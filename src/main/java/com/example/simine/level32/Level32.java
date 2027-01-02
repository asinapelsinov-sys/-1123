package com.example.simine.level32;

import com.example.simine.SiMine;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.Vec3;

/** Уровень 32: регистрация всего, что к нему относится. */
public final class Level32 {

    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, id("level32"));

    /** Высота, на которой стоят на ровной земле уровня. */
    public static final int GROUND = 7;
    /** Где на небе уровня висит полумесяц. */
    public static final Vec3 MOON = new Vec3(0.25, 0.72, -0.65).normalize();

    public static Block SKELETON;
    public static BlockEntityType<HangingSkeletonBlockEntity> SKELETON_ENTITY;
    public static EntityType<BelleEntity> BELLE;
    public static EntityType<QueenEntity> QUEEN;

    private Level32() {}

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SiMine.MODID, name);
    }

    public static void register() {
        SKELETON = Registry.register(BuiltInRegistries.BLOCK, id("hanging_skeleton"),
                new HangingSkeletonBlock(BlockBehaviour.Properties.of()
                        .strength(-1.0F, 3600000.0F).noCollission().noOcclusion().noLootTable()
                        .sound(SoundType.BONE_BLOCK)));
        SKELETON_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("hanging_skeleton"),
                BlockEntityType.Builder.of(HangingSkeletonBlockEntity::new, SKELETON).build(null));
        Registry.register(BuiltInRegistries.FEATURE, id("skeleton_tree"),
                (Feature<NoneFeatureConfiguration>) new SkeletonTreeFeature());

        BELLE = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("belle"),
                EntityType.Builder.<BelleEntity>of(BelleEntity::new, MobCategory.MISC)
                        .sized(0.6F, 1.9F).clientTrackingRange(8).noSave().build("belle"));
        QUEEN = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("skeleton_queen"),
                EntityType.Builder.<QueenEntity>of(QueenEntity::new, MobCategory.MISC)
                        .sized(0.8F, 3.0F).clientTrackingRange(8).noSave().build("skeleton_queen"));
        FabricDefaultAttributeRegistry.register(BELLE, BelleEntity.attributes());
        FabricDefaultAttributeRegistry.register(QUEEN, QueenEntity.attributes());

        PayloadTypeRegistry.playS2C().register(QueenSayPayload.TYPE, QueenSayPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(PitPayload.TYPE, PitPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(QueenChoicePayload.TYPE, QueenChoicePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(QueenChoicePayload.TYPE,
                (payload, context) -> QueenDialogue.choose(context.player(), payload.choice()));

        SkullRitual.init();
        Level32Manager.init();

        // для проверки: оператор попадает на уровень и обратно
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("simine_level32")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            if (player.level().dimension() == DIM) Level32Manager.leave(player);
                            else Level32Manager.enter(player);
                            return 1;
                        })
                        // для проверки: пропустить четыре испытания и сразу позвать Белль
                        .then(Commands.literal("skip").executes(context -> {
                            Level32Manager.skipTrials(context.getSource().getPlayerOrException());
                            return 1;
                        }))));
    }
}
