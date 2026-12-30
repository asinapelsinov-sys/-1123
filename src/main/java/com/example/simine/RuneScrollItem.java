package com.example.simine;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Рунный свиток: несколько рун, скрещённых на рунном столе (как зачарованная книга с несколькими чарами).
 * Кладётся в слот руны и накладывает все руны сразу. Внутри не больше {@link ModComponents#MAX_RUNES} рун,
 * поэтому вместе с уже наложенными на предмет рун всё равно не больше четырёх.
 */
public class RuneScrollItem extends RuneItem {

    public RuneScrollItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------ состав
    /** Руны внутри предмета: для свитка - его список, для обычной руны - она сама. */
    public static List<ResourceLocation> contents(ItemStack stack) {
        if (stack.getItem() instanceof RuneScrollItem) {
            return new ArrayList<>(stack.getOrDefault(ModComponents.RUNE_LIST, List.of()));
        }
        List<ResourceLocation> one = new ArrayList<>();
        one.add(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return one;
    }

    private static RuneItem lookup(ResourceLocation id) {
        Item item = BuiltInRegistries.ITEM.get(id);
        return item instanceof RuneItem rune && !(item instanceof RuneScrollItem) ? rune : null;
    }

    /** Можно ли скрестить две руны (или руну со свитком): без повторов, не больше 4, без мощного выстрела. */
    public static boolean canCombine(ItemStack a, ItemStack b) {
        if (!(a.getItem() instanceof RuneItem) || !(b.getItem() instanceof RuneItem)) return false;
        List<ResourceLocation> all = contents(a);
        for (ResourceLocation id : contents(b)) {
            if (all.contains(id)) return false;
            all.add(id);
        }
        if (all.size() > ModComponents.MAX_RUNES) return false;
        for (ResourceLocation id : all) {
            RuneItem rune = lookup(id);
            if (rune == null || rune instanceof PowerShotRuneItem) return false;
        }
        return true;
    }

    /** Результат скрещивания: новый свиток со всеми рунами обеих половин. */
    public static ItemStack combine(ItemStack a, ItemStack b) {
        List<ResourceLocation> all = contents(a);
        all.addAll(contents(b));
        ItemStack scroll = new ItemStack(ModItems.RUNE_SCROLL);
        scroll.set(ModComponents.RUNE_LIST, List.copyOf(all));
        return scroll;
    }

    // ------------------------------------------------------------------ наложение
    @Override
    public Check check(ItemStack target) {
        return Check.INCOMPATIBLE;   // без самого свитка проверить нельзя: см. checkWith
    }

    @Override
    public Check checkWith(ItemStack target, ItemStack scroll, Level level) {
        List<ResourceLocation> ids = contents(scroll);
        if (ids.isEmpty()) return Check.INCOMPATIBLE;
        ItemStack probe = target.copy();
        for (ResourceLocation id : ids) {
            RuneItem rune = lookup(id);
            if (rune == null) return Check.INCOMPATIBLE;
            if (probe.getItem() instanceof PowerCrossbowItem && !(rune instanceof PowerShotRuneItem)) return Check.CONFLICT;
            Check c = rune.check(probe);
            if (c != Check.OK) return c;
            probe = rune.applyTo(probe, level);   // дальше проверяем уже с наложенной руной
        }
        return Check.OK;
    }

    @Override
    public ItemStack applyWith(ItemStack target, ItemStack scroll, Level level) {
        ItemStack result = target;
        for (ResourceLocation id : contents(scroll)) {
            RuneItem rune = lookup(id);
            if (rune != null) result = rune.applyTo(result, level);
        }
        return result;
    }

    @Override
    public int runeWeight(ItemStack scroll) {
        return Math.max(1, contents(scroll).size());
    }

    @Override
    public void apply(ItemStack target, Level level) {
        // не используется: см. applyWith
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    protected String descriptionKey() {
        return "tooltip.simine.rune.scroll";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.simine.rune.scroll.1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        for (ResourceLocation id : contents(stack)) {
            Item item = BuiltInRegistries.ITEM.get(id);
            lines.add(Component.literal("• ").append(item.getDescription()).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("tooltip.simine.rune.scroll.2").withStyle(ChatFormatting.AQUA));
    }
}
