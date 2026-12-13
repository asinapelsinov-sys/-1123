package com.example.simine;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Руна тепла: хотя бы одна такая часть брони защищает от замерзания в метели. */
public class WarmthRuneItem extends RuneItem {

    public WarmthRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!(target.getItem() instanceof ArmorItem)) return Check.INCOMPATIBLE;
        return target.has(ModComponents.WARMTH_RUNE) ? Check.ALREADY : Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.WARMTH_RUNE, Boolean.TRUE);
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.warmth";
    }
}
