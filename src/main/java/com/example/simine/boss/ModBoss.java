package com.example.simine.boss;

import com.example.simine.SiMine;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Алтарь, Пожиратель Времени, злые копии и Клык Уробороса. */
public final class ModBoss {

    public static Block ALTAR;
    public static Item ALTAR_ITEM;
    public static Item FANG;
    public static EntityType<TimeEaterEntity> EATER;
    public static EntityType<EvilCloneEntity> CLONE;

    private ModBoss() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SiMine.MODID, name);
    }

    public static void register() {
        ALTAR = Registry.register(BuiltInRegistries.BLOCK, id("time_altar"),
                new TimeAltarBlock(BlockBehaviour.Properties.of()
                        .strength(6.0F, 1200.0F)
                        .sound(SoundType.DEEPSLATE)
                        .noOcclusion()
                        .lightLevel(state -> state.getValue(BlockStateProperties.LIT) ? 14 : 6)));
        ALTAR_ITEM = Registry.register(BuiltInRegistries.ITEM, id("time_altar"),
                new BlockItem(ALTAR, new Item.Properties().rarity(Rarity.EPIC)));
        FANG = Registry.register(BuiltInRegistries.ITEM, id("ouroboros_fang"),
                new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
        EATER = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("time_eater"),
                EntityType.Builder.<TimeEaterEntity>of(TimeEaterEntity::new, MobCategory.MONSTER)
                        .sized(3.2F, 3.2F).clientTrackingRange(12).updateInterval(1).fireImmune().build("time_eater"));
        CLONE = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("evil_clone"),
                EntityType.Builder.<EvilCloneEntity>of(EvilCloneEntity::new, MobCategory.MONSTER)
                        .sized(0.6F, 1.8F).clientTrackingRange(8).build("evil_clone"));
        FabricDefaultAttributeRegistry.register(EATER, TimeEaterEntity.attributes());
        FabricDefaultAttributeRegistry.register(CLONE, EvilCloneEntity.attributes());

        // для проверки: снова разрешить призыв (только оператор)
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(net.minecraft.commands.Commands.literal("simine_resetboss")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            TimeEaterData.set(context.getSource().getServer(), false);
                            context.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                                    "Пожирателя снова можно призвать"), true);
                            return 1;
                        })));
    }
}
