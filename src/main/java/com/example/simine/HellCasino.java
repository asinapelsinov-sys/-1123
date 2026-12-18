package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

/**
 * Адское казино: зал 27x27 в пустом измерении. Строится кодом при первом входе.
 * Вход с юга (z = +13), у северной стены на помосте восседает демон азарта.
 */
public final class HellCasino {

    public static final double ARRIVE_X = 0.5;
    public static final double ARRIVE_Y = 64.0;
    public static final double ARRIVE_Z = 9.5;
    private static final BlockPos MARKER = new BlockPos(0, 62, 0);
    private static final AABB HALL = new AABB(-16, 60, -16, 16, 90, 16);
    private static final int MUSIC_TICKS = 3740;   // трек длится около 187 секунд
    private static long lastMusic = -100000;

    private HellCasino() {}

    public static void init() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (level.dimension() == HellTravel.DIM && level.getGameTime() % 100 == 0) playMusic(level, false);
        });
    }

    /** Заставляет играть музыку, пока в зале есть игроки. */
    public static void playMusic(ServerLevel level, boolean force) {
        if (level.players().isEmpty()) return;
        long now = level.getGameTime();
        if (now - lastMusic < MUSIC_TICKS) return;
        lastMusic = now;
        level.playSound(null, new BlockPos(0, 68, 0), SiMine.MUSIC_DISC_MARTINE_ROSE, SoundSource.RECORDS, 6.0F, 1.0F);
    }

    /** Загружает зал и строит его, если ещё не построен. */
    public static void prepare(ServerLevel level) {
        for (int cx = -1; cx <= 0; cx++) {
            for (int cz = -1; cz <= 0; cz++) {
                level.setChunkForced(cx, cz, true);   // зал и его жители всегда загружены
                level.getChunk(cx, cz);
            }
        }
        if (!level.getBlockState(MARKER).is(Blocks.CRYING_OBSIDIAN)) {
            build(level);
            set(level, 0, 62, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        }
    }

    /** Возвратные врата у входа и демон на троне (если их ещё нет). */
    public static void spawnResidents(ServerLevel level) {
        boolean gate = false;
        for (HellGate g : level.getEntitiesOfClass(HellGate.class, HALL)) {
            if (g.mode() == 1) gate = true;
        }
        if (!gate) {
            HellGate g = new HellGate(ModEntities.HELL_GATE, level);
            g.begin(0.5, 64.0, 12.4, 180.0F, 1, -1);
            level.addFreshEntity(g);
        }
        if (level.getEntitiesOfClass(CasinoDemon.class, HALL).isEmpty()) {
            CasinoDemon demon = new CasinoDemon(ModEntities.CASINO_DEMON, level);
            demon.moveTo(0.5, 65.0, -11.7, 0.0F, 0.0F);
            level.addFreshEntity(demon);
        }
    }

    // ------------------------------------------------------------------ постройка
    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2 | 16);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(level, x, y, z, state);
            }
        }
    }

    private static BlockState stairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private static BlockState slab(Block block, SlabType type) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, type);
    }

    private static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    private static BlockState candle() {
        return Blocks.RED_CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3);
    }

    private static void build(ServerLevel level) {
        BlockState bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState red = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        BlockState light = Blocks.SHROOMLIGHT.defaultBlockState();

        // пол: шашки, у центра рулеточное колесо
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                double r = Math.hypot(x, z);
                BlockState floor;
                if (r <= 5.4) {
                    int sector = (int) Math.floor((Math.atan2(z, x) + Math.PI) / (Math.PI * 2 / 12));
                    if (r < 1.5) floor = Blocks.MAGENTA_CONCRETE.defaultBlockState();
                    else if (r > 4.6) floor = Blocks.PURPLE_CONCRETE.defaultBlockState();
                    else floor = (sector % 2 == 0 ? Blocks.RED_CONCRETE : Blocks.BLACK_CONCRETE).defaultBlockState();
                } else {
                    floor = (((x >> 1) + (z >> 1)) & 1) == 0 ? Blocks.PURPLE_TERRACOTTA.defaultBlockState() : red;
                }
                set(level, x, 63, z, floor);
            }
        }
        // ковровая дорожка от входа к помосту
        for (int z = -7; z <= 13; z++) {
            for (int x = -1; x <= 1; x++) {
                if (Math.hypot(x, z) > 5.4) set(level, x, 64, z, Blocks.RED_CARPET.defaultBlockState());
            }
        }

        // стены в два слоя, колонны, окна с подсветкой
        for (int y = 64; y <= 74; y++) {
            for (int i = -15; i <= 15; i++) {
                for (int side = 0; side < 4; side++) {
                    int inner = 14;
                    int x = side == 0 ? -inner : side == 1 ? inner : i;
                    int z = side == 2 ? -inner : side == 3 ? inner : i;
                    int ox = side == 0 ? -15 : side == 1 ? 15 : i;
                    int oz = side == 2 ? -15 : side == 3 ? 15 : i;
                    boolean window = y >= 67 && y <= 71 && Math.floorMod(i + 14, 7) >= 2 && Math.floorMod(i + 14, 7) <= 4 && Math.abs(i) < 14;
                    set(level, x, y, z, window ? Blocks.PURPLE_STAINED_GLASS.defaultBlockState() : bricks);
                    set(level, ox, y, oz, window ? light : bricks);
                }
            }
        }
        for (int k = -14; k <= 14; k += 7) {   // колонны с красным основанием и капителью
            for (int[] p : new int[][]{{-13, k}, {13, k}, {k, -13}, {k, 13}}) {
                for (int y = 64; y <= 74; y++) {
                    BlockState s = y == 64 || y == 74 ? red : (y % 3 == 0 ? Blocks.CRYING_OBSIDIAN.defaultBlockState()
                            : Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
                    set(level, p[0], y, p[1], s);
                }
            }
        }
        // потолок, балки, светильники
        fill(level, -15, 75, -15, 15, 75, 15, bricks);
        for (int i = -13; i <= 13; i++) {
            for (int c = -14; c <= 14; c += 7) {
                set(level, c, 74, i, red);
                set(level, i, 74, c, red);
            }
            if (i % 3 == 0) {
                set(level, i, 74, -13, light);
                set(level, i, 74, 13, light);
                set(level, -13, 74, i, light);
                set(level, 13, 74, i, light);
            }
        }
        int[][] lamps = {{0, 0}, {-7, -7}, {7, -7}, {-7, 7}, {7, 7}};
        for (int[] l : lamps) {
            BlockState chain = Blocks.CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
            int low = l[0] == 0 && l[1] == 0 ? 69 : 71;
            for (int y = 73; y > low; y--) set(level, l[0], y, l[1], chain);
            set(level, l[0], low, l[1], hanging(Blocks.SOUL_LANTERN));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                set(level, l[0] + d.getStepX(), low + 1, l[1] + d.getStepZ(), Blocks.CRIMSON_FENCE.defaultBlockState());
                set(level, l[0] + d.getStepX(), low, l[1] + d.getStepZ(), hanging(Blocks.LANTERN));
            }
        }

        buildDais(level);
        buildBar(level);
        int[][] tables = {{-10, 8}, {-10, 1}, {-10, -6}, {5, 9}, {10, -9}};
        for (int[] t : tables) buildTable(level, t[0], t[1]);
    }

    /** Помост с троном, столом демона и огромным глазом на стене. */
    private static void buildDais(ServerLevel level) {
        BlockState bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        fill(level, -6, 64, -13, 6, 64, -9, bricks);
        for (int x = -6; x <= 6; x++) {
            set(level, x, 64, -8, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
        }
        for (int x = -6; x <= 6; x += 6) set(level, x, 65, -9, Blocks.SOUL_LANTERN.defaultBlockState());
        // трон: сиденье, спинка, подлокотники, рога
        set(level, 0, 65, -12, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.NORTH));
        fill(level, -1, 65, -13, 1, 69, -13, bricks);
        for (int x = -1; x <= 1; x += 2) {
            set(level, x, 65, -12, slab(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, SlabType.BOTTOM));
            set(level, x, 70, -13, Blocks.CRYING_OBSIDIAN.defaultBlockState());
            set(level, x, 71, -13, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        }
        fill(level, 0, 70, -13, 0, 72, -13, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        // стол демона: сплошной, сверху ковёр, свечи и фонари
        fill(level, -3, 65, -11, 3, 65, -10, Blocks.CRIMSON_PLANKS.defaultBlockState());
        fill(level, -3, 66, -11, 3, 66, -10, Blocks.RED_CARPET.defaultBlockState());
        set(level, -3, 66, -11, candle());
        set(level, 3, 66, -11, candle());
        set(level, 2, 66, -10, Blocks.LANTERN.defaultBlockState());
        // огромный глаз на северной стене
        for (int dx = -6; dx <= 6; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                double e = Math.pow(dx / 6.0, 2) + Math.pow(dy / 3.0, 2);
                if (e > 1.0) continue;
                BlockState s = e > 0.72 ? Blocks.RED_CONCRETE.defaultBlockState() : Blocks.PINK_CONCRETE.defaultBlockState();
                if (dx * dx + (dy * 2) * (dy * 2) <= 12) s = Blocks.MAGENTA_CONCRETE.defaultBlockState();
                if (dx == 0 && Math.abs(dy) <= 2) s = Blocks.BLACK_CONCRETE.defaultBlockState();
                set(level, dx, 71 + dy, -14, s);
            }
        }
    }

    /** Барная стойка у восточной стены с табуретами и полками. */
    private static void buildBar(ServerLevel level) {
        for (int z = -4; z <= 6; z++) {
            set(level, 10, 64, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            set(level, 10, 65, z, Blocks.CRIMSON_PLANKS.defaultBlockState());
            set(level, 10, 66, z, Blocks.PURPLE_CARPET.defaultBlockState());
            if ((z & 1) == 0) set(level, 8, 64, z, stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
            if ((z & 1) == 0) set(level, 12, 64, z, Blocks.BARREL.defaultBlockState());
            if ((z & 1) == 0) set(level, 12, 65, z, Blocks.LANTERN.defaultBlockState());
            for (int y = 65; y <= 67; y++) set(level, 13, y, z, Blocks.BOOKSHELF.defaultBlockState());
            if (z % 3 == 0) set(level, 10, 67, z, candle());
        }
    }

    /** Круглый стол на одной ножке и четыре стула. */
    private static void buildTable(ServerLevel level, int cx, int cz) {
        set(level, cx, 64, cz, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                set(level, cx + dx, 64, cz + dz, slab(Blocks.CRIMSON_SLAB, SlabType.TOP));
                set(level, cx + dx, 65, cz + dz, Blocks.PURPLE_CARPET.defaultBlockState());
            }
        }
        set(level, cx, 65, cz, candle());
        for (Direction d : Direction.Plane.HORIZONTAL) {
            set(level, cx + d.getStepX() * 2, 64, cz + d.getStepZ() * 2, stairs(Blocks.CRIMSON_STAIRS, d));
        }
    }
}
