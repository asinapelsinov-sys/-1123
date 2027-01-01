package com.example.simine.level32;

import com.example.simine.Sfx;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Четыре черепа скелета на земле крестом, в двух блоках от центра, лицом друг к другу - пол между ними
 * проваливается. Через восемь секунд земля возвращается на место.
 */
public final class SkullRitual {

    private static final class Pit {
        final ServerLevel level;
        final BlockPos center;   // блок пола под центром
        final int radius;
        final boolean ritual;
        final Map<BlockPos, BlockState> removed = new LinkedHashMap<>();
        final List<ServerPlayer> falling = new ArrayList<>();
        int age;

        Pit(ServerLevel level, BlockPos center, int radius, boolean ritual) {
            this.level = level;
            this.center = center;
            this.radius = radius;
            this.ritual = ritual;
        }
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
        PITS.add(new Pit(level, floor, 1, true));
        level.playSound(null, center, Sfx.of("entity.skeleton.ambient"), SoundSource.BLOCKS, 2.0F, 0.5F);
        level.playSound(null, center, Sfx.of("block.end_portal.spawn"), SoundSource.BLOCKS, 0.5F, 0.5F);
    }

    /** Яма без черепов - для приговора Королевы. */
    static void collapse(ServerLevel level, BlockPos floor, int radius) {
        Pit pit = new Pit(level, floor, radius, false);
        pit.age = 29;
        PITS.add(pit);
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
            ServerLevel level = pit.level;
            BlockPos c = pit.center;
            if (pit.age < 30) {   // пол дрожит и трескается
                if (pit.age % 3 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(c)),
                            c.getX() + 0.5, c.getY() + 1.05, c.getZ() + 0.5, 25, 1.2, 0.05, 1.2, 0.1);
                    level.sendParticles(ParticleTypes.SOUL, c.getX() + 0.5, c.getY() + 1.1, c.getZ() + 0.5, 4, 1.0, 0.1, 1.0, 0.02);
                }
                if (pit.age % 10 == 1) level.playSound(null, c, Sfx.of("block.deepslate.break"), SoundSource.BLOCKS, 2.0F, 0.5F);
            } else if (pit.age == 30) {
                if (pit.ritual) {
                    for (ServerPlayer p : level.players()) {
                        if (!p.isSpectator() && Math.abs(p.getX() - c.getX() - 0.5) < 1.8 && Math.abs(p.getZ() - c.getZ() - 0.5) < 1.8
                                && p.getY() > c.getY() - 0.5 && p.getY() < c.getY() + 3) pit.falling.add(p);
                    }
                }
                open(pit);
            } else if (pit.age == 42) {
                for (ServerPlayer p : pit.falling) {
                    if (p.isAlive() && p.level() == level) {
                        Level32Manager.enter(p, new net.minecraft.world.phys.Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 3.5));
                    }
                }
            } else if (pit.age >= 190) {
                restore(pit);
                it.remove();
            }
        }
    }

    private static void open(Pit pit) {
        ServerLevel level = pit.level;
        BlockPos c = pit.center;
        for (int y = 0; y >= -3; y--) {
            for (int x = -pit.radius; x <= pit.radius; x++) {
                for (int z = -pit.radius; z <= pit.radius; z++) {
                    BlockPos pos = c.offset(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    // сундуки, печи и бедрок не трогаем
                    if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) continue;
                    pit.removed.put(pos.immutable(), state);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
        level.playSound(null, c, Sfx.of("entity.generic.explode"), SoundSource.BLOCKS, 1.5F, 0.5F);
    }

    private static void restore(Pit pit) {
        List<Map.Entry<BlockPos, BlockState>> entries = new ArrayList<>(pit.removed.entrySet());
        for (int i = entries.size() - 1; i >= 0; i--) {   // снизу вверх
            BlockPos pos = entries.get(i).getKey();
            if (pit.level.getBlockState(pos).canBeReplaced()) pit.level.setBlock(pos, entries.get(i).getValue(), 2 | 16);
        }
        pit.removed.clear();
    }
}
