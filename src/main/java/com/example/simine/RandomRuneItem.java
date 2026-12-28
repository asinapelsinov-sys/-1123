package com.example.simine;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Случайная руна: ПКМ в руке - расходуется и вместо неё выпадает одна из рун.
 * Мощный выстрел и руна удачи выпасть не могут.
 * Шансы задаются весами ниже: чем БОЛЬШЕ вес - тем ЧАЩЕ выпадает. Простые руны-зачарования - самые частые,
 * чем мощнее руна - тем она реже. Чтобы поменять шансы, правьте только числа в {@link #table()}.
 */
public class RandomRuneItem extends Item {

    /** Простые руны, повторяющие обычные зачарования: очень частые. */
    private static final int COMMON = 24;
    private static final int PLAIN_PLUS = 16;
    /** Руны с заметным эффектом. */
    private static final int USEFUL = 8;
    /** Сильные руны. */
    private static final int STRONG = 4;
    /** Самые имбовые руны: самые редкие. */
    private static final int IMBA = 2;

    private record Entry(Supplier<Item> item, int weight) {}

    private static List<Entry> cache;

    public RandomRuneItem(Properties properties) {
        super(properties);
    }

    private static List<Entry> table() {
        if (cache != null) return cache;
        List<Entry> t = new ArrayList<>();
        // --- простые зачарования ---
        t.add(new Entry(() -> ModItems.FROST_WALKER_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.RESPIRATION_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.AQUA_AFFINITY_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.SMITE_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.BANE_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.UNBREAKING_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.FIRE_ASPECT_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.DENSITY_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.BREACH_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.VANISHING_RUNE, COMMON));
        t.add(new Entry(() -> ModItems.SILK_RUNE, PLAIN_PLUS));
        t.add(new Entry(() -> ModItems.RIPTIDE_RUNE, PLAIN_PLUS));
        t.add(new Entry(() -> ModItems.INFINITY_RUNE, PLAIN_PLUS));
        // --- полезные ---
        t.add(new Entry(() -> ModItems.REPAIR_RUNE, USEFUL));
        t.add(new Entry(() -> ModItems.WARMTH_RUNE, USEFUL));
        t.add(new Entry(() -> ModItems.PROTECTION_RUNE, USEFUL));
        t.add(new Entry(() -> ModItems.SOUL_SPEED_RUNE, USEFUL));
        t.add(new Entry(() -> ModItems.IGNITION_RUNE, USEFUL));
        // --- сильные ---
        t.add(new Entry(() -> ModItems.LOYALTY_RUNE, STRONG));
        t.add(new Entry(() -> ModItems.MUSIC_RUNE, STRONG));
        t.add(new Entry(() -> ModItems.INTOXICATION_RUNE, STRONG));
        t.add(new Entry(() -> ModItems.WIND_RUNE, STRONG));
        t.add(new Entry(() -> ModItems.FREEZE_RUNE, STRONG));
        // --- самые имбовые ---
        t.add(new Entry(() -> ModItems.GREED_RUNE, IMBA));
        t.add(new Entry(() -> ModItems.RECKLESS_RUNE, IMBA));
        t.add(new Entry(() -> ModItems.BLAST_RUNE, IMBA));
        t.add(new Entry(() -> ModItems.GAMBLER_RUNE, IMBA));
        cache = t;
        return t;
    }

    public static Item pick(RandomSource random) {
        List<Entry> t = table();
        int total = 0;
        for (Entry e : t) total += e.weight();
        int roll = random.nextInt(total);
        for (Entry e : t) {
            roll -= e.weight();
            if (roll < 0) return e.item().get();
        }
        return t.get(0).item().get();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.simine.random_rune").withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        ItemStack out = new ItemStack(pick(level.random));
        // Имя берём до выдачи: Inventory.add обнуляет переданную стопку, и в сообщении оказывался «Воздух».
        Component name = out.getHoverName();
        level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.8F, 1.0F);
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.4, player.getZ(), 30, 0.5, 0.5, 0.5, 0.6);
        }
        player.displayClientMessage(Component.translatable("message.simine.random_rune.got", name), true);
        if (player.getAbilities().instabuild) {
            // в творческом руна не расходуется, новая просто появляется в инвентаре
            if (!player.getInventory().add(out)) player.drop(out, false);
            return InteractionResultHolder.consume(stack);
        }
        if (stack.getCount() == 1) {
            // последняя случайная руна в руке сама превращается в выпавшую: слот не освобождается раньше времени
            return InteractionResultHolder.consume(out);
        }
        // Сначала кладём руну (слот в руке ещё занят), потом уменьшаем стопку - иначе руна «встаёт» в руку и затирается.
        if (!player.getInventory().add(out)) player.drop(out, false);
        stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }
}
