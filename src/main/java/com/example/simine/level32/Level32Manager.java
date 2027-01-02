package com.example.simine.level32;

import com.example.simine.Sfx;
import com.example.simine.network.AdminPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Кто сейчас на уровне, кто его ведёт, как он оттуда выйдет и как Королева наказывает. */
public final class Level32Manager {

    /** Вид AdminPayload: показать на клиенте катсцену прибытия. */
    public static final int ARRIVE = 20;
    /** Вид AdminPayload: на клиенте темнота падения в яму. */
    public static final int FALL = 21;
    private static final int GROUND = Level32.GROUND;

    private enum Punishment { NONE, TEAR, HUNT, SWALLOW }

    private static final class Visit {
        int ticks;
        BelleEntity belle;
        QueenEntity queen;
        Punishment punishment = Punishment.NONE;
        int time;
        Vec3 mirage;
        int mirages;
        final Trials trials = new Trials();

        void dispose() {
            trials.close();
            if (belle != null) belle.discard();
            if (queen != null) queen.discard();
        }
    }

    private static final Map<UUID, Visit> VISITS = new HashMap<>();

    private Level32Manager() {}

    // ------------------------------------------------------------------ откуда пришли

    private static final class Store extends SavedData {
        private final CompoundTag homes = new CompoundTag();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("homes", homes);
            return tag;
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            store.homes.merge(tag.getCompound("homes"));
            return store;
        }
    }

    private static Store store(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Store::new, Store::load, null), "simine_level32");
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(Level32Manager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> VISITS.clear());
    }

    public static void enter(ServerPlayer player) {
        enter(player, player.position());
    }

    static void enter(ServerPlayer player, Vec3 home) {
        ServerLevel level = player.server.getLevel(Level32.DIM);
        if (level == null) {
            player.displayClientMessage(Component.literal("Уровень 32 не загрузился: перезапустите мир"), false);
            return;
        }
        if (player.level().dimension() != Level32.DIM) {
            CompoundTag tag = new CompoundTag();
            tag.putString("dim", player.level().dimension().location().toString());
            tag.putDouble("x", home.x);
            tag.putDouble("y", home.y);
            tag.putDouble("z", home.z);
            Store store = store(player.server);
            store.homes.put(player.getStringUUID(), tag);
            store.setDirty();
        }
        int x = player.getBlockX(), z = player.getBlockZ();
        level.getChunk(x >> 4, z >> 4);
        // расчищаем место прибытия, чтобы не оказаться внутри ствола
        for (BlockPos pos : BlockPos.betweenClosed(x - 2, GROUND, z - 2, x + 2, GROUND + 5, z + 2)) {
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
        player.stopRiding();
        player.teleportTo(level, x + 0.5, GROUND, z + 0.5, player.getYRot(), 0.0F);
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 260, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 220, 6, false, false));
        Visit old = VISITS.put(player.getUUID(), new Visit());
        if (old != null) old.dispose();
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + 0.5, GROUND + 0.2, z + 0.5, 120, 0.2, 0.05, 0.2, 0.22);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, GROUND + 0.2, z + 0.5, 60, 1.2, 0.1, 1.2, 0.04);
        QueenDialogue.forget(player.getUUID());
        ServerPlayNetworking.send(player, new AdminPayload(ARRIVE, 0, ""));
    }

    /** Вернуть туда, откуда провалился. */
    public static void leave(ServerPlayer player) {
        CompoundTag tag = store(player.server).homes.getCompound(player.getStringUUID());
        ServerLevel target = player.server.overworld();
        Vec3 at = Vec3.atBottomCenterOf(target.getSharedSpawnPos());
        if (tag.contains("dim")) {
            ServerLevel saved = player.server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    ResourceLocation.parse(tag.getString("dim"))));
            if (saved != null && saved.dimension() != Level32.DIM) {
                target = saved;
                at = new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            }
        }
        cleanup(player.getUUID());
        player.teleportTo(target, at.x, at.y + 0.2, at.z, player.getYRot(), 0.0F);
        player.resetFallDistance();
        target.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 60, 0.4, 0.8, 0.4, 0.03);
        target.playSound(null, BlockPos.containing(at), Sfx.of("block.respawn_anchor.deplete"), SoundSource.PLAYERS, 1.0F, 0.6F);
    }

    private static void cleanup(UUID id) {
        Visit visit = VISITS.remove(id);
        if (visit == null) return;
        visit.dispose();
        QueenDialogue.forget(id);
    }

    // ------------------------------------------------------------------ приговоры

    static boolean punished(ServerPlayer player) {
        Visit visit = VISITS.get(player.getUUID());
        return visit != null && visit.punishment != Punishment.NONE;
    }

    static boolean nearQueen(ServerPlayer player) {
        Visit visit = VISITS.get(player.getUUID());
        return visit != null && visit.queen != null && player.distanceTo(visit.queen) < 12
                && player.level() == visit.queen.level();
    }

    static void release(ServerPlayer player) {
        Visit visit = VISITS.get(player.getUUID());
        if (visit != null) visit.time = 100;   // дослушать прощание
        gesture(player, QueenEntity.Emote.FAREWELL);
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 140, 0, false, false));
    }

    static void tear(ServerPlayer player) {
        gesture(player, QueenEntity.Emote.ANGRY);
        punish(player, Punishment.TEAR);
    }

    static void hunt(ServerPlayer player) {
        gesture(player, QueenEntity.Emote.SWEEP);
        punish(player, Punishment.HUNT);
    }

    private static void punish(ServerPlayer player, Punishment punishment) {
        Visit visit = VISITS.computeIfAbsent(player.getUUID(), id -> new Visit());
        if (visit.punishment == Punishment.HUNT || visit.punishment == Punishment.SWALLOW) return;
        visit.punishment = punishment;
        visit.time = 0;
        visit.mirage = null;
        visit.mirages = 0;
        player.playNotifySound(Sfx.of("entity.wither.ambient"), SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    /** Королеву ударили. */
    static void insulted(ServerPlayer player) {
        if (punished(player)) return;
        say(player, "§5Ты поднял руку на хозяйку леса. Что ж, давай поиграем.");
        hunt(player);
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private static void kill(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            leave(player);
            return;
        }
        player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
        cleanup(player.getUUID());
    }

    /** Жест Королевы, которая разговаривает с этим игроком. */
    static void gesture(ServerPlayer player, QueenEntity.Emote emote) {
        Visit visit = VISITS.get(player.getUUID());
        if (visit != null && visit.queen != null) visit.queen.play(emote);
    }

    static void skipTrials(ServerPlayer player) {
        Visit visit = VISITS.get(player.getUUID());
        if (visit != null) visit.trials.skip();
    }

    // ------------------------------------------------------------------ тик

    private static void tick(MinecraftServer server) {
        // духи-проводники тех, кто ушёл с уровня, исчезают
        VISITS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null && player.isAlive() && player.level().dimension() == Level32.DIM) return false;
            entry.getValue().dispose();
            QueenDialogue.forget(entry.getKey());
            return true;
        });
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level().dimension() != Level32.DIM || !player.isAlive()) continue;
            Visit visit = VISITS.computeIfAbsent(player.getUUID(), id -> new Visit());
            visit.ticks++;
            ServerLevel level = player.serverLevel();
            switch (visit.punishment) {
                case TEAR -> tearTick(level, player, visit);
                case HUNT -> huntTick(level, player, visit);
                case SWALLOW -> swallowTick(level, player, visit);
                default -> guide(level, player, visit);
            }
        }
    }

    private static void guide(ServerLevel level, ServerPlayer player, Visit visit) {
        if (visit.time > 0) {   // отпущен: ждём конца прощания
            if (--visit.time == 0) leave(player);
            return;
        }
        if (visit.ticks % 700 == 400) say(player, "§7" + Whispers.random(player.getRandom()));
        if (visit.queen != null && (visit.queen.isRemoved() || player.distanceTo(visit.queen) > 64)) {
            visit.queen.discard();
            visit.queen = null;
        }
        if (visit.queen != null) return;
        visit.trials.tick(level, player, visit.ticks);
        if (!visit.trials.done() || visit.ticks % 20 != 0) return;
        if (visit.belle == null || visit.belle.isRemoved()) {
            BelleEntity belle = Level32.BELLE.create(level);
            if (belle == null) return;
            double facing = Math.toRadians(player.getYRot() + 90);
            Vec3 spot = new Vec3(player.getX() + Math.cos(facing) * 9, GROUND, player.getZ() + Math.sin(facing) * 9);
            belle.moveTo(spot.x, spot.y, spot.z, player.getYRot() + 180.0F, 0);
            double angle = facing + (player.getRandom().nextDouble() - 0.5);
            belle.lead(player, new Vec3(player.getX() + Math.cos(angle) * 60, GROUND, player.getZ() + Math.sin(angle) * 60));
            level.addFreshEntity(belle);
            level.sendParticles(ParticleTypes.SOUL, spot.x, spot.y + 1, spot.z, 60, 0.4, 0.8, 0.4, 0.04);
            say(player, "§6Белль молча манит тебя за собой.");
            visit.belle = belle;
        }
    }

    /** Белль привела гостя: расчищаем поляну, ставим трон, она становится Королевой. */
    static void reveal(ServerPlayer player, BelleEntity belle) {
        Visit visit = VISITS.get(player.getUUID());
        if (visit == null || visit.belle != belle) return;
        ServerLevel level = player.serverLevel();
        BlockPos c = belle.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-7, 0, -7), c.offset(7, 24, 7))) {
            if (pos.distToCenterSqr(c.getX() + 0.5, pos.getY() + 0.5, c.getZ() + 0.5) > 52) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Level32.SKELETON)
                    || state.is(Blocks.CHAIN)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        QueenEntity queen = Level32.QUEEN.create(level);
        if (queen == null) return;
        Vec3 back = belle.position().subtract(player.position()).multiply(1, 0, 1).normalize();
        queen.moveTo(belle.getX(), belle.getY(), belle.getZ(), 0, 0);
        queen.face(player);
        queen.play(QueenEntity.Emote.APPEAR);
        throne(level, BlockPos.containing(belle.position().add(back.scale(2))), back);
        level.addFreshEntity(queen);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, belle.getX(), belle.getY() + 1.4, belle.getZ(), 80, 0.4, 1.2, 0.4, 0.03);
        level.sendParticles(ParticleTypes.SOUL, belle.getX(), belle.getY() + 1.4, belle.getZ(), 80, 0.6, 1.4, 0.6, 0.05);
        level.playSound(null, c, Sfx.of("entity.wither.spawn"), SoundSource.HOSTILE, 0.5F, 1.4F);
        belle.discard();
        visit.belle = null;
        visit.queen = queen;
        say(player, "§5Королева Скелетов ждёт. Заговори с ней.");
    }

    private static void throne(ServerLevel level, BlockPos base, Vec3 back) {
        net.minecraft.core.Direction side = net.minecraft.core.Direction.getNearest(back.x, 0, back.z).getClockWise();
        for (int i = -2; i <= 2; i++) {
            int height = Math.abs(i) == 2 ? 5 : Math.abs(i) == 1 ? 3 : 4;
            for (int y = 0; y < height; y++) level.setBlock(base.relative(side, i).above(y), Blocks.BONE_BLOCK.defaultBlockState(), 3);
            if (Math.abs(i) != 1) level.setBlock(base.relative(side, i).above(height),
                    i == 0 ? Blocks.SKELETON_SKULL.defaultBlockState() : Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        }
    }

    /** Деревья берут своё: каждую секунду новый удар, четвёртый - последний. */
    private static void tearTick(ServerLevel level, ServerPlayer player, Visit visit) {
        player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 9, false, false));
        player.hurtMarked = true;
        if (visit.time % 3 == 0) {   // ветви тянутся сверху
            double a = visit.time * 0.7;
            for (int i = 0; i < 12; i++) {
                double k = i / 12.0;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DARK_OAK_LOG.defaultBlockState()),
                        player.getX() + Math.cos(a) * 3 * (1 - k), player.getY() + 4 - 3 * k,
                        player.getZ() + Math.sin(a) * 3 * (1 - k), 2, 0.05, 0.05, 0.05, 0);
            }
        }
        if (++visit.time % 20 != 0) return;
        int limb = visit.time / 20;
        String[] limbs = {"за правую руку", "за левую руку", "за правую ногу", "за левую ногу"};
        if (limb <= 4) say(player, "§4Ветвь вцепляется " + limbs[limb - 1] + "!");
        level.playSound(null, player.blockPosition(), Sfx.of("entity.zombie.break_wooden_door"), SoundSource.HOSTILE, 1.0F, 0.6F);
        if (limb >= 4 || player.isCreative()) {
            if (limb >= 4) kill(player);
        } else {
            player.invulnerableTime = 0;
            player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
            player.hurt(player.damageSources().magic(), player.getMaxHealth() * 0.22F);
        }
    }

    /** Игра в спасение: ложные выходы, усталость, а потом земля разверзается. */
    private static void huntTick(ServerLevel level, ServerPlayer player, Visit visit) {
        visit.time++;
        if (visit.mirage == null && visit.time % 100 == 40) {
            double a = player.getRandom().nextDouble() * Math.PI * 2;
            visit.mirage = new Vec3(player.getX() + Math.cos(a) * 28, GROUND, player.getZ() + Math.sin(a) * 28);
            say(player, "§bВдалеке мерцает проход... кажется, это выход!");
            player.playNotifySound(Sfx.of("block.portal.trigger"), SoundSource.AMBIENT, 0.4F, 1.6F);
        }
        if (visit.mirage != null) {
            for (int i = 0; i < 14; i++) {
                double a = visit.time * 0.2 + i * 0.45;
                level.sendParticles(player, ParticleTypes.SOUL_FIRE_FLAME, true, visit.mirage.x + Math.cos(a) * 1.1,
                        visit.mirage.y + 1.4 + Math.sin(a) * 1.4, visit.mirage.z, 1, 0, 0, 0, 0);
            }
            if (player.position().distanceTo(visit.mirage) < 2.5) {
                visit.mirage = null;
                visit.mirages++;
                if (visit.queen != null) visit.queen.play(QueenEntity.Emote.LAUGH);
                say(player, "§5Хи-хи... Не тот. Попробуй ещё.");
                player.playNotifySound(Sfx.of("entity.witch.celebrate"), SoundSource.HOSTILE, 1.0F, 0.6F);
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            }
        }
        if (visit.time % 40 == 0) {   // силы уходят
            player.causeFoodExhaustion(6.0F);
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, Math.min(3, visit.time / 300), false, false));
            player.playNotifySound(Sfx.of("entity.warden.heartbeat"), SoundSource.HOSTILE, 1.0F, 0.7F + visit.time / 2000.0F);
        }
        if (visit.mirages >= 3 || visit.time > 1100) {
            visit.punishment = Punishment.SWALLOW;
            visit.time = 0;
            say(player, "§4Ты выдохся. Земля тоже проголодалась.");
        }
    }

    private static void swallowTick(ServerLevel level, ServerPlayer player, Visit visit) {
        visit.time++;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 9, false, false));
        BlockParticleOption dirt = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState());
        level.sendParticles(dirt, player.getX(), GROUND + 0.1, player.getZ(), 60, 1.4, 0.1, 1.4, 0.3);
        if (visit.time % 10 == 1) level.playSound(null, player.blockPosition(), Sfx.of("entity.warden.dig"), SoundSource.HOSTILE, 2.0F, 0.6F);
        if (visit.time == 20) {
            SkullRitual.collapse(level, player.blockPosition().below(), 1);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
        }
        if (visit.time >= 45) {
            // вещи остаются наверху, на краю ямы, чтобы за ними можно было вернуться
            player.teleportTo(player.getX() + 3, GROUND + 0.1, player.getZ());
            kill(player);
        }
    }
}
