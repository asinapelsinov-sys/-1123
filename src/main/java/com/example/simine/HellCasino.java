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
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

/**
 * Адское казино в пустом измерении (по концепт-арту «Адский бар»): зал 29x29, вход с юга (z = +12),
 * у северной стены длинный бар, в центре овальный стол: на северном конце сидит демон азарта,
 * на южном - игрок, по бокам - места для гостей. В четырёх углах круглые столики гостей.
 */
public final class HellCasino {

    public static final double ARRIVE_X = 0.5;
    public static final double ARRIVE_Y = 64.0;
    public static final double ARRIVE_Z = 9.5;
    /** Где сидит демон, где садится игрок и откуда гости играют за большим столом. */
    public static final double DEMON_Z = -5.7;
    public static final double PLAYER_Z = 5.7;
    /** Места гостей за столом (x, z, поворот: 90 - смотрит на запад, -90 - на восток). */
    public static final double[][] TABLE_SEATS = {{-4.9, 0.0, -90.0}, {5.9, 0.0, 90.0}};
    /** Столики гостей: центр столика (x, z) и место гостя (x, z, поворот). У гостя 0 - северо-запад, 1 - северо-восток, 2 - юго-запад, 3 - юго-восток. */
    public static final double[][] GUEST_HOME = {
            {-11.5, -2.5, -90.0}, {12.5, -2.5, 90.0}, {-11.5, 7.5, -90.0}, {12.5, 7.5, 90.0}};
    /** Метка «зал построен по новому плану»: у старого зала метка стояла в (0,62,0), поэтому он перестроится. */
    private static final BlockPos MARKER = new BlockPos(1, 62, 0);
    private static final AABB HALL = new AABB(-16, 60, -16, 16, 90, 16);
    /** Длина треков бара в секундах (в том же порядке, что SiMine.BAR_TRACKS). */
    private static final int[] TRACK_SECONDS = {272, 168, 199, 283};
    private static long nextMusicAt = -100000;
    private static int lastTrack = -1;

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
        if (now < nextMusicAt && nextMusicAt - now < 20 * 300) return;   // трек ещё играет (защита от сбитого времени мира)
        int track;
        do {
            track = level.random.nextInt(SiMine.BAR_MUSIC.length);
        } while (track == lastTrack && SiMine.BAR_MUSIC.length > 1);
        lastTrack = track;
        nextMusicAt = now + TRACK_SECONDS[track] * 20L + 60;
        level.playSound(null, new BlockPos(0, 68, 0), SiMine.BAR_MUSIC[track], SoundSource.RECORDS, 6.0F, 1.0F);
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
            clearResidents(level);
            build(level);
            set(level, 1, 62, 0, Blocks.CRYING_OBSIDIAN.defaultBlockState());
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
            demon.moveTo(0.5, 64.0, DEMON_Z, 0.0F, 0.0F);
            level.addFreshEntity(demon);
        }
        for (int v = 0; v < 4; v++) {
            final int variant = v;
            boolean present = false;
            for (CasinoGuest g : level.getEntitiesOfClass(CasinoGuest.class, HALL)) {
                if (g.variant() == variant) present = true;
            }
            if (!present) {
                CasinoGuest guest = new CasinoGuest(ModEntities.CASINO_GUEST, level);
                guest.setVariant(variant);
                double[] h = GUEST_HOME[variant];
                guest.moveTo(h[0], 64.0, h[1], (float) h[2], 0.0F);
                level.addFreshEntity(guest);
            }
        }
    }

    /** Убирает прежних жителей (после перестройки зала они стояли бы по старой планировке). */
    private static void clearResidents(ServerLevel level) {
        for (CasinoDemon d : level.getEntitiesOfClass(CasinoDemon.class, HALL)) d.discard();
        for (CasinoGuest g : level.getEntitiesOfClass(CasinoGuest.class, HALL)) g.discard();
        for (HellGate g : level.getEntitiesOfClass(HellGate.class, HALL)) g.discard();
    }

    // ------------------------------------------------------------------ постройка
    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2 | 16);
    }

    private static void set(ServerLevel level, int x, int y, int z, Block block) {
        set(level, x, y, z, block.defaultBlockState());
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) set(level, x, y, z, state);
            }
        }
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        fill(level, x0, y0, z0, x1, y1, z1, block.defaultBlockState());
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

    private static BlockState banner(Direction facing) {
        return Blocks.RED_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, facing);
    }

    /** Рисунок рогатой морды над баром: R - красный, K - чёрный, Y - жёлтые глаза, . - пусто. */
    private static final String[] EMBLEM = {
            "KK...........KK",
            ".KK.........KK.",
            "..KKRRRRRRRKK..",
            "...RYYRRRYYR...",
            "...RYKRRRKYR...",
            "...RRRRKRRRR...",
            "...RKKKKKKKR...",
            "....RKRKRKR....",
            "......RRR......"};

    private static void build(ServerLevel level) {
        BlockState bricks = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState dark = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState red = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        BlockState wood = Blocks.CRIMSON_PLANKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState light = Blocks.SHROOMLIGHT.defaultBlockState();

        // 0. очищаем место (после прошлой планировки) и строим коробку зала
        fill(level, -16, 62, -16, 16, 82, 16, air);
        fill(level, -16, 63, -16, 16, 63, 16, dark);
        fill(level, -16, 64, -16, 16, 75, -15, bricks);
        fill(level, -16, 64, 15, 16, 75, 16, bricks);
        fill(level, -16, 64, -16, -15, 75, 16, bricks);
        fill(level, 15, 64, -16, 16, 75, 16, bricks);
        fill(level, -15, 75, -15, 15, 76, 15, Blocks.DEEPSLATE_TILES);
        fill(level, -14, 64, -14, 14, 74, 14, air);

        // 1. пол: ромбы из красного и чёрного кирпича
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                int cell = Math.floorDiv(x + z, 3) + Math.floorDiv(x - z, 3);
                set(level, x, 63, z, (cell & 1) == 0 ? bricks : red);
            }
        }
        // ковёр в центре: красный прямоугольник с чёрной каймой
        for (int x = -8; x <= 9; x++) {
            for (int z = -9; z <= 9; z++) {
                boolean edge = x == -8 || x == 9 || z == -9 || z == 9;
                boolean inner = x == -7 || x == 8 || z == -8 || z == 8;
                set(level, x, 63, z, edge ? Blocks.BLACKSTONE.defaultBlockState()
                        : inner ? Blocks.NETHER_BRICKS.defaultBlockState() : Blocks.RED_TERRACOTTA.defaultBlockState());
            }
        }
        // красная дорожка от входа до стола
        for (int z = 6; z <= 14; z++) {
            for (int x = -1; x <= 2; x++) set(level, x, 64, z, Blocks.RED_CARPET);
        }

        // 2. стены: колонны, плинтус, балки на потолке
        for (int i = -14; i <= 14; i += 7) {
            for (int y = 64; y <= 74; y++) {
                set(level, i, y, -14, red); set(level, i, y, 14, red);
                set(level, -14, y, i, red); set(level, 14, y, i, red);
            }
        }
        for (int x = -14; x <= 14; x++) {
            set(level, x, 64, -14, Blocks.CHISELED_POLISHED_BLACKSTONE); set(level, x, 64, 14, Blocks.CHISELED_POLISHED_BLACKSTONE);
            set(level, -14, 64, x, Blocks.CHISELED_POLISHED_BLACKSTONE); set(level, 14, 64, x, Blocks.CHISELED_POLISHED_BLACKSTONE);
            set(level, x, 74, -14, Blocks.DARK_OAK_PLANKS); set(level, x, 74, 14, Blocks.DARK_OAK_PLANKS);
            set(level, -14, 74, x, Blocks.DARK_OAK_PLANKS); set(level, 14, 74, x, Blocks.DARK_OAK_PLANKS);
        }
        for (int i = -14; i <= 14; i += 7) {
            fill(level, i, 74, -14, i, 74, 14, Blocks.DARK_OAK_PLANKS);
            fill(level, -14, 74, i, 14, 74, i, Blocks.DARK_OAK_PLANKS);
        }
        // скрытая подсветка: грибосвет в потолке между балками
        for (int x = -10; x <= 10; x += 7) {
            for (int z = -10; z <= 10; z += 7) set(level, x + 3, 75, z + 3, light);
        }
        // окна с фиолетовым светом на западной стене
        for (int z : new int[]{-2, 5}) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = 66; y <= 70; y++) set(level, -15, y, z + dz, Blocks.PURPLE_STAINED_GLASS);
                set(level, -15, 71, z + dz, stairs(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Direction.EAST).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
                for (int y = 66; y <= 70; y++) set(level, -16, y, z + dz, Blocks.MAGENTA_GLAZED_TERRACOTTA);
                set(level, -16, 68, z + dz, light);
            }
            set(level, -15, 71, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
        }

        // 3. бар у северной стены
        fill(level, -10, 64, -13, 10, 64, -13, Blocks.DARK_OAK_PLANKS);                // подиум за стойкой
        for (int x = -10; x <= 10; x++) {
            for (int y = 65; y <= 66; y++) set(level, x, y, -13, Blocks.BOOKSHELF);        // полки с «бутылками»
            set(level, x, 67, -13, slab(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, SlabType.TOP));
            set(level, x, 65, -10, wood);                                                  // стойка
            set(level, x, 66, -10, slab(Blocks.CRIMSON_SLAB, SlabType.BOTTOM));
            set(level, x, 64, -10, wood);
        }
        for (int x = -10; x <= 10; x += 3) {
            set(level, x, 67, -10, candle());
            set(level, x, 68, -13, Blocks.SOUL_LANTERN);
        }
        for (int x = -9; x <= 9; x += 2) {                                                  // барные стулья
            set(level, x, 64, -8, Blocks.CRIMSON_FENCE);
            set(level, x, 65, -8, Blocks.CRIMSON_PRESSURE_PLATE);
        }
        // рогатая морда над баром
        for (int row = 0; row < EMBLEM.length; row++) {
            for (int col = 0; col < EMBLEM[row].length(); col++) {
                char c = EMBLEM[row].charAt(col);
                if (c == '.') continue;
                BlockState b = switch (c) {
                    case 'R' -> Blocks.RED_CONCRETE.defaultBlockState();
                    case 'K' -> Blocks.BLACK_CONCRETE.defaultBlockState();
                    default -> Blocks.SHROOMLIGHT.defaultBlockState();
                };
                set(level, col - 7, 74 - row, -14, b);
            }
        }
        // баннеры: по бокам от бара и вдоль боковых стен
        for (int x : new int[]{-12, 12}) set(level, x, 71, -13, banner(Direction.SOUTH));
        for (int z : new int[]{-9, 11}) {
            set(level, -14, 71, z, banner(Direction.EAST));
            set(level, 14, 71, z, banner(Direction.WEST));
        }
        for (int x : new int[]{-5, 6}) set(level, x, 71, 14, banner(Direction.NORTH));

        // 4. большой овальный стол: на севере сидит демон, на юге - игрок, по бокам - гости
        for (int bx = -3; bx <= 3; bx++) {
            for (int bz = -5; bz <= 4; bz++) {
                double xc = bx, zc = bz + 0.5;
                if ((xc / 3.6) * (xc / 3.6) + (zc / 5.1) * (zc / 5.1) <= 1.0) {
                    set(level, bx, 64, bz, Blocks.DARK_OAK_PLANKS);
                    set(level, bx, 65, bz, Blocks.RED_CARPET);
                }
            }
        }
        set(level, 0, 65, 0, Blocks.BLACK_CARPET); set(level, 1, 65, 0, Blocks.BLACK_CARPET);
        set(level, 0, 65, -1, Blocks.BLACK_CARPET); set(level, 1, 65, -1, Blocks.BLACK_CARPET);
        set(level, 0, 66, -1, candle());
        // кресла: трон демона на севере, кресла гостей по бокам, кресло игрока позади
        set(level, 0, 64, -6, stairs(Blocks.CRIMSON_STAIRS, Direction.NORTH));
        set(level, 0, 65, -7, Blocks.POLISHED_BLACKSTONE_WALL); set(level, 0, 66, -7, Blocks.POLISHED_BLACKSTONE_WALL);
        for (int dx : new int[]{-1, 1}) {
            set(level, dx, 64, -6, slab(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB, SlabType.BOTTOM));
            set(level, dx, 64, -7, Blocks.POLISHED_BLACKSTONE_WALL); set(level, dx, 65, -7, Blocks.POLISHED_BLACKSTONE_WALL);
            set(level, dx, 66, -7, Blocks.SOUL_LANTERN);
        }
        set(level, -5, 64, 0, stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
        set(level, 5, 64, 0, stairs(Blocks.CRIMSON_STAIRS, Direction.EAST));
        set(level, 0, 64, 7, stairs(Blocks.CRIMSON_STAIRS, Direction.SOUTH));
        // пустые кресла у стола
        for (int bz : new int[]{-3, 3}) {
            set(level, -5, 64, bz, stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
            set(level, 5, 64, bz, stairs(Blocks.CRIMSON_STAIRS, Direction.EAST));
        }

        // 5. люстра над столом: кольцо с горящими свечами на цепях
        int cx = 0, cz = 0, cy = 71;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24.0;
            int px = cx + (int) Math.round(Math.cos(a) * 3.4), pz = cz + (int) Math.round(Math.sin(a) * 3.4);
            set(level, px, cy, pz, Blocks.POLISHED_BLACKSTONE_WALL);
            if (i % 3 == 0) set(level, px, cy + 1, pz, candle());
            if (i % 6 == 0) set(level, px, cy - 1, pz, hanging(Blocks.SOUL_LANTERN));
        }
        for (int[] c : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}}) {
            for (int y = cy + 1; y <= 74; y++) set(level, c[0], y, c[1], Blocks.CHAIN);
        }

        // 6. столики гостей в четырёх углах (плюс из досок, свеча, четыре кресла)
        int[][] tables = {{-10, -3}, {11, -3}, {-10, 7}, {11, 7}};
        for (int[] t : tables) {
            for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                set(level, t[0] + d[0], 64, t[1] + d[1], Blocks.DARK_OAK_PLANKS);
                set(level, t[0] + d[0], 65, t[1] + d[1], Blocks.BLACK_CARPET);
            }
            set(level, t[0], 66, t[1], candle());
            set(level, t[0] - 2, 64, t[1], stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
            set(level, t[0] + 2, 64, t[1], stairs(Blocks.CRIMSON_STAIRS, Direction.EAST));
            set(level, t[0], 64, t[1] - 2, stairs(Blocks.CRIMSON_STAIRS, Direction.NORTH));
            set(level, t[0], 64, t[1] + 2, stairs(Blocks.CRIMSON_STAIRS, Direction.SOUTH));
        }
        // диваны вдоль боковых стен
        for (int z = -10; z <= -6; z++) {
            set(level, -13, 64, z, stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
            set(level, 13, 64, z, stairs(Blocks.CRIMSON_STAIRS, Direction.EAST));
        }
        for (int z = 11; z <= 13; z++) {
            set(level, -13, 64, z, stairs(Blocks.CRIMSON_STAIRS, Direction.WEST));
            set(level, 13, 64, z, stairs(Blocks.CRIMSON_STAIRS, Direction.EAST));
        }

        // 7. вход: арка у южной стены и светильники на колоннах
        for (int x : new int[]{-3, 4}) {
            for (int y = 64; y <= 66; y++) set(level, x, y, 12, Blocks.POLISHED_BLACKSTONE_WALL);
            set(level, x, 67, 12, Blocks.LANTERN);
            for (int y = 64; y <= 70; y++) set(level, x, y, 14, red);
        }
        fill(level, -3, 71, 14, 4, 71, 14, bricks);
        fill(level, -2, 64, 14, 3, 70, 14, Blocks.AIR);

        // 8. растения и свечи для уюта
        for (int[] p : new int[][]{{-13, -13}, {13, -13}, {-13, 13}, {13, 13}}) {
            set(level, p[0], 64, p[1], Blocks.POTTED_CRIMSON_ROOTS);
        }
        for (int x : new int[]{-12, 12}) {
            set(level, x, 64, -11, Blocks.POLISHED_BLACKSTONE_WALL); set(level, x, 65, -11, Blocks.POLISHED_BLACKSTONE_WALL);
            set(level, x, 66, -11, candle());
        }
    }

    public static void playMusicFor(ServerLevel level) {
        playMusic(level, true);
    }
}
