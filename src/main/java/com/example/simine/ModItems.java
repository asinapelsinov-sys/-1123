package com.example.simine;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public class ModItems {

    public static final ResourceKey<JukeboxSong> COLD_DISC_SONG = ResourceKey.create(
            Registries.JUKEBOX_SONG, ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "cold_disc"));

    public static Item COLD_DISC;
    public static CreativeModeTab COLD_RECORDS_TAB;

    public static Item HAMMER;
    public static Item LOYALTY_RUNE;
    public static Item REPAIR_RUNE;
    public static Item IGNITION_RUNE;
    public static Item MUSIC_RUNE;
    public static Item INTOXICATION_RUNE;
    public static Item LUCK_RUNE;
    public static Item GAMBLER_RUNE;
    public static Item SILK_RUNE;
    public static Item PROTECTION_RUNE;
    public static Item POWER_SHOT_RUNE;
    public static Item RIPTIDE_RUNE;
    public static Item SOUL_SPEED_RUNE;
    public static Item WARMTH_RUNE;
    public static Item BLAST_RUNE;
    public static Item FREEZE_RUNE;
    public static Item RECKLESS_RUNE;
    public static Item GREED_RUNE;
    public static Item WIND_RUNE;
    public static Item INFINITY_RUNE;
    public static Item POWER_CROSSBOW;
    /** Служебные предметы: только их модели (2D-спрайт и 3D) использует рендер молота. */
    public static Item HAMMER_ICON;
    public static Item HAMMER_MODEL;

    public static Block RUNE_TABLE;
    public static Item RUNE_TABLE_ITEM;
    public static CreativeModeTab SI_TAB;

    /**
     * Открыта ли вкладка Si-mine (хранится на клиенте, приходит с сервера).
     * Пока false - вкладка пустая, а пустые вкладки Minecraft не показывает.
     */
    public static volatile boolean siTabUnlocked = false;

    public static void register() {
        // --- Пластинка и её вкладка ---
        COLD_DISC = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "cold_disc"),
                new Item(new Item.Properties()
                        .stacksTo(1)
                        .rarity(Rarity.RARE)
                        .jukeboxPlayable(COLD_DISC_SONG)));

        COLD_RECORDS_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "cold_records"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.simine.cold_records"))
                        .icon(() -> new ItemStack(COLD_DISC))
                        .displayItems((params, output) -> output.accept(COLD_DISC))
                        .build());

        // --- Рунный стол ---
        RUNE_TABLE = Registry.register(BuiltInRegistries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_table"),
                new RuneTableBlock(BlockBehaviour.Properties.of()
                        .mapColor(MapColor.STONE)
                        .requiresCorrectToolForDrops()
                        .strength(4.0F, 1200.0F)
                        .sound(SoundType.STONE)
                        .lightLevel(state -> 7))); // зелёное свечение

        RUNE_TABLE_ITEM = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_table"),
                new BlockItem(RUNE_TABLE, new Item.Properties()));

        // --- Молот: 6 урона (1 базовый + 5), скорость атаки 1.0 ---
        HAMMER = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hammer"),
                new HammerItem(new Item.Properties()
                        .durability(200)
                        .attributes(ItemAttributeModifiers.builder()
                                .add(Attributes.ATTACK_DAMAGE,
                                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, 5.0,
                                                AttributeModifier.Operation.ADD_VALUE),
                                        EquipmentSlotGroup.MAINHAND)
                                .add(Attributes.ATTACK_SPEED,
                                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, -3.0,
                                                AttributeModifier.Operation.ADD_VALUE),
                                        EquipmentSlotGroup.MAINHAND)
                                .build())));

        HAMMER_ICON = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hammer_icon"), new Item(new Item.Properties()));
        HAMMER_MODEL = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hammer_model"), new Item(new Item.Properties()));

        // --- Руны (все используют текстуру item/rune.png) ---
        LOYALTY_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "loyalty_rune"),
                new LoyaltyRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        REPAIR_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "repair_rune"),
                new RepairRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        IGNITION_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "ignition_rune"),
                new IgnitionRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        MUSIC_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "music_rune"),
                new MusicRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        INTOXICATION_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "intoxication_rune"),
                new IntoxicationRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        LUCK_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "luck_rune"),
                new LuckRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        GAMBLER_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "gambler_rune"),
                new GamblerRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
        SILK_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "silk_rune"),
                new SilkRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        PROTECTION_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "protection_rune"),
                new ProtectionRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
        POWER_SHOT_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "power_shot_rune"),
                new PowerShotRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
        POWER_CROSSBOW = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "power_crossbow"),
                new PowerCrossbowItem(new Item.Properties().stacksTo(1).durability(465).rarity(Rarity.EPIC)));

        RIPTIDE_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "riptide_rune"),
                new RiptideRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
        SOUL_SPEED_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "soul_speed_rune"),
                new SoulSpeedRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        WARMTH_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "warmth_rune"),
                new WarmthRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
        INFINITY_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "infinity_rune"),
                new InfinityRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

        BLAST_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "blast_rune"),
                new SimpleRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                        SimpleRuneItem::isChestplate, () -> ModComponents.BLAST_RUNE, "blast"));
        FREEZE_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "freeze_rune"),
                new SimpleRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                        SimpleRuneItem::isMeleeWeapon, () -> ModComponents.FREEZE_RUNE, "freeze"));
        RECKLESS_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "reckless_rune"),
                new SimpleRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                        SimpleRuneItem::isMeleeWeapon, () -> ModComponents.RECKLESS_RUNE, "reckless"));
        GREED_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "greed_rune"),
                new SimpleRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                        SimpleRuneItem::isMeleeWeapon, () -> ModComponents.GREED_RUNE, "greed"));
        WIND_RUNE = Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "wind_rune"),
                new SimpleRuneItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                        SimpleRuneItem::isMaceOrPickaxe, () -> ModComponents.WIND_RUNE, "wind"));

        // --- Скрытая вкладка Si-mine ---
        SI_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hidden"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.simine.hidden"))
                        .icon(() -> new ItemStack(RUNE_TABLE_ITEM))
                        .displayItems((params, output) -> {
                            if (siTabUnlocked) {
                                output.accept(RUNE_TABLE_ITEM);
                                output.accept(HAMMER);
                                output.accept(LOYALTY_RUNE);
                                output.accept(REPAIR_RUNE);
                                output.accept(IGNITION_RUNE);
                                output.accept(MUSIC_RUNE);
                                output.accept(INTOXICATION_RUNE);
                                output.accept(LUCK_RUNE);
                                output.accept(GAMBLER_RUNE);
                                output.accept(SILK_RUNE);
                                output.accept(PROTECTION_RUNE);
                                output.accept(POWER_SHOT_RUNE);
                                output.accept(RIPTIDE_RUNE);
                                output.accept(SOUL_SPEED_RUNE);
                                output.accept(WARMTH_RUNE);
                                output.accept(INFINITY_RUNE);
                                output.accept(BLAST_RUNE);
                                output.accept(FREEZE_RUNE);
                                output.accept(RECKLESS_RUNE);
                                output.accept(GREED_RUNE);
                                output.accept(WIND_RUNE);
                                // сюда добавляйте следующие предметы вкладки
                            }
                        })
                        .build());
    }
}
