package com.example.simine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Нужен только для рендерера зеркала: хранить нечего, состояние «уробороса» общее (см. MirrorManager). */
public class MirrorBlockEntity extends BlockEntity {

    public MirrorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MIRROR, pos, state);
    }
}
