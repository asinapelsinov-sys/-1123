package com.example.simine;

import net.minecraft.world.item.BrushItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;

/** "Инструмент" для рун лудомана и шелкового касания: кирка, топор, лопата, мотыга, ножницы, удочка, огниво, кисть. */
public final class ToolUtil {

    private ToolUtil() {}

    public static boolean isTool(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof DiggerItem
                || item instanceof ShearsItem
                || item instanceof FishingRodItem
                || item instanceof FlintAndSteelItem
                || item instanceof BrushItem;
    }
}
