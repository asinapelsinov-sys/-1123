package com.example.simine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Радио на барной стойке. ПКМ переключает: музыка бара, ночной плейлист, тишина. */
public class RadioBlock extends Block {

    public static final MapCodec<RadioBlock> CODEC = simpleCodec(RadioBlock::new);
    public static final int BAR = 0, NIGHT = 1, OFF = 2;
    public static final IntegerProperty MODE = IntegerProperty.create("mode", 0, 2);
    private static final VoxelShape SHAPE = Block.box(2, -8, 5, 14, 2, 11);

    public RadioBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MODE, BAR));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockState next = state.cycle(MODE);
        level.setBlock(pos, next, 3);
        level.playSound(null, pos, Sfx.of("ui.button.click"), SoundSource.BLOCKS, 0.6F, 0.8F);
        player.displayClientMessage(Component.translatable("message.simine.radio." + next.getValue(MODE)), true);
        return InteractionResult.CONSUME;
    }
}
