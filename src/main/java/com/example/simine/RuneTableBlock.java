package com.example.simine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Рунный стол - древний каменный полноценный блок с зелёным свечением.
 * Открывается ТОЛЬКО если игрок держит молот в руке.
 */
public class RuneTableBlock extends Block implements EntityBlock {

    public static final MapCodec<RuneTableBlock> CODEC = simpleCodec(RuneTableBlock::new);

    public RuneTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RuneTableBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.RUNE_TABLE) return null;
        return (l, p, s, be) -> RuneTableBlockEntity.serverTick(l, p, s, (RuneTableBlockEntity) be);
    }

    public static boolean holdsHammer(Player player) {
        return player.getMainHandItem().is(ModItems.HAMMER) || player.getOffhandItem().is(ModItems.HAMMER);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hitResult) {
        if (!holdsHammer(player)) {
            // Пустой рукой - подсказка. С другим предметом в руке ничего не перехватываем
            // (чтобы можно было, например, ставить блоки рядом со столом).
            if (player.getMainHandItem().isEmpty()) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable("message.simine.need_hammer"), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new RuneTableMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                Component.translatable("container.simine.rune_table")));
        return InteractionResult.CONSUME;
    }

    /** Зелёные искорки над столом. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + random.nextDouble(),
                    pos.getY() + 1.0 + random.nextDouble() * 0.4,
                    pos.getZ() + random.nextDouble(),
                    0.0, 0.02, 0.0);
        }
    }
}
