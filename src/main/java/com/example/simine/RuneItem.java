package com.example.simine;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Основа для всех рун. Все руны используют одну текстуру (item/rune.png).
 * Новая руна = наследник с check() и apply().
 */
public abstract class RuneItem extends Item {

    public enum Check { OK, INCOMPATIBLE, ALREADY, CONFLICT }

    public RuneItem(Properties properties) {
        super(properties);
    }

    /** Можно ли наложить эту руну на предмет. */
    public abstract Check check(ItemStack target);

    /** Проверка с учётом самой руны (рунный свиток несёт несколько рун). */
    public Check checkWith(ItemStack target, ItemStack runeStack, Level level) {
        return check(target);
    }

    /** Применение с учётом самой руны. */
    public ItemStack applyWith(ItemStack target, ItemStack runeStack, Level level) {
        return applyTo(target, level);
    }

    /** Сколько «слотов рун» занимает эта руна на предмете (свиток - по числу рун внутри). */
    public int runeWeight(ItemStack runeStack) {
        return 1;
    }

    /** Сколько предметов из слота превращает одна руна (обычно 1; сахар - вся стопка). */
    public int consumeCount(ItemStack target) {
        return 1;
    }

    /**
     * Применяет руну и возвращает результат. По умолчанию правит переданную копию на месте;
     * руна мощного выстрела превращает арбалет в другой предмет.
     */
    public ItemStack applyTo(ItemStack target, Level level) {
        apply(target, level);
        return target;
    }

    /** Накладывает эффект руны на предмет (вызывается на сервере). */
    public abstract void apply(ItemStack target, Level level);

    /** Базовый ключ перевода для описания (…1, …2, …3). */
    protected abstract String descriptionKey();

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(descriptionKey() + ".1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        lines.add(Component.translatable(descriptionKey() + ".2").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(descriptionKey() + ".3").withStyle(ChatFormatting.GREEN));
    }
}
