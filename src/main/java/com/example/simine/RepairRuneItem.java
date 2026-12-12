package com.example.simine;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Руна починки. Подходит для любых предметов, у которых есть прочность.
 * После наложения такой предмет можно чинить за опыт у рунного стола:
 * чем сильнее поломан - тем больше уровней (максимум 50).
 */
public class RepairRuneItem extends RuneItem {

    /** Максимальная цена починки в уровнях опыта. */
    public static final int MAX_COST = 50;

    public RepairRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!target.isDamageableItem()) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.REPAIR_RUNE)) {
            return Check.ALREADY;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.REPAIR_RUNE, Boolean.TRUE);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.repair";
    }

    /** Цена починки в уровнях: пропорциональна поломке, от 1 до 50. */
    public static int repairCost(ItemStack stack) {
        int max = stack.getMaxDamage();
        if (max <= 0 || !stack.isDamaged()) return 0;
        int cost = (int) Math.ceil((double) MAX_COST * stack.getDamageValue() / max);
        return Math.max(1, Math.min(MAX_COST, cost));
    }
}
