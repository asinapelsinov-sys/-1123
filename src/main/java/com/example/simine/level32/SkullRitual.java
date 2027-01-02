package com.example.simine.level32;

import com.example.simine.Sfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.example.simine.network.AdminPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Четыре черепа скелета на земле крестом, в двух блоках от центра, лицом друг к другу. Три секунды черепа
 * читают обряд и пол трескается, потом он осыпается от середины к краям. Яма остаётся открытой, и в неё
 * можно прыгнуть в любой момент, пока она не сомкнулась.
 */
public final class SkullRitual {

    private static final int COLLAPSE_AT = 70;        // конец обряда
    private static final int OPEN_AT = COLLAPSE_AT + 14;
    private static final int OPEN_FOR = 900;          // 45 секунд после последнего прыжка
    private static final int RITUAL_DEPTH = 7;
    private static final int FALL_TIME = 34;          // сколько летим в темноте до Уровня 32

    private static final class Pit {
        final ServerLevel level;
        final BlockPos center;   // блок пола под центром
        final int radius;
        final boolean ritual;
        final Map<BlockPos, BlockState> removed = new LinkedHashMap<>();
        final Map<UUID, Integer> falling = new HashMap<>();
        final List<BlockPos> cells = new ArrayList<>();   // клетки пола
        int age;
        int lastJump = OPEN_AT;

