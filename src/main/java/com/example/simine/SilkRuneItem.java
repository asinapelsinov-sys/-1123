package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/** Руна шелкового касания: даёт инструменту настоящее зачарование "Шёлковое касание". */
public class SilkRuneItem extends RuneItem {

    public SilkRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!ToolUtil.isTool(target)) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.SILK_RUNE)) {
            return Check.ALREADY;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.SILK_RUNE, Boolean.TRUE);
        // обычное фиолетовое свечение выключаем - у рун своё зелёное переливание
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        Holder<Enchantment> silk = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.SILK_TOUCH);
        target.enchant(silk, 1);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.silk";
    }
}
