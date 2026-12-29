package com.example.simine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Мощный арбалет (результат руны мощного выстрела) - снайперская модель в скандинавском стиле.
 * Управление (см. PowerCrossbowHandler / PowerCrossbowClient):
 * ЛКМ - выстрел, ПКМ - прицел (2 ступени), R - перезарядка. Магазин на 5 стрел, кулдаун между выстрелами 1.5 с.
 */
public class PowerCrossbowItem extends CrossbowItem {

    public static final int MAGAZINE = 5;
    public static final String POWER_TAG = "simine_power_arrow";

    public PowerCrossbowItem(Properties properties) {
        super(properties);
    }

    public static List<ItemStack> getLoaded(ItemStack stack) {
        ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
        return charged == null ? new ArrayList<>() : new ArrayList<>(charged.getItems());
    }

    public static int loadedCount(ItemStack stack) {
        return getLoaded(stack).size();
    }

    /** ПКМ - только прицел (его рисует клиент), обычного использования арбалета нет. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.fail(player.getItemInHand(hand));
    }

    /** Арбалетом нельзя ломать блоки (ЛКМ - это выстрел). */
    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }
}
