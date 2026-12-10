package com.example.simine;

import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;

/**
 * Руна удачи.
 * Кирка: шанс получить больше руды. Топор: шанс получить больше дерева.
 * Меч: при наложении случайно выбирается ОДНА из трёх способностей, которая остаётся навсегда:
 *   1 - на месте убитого моба появляется кот,
 *   2 - удар по мобу сопровождается молнией,
 *   3 - убийство даёт игроку скорость и прыжок.
 */
public class LuckRuneItem extends RuneItem {

    public LuckRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        boolean suitable = target.getItem() instanceof PickaxeItem
                || target.getItem() instanceof AxeItem
                || target.getItem() instanceof SwordItem;
        if (!suitable) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.LUCK_RUNE)) {
            return Check.ALREADY;
        }
        if (target.has(ModComponents.IGNITION_RUNE)) {
            return Check.CONFLICT; // нельзя совместить с руной воспламенения
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        int value = 0;
        if (target.getItem() instanceof SwordItem) {
            value = 1 + level.random.nextInt(3); // случайная способность меча (1..3)
        }
        target.set(ModComponents.LUCK_RUNE, value);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.luck";
    }
}
