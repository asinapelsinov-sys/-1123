package com.example.simine.mobs;

import com.example.simine.SiMine;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;

/** Крикун и мстительный дух: регистрация, яйца призыва и редкий естественный спавн. */
public final class ModMobs {

    public static EntityType<ScreamerEntity> SCREAMER;
    public static EntityType<SpiritEntity> SPIRIT;
    public static Item SCREAMER_EGG;
    public static Item SPIRIT_EGG;

    private ModMobs() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(SiMine.MODID, name);
    }

    public static void register() {
        SCREAMER = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("screamer"),
                EntityType.Builder.<ScreamerEntity>of(ScreamerEntity::new, MobCategory.CREATURE)
                        .sized(0.9F, 1.3F).clientTrackingRange(10).build("screamer"));
        SPIRIT = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("vengeful_spirit"),
                EntityType.Builder.<SpiritEntity>of(SpiritEntity::new, MobCategory.MONSTER)
                        .sized(0.35F, 0.6F).clientTrackingRange(8).build("vengeful_spirit"));

        FabricDefaultAttributeRegistry.register(SCREAMER, ScreamerEntity.attributes());
        FabricDefaultAttributeRegistry.register(SPIRIT, SpiritEntity.attributes());

        SCREAMER_EGG = Registry.register(BuiltInRegistries.ITEM, id("screamer_spawn_egg"),
                new SpawnEggItem(SCREAMER, 0x443626, 0x8A0F22, new Item.Properties()));
        SPIRIT_EGG = Registry.register(BuiltInRegistries.ITEM, id("vengeful_spirit_spawn_egg"),
                new SpawnEggItem(SPIRIT, 0x1B1430, 0x6FE8FF, new Item.Properties()));

        SpawnPlacements.register(SCREAMER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) ->
                        level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && level.getRawBrightness(pos, 0) > 8);
        SpawnPlacements.register(SPIRIT, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules);

        // у мирных зверей суммарный вес около 40, поэтому вес 1 - это примерно 2%
        BiomeModifications.addSpawn(BiomeSelectors.spawnsOneOf(EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN),
                MobCategory.CREATURE, SCREAMER, 1, 1, 1);
        // у монстров суммарный вес около 500: дух выпадает меньше чем в 1% случаев
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, SPIRIT, 4, 1, 1);
    }
}
