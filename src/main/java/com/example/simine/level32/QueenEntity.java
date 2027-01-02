package com.example.simine.level32;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Королева Скелетов. С ней разговаривают; бить её не стоит. */
public class QueenEntity extends PathfinderMob {

    /** Жесты Королевы; число - длительность в тиках. */
    public enum Emote {
        IDLE(0), APPEAR(60), GREET(60), TALK(80), NOD(70), LAUGH(60), DISPLEASED(60), ANGRY(80), SWEEP(60), FAREWELL(100);

        public final int length;

        Emote(int length) { this.length = length; }
    }

    // номер жеста и счётчик, чтобы повтор того же жеста тоже был виден клиенту
    private static final EntityDataAccessor<Integer> EMOTE =
            SynchedEntityData.defineId(QueenEntity.class, EntityDataSerializers.INT);

    private int plays;
    /** Тик клиента, когда начался нынешний жест. */
    public int emoteStart;

    public QueenEntity(EntityType<? extends QueenEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes();
    }

    public Emote emote() { return Emote.values()[entityData.get(EMOTE) & 15]; }

    void play(Emote emote) {
        entityData.set(EMOTE, (++plays << 4) | emote.ordinal());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(EMOTE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (EMOTE.equals(key)) emoteStart = tickCount;
    }

    void face(Entity who) {
        float yaw = (float) Math.toDegrees(Math.atan2(who.getZ() - getZ(), who.getX() - getX())) - 90.0F;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 24.0F, 1.0F));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && random.nextInt(3) == 0) {
            level().addParticle(random.nextBoolean() ? ParticleTypes.SOUL : ParticleTypes.SMOKE,
                    getRandomX(1.6), getY() + random.nextDouble() * 0.6, getRandomZ(1.6), 0, 0.02, 0);
        }
        Emote emote = emote();
        if (level().isClientSide && tickCount - emoteStart < emote.length
                && (emote == Emote.ANGRY || emote == Emote.APPEAR || emote == Emote.SWEEP)) {
            for (int i = 0; i < 4; i++) {
                double a = tickCount * 0.45 + i * Math.PI / 2;
                double up = (tickCount * 0.09 + i * 0.7) % 3.2;
                level().addParticle(emote == Emote.ANGRY ? ParticleTypes.WITCH : ParticleTypes.SOUL_FIRE_FLAME,
                        getX() + Math.cos(a) * 1.3, getY() + up, getZ() + Math.sin(a) * 1.3, 0, 0.03, 0);
            }
        }
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) QueenDialogue.open(server);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof ServerPlayer player) Level32Manager.insulted(player);
        return false;
    }

    @Override
    public boolean isPushable() { return false; }
}
