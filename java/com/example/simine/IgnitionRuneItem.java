package com.example.simine;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;

/**
 * Руна воспламенения.
 * Меч / топор: удар поджигает врага.
 * Броня: если на всех четырёх частях сета есть руна - нападающий в ближнем бою загорается.
 * Лук: стреляет огненными стрелами.
 */
public class IgnitionRuneItem extends RuneItem {

    public IgnitionRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        boolean suitable = target.getItem() instanceof SwordItem
                || target.getItem() instanceof AxeItem
                || target.getItem() instanceof ArmorItem
                || target.getItem() instanceof BowItem;
        if (!suitable) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.IGNITION_RUNE)) {
            return Check.ALREADY;
        }
        if (target.has(ModComponents.INTOXICATION_RUNE) || target.has(ModComponents.LUCK_RUNE)) {
            return Check.CONFLICT; // нельзя совместить с рунами опьянения и удачи
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.IGNITION_RUNE, Boolean.TRUE);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.ignition";
    }
}
