package com.example.simine;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Кирка с руной ветра: копает 3x3, каждый блок стоит 9 прочности. */
public class WindMiningHandler {

    private static final int COST = 9;
    /** Сколько фраз в lang-файле: message.simine.wind.1 ... N. */
    private static final int PHRASES = 6;

    public static void init() {
        PlayerBlockBreakEvents.AFTER.register((world, player, center, state, blockEntity) -> {
            if (!(world instanceof ServerLevel level) || player.getAbilities().instabuild) return;
            ItemStack tool = player.getMainHandItem();
            if (!(tool.getItem() instanceof PickaxeItem) || !tool.has(ModComponents.WIND_RUNE)
                    || !state.is(BlockTags.MINEABLE_WITH_PICKAXE)) return;

            // плоскость 3x3 повёрнута к игроку: смотрим вверх/вниз - горизонтальная
            boolean flat = Math.abs(player.getXRot()) > 45.0F;
            Direction facing = player.getDirection();
            Direction side = flat ? Direction.EAST : facing.getClockWise();
            Direction up = flat ? Direction.SOUTH : Direction.UP;

            // за центральный блок ваниль уже сняла 1
            tool.hurtAndBreak(COST - 1, player, EquipmentSlot.MAINHAND);

            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (tool.isEmpty()) return;          // кирка сломалась
                    if (a == 0 && b == 0) continue;
                    BlockPos pos = center.relative(side, a).relative(up, b);
                    BlockState other = level.getBlockState(pos);
                    if (!other.is(BlockTags.MINEABLE_WITH_PICKAXE) || !tool.isCorrectToolForDrops(other)
                            || other.getDestroySpeed(level, pos) < 0 || !level.mayInteract(player, pos)) continue;
                    Block.dropResources(other, level, pos, level.getBlockEntity(pos), player, tool);
                    level.destroyBlock(pos, false, player);
                    tool.hurtAndBreak(COST, player, EquipmentSlot.MAINHAND);
                }
            }
            level.sendParticles(ParticleTypes.GUST, center.getX() + 0.5, center.getY() + 0.5,
                    center.getZ() + 0.5, 3, 0.6, 0.6, 0.6, 0);
            level.playSound(null, center, Sfx.of("entity.wind_charge.wind_burst"), SoundSource.PLAYERS, 0.8F, 1.0F);
            player.displayClientMessage(Component.translatable(
                    "message.simine.wind." + (1 + player.getRandom().nextInt(PHRASES))), true);
        });
    }
}
