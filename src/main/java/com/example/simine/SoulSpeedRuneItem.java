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

/** Руна скорости душ: ботинки получают зачарование "Скорость души III", меч можно крутить и он ускоряет. */
public class SoulSpeedRuneItem extends RuneItem {

    public SoulSpeedRuneItem(Properties properties) {
        super(properties);
    }

    @Override
    public Check check(ItemStack target) {
        boolean boots = target.getItem() instanceof ArmorItem armor && armor.getType() == ArmorItem.Type.BOOTS;
        if (!boots && !(target.getItem() instanceof SwordItem)) return Check.INCOMPATIBLE;
        return target.has(ModComponents.SOUL_SPEED_RUNE) ? Check.ALREADY : Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.SOUL_SPEED_RUNE, Boolean.TRUE);
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        if (target.getItem() instanceof ArmorItem) {
            Holder<Enchantment> enchantment = level.registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.SOUL_SPEED);
            target.enchant(enchantment, 3);
        }
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.soul_speed";
    }
}
