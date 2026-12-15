package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/** Руна тягуна: трезубец получает "Тягун III". Несовместима с верностью и громовержцем. */
public class RiptideRuneItem extends RuneItem {

    public RiptideRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!target.is(Items.TRIDENT)) return Check.INCOMPATIBLE;
        if (target.has(ModComponents.RIPTIDE_RUNE)) return Check.ALREADY;
        boolean conflict = target.has(ModComponents.LOYALTY_RUNE) || target.getEnchantments().keySet().stream()
                .anyMatch(e -> e.is(Enchantments.LOYALTY) || e.is(Enchantments.CHANNELING));
        return conflict ? Check.CONFLICT : Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.RIPTIDE_RUNE, Boolean.TRUE);
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        {
            Holder<Enchantment> enchantment = level.registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.RIPTIDE);
            target.enchant(enchantment, 3);
        }
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.riptide";
    }
}
