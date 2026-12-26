package com.example.simine;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Predicate;

/** Руна, которая накладывает одно обычное зачарование. */
public class EnchantRuneItem extends RuneItem {

    private final Predicate<ItemStack> target;
    private final ResourceKey<Enchantment> enchantment;
    private final int enchantmentLevel;
    private final List<ResourceKey<Enchantment>> conflicts;
    private final String key;

    public EnchantRuneItem(Properties properties, Predicate<ItemStack> target, ResourceKey<Enchantment> enchantment,
                           int enchantmentLevel, List<ResourceKey<Enchantment>> conflicts, String key) {
        super(properties);
        this.target = target;
        this.enchantment = enchantment;
        this.enchantmentLevel = enchantmentLevel;
        this.conflicts = conflicts;
        this.key = key;
    }

    /** Подходит всему, что отмечено ванильным тегом зачаровываемости (например, enchantable/mace). */
    public static Predicate<ItemStack> tag(String path) {
        TagKey<Item> key = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("minecraft", path));
        return stack -> stack.is(key);
    }

    @Override
    public Check check(ItemStack stack) {
        if (stack.getItem() instanceof PowerCrossbowItem || !target.test(stack)) return Check.INCOMPATIBLE;
        for (var present : stack.getEnchantments().keySet()) {
            if (present.is(enchantment)) return Check.ALREADY;
            if (conflicts.stream().anyMatch(present::is)) return Check.CONFLICT;
        }
        return Check.OK;
    }

    @Override
    public void apply(ItemStack stack, Level level) {
        stack.set(ModComponents.ENCHANT_RUNE, Boolean.TRUE);
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, Boolean.FALSE);
        stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(enchantment), enchantmentLevel);
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune." + key;
    }
}
