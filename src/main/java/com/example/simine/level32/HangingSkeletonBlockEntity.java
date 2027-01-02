package com.example.simine.level32;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class HangingSkeletonBlockEntity extends BlockEntity {

    public HangingSkeletonBlockEntity(BlockPos pos, BlockState state) {
        super(Level32.SKELETON_ENTITY, pos, state);
    }
}
