package com.example.simine;

import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Руна опьянения.
 * Сахар: вся стопка становится дурманящей - её можно внюхать (ПКМ) и получить галлюцинации.
 * Лук / арбалет: мобы, в которых попала стрела, теряют рассудок и бегают как попало.
 * Несовместима с руной воспламенения.
 */
public class IntoxicationRuneItem extends RuneItem {

    public IntoxicationRuneItem(Properties properties) {
        super(properties);
    }

    public static boolean isRanged(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof BowItem || item instanceof CrossbowItem;
    }

    @Override
    public Check check(ItemStack target) {
        boolean sugar = target.is(Items.SUGAR);
        boolean ranged = isRanged(target);
        if (!sugar && !ranged) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.INTOXICATION_RUNE)) {
            return Check.ALREADY;
        }
        if (ranged && target.has(ModComponents.IGNITION_RUNE)) {
            return Check.CONFLICT;
        }
        return Check.OK;
    }

    @Override
    public int consumeCount(ItemStack target) {
        return target.is(Items.SUGAR) ? target.getCount() : 1;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.INTOXICATION_RUNE, Boolean.TRUE);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.intoxication";
    }
}
