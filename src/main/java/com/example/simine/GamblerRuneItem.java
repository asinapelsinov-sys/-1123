package com.example.simine;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Руна лудомана: на инструменте ПКМ открывает "колесо удачи" (умножение предметов с шансом до 30%). */
public class GamblerRuneItem extends RuneItem {

    public GamblerRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!ToolUtil.isTool(target)) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.GAMBLER_RUNE)) {
            return Check.ALREADY;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.GAMBLER_RUNE, Boolean.TRUE);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.gambler";
    }
}
