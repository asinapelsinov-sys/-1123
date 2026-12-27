package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

/**
 * Адское казино в пустом измерении: зал из структуры data/simine/structure/hell_bar.nbt, вход с юга,
 * у северной стены бар, в центре стол: на северном конце сидит демон азарта, на южном - игрок,
 * по бокам - места для гостей. Гости сидят за четырьмя маленькими столиками.
 */
public final class HellCasino {

    public static final double ARRIVE_X = 0.5;
    public static final double ARRIVE_Y = 64.0;
    public static final double ARRIVE_Z = 16.5;
    /** Возвратные врата в коридоре у входа. */
    public static final double GATE_Z = 20.5;
    /** Где сидит демон и где садится игрок. */
    public static final double DEMON_Z = -3.7;
    public static final double PLAYER_Z = 4.7;
    /** Места гостей за столом (x, z, поворот: 90 - смотрит на запад, -90 - на восток). */
    public static final double[][] TABLE_SEATS = {{-7.4, -0.5, -90.0}, {8.4, -0.5, 90.0}};
    /** Места гостей за столиками (x, z, поворот): северо-запад, северо-восток, юго-запад, юго-восток. */
    public static final double[][] GUEST_HOME = {
            {-13.5, -2.5, -90.0}, {14.5, -2.5, 90.0}, {-13.5, 10.5, -90.0}, {14.5, 10.5, 90.0}};
    public static final AABB HALL = new AABB(-19, 58, -20, 20, 90, 24);
    /** Угол структуры в мире: пол зала оказывается на высоте 64. */
    private static final BlockPos ORIGIN = new BlockPos(-18, 60, -19);
    /** Метка «зал построен по этому плану» (под полом). У прежних залов метки здесь нет, и они перестроятся. */
    private static final BlockPos MARKER = new BlockPos(1, 57, 0);
    /** Метка прошлой версии зала: если она есть, перестраиваем поверх старых декораций. */
    private static final BlockPos OLD_MARKER = new BlockPos(1, 58, 0);
    /** Радио на барной стойке. */
    public static final BlockPos RADIO_POS = new BlockPos(3, 66, -13);
    private static final String DISPLAY_TAG = "hellbar";

    private HellCasino() {}

    public static void init() {
        // жители не сохраняются вместе с миром, поэтому после перезахода ставим их заново
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (level.dimension() != HellTravel.DIM || level.getGameTime() % 20 != 0 || level.players().isEmpty()) return;
            prepare(level);
            spawnResidents(level);
        });
    }

    /** Загружает зал и строит его, если ещё не построен. */
    public static void prepare(ServerLevel level) {
        for (int cx = -2; cx <= 1; cx++) {
            for (int cz = -2; cz <= 1; cz++) {
                level.setChunkForced(cx, cz, true);   // зал и его жители всегда загружены
                level.getChunk(cx, cz);
            }
        }
        // старые декорации можно убрать только когда они загружены, иначе задвоятся: тогда построит следующий тик
        boolean rebuild = level.getBlockState(OLD_MARKER).is(Blocks.CRYING_OBSIDIAN);
        if (!level.getBlockState(MARKER).is(Blocks.CRYING_OBSIDIAN) && (!rebuild || loaded(level))) {
            clearResidents(level);
            if (build(level)) level.setBlock(MARKER, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 2 | 16);
        }
    }

    private static boolean loaded(ServerLevel level) {
        for (int x : new int[]{-17, 17}) {
            for (int z : new int[]{-18, 21}) {
                if (!level.isPositionEntityTicking(new BlockPos(x, 64, z))) return false;
            }
        }
        return true;
    }

    /** Возвратные врата у входа и демон на троне (если их ещё нет). */
    public static void spawnResidents(ServerLevel level) {
        // пока чанки не загружены, уже стоящие жители не видны поиску: подождём, чтобы не поставить двойников
        for (int x : new int[]{-8, 8}) {
            for (int z : new int[]{-8, 8}) {
                if (!level.isPositionEntityTicking(new BlockPos(x, 64, z))) return;
            }
        }
        boolean gate = false;
        for (HellGate g : level.getEntitiesOfClass(HellGate.class, HALL)) {
            if (g.mode() == 1) gate = true;
        }
        if (!gate) {
            HellGate g = new HellGate(ModEntities.HELL_GATE, level);
            g.begin(0.5, 64.0, GATE_Z, 180.0F, 1, -1);
            g.openNow();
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

    /** Убирает прежних жителей и декорации (после перестройки зала они стояли бы по старой планировке). */
    private static void clearResidents(ServerLevel level) {
        for (CasinoDemon d : level.getEntitiesOfClass(CasinoDemon.class, HALL)) d.discard();
        for (CasinoGuest g : level.getEntitiesOfClass(CasinoGuest.class, HALL)) g.discard();
        for (HellGate g : level.getEntitiesOfClass(HellGate.class, HALL)) g.discard();
        for (Display d : level.getEntitiesOfClass(Display.class, HALL)) {
            if (d.getTags().contains(DISPLAY_TAG)) d.discard();
        }
    }

    // ------------------------------------------------------------------ постройка
    private static boolean build(ServerLevel level) {
        StructureTemplate template = level.getStructureManager()
                .get(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hell_bar")).orElse(null);
        if (template == null) return false;
        template.placeInWorld(level, ORIGIN, ORIGIN, new StructurePlaceSettings(), level.random, 2 | 16);
        level.setBlock(RADIO_POS, ModItems.RADIO.defaultBlockState(), 2 | 16);

        return true;
    }
}
