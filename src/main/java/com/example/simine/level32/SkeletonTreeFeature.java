package com.example.simine.level32;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Высокое тёмное дерево с длинными ветвями, на цепях которых висят скелеты. */
public class SkeletonTreeFeature extends Feature<NoneFeatureConfiguration> {

    public SkeletonTreeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos base = context.origin();
        if (!level.getBlockState(base).canBeReplaced() || !level.getBlockState(base.below()).isSolid()) return false;

        int height = 9 + random.nextInt(8);
        BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
        for (int y = 0; y < height; y++) set(level, base.above(y), log);
        for (Direction side : Direction.Plane.HORIZONTAL) {   // корни
            if (random.nextBoolean()) set(level, base.relative(side), Blocks.DARK_OAK_WOOD.defaultBlockState());
        }
        int branches = 2 + random.nextInt(3);
        int first = random.nextInt(4);
        for (int i = 0; i < branches; i++) {
            Direction side = Direction.from2DDataValue((first + i) % 4);
            int y = height - 1 - random.nextInt(4);
            int length = 2 + random.nextInt(3);
            BlockPos end = base.above(y);
            for (int step = 1; step <= length; step++) {
                end = base.above(y).relative(side, step);
                put(level, end, log.setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            }
            foliage(level, random, end.above(), 2);
            int chain = 1 + random.nextInt(3);
            BlockPos hang = end.below();
            for (int c = 0; c < chain; c++, hang = hang.below()) put(level, hang, Blocks.CHAIN.defaultBlockState());
            if (random.nextInt(5) != 0) put(level, hang, Level32.SKELETON.defaultBlockState());
        }
        foliage(level, random, base.above(height), 3);
        // трава и сухие кусты вокруг
        for (int i = 0; i < 10; i++) {
            BlockPos pos = base.offset(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)) {
                set(level, pos, (random.nextInt(4) == 0 ? Blocks.FERN : Blocks.SHORT_GRASS).defaultBlockState());
            }
        }
        return true;
    }

    private void put(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (level.getBlockState(pos).canBeReplaced() || level.getBlockState(pos).is(Blocks.DARK_OAK_LEAVES)) set(level, pos, state);
    }

    private void set(WorldGenLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, 2);
    }

    /** Редкая крона: сквозь неё видно луну. */
    private void foliage(WorldGenLevel level, RandomSource random, BlockPos center, int radius) {
        BlockState leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 1, radius))) {
            if (pos.distSqr(center) <= radius * radius + 1 && random.nextInt(3) != 0 && level.isEmptyBlock(pos)) {
                set(level, pos, leaves);
            }
        }
    }
}
