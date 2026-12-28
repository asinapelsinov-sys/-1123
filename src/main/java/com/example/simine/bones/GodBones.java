package com.example.simine.bones;

import com.example.simine.Sfx;
import com.example.simine.SiMine;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Событие «Кости умерших богов»: регистрация, призыв и уборка. */
public final class GodBones {

    public static Block BLOCK;
    public static EntityType<GodBoneEntity> BONE;
    public static EntityType<SkyRiftEntity> RIFT;

    private GodBones() {}

    public static void register() {
        BLOCK = Registry.register(BuiltInRegistries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "god_bone"),
                new BoneCollisionBlock(BlockBehaviour.Properties.of()
                        .strength(-1.0F, 3600000.0F)
                        .sound(SoundType.BONE_BLOCK)
                        .noOcclusion()
                        .isSuffocating((state, level, pos) -> false)
                        .isViewBlocking((state, level, pos) -> false)
                        .noLootTable()
                        .pushReaction(PushReaction.BLOCK)));
        BONE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "god_bone"),
                EntityType.Builder.<GodBoneEntity>of(GodBoneEntity::new, MobCategory.MISC)
                        .sized(1.0F, 1.0F)
                        .clientTrackingRange(16)
                        .updateInterval(20)
                        .noSummon()
                        .build("god_bone"));
        RIFT = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "sky_rift"),
                EntityType.Builder.<SkyRiftEntity>of(SkyRiftEntity::new, MobCategory.MISC)
                        .sized(1.0F, 1.0F)
                        .clientTrackingRange(16)
                        .updateInterval(20)
                        .noSave()
                        .noSummon()
                        .build("sky_rift"));
    }

    /** Расщелина открывается над тем местом, где стоит нажавший кнопку. */
    public static void summon(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position();
        double facing = Math.toRadians(player.getYRot() + 90);   // угол взгляда в плоскости XZ
        float riftYaw = (float) (facing + Math.PI / 2);

        SkyRiftEntity rift = RIFT.create(level);
        if (rift == null) return;
        rift.moveTo(center.x, center.y, center.z, 0, 0);
        rift.begin(riftYaw);
        level.addFreshEntity(rift);

        // вид кости, смещение вперёд, смещение вбок
        double[][] layout = {
                {BoneShape.SKULL, 0, 0}, {BoneShape.RIB, 8, -6}, {BoneShape.FEMUR, -3, 10},
                {BoneShape.VERTEBRA, 10, 7}, {BoneShape.RIB, -10, -5}, {BoneShape.FEMUR, 2, -13},
                {BoneShape.VERTEBRA, -9, 5}};
        int epoch = epoch(level);
        for (int i = 0; i < layout.length; i++) {
            int kind = (int) layout[i][0];
            double x = center.x + Math.cos(facing) * layout[i][1] - Math.sin(facing) * layout[i][2];
            double z = center.z + Math.sin(facing) * layout[i][1] + Math.cos(facing) * layout[i][2];
            float yaw = (float) (kind == BoneShape.SKULL ? facing : level.random.nextDouble() * Math.PI * 2);
            float tilt = kind == BoneShape.FEMUR ? (level.random.nextFloat() - 0.5F) * 0.3F : 0.0F;

            // в мирах с потолком (Незер) карта высот показала бы крышу
            double ground = level.dimensionType().hasCeiling() ? center.y
                    : level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
            List<BoneShape.Part> parts = BoneShape.placed(kind, yaw, tilt);
            double lowest = 0;
            for (BoneShape.Part p : parts) lowest = Math.min(lowest, Math.min(p.a().y - p.ra(), p.b().y - p.rb()));
            double y = ground - lowest - 0.35;

            GodBoneEntity bone = BONE.create(level);
            if (bone == null) continue;
            bone.moveTo(x, y, z, 0, 0);
            bone.begin(kind, 40 + i * 14, yaw, tilt,
                    new Vec3((center.x - x) * 0.8, center.y + SkyRiftEntity.HEIGHT - y, (center.z - z) * 0.8), epoch);
            level.addFreshEntity(bone);
        }
        level.playSound(null, center.x, center.y, center.z, Sfx.of("entity.lightning_bolt.thunder"), SoundSource.AMBIENT, 8.0F, 0.5F);
        level.playSound(null, center.x, center.y, center.z, Sfx.of("block.end_portal.spawn"), SoundSource.AMBIENT, 1.0F, 0.6F);
    }

    /** Убирает все кости этого измерения; те, что в незагруженных чанках, исчезнут при загрузке. */
    public static void clear(ServerLevel level) {
        Store store = store(level);
        store.epoch++;
        store.setDirty();
    }

    static int epoch(ServerLevel level) {
        return store(level).epoch;
    }

    private static final class Store extends SavedData {
        private int epoch;

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putInt("epoch", epoch);
            return tag;
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            store.epoch = tag.getInt("epoch");
            return store;
        }
    }

    private static Store store(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Store::new, Store::load, null), "simine_god_bones");
    }
}
