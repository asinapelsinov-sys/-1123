package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Руна верности. Подходит для топора и трезубца.
 * Трезубец получает настоящую "Верность III", топор становится метательным и возвращается к владельцу.
 */
public class LoyaltyRuneItem extends RuneItem {

    public LoyaltyRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!(target.getItem() instanceof AxeItem) && !target.is(Items.TRIDENT)) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.LOYALTY_RUNE)) {
            return Check.ALREADY;
        }
        if (target.has(ModComponents.RIPTIDE_RUNE)) {
            return Check.CONFLICT;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.LOYALTY_RUNE, Boolean.TRUE);
        // обычное фиолетовое свечение выключаем - вместо него зелёное переливание (см. клиент)
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        if (target.is(Items.TRIDENT)) {
            Holder<Enchantment> loyalty = level.registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.LOYALTY);
            target.enchant(loyalty, 3);
        }
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.loyalty";
    }
}
