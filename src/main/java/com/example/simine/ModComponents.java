package com.example.simine;

import com.mojang.serialization.Codec;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;

public class ModComponents {

    /** Метка на предмете: на него наложена руна верности. */
    public static DataComponentType<Boolean> LOYALTY_RUNE;

    /** Метка на предмете: на него наложена руна починки (чинится за опыт у рунного стола). */
    public static DataComponentType<Boolean> REPAIR_RUNE;

    /** Метка на предмете: на него наложена руна воспламенения. */
    public static DataComponentType<Boolean> IGNITION_RUNE;

    /** Метка на предмете: на него наложена руна музыки. */
    public static DataComponentType<Boolean> MUSIC_RUNE;

    /** Метка на предмете: на него наложена руна опьянения. */
    public static DataComponentType<Boolean> INTOXICATION_RUNE;

    /**
     * Метка на предмете: на него наложена руна удачи.
     * 0 - кирка/топор (шанс на больше добычи); для меча - способность:
     * 1 - кот на месте убитого моба, 2 - молния при ударе, 3 - скорость и прыжок после убийства.
     */
    public static DataComponentType<Integer> LUCK_RUNE;

    /** Метка: на инструмент наложена руна лудомана (ПКМ открывает колесо удачи). */
    public static DataComponentType<Boolean> GAMBLER_RUNE;

    /** Метка: на инструмент наложена руна шелкового касания. */
    public static DataComponentType<Boolean> SILK_RUNE;

    /** Метка: на броню / меч наложена руна защиты. */
    public static DataComponentType<Boolean> PROTECTION_RUNE;

    /** Метка: на трезубец наложена руна тягуна. */
    public static DataComponentType<Boolean> RIPTIDE_RUNE;

    /** Метка: на ботинки / меч наложена руна скорости душ. */
    public static DataComponentType<Boolean> SOUL_SPEED_RUNE;

    /** Метка: на броню наложена руна тепла. */
    public static DataComponentType<Boolean> WARMTH_RUNE;

    /** Метка: на лук / арбалет наложена руна бесконечности. */
    public static DataComponentType<Boolean> INFINITY_RUNE;

    public static DataComponentType<Boolean> BLAST_RUNE;
    public static DataComponentType<Boolean> FREEZE_RUNE;
    public static DataComponentType<Boolean> RECKLESS_RUNE;
    public static DataComponentType<Boolean> GREED_RUNE;
    public static DataComponentType<Boolean> WIND_RUNE;

    /** Метка: на предмет наложена руна с обычным зачарованием. */
    public static DataComponentType<Boolean> ENCHANT_RUNE;

    /** Сколько рун уже наложено на предмет (у старых предметов считается по меткам). */
    public static DataComponentType<Integer> RUNE_COUNT;

    /** Руны внутри рунного свитка (id предметов-рун). */
    public static DataComponentType<java.util.List<ResourceLocation>> RUNE_LIST;

    /** Максимум рун на одном предмете. */
    public static final int MAX_RUNES = 4;

    /** Сколько разных меток рун на предмете (обычные зачарования считаются одной меткой). */
    public static int markCount(net.minecraft.world.item.ItemStack s) {
        int n = 0;
        for (DataComponentType<?> t : new DataComponentType<?>[]{LOYALTY_RUNE, REPAIR_RUNE, IGNITION_RUNE, MUSIC_RUNE,
                INTOXICATION_RUNE, LUCK_RUNE, GAMBLER_RUNE, SILK_RUNE, PROTECTION_RUNE, RIPTIDE_RUNE, SOUL_SPEED_RUNE,
                WARMTH_RUNE, INFINITY_RUNE, BLAST_RUNE, FREEZE_RUNE, RECKLESS_RUNE, GREED_RUNE, WIND_RUNE, ENCHANT_RUNE}) {
            if (s.has(t)) n++;
        }
        return n;
    }

    /** Сколько рун на предмете: записанный счётчик или число меток (что больше). */
    public static int runeCount(net.minecraft.world.item.ItemStack s) {
        Integer c = s.get(RUNE_COUNT);
        return Math.max(c == null ? 0 : c, markCount(s));
    }

    /** Есть ли на предмете хоть одна руна (для зелёного переливания). */
    public static boolean hasAnyRune(net.minecraft.world.item.ItemStack stack) {
        return stack.has(RUNE_COUNT) || stack.has(LOYALTY_RUNE) || stack.has(REPAIR_RUNE) || stack.has(IGNITION_RUNE) || stack.has(MUSIC_RUNE) || stack.has(INTOXICATION_RUNE) || stack.has(LUCK_RUNE)
                || stack.has(GAMBLER_RUNE) || stack.has(SILK_RUNE) || stack.has(PROTECTION_RUNE)
                || stack.has(RIPTIDE_RUNE) || stack.has(SOUL_SPEED_RUNE)
                || stack.has(WARMTH_RUNE) || stack.has(INFINITY_RUNE)
                || stack.has(BLAST_RUNE)|| stack.has(FREEZE_RUNE)|| stack.has(RECKLESS_RUNE)|| stack.has(GREED_RUNE)|| stack.has(WIND_RUNE) || stack.has(ENCHANT_RUNE);
    }

    public static void register() {
        LOYALTY_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "loyalty_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        REPAIR_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "repair_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        IGNITION_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "ignition_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        MUSIC_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "music_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        INTOXICATION_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "intoxication_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        LUCK_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "luck_rune"),
                DataComponentType.<Integer>builder()
                        .persistent(Codec.INT)
                        .networkSynchronized(ByteBufCodecs.VAR_INT)
                        .build());

        GAMBLER_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "gambler_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        SILK_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "silk_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        PROTECTION_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "protection_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        RIPTIDE_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "riptide_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        SOUL_SPEED_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "soul_speed_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        WARMTH_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "warmth_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        INFINITY_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "infinity_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        BLAST_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "blast_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        FREEZE_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "freeze_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        RECKLESS_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "reckless_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        GREED_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "greed_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        WIND_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "wind_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());

        RUNE_COUNT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_count"),
                DataComponentType.<Integer>builder()
                        .persistent(Codec.INT)
                        .networkSynchronized(ByteBufCodecs.VAR_INT)
                        .build());

        RUNE_LIST = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_list"),
                DataComponentType.<java.util.List<ResourceLocation>>builder()
                        .persistent(ResourceLocation.CODEC.listOf())
                        .networkSynchronized(ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()))
                        .build());

        ENCHANT_RUNE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "enchant_rune"),
                DataComponentType.<Boolean>builder()
                        .persistent(Codec.BOOL)
                        .networkSynchronized(ByteBufCodecs.BOOL)
                        .build());
    }
}
