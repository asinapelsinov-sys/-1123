package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/** Руна бесконечности: лук и арбалет получают зачарование "Бесконечность". */
public class InfinityRuneItem extends RuneItem {

    public InfinityRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        if (!(target.getItem() instanceof BowItem) && !(target.getItem() instanceof CrossbowItem)) {
            return Check.INCOMPATIBLE;
        }
        return target.has(ModComponents.INFINITY_RUNE) ? Check.ALREADY : Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.INFINITY_RUNE, Boolean.TRUE);
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        Holder<Enchantment> infinity = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.INFINITY);
        target.enchant(infinity, 1);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.infinity";
    }
}
