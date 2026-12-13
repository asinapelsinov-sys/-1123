package com.example.simine;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public class ModMenus {

    public static MenuType<RuneTableMenu> RUNE_TABLE;
    public static MenuType<GamblerMenu> GAMBLER;

    public static void register() {
        RUNE_TABLE = Registry.register(BuiltInRegistries.MENU,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_table"),
                new MenuType<>(RuneTableMenu::new, FeatureFlags.VANILLA_SET));

        GAMBLER = Registry.register(BuiltInRegistries.MENU,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "gambler"),
                new MenuType<>(GamblerMenu::new, FeatureFlags.VANILLA_SET));
    }
}
