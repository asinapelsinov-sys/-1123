package com.example.simine.boss;

import com.example.simine.Sfx;
import com.example.simine.mobs.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Пожиратель Времени: выход из земли, три фазы, семь атак и долгая смерть. */
public class TimeEaterEntity extends Monster {

    public static final int EMERGE = 0, FIGHT = 1, DYING = 2;
    public static final int NONE = 0, DASH = 1, SWIPE = 2, BITE = 3, BEAM = 4, CLONES = 5, LEAP = 6, FIRE = 7, ROAR = 8;
    /** Обряд с сердцем (RITUAL тиков), потом 200 тиков выхода из земли. */
    public static final int RITUAL = 80, EMERGE_TICKS = RITUAL + 200, DEATH_TICKS = 280;
    public static final int IMPACT = 182;
    /** Длительности атак по номерам. */
    private static final int[] LENGTH = {0, 46, 26, 34, 74, 40, 80, 90, 50};

    private static final EntityDataAccessor<Integer> STATE = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> STATE_START = data(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> ATTACK = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ATTACK_START = data(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> PHASE = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> BEAM_YAW = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BEAM_PITCH = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> BEAM_LENGTH = data(EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<BlockPos> ALTAR_POS = data(EntityDataSerializers.BLOCK_POS);

    private static <T> EntityDataAccessor<T> data(net.minecraft.network.syncher.EntityDataSerializer<T> serializer) {
        return SynchedEntityData.defineId(TimeEaterEntity.class, serializer);
    }

    /** Огненное пятно: предупреждает, а потом взрывается. */
    private record Flame(Vec3 at, long boom) { }

    private final List<Flame> flames = new ArrayList<>();
    private final Set<UUID> struck = new HashSet<>();
    private BlockPos altar;
    private Vec3 dash = Vec3.ZERO;
    private Vec3 landing;
    private int cooldown = 30;
    private int lonely;
    private int lastAttack;

    public TimeEaterEntity(EntityType<? extends TimeEaterEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 600.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    void begin(BlockPos altar) {
        this.altar = altar;
        entityData.set(ALTAR_POS, altar);
        setState(EMERGE);
    }

    private void setState(int state) {
        entityData.set(STATE, state);
        entityData.set(STATE_START, level().getGameTime());
        entityData.set(ATTACK, NONE);
    }

    private void setAttack(int attack) {
        entityData.set(ATTACK, attack);
        entityData.set(ATTACK_START, level().getGameTime());
        struck.clear();
        if (attack != NONE) lastAttack = attack;
    }

    public int state() { return entityData.get(STATE); }
    public int attack() { return entityData.get(ATTACK); }
    public int phase() { return entityData.get(PHASE); }
    public float beamYaw() { return entityData.get(BEAM_YAW); }
    public float beamPitch() { return entityData.get(BEAM_PITCH); }
    public float beamLength() { return entityData.get(BEAM_LENGTH); }
    public float stateAge(float partial) { return level().getGameTime() - entityData.get(STATE_START) + partial; }
    public float attackAge(float partial) { return level().getGameTime() - entityData.get(ATTACK_START) + partial; }

    public BlockPos altarPos() { return entityData.get(ALTAR_POS); }

    private static double smooth(double k) {
        k = Math.max(0, Math.min(1, k));
        return k * k * (3 - 2 * k);
    }

    /** Насколько (в блоках) тело поднято над землёй во время смерти: взлёт, зависание, падение и отскок. */
    public static float deathLift(float t) {
        if (t < 90) return 0.0F;
        if (t < 150) return (float) (6.0 * smooth((t - 90) / 60.0));
        if (t < 170) return 6.0F + net.minecraft.util.Mth.sin(t * 0.9F) * 0.15F;
        if (t < IMPACT) {
            float k = (t - 170) / (IMPACT - 170);
            return 6.0F * (1.0F - k * k * k);
        }
        return t < IMPACT + 12 ? net.minecraft.util.Mth.sin(net.minecraft.util.Mth.PI * (t - IMPACT) / 12.0F) * 0.6F : 0.0F;
    }

    public Vec3 mouth(float yaw) {
        return position().add(Vec3.directionFromRotation(0, yaw).scale(2.3)).add(0, 1.65, 0);
    }

    @Override
    protected void registerGoals() {
        // всем управляет tick(): обычные цели мобов мешали бы атакам
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, EMERGE);
        builder.define(STATE_START, 0L);
        builder.define(ATTACK, NONE);
        builder.define(ATTACK_START, 0L);
        builder.define(PHASE, 1);
        builder.define(BEAM_YAW, 0.0F);
        builder.define(BEAM_PITCH, 0.0F);
        builder.define(BEAM_LENGTH, 0.0F);
        builder.define(ALTAR_POS, BlockPos.ZERO);
    }

    // ------------------------------------------------------------------ тик

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientEffects();
            return;
        }
        if (!isAlive()) return;
        ServerLevel level = (ServerLevel) level();
        switch (state()) {
            case EMERGE -> emerge(level);
            case DYING -> dying(level);
            default -> fight(level);
        }
    }

    private List<Player> players(double range) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(range),
                p -> p.isAlive() && !p.isSpectator());
    }

    private void emerge(ServerLevel level) {
        float age = stateAge(0);
        float t = age - RITUAL;
        setDeltaMovement(Vec3.ZERO);
        if (age < 5) {
            for (Player p : players(40)) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, EMERGE_TICKS + 40, 4, false, false));
        }
        if (t < 0) {
            ritual(level, (int) age);
            return;
        }
        if (t < 135 && tickCount % 2 == 0) {   // земля трескается и летит вверх
            dirt(level, 40, 2.0);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.3, getZ(), 20, 2.2, 0.2, 2.2, 0.05);
        }
        if (t == 8 || t == 30) {   // лапы пробивают землю
            sound(Sfx.of("entity.generic.explode"), 3.0F, 0.7F);
            dirt(level, 150, 1.5);
        }
        if (t % 24 == 1 && t < 110) sound(Sfx.of("entity.warden.dig"), 3.0F, 0.6F);
        if (t % 40 == 5 && t < 140) sound(Sfx.of("entity.warden.heartbeat"), 4.0F, 0.5F);
        if (t >= 108 && t < 128) {   // стряхивает землю
            if (t % 4 == 0) sound(Sfx.of("entity.wolf.shake"), 3.0F, 0.4F);
            dirt(level, 30, 1.8);
        }
        if (t == 137) sound(ModSounds.of("eater.roar"), 6.0F, 1.0F);
        if (t > 137 && t < 172 && t % 8 == 0) shockParticles(level, 2 + (t - 137) * 0.25);
        if (t == 182) {   // обрушивает передние лапы
            sound(Sfx.of("entity.generic.explode"), 5.0F, 0.5F);
            shockParticles(level, 8);
            dirt(level, 200, 3.0);
        }
        if (age >= EMERGE_TICKS) {
            int crowd = Math.max(1, players(48).size());
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(1024, 600 + 200 * (crowd - 1)));
            setHealth(getMaxHealth());
            setState(FIGHT);
        }
    }

    /** Сердце поднимается над алтарём и уходит в него (саму картинку рисует клиент). */
    private void ritual(ServerLevel level, int age) {
        if (altar == null) return;
        double x = altar.getX() + 0.5, y = altar.getY() + 1.0, z = altar.getZ() + 0.5;
        if (age == 1) level.playSound(null, altar, Sfx.of("block.end_portal_frame.fill"), SoundSource.BLOCKS, 2.0F, 0.5F);
        if (age == 18) level.playSound(null, altar, Sfx.of("block.beacon.activate"), SoundSource.BLOCKS, 2.0F, 0.6F);
        if (age % 14 == 6 && age < 70) level.playSound(null, altar, Sfx.of("entity.warden.heartbeat"), SoundSource.BLOCKS,
                2.0F, 0.6F + age / 90.0F);
        if (age % 2 == 0) level.sendParticles(violet(1.0F), x, y + 0.4, z, 8, 1.2, 0.5, 1.2, 0);
        if (age == 66) {
            BlockState state = level.getBlockState(altar);
            if (state.is(ModBoss.ALTAR)) level.setBlock(altar, state.setValue(BlockStateProperties.LIT, true), 3);
            level.playSound(null, altar, Sfx.of("block.end_portal.spawn"), SoundSource.BLOCKS, 1.0F, 0.5F);
            level.sendParticles(ParticleTypes.FLASH, x, y + 0.5, z, 1, 0, 0, 0, 0);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y + 0.4, z, 200, 0.3, 0.5, 0.3, 0.3);
        }
        if (age > 66) {   // волна бежит по земле от алтаря туда, откуда он вылезет
            double k = (age - 66) / (double) (RITUAL - 66);
            level.sendParticles(violet(2.0F), x + (getX() - x) * k, getY() + 0.2, z + (getZ() - z) * k, 25, 0.3, 0.1, 0.3, 0);
        }
    }

    private void dirt(ServerLevel level, int count, double spread) {
        BlockState under = level.getBlockState(getOnPos());
        ParticleOptions dirt = new BlockParticleOption(ParticleTypes.BLOCK, under.isAir() ? Blocks.DIRT.defaultBlockState() : under);
        level.sendParticles(dirt, getX(), getY() + 0.2, getZ(), count, spread, 0.1, spread, 0.4);
    }

    private void fight(ServerLevel level) {
        List<Player> around = players(64);
        lonely = around.isEmpty() ? lonely + 1 : 0;
        if (lonely > 600) {   // все ушли или погибли: уходит под землю и возвращает сердце
            spawnAtLocation(new ItemStack(com.example.simine.mobs.ModMobs.MOTH_HEART));
            finish();
            return;
        }
        tickFlames(level);

        int phase = getHealth() > getMaxHealth() * 0.66F ? 1 : getHealth() > getMaxHealth() * 0.33F ? 2 : 3;
        if (phase > phase()) {
            entityData.set(PHASE, phase);
            setNoGravity(false);
            setAttack(ROAR);
        }

        Player target = null;
        for (Player p : around) {
            if (!p.isCreative() && (target == null || distanceToSqr(p) < distanceToSqr(target))) target = p;
        }
        if (target == null && !around.isEmpty()) target = around.get(0);   // в творческом можно посмотреть на атаки
        setTarget(target != null && !target.isCreative() ? target : null);

        if (attack() != NONE) {
            getNavigation().stop();
            runAttack(level, target);
            if (attackAge(0) >= LENGTH[attack()]) {
                setAttack(NONE);
                setNoGravity(false);
                cooldown = phase() == 1 ? 30 : phase() == 2 ? 22 : 12;
            }
            return;
        }
        if (target == null) return;
        face(target, 12.0F);
        if (tickCount % 5 == 0) getNavigation().moveTo(target, 1.0 + 0.15 * (phase() - 1));
        if (--cooldown <= 0) choose(target);
    }

    private void choose(Player target) {
        double d = distanceTo(target);
        List<Integer> options = new ArrayList<>();
        if (d < 6.5) {
            options.add(SWIPE);
            options.add(BITE);
        } else {
            options.add(DASH);
            if (d > 20) return;   // сначала подойти
        }
        if (d < 12) options.add(DASH);
        if (phase() >= 2) {
            options.add(BEAM);
            if (level().getEntitiesOfClass(EvilCloneEntity.class, getBoundingBox().inflate(48)).isEmpty()) options.add(CLONES);
        }
        if (phase() >= 3) {
            options.add(LEAP);
            options.add(FIRE);
        }
        if (options.stream().anyMatch(a -> a != lastAttack)) options.removeIf(a -> a == lastAttack);
        int attack = options.get(random.nextInt(options.size()));
        setAttack(attack);
        dash = flat(target.position().subtract(position()));
    }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = new Vec3(v.x, 0, v.z);
        return f.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : f.normalize();
    }

    private void face(Entity target, float maxTurn) {
        float want = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90.0F;
        look(net.minecraft.util.Mth.approachDegrees(getYRot(), want, maxTurn));
    }

    private void look(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void lookAlong(Vec3 dir) {
        look((float) Math.toDegrees(Math.atan2(dir.z, dir.x)) - 90.0F);
    }

    // ------------------------------------------------------------------ атаки

    private void runAttack(ServerLevel level, Player target) {
        int t = (int) attackAge(0);
        switch (attack()) {
            case DASH -> {
                if (t < 20) {
                    if (t < 16 && target != null) dash = flat(target.position().subtract(position()));
                    lookAlong(dash);
                    if (t == 1) sound(ModSounds.of("eater.growl"), 3.0F, 1.2F);
                } else if (t < 36) {
                    lookAlong(dash);
                    move(MoverType.SELF, dash.scale(1.15).add(0, -0.3, 0));
                    for (Player p : players(1.2)) strike(p, 16.0F, dash.scale(1.6), 0.6);
                    level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 14, 1.0, 1.0, 1.0, 0.02);
                }
            }
            case SWIPE -> {
                if (t < 10 && target != null) face(target, 10.0F);
                if (t == 13) {
                    sound(Sfx.of("entity.player.attack.sweep"), 3.0F, 0.4F);
                    Vec3 look = Vec3.directionFromRotation(0, getYRot());
                    Vec3 front = position().add(look.scale(3));
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, getY() + 1, front.z, 8, 1.6, 0.4, 1.6, 0);
                    cone(look, 5.8, 0.1, 15.0F, 1.4, 0.4);
                }
            }
            case BITE -> {
                if (t < 14 && target != null) face(target, 9.0F);
                Vec3 look = Vec3.directionFromRotation(0, getYRot());
                if (t >= 15 && t < 19) move(MoverType.SELF, look.scale(0.55).add(0, -0.2, 0));
                if (t == 18) {
                    sound(Sfx.of("entity.ravager.attack"), 3.0F, 0.5F);
                    for (Player p : cone(look, 5.8, 0.55, 22.0F, 0.6, 0.2)) {
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                        heal(20.0F);   // пожирает время жертвы
                        level.sendParticles(ParticleTypes.SOUL, p.getX(), p.getY() + 1, p.getZ(), 20, 0.3, 0.5, 0.3, 0.05);
                    }
                }
            }
            case BEAM -> beam(level, target, t);
            case CLONES -> {
                if (t == 1) sound(ModSounds.of("eater.growl"), 4.0F, 0.6F);
                if (t == 20) summonClones(level);
            }
            case LEAP -> leap(level, target, t);
            case FIRE -> {
                if (t == 1) sound(ModSounds.of("eater.roar"), 5.0F, 1.3F);
                if (t >= 16 && t < 70 && t % 7 == 0) {
                    for (Player p : players(32)) {
                        addFlame(p.position(), level.getGameTime() + 20);
                        for (int i = 0; i < 2; i++) {
                            addFlame(p.position().add((random.nextDouble() - 0.5) * 9, 0, (random.nextDouble() - 0.5) * 9),
                                    level.getGameTime() + 20);
                        }
                    }
                }
                if (t == 30 || t == 58) {   // кольца огня вокруг босса: перепрыгнуть или отойти
                    for (double r = 5; r <= 11; r += 3) {
                        for (int i = 0; i < r * 2; i++) {
                            double a = Math.PI * 2 * i / (r * 2);
                            addFlame(position().add(Math.cos(a) * r, 0, Math.sin(a) * r), level.getGameTime() + 14 + (long) r * 2);
                        }
                    }
                }
            }
            case ROAR -> {
                if (t == 1) {
                    sound(ModSounds.of("eater.roar"), 6.0F, phase() == 3 ? 0.8F : 1.0F);
                    shockParticles(level, 8);
                    for (Player p : players(9)) {
                        Vec3 away = flat(p.position().subtract(position()));
                        p.push(away.x * 1.4, 0.6, away.z * 1.4);
                        p.hurtMarked = true;
                    }
                }
            }
            default -> { }
        }
    }

    private void strike(Player p, float damage, Vec3 push, double up) {
        if (!struck.add(p.getUUID())) return;
        if (p.hurt(damageSources().mobAttack(this), damage)) {
            p.push(push.x, up, push.z);
            p.hurtMarked = true;
        }
    }

    private List<Player> cone(Vec3 look, double reach, double minDot, float damage, double push, double up) {
        List<Player> hit = new ArrayList<>();
        for (Player p : players(reach)) {
            Vec3 to = p.position().subtract(position());
            if (to.horizontalDistance() > reach || flat(to).dot(look) < minDot || Math.abs(to.y) > 4) continue;
            if (p.hurt(damageSources().mobAttack(this), damage)) {
                p.push(look.x * push, up, look.z * push);
                p.hurtMarked = true;
                hit.add(p);
            }
        }
        return hit;
    }

    private void beam(ServerLevel level, Player target, int t) {
        if (t == 1) sound(Sfx.of("entity.warden.sonic_charge"), 4.0F, 0.6F);
        if (target != null && t < 24) {
            face(target, 14.0F);
            Vec3 to = target.position().add(0, 1, 0).subtract(mouth(getYRot()));
            entityData.set(BEAM_PITCH, (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
        } else if (target != null && t >= 30) {
            face(target, phase() == 3 ? 2.2F : 1.3F);   // луч медленно ведёт за целью: от него можно убежать
        }
        entityData.set(BEAM_YAW, getYRot());
        Vec3 from = mouth(getYRot());
        Vec3 dir = Vec3.directionFromRotation(beamPitch(), beamYaw());
        HitResult wall = level.clip(new ClipContext(from, from.add(dir.scale(30)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        float length = (float) wall.getLocation().distanceTo(from);
        entityData.set(BEAM_LENGTH, length);
        if (t == 30) sound(ModSounds.of("eater.beam"), 5.0F, 1.0F);
        if (t >= 30 && t < 66) {
            for (Player p : players(34)) {
                Vec3 centre = p.getBoundingBox().getCenter();
                double along = Math.max(0, Math.min(length, centre.subtract(from).dot(dir)));
                if (centre.distanceTo(from.add(dir.scale(along))) < 1.35) {
                    p.hurt(damageSources().indirectMagic(this, this), 9.0F);
                }
            }
            Vec3 end = from.add(dir.scale(length));
            level.sendParticles(ParticleTypes.WITCH, end.x, end.y, end.z, 10, 0.4, 0.4, 0.4, 0.1);
        }
    }

    private void summonClones(ServerLevel level) {
        int made = 0;
        for (Player p : players(40)) {
            if (made >= 4) break;
            // один игрок в бою - две копии, чтобы было потруднее
            int copies = players(40).size() == 1 && phase() == 3 ? 2 : 1;
            for (int i = 0; i < copies; i++) {
                EvilCloneEntity clone = ModBoss.CLONE.create(level);
                if (clone == null) continue;
                double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * 3;
                clone.moveTo(p.getX() + Math.cos(a) * r, p.getY(), p.getZ() + Math.sin(a) * r, p.getYRot(), 0);
                if (!level.noCollision(clone)) clone.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
                clone.copy(p, this);
                level.addFreshEntity(clone);
                made++;
            }
        }
        if (made > 0) sound(Sfx.of("entity.illusioner.mirror_move"), 4.0F, 0.6F);
    }

    private void leap(ServerLevel level, Player target, int t) {
        if (t < 14) {
            if (target != null) face(target, 10.0F);
            return;
        }
        if (t == 14) {
            sound(Sfx.of("entity.ravager.roar"), 4.0F, 0.7F);
            setNoGravity(true);
            landing = target != null ? target.position() : position();
        }
        if (t < 28) {
            move(MoverType.SELF, new Vec3(0, 1.5, 0));
        } else if (t < 54) {
            if (target != null && t < 46) landing = target.position();   // последние тики точка уже не двигается
            setPos(landing.x, landing.y + headroom(landing), landing.z);
            if (t % 2 == 0) {
                for (int i = 0; i < 32; i++) {
                    double a = Math.PI * 2 * i / 32;
                    level.sendParticles(violet(1.8F), landing.x + Math.cos(a) * 5, landing.y + 0.15,
                            landing.z + Math.sin(a) * 5, 1, 0, 0, 0, 0);
                }
            }
        } else if (t == 54) {
            setNoGravity(false);
            move(MoverType.SELF, new Vec3(0, -22, 0));
            sound(Sfx.of("entity.generic.explode"), 5.0F, 0.5F);
            shockParticles(level, 5);
            for (Player p : players(6)) {
                if (p.position().subtract(position()).horizontalDistance() > 5.3 || Math.abs(p.getY() - getY()) > 4) continue;
                Vec3 away = flat(p.position().subtract(position()));
                if (p.hurt(damageSources().mobAttack(this), 24.0F)) {
                    p.push(away.x, 0.9, away.z);
                    p.hurtMarked = true;
                }
            }
        }
    }

    /** Как высоко можно зависнуть над точкой: в пещере - под самым потолком, а не внутри камня. */
    private double headroom(Vec3 at) {
        Vec3 from = at.add(0, 1, 0);
        HitResult roof = level().clip(new ClipContext(from, from.add(0, 23, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        return Math.max(0.2, Math.min(20.0, roof.getLocation().y - at.y - getBbHeight() - 0.2));
    }

    private void addFlame(Vec3 at, long boom) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 3, at.z).mutable();
        for (int i = 0; i < 10 && level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty(); i++) {
            pos.move(0, -1, 0);
        }
        flames.add(new Flame(new Vec3(at.x, pos.getY(), at.z), boom));
    }

    private void tickFlames(ServerLevel level) {
        long now = level.getGameTime();
        flames.removeIf(f -> {
            if (now < f.boom()) {
                if (now % 3 == 0) level.sendParticles(violet(1.0F), f.at().x, f.at().y + 0.1, f.at().z, 6, 0.6, 0.0, 0.6, 0);
                return false;
            }
            level.sendParticles(violet(2.6F), f.at().x, f.at().y + 1.2, f.at().z, 24, 0.35, 1.0, 0.35, 0);
            level.sendParticles(ParticleTypes.DRAGON_BREATH, f.at().x, f.at().y + 0.2, f.at().z, 12, 0.5, 0.2, 0.5, 0.03);
            if (random.nextInt(3) == 0) level.playSound(null, f.at().x, f.at().y, f.at().z, Sfx.of("item.firecharge.use"),
                    SoundSource.HOSTILE, 1.0F, 0.6F);
            for (Player p : players(40)) {
                if (p.position().subtract(f.at()).horizontalDistance() < 1.5 && p.getY() > f.at().y - 1 && p.getY() < f.at().y + 0.9
                        && p.hurt(damageSources().indirectMagic(this, this), 10.0F)) {
                    p.setRemainingFireTicks(80);
                }
            }
            return true;
        });
    }

    private static DustParticleOptions violet(float size) {
        return new DustParticleOptions(new Vector3f(0.62F, 0.15F, 1.0F), size);
    }

    private void shockParticles(ServerLevel level, double radius) {
        for (int i = 0; i < 80; i++) {
            double a = Math.PI * 2 * i / 80;
            level.sendParticles(violet(2.2F), getX() + Math.cos(a) * radius, getY() + 0.3, getZ() + Math.sin(a) * radius, 2, 0.2, 0.2, 0.2, 0);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
    }

    // ------------------------------------------------------------------ смерть

    private void dying(ServerLevel level) {
        float t = stateAge(0);
        setDeltaMovement(Vec3.ZERO);
        if (!onGround()) move(MoverType.SELF, new Vec3(0, -1.0, 0));   // умер в прыжке - сначала опускается
        flames.clear();
        double height = getY() + 2 + deathLift(t);
        if (t == 2) sound(ModSounds.of("eater.death"), 6.0F, 1.0F);
        if (t == 52 || t == 70) {   // подкашиваются лапы
            sound(Sfx.of("entity.ravager.step"), 4.0F, 0.4F);
            dirt(level, 80, 2.0);
        }
        if (t % 4 == 0 && t < 170) {
            level.sendParticles(ParticleTypes.END_ROD, getX(), height, getZ(), (int) (t / 10), 1.2, 1.0, 1.2, 0.15);
            level.sendParticles(violet(2.5F), getX(), height, getZ(), 20, 1.6, 1.4, 1.6, 0);
        }
        if (t % 20 == 10 && t > 80 && t < 170) sound(Sfx.of("block.bell.resonate"), 4.0F, 0.5F + t / 200.0F);
        if (t > 90 && t < 165 && t % 2 == 0) {   // пыль тянется вверх следом
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.5, getZ(), 25, 2.0, 0.3, 2.0, 0.1);
        }
        if (t == 150) level.sendParticles(ParticleTypes.FLASH, getX(), height, getZ(), 4, 1, 1, 1, 0);
        if (t == 170) sound(Sfx.of("item.trident.riptide_3"), 5.0F, 0.5F);
        if (t == IMPACT) {   // удар о землю
            sound(Sfx.of("entity.generic.explode"), 8.0F, 0.45F);
            sound(Sfx.of("entity.lightning_bolt.thunder"), 8.0F, 0.6F);
            shockParticles(level, 6);
            shockParticles(level, 11);
            dirt(level, 500, 4.0);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3, getZ(), 80, 3.5, 0.2, 3.5, 0.03);
        }
        if (t > 240 && t % 3 == 0) {   // тает и уходит в землю
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.5, getZ(), 12, 1.6, 0.3, 1.6, 0.05);
            level.sendParticles(violet(2.0F), getX(), getY() + 0.5, getZ(), 30, 1.8, 0.5, 1.8, 0);
        }
        if (t >= DEATH_TICKS) {
            ItemEntity fang = new ItemEntity(level, getX(), getY() + 1.5, getZ(), new ItemStack(ModBoss.FANG), 0, 0.25, 0);
            fang.setUnlimitedLifetime();
            fang.setGlowingTag(true);
            level.addFreshEntity(fang);
            ExperienceOrb.award(level, position(), 2000);
            for (Player p : players(64)) p.displayClientMessage(Component.literal("§dВремя снова течёт своим чередом..."), false);
            finish();
        }
    }

    /** Убрать копии, погасить алтарь и исчезнуть. */
    private void finish() {
        level().getEntitiesOfClass(EvilCloneEntity.class, getBoundingBox().inflate(96)).forEach(Entity::discard);
        if (altar != null && level().getBlockState(altar).is(ModBoss.ALTAR)) {
            level().setBlock(altar, level().getBlockState(altar).setValue(BlockStateProperties.LIT, false), 3);
        }
        discard();
    }

    // ------------------------------------------------------------------ урон и прочее

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (state() != FIGHT || attack() == ROAR || source.is(DamageTypeTags.IS_FALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.getEntity() instanceof TimeEaterEntity || source.getEntity() instanceof EvilCloneEntity) {
            return false;
        }
        return super.hurt(source, Math.min(amount, 30.0F));   // нельзя убить одним сверхударом
    }

    /** Вместо обычной смерти начинается катсцена; /kill действует как всегда. */
    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (state() != DYING) {
                TimeEaterData.set(((ServerLevel) level()).getServer(), true);   // второй раз не призвать
                setState(DYING);
                setNoGravity(false);
            }
            setHealth(1.0F);
            return;
        }
        super.die(source);
    }

    private void clientEffects() {
        if (state() != FIGHT) return;
        if (random.nextInt(phase() == 1 ? 4 : 1) == 0) {
            level().addParticle(phase() == 3 ? ParticleTypes.DRAGON_BREATH : ParticleTypes.REVERSE_PORTAL,
                    getRandomX(0.8), getRandomY() + 0.3, getRandomZ(0.8), 0, 0.01, 0);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    @Override
    protected SoundEvent getAmbientSound() { return state() == FIGHT ? ModSounds.of("eater.growl") : null; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return Sfx.of("entity.ravager.hurt"); }

    @Override
    public float getVoicePitch() { return 0.7F; }

    @Override
    protected float getSoundVolume() { return 2.5F; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected boolean canRide(Entity vehicle) { return false; }

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    protected boolean shouldDespawnInPeaceful() { return false; }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160.0 * 160.0; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("state", state());
        tag.putInt("phase", phase());
        tag.putLong("stateStart", entityData.get(STATE_START));
        if (altar != null) tag.putLong("altar", altar.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(STATE, tag.getInt("state"));
        entityData.set(PHASE, Math.max(1, tag.getInt("phase")));
        entityData.set(STATE_START, tag.getLong("stateStart"));
        if (tag.contains("altar")) {
            altar = BlockPos.of(tag.getLong("altar"));
            entityData.set(ALTAR_POS, altar);
        }
        setNoGravity(false);
    }
}
