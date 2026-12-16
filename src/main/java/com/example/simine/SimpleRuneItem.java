package com.example.simine;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import java.util.function.Predicate;
import java.util.function.Supplier;

/** Руны взрыва, заморозки, безрассудства, алчности и ветра: отличаются только целью и меткой. */
public class SimpleRuneItem extends RuneItem {

    private final Predicate<ItemStack> target;
    private final Supplier<DataComponentType<Boolean>> mark;
    private final String key;

    public SimpleRuneItem(Properties properties, Predicate<ItemStack> target,
                          Supplier<DataComponentType<Boolean>> mark, String key) {
        super(properties);
        this.target = target;
        this.mark = mark;
        this.key = key;
    }

    public static boolean isChestplate(ItemStack stack) {
        return stack.getItem() instanceof ArmorItem armor && armor.getType() == ArmorItem.Type.CHESTPLATE;
    }

    public static boolean isMeleeWeapon(ItemStack stack) {
        return stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof TridentItem || stack.getItem() instanceof MaceItem;
    }

    public static boolean isMaceOrPickaxe(ItemStack stack) {
        return stack.getItem() instanceof MaceItem || stack.getItem() instanceof PickaxeItem;
    }

    @Override
    public Check check(ItemStack stack) {
        if (!target.test(stack)) return Check.INCOMPATIBLE;
        if (stack.has(mark.get())) return Check.ALREADY;
        if (mark.get() == ModComponents.GREED_RUNE && stack.has(ModComponents.RECKLESS_RUNE)
                || mark.get() == ModComponents.RECKLESS_RUNE && stack.has(ModComponents.GREED_RUNE)) {
            return Check.CONFLICT;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack stack, Level level) {
        stack.set(mark.get(), Boolean.TRUE);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        if (mark.get() == ModComponents.WIND_RUNE && stack.getItem() instanceof MaceItem) {
            stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.WIND_BURST), 3);
        }
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune." + key;
    }
}
