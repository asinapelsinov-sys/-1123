package com.example.simine;

import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Руна мощного выстрела. Превращает арбалет в "Мощный арбалет" (магазин на 5 стрел,
 * снайперский выстрел). Нельзя сочетать ни с какой другой руной.
 */
public class PowerShotRuneItem extends RuneItem {

    public PowerShotRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (target.getItem() instanceof PowerCrossbowItem) {
            return Check.ALREADY;
        }
        if (!(target.getItem() instanceof CrossbowItem)) {
            return Check.INCOMPATIBLE;
        }
        if (ModComponents.hasAnyRune(target)) {
            return Check.CONFLICT; // на арбалете уже есть другая руна
        }
        return Check.OK;
    }

    @Override
    public ItemStack applyTo(ItemStack target, Level level) {
        // тот же арбалет (повреждения, зачарования), но другой предмет
        return new ItemStack(ModItems.POWER_CROSSBOW.builtInRegistryHolder(), 1, target.getComponentsPatch());
    }

    @Override
    public void apply(ItemStack target, Level level) {
        // не используется: см. applyTo
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.power_shot";
    }
}
