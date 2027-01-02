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

/** Крикун, мстительный дух, Эйри и Тёмный Мотылёк: регистрация, яйца призыва и редкий естественный спавн. */
public final class ModMobs {

    public static EntityType<ScreamerEntity> SCREAMER;
    public static EntityType<SpiritEntity> SPIRIT;
    public static EntityType<EyriEntity> EYRI;
    public static EntityType<DarkMothEntity> MOTH;
    public static Item EYRI_EGG;
    public static Item MOTH_EGG;
    /** Выпадает с Тёмного Мотылька (30%), пригодится для крафтов. */
    public static Item MOTH_HEART;
    public static Item SCREAMER_EGG;
    public static Item SPIRIT_EGG;

    private ModMobs() {}

    private static boolean night(net.minecraft.world.level.Level level) {
        long time = level.getDayTime() % 24000L;
        return level.dimension() == net.minecraft.world.level.Level.OVERWORLD && time >= 13000 && time <= 23000;
    }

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

        EYRI = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("eyri"),
                EntityType.Builder.<EyriEntity>of(EyriEntity::new, MobCategory.MONSTER)
                        .sized(0.4F, 0.6F).clientTrackingRange(8).updateInterval(2).build("eyri"));
        MOTH = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("dark_moth"),
                EntityType.Builder.<DarkMothEntity>of(DarkMothEntity::new, MobCategory.MONSTER)
                        .sized(1.6F, 1.2F).clientTrackingRange(10).updateInterval(2).build("dark_moth"));
        MOTH_HEART = Registry.register(BuiltInRegistries.ITEM, id("moth_heart"),
                new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()));
        FabricDefaultAttributeRegistry.register(EYRI, EyriEntity.attributes());
        FabricDefaultAttributeRegistry.register(MOTH, DarkMothEntity.attributes());
        EYRI_EGG = Registry.register(BuiltInRegistries.ITEM, id("eyri_spawn_egg"),
                new SpawnEggItem(EYRI, 0x1FA8D8, 0xE8FFFF, new Item.Properties()));
        MOTH_EGG = Registry.register(BuiltInRegistries.ITEM, id("dark_moth_spawn_egg"),
                new SpawnEggItem(MOTH, 0x0E0818, 0x9A4CFF, new Item.Properties()));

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
                (type, level, reason, pos, random) -> night(level.getLevel())
                        && random.nextInt(2) == 0 && Monster.checkMonsterSpawnRules(type, level, reason, pos, random));
        SpawnPlacements.register(EYRI, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> night(level.getLevel()) && random.nextInt(2) == 0 && level.canSeeSky(pos));
        SpawnPlacements.register(MOTH, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> night(level.getLevel()) && random.nextInt(2) == 0 && level.canSeeSky(pos));

        // у мирных зверей суммарный вес около 40, поэтому вес 2 - это примерно 5%
        BiomeModifications.addSpawn(BiomeSelectors.spawnsOneOf(EntityType.COW, EntityType.SHEEP, EntityType.CHICKEN),
                MobCategory.CREATURE, SCREAMER, 2, 1, 1);
        // очень редкие: вес 1 из ~515, и ещё половина попыток отсеивается - около 0.1% ночных монстров
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, SPIRIT, 1, 1, 1);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, EYRI, 1, 1, 1);
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, MOTH, 1, 1, 1);
        EyriKeeper.init();
    }
}
