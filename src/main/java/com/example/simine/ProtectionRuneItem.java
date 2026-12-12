package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Руна защиты.
 * Броня: настоящее зачарование "Защита IV".
 * Меч: им можно блокировать удары, зажав ПКМ (как щитом).
 */
public class ProtectionRuneItem extends RuneItem {

    public static final int PROTECTION_LEVEL = 4;

    public ProtectionRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!(target.getItem() instanceof ArmorItem) && !(target.getItem() instanceof SwordItem)) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.PROTECTION_RUNE)) {
            return Check.ALREADY;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.PROTECTION_RUNE, Boolean.TRUE);
        if (target.getItem() instanceof ArmorItem) {
            target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
            Holder<Enchantment> protection = level.registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.PROTECTION);
            target.enchant(protection, PROTECTION_LEVEL);
        }
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.protection";
    }
}
