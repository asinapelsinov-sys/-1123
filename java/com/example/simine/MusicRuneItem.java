package com.example.simine;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Руна музыки. Подходит для всего ближнего оружия: мечи, топоры, булавы, трезубцы и молот.
 * После убийства играет короткую мелодию (одну из 10), а оружие получает "Добычу III".
 */
public class MusicRuneItem extends RuneItem {

    /** Уровень добычи, который даёт руна (как зачарование "Добыча"). */
    public static final int LOOTING_LEVEL = 3;

    public MusicRuneItem(Properties properties) {
        super(properties);
    }

    /** Ближнее оружие, на которое можно наложить руну. */
    public static boolean isMeleeWeapon(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof SwordItem
                || item instanceof AxeItem
                || item instanceof TridentItem
                || item instanceof MaceItem
                || item instanceof HammerItem;
    }

    @Override
    public Check check(ItemStack target) {
        if (!isMeleeWeapon(target)) {
            return Check.INCOMPATIBLE;
        }
        if (target.has(ModComponents.MUSIC_RUNE)) {
            return Check.ALREADY;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack target, Level level) {
        target.set(ModComponents.MUSIC_RUNE, Boolean.TRUE);
        // обычное фиолетовое свечение выключаем - у рун своё зелёное переливание
        target.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        // больше добычи с мобов - настоящее зачарование "Добыча"
        Holder<Enchantment> looting = level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.LOOTING);
        target.enchant(looting, LOOTING_LEVEL);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.music";
    }
}
