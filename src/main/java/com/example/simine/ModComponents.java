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

    /** Есть ли на предмете хоть одна руна (для зелёного переливания). */
    public static boolean hasAnyRune(net.minecraft.world.item.ItemStack stack) {
        return stack.has(LOYALTY_RUNE) || stack.has(REPAIR_RUNE) || stack.has(IGNITION_RUNE) || stack.has(MUSIC_RUNE) || stack.has(INTOXICATION_RUNE);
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
    }
}