        Pit(ServerLevel level, BlockPos center, int radius, boolean ritual) {
            this.level = level;
            this.center = center;
            this.radius = radius;
            this.ritual = ritual;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    // у обрядовой ямы не трогаем опоры черепов и углы
                    if (ritual && (Math.abs(x) + Math.abs(z) > 3 || (x * z == 0 && Math.abs(x + z) == 2))) continue;
                    cells.add(center.offset(x, 0, z));
                }
            }
            cells.sort(Comparator.comparingDouble(p -> p.distSqr(center)));
        }

        int depth() { return ritual ? RITUAL_DEPTH : 4; }
    }

    private record Check(ServerLevel level, BlockPos pos) { }

    private static final List<Check> CHECKS = new ArrayList<>();
    private static final List<Pit> PITS = new ArrayList<>();

    private SkullRitual() {}

    public static void init() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world instanceof ServerLevel level && player.getItemInHand(hand).is(Items.SKELETON_SKULL)) {
                CHECKS.add(new Check(level, hit.getBlockPos().relative(hit.getDirection())));
                CHECKS.add(new Check(level, hit.getBlockPos()));   // если поставили прямо в траву
            }
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(SkullRitual::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PITS.forEach(SkullRitual::restore);
            PITS.clear();
            CHECKS.clear();
        });
    }

    /** Куда смотрит напольный череп: 0 - север, 1 - восток, 2 - юг, 3 - запад; -1 - не череп или криво. */
    private static int facing(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.SKELETON_SKULL)) return -1;
        int rotation = state.getValue(SkullBlock.ROTATION);
        int quarter = Math.floorMod(Math.round(rotation / 4.0F), 4);
        int off = Math.abs(rotation - quarter * 4);
        return Math.min(off, 16 - off) <= 1 ? quarter : -1;
    }

    private static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

    private static void check(ServerLevel level, BlockPos skull) {
        if (level.dimension() == Level32.DIM) return;
        int look = facing(level, skull);
        if (look < 0) return;
        BlockPos center = skull.offset(DIRS[look][0] * 2, 0, DIRS[look][1] * 2);
        for (int side = 0; side < 4; side++) {
            BlockPos at = center.offset(DIRS[side][0] * 2, 0, DIRS[side][1] * 2);
            if (facing(level, at) != (side + 2) % 4) return;   // каждый смотрит в центр
        }
        BlockPos floor = center.below();
        if (PITS.stream().anyMatch(p -> p.level == level && p.center.equals(floor))) return;
        Pit pit = new Pit(level, floor, 2, true);
        PITS.add(pit);
        send(pit, PitPayload.RITUAL, List.of());
        sound(level, center, "block.end_portal_frame.fill", 2.0F, 0.5F);
        sound(level, center, "entity.skeleton.ambient", 2.0F, 0.5F);
    }

    /** Яма без черепов - для приговора Королевы. */
    static void collapse(ServerLevel level, BlockPos floor, int radius) {
        Pit pit = new Pit(level, floor, radius, false);
        pit.age = COLLAPSE_AT - 1;
        PITS.add(pit);
    }

    private static void sound(ServerLevel level, BlockPos pos, String id, float volume, float pitch) {
        level.playSound(null, pos, Sfx.of(id), SoundSource.BLOCKS, volume, pitch);
    }

    private static void send(Pit pit, int stage, List<PitPayload.Piece> pieces) {
        PitPayload payload = new PitPayload(stage, pit.center, pit.ritual, pieces);
        for (ServerPlayer p : pit.level.players()) {
            if (p.blockPosition().closerThan(pit.center, 64)) ServerPlayNetworking.send(p, payload);
        }
    }

    private static void tick(MinecraftServer server) {
        if (!CHECKS.isEmpty()) {
            List<Check> now = new ArrayList<>(CHECKS);
            CHECKS.clear();
            now.forEach(c -> check(c.level(), c.pos()));
        }
        for (Iterator<Pit> it = PITS.iterator(); it.hasNext(); ) {
            Pit pit = it.next();
            pit.age++;
            if (pit.age < COLLAPSE_AT) ritual(pit);
            else if (pit.age <= OPEN_AT) open(pit);
            if (pit.ritual && pit.age > COLLAPSE_AT) catchFalling(pit);
            if (pit.ritual && pit.age > OPEN_AT && pit.age % 20 == 0) {
                send(pit, PitPayload.OPEN, List.of());
                if (pit.age % 60 == 0) sound(pit.level, pit.center.below(3), "block.portal.ambient", 1.2F, 0.5F);
            }
            int end = pit.ritual ? pit.lastJump + OPEN_FOR : 200;
            if (pit.age >= end && pit.falling.isEmpty() && !occupied(pit)) {
                send(pit, PitPayload.CLOSE, List.of());
                sound(pit.level, pit.center, "block.respawn_anchor.charge", 1.5F, 0.5F);
                restore(pit);
                it.remove();
            }
        }
    }

    /** Обряд: нити душ от черепов к центру, круг на полу, трещины и всё более частое сердцебиение. */
    private static void ritual(Pit pit) {
        ServerLevel level = pit.level;
        BlockPos c = pit.center;
        double x = c.getX() + 0.5, y = c.getY() + 1.08, z = c.getZ() + 0.5;
        float k = pit.age / (float) COLLAPSE_AT;
        if (pit.ritual) {
            if (pit.age % 2 == 0) {
                double reach = Math.min(1.0, k * 2.2);
                for (int[] d : DIRS) {
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + d[0] * 2, y + 0.55, z + d[1] * 2, 1, 0.08, 0.05, 0.08, 0.005);
                    double at = 2.0 * (1.0 - reach * ((pit.age % 10) / 10.0 + 0.1));
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + d[0] * at, y, z + d[1] * at, 1, 0, 0, 0, 0);
                }
                for (int i = 0; i < 6; i++) {
                    double a = pit.age * 0.11 + i * Math.PI / 3;
                    level.sendParticles(ParticleTypes.WITCH, x + Math.cos(a) * 2, y, z + Math.sin(a) * 2, 1, 0, 0, 0, 0);
                }
            }
            if (pit.age % Math.max(5, 18 - pit.age / 4) == 0) sound(level, c, "entity.warden.heartbeat", 2.0F, 0.6F + k * 0.5F);
            if (pit.age == 45) sound(level, c, "entity.wither.ambient", 0.8F, 0.5F);
        }
        // трещины расползаются от середины
        int from = pit.ritual ? 20 : COLLAPSE_AT;
        for (int i = 0; i < pit.cells.size(); i++) {
            int stage = Math.min(9, (pit.age - from - i * 2) / 4);
            if (stage >= 0) level.destroyBlockProgress(crackId(pit, i), pit.cells.get(i), stage);
        }
        if (pit.age % 12 == 1 && pit.age > from) sound(level, c, "block.deepslate.break", 2.0F, 0.5F);
    }

    private static int crackId(Pit pit, int cell) {
        return -1_000_000 - (pit.center.hashCode() & 0xFFFF) * 32 - cell;
    }

    /** Пол осыпается кольцами, от центра к краям. */
    private static void open(Pit pit) {
        ServerLevel level = pit.level;
        int step = pit.age - COLLAPSE_AT;
        if (step == 0) {
            sound(level, pit.center, "entity.generic.explode", 2.0F, 0.5F);
            sound(level, pit.center, "entity.warden.sonic_boom", 1.0F, 0.6F);
        }
        List<PitPayload.Piece> pieces = new ArrayList<>();
        for (int i = 0; i < pit.cells.size(); i++) {
            BlockPos cell = pit.cells.get(i);
            int when = (int) (Math.sqrt(cell.distSqr(pit.center)) * 6);
            if (when != step && !(step == OPEN_AT - COLLAPSE_AT && when > step)) continue;
            level.destroyBlockProgress(crackId(pit, i), cell, -1);
            for (int y = 1; y > -pit.depth(); y--) {
                BlockPos pos = cell.above(y);
                BlockState state = level.getBlockState(pos);
                // сверху убираем только траву и снег; сундуки, печи и бедрок не трогаем
                if (y == 1 && !state.canBeReplaced()) continue;
                if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) continue;
                pit.removed.put(pos.immutable(), state);
                if (y == 0 || y == -1) pieces.add(new PitPayload.Piece(pos.immutable(), Block.getId(state)));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
        if (!pieces.isEmpty()) {
            send(pit, PitPayload.COLLAPSE, pieces);
            sound(level, pit.center, "block.gravel.break", 2.0F, 0.5F);
        }
    }

    private static boolean inside(Pit pit, ServerPlayer p) {
        BlockPos c = pit.center;
        return Math.abs(p.getX() - c.getX() - 0.5) < pit.radius + 0.5 && Math.abs(p.getZ() - c.getZ() - 0.5) < pit.radius + 0.5
                && p.getY() < c.getY() + 0.3 && p.getY() > c.getY() - pit.depth() - 1;
    }

    private static boolean occupied(Pit pit) {
        return pit.ritual && pit.level.players().stream().anyMatch(p -> !p.isSpectator() && inside(pit, p));
    }

    /** Все, кто упал в яму (стоял на полу или прыгнул позже), летят на Уровень 32. */
    private static void catchFalling(Pit pit) {
        for (ServerPlayer p : pit.level.players()) {
            if (p.isSpectator() || !p.isAlive() || pit.falling.containsKey(p.getUUID()) || !inside(pit, p)) continue;
            pit.falling.put(p.getUUID(), 0);
            pit.lastJump = Math.max(pit.lastJump, pit.age);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false));
            ServerPlayNetworking.send(p, new AdminPayload(Level32Manager.FALL, 0, ""));
        }
        List<ServerPlayer> ready = new ArrayList<>();
        pit.falling.entrySet().removeIf(entry -> {
            ServerPlayer p = pit.level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (p == null || !p.isAlive() || p.level() != pit.level) return true;
            p.resetFallDistance();
            entry.setValue(entry.getValue() + 1);
            if (entry.getValue() < FALL_TIME) return false;
            ready.add(p);
            return true;
        });
        BlockPos c = pit.center;
        for (ServerPlayer p : ready) {
            Level32Manager.enter(p, new net.minecraft.world.phys.Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 3.5));
        }
    }

    private static void restore(Pit pit) {
        for (int i = 0; i < pit.cells.size(); i++) pit.level.destroyBlockProgress(crackId(pit, i), pit.cells.get(i), -1);
        List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(pit.removed.entrySet());
        entries.sort(Comparator.comparingInt(e -> e.getKey().getY()));   // снизу вверх
        for (Map.Entry<BlockPos, BlockState> e : entries) {
            if (pit.level.getBlockState(e.getKey()).canBeReplaced()) pit.level.setBlock(e.getKey(), e.getValue(), 2 | 16);
        }
        pit.removed.clear();
    }
}
