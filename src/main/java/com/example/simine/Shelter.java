package com.example.simine;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Решает, защищает ли что-то над точкой от метели.
 * Защищают ТОЛЬКО сплошные блоки с полной коллизией (камень, дерево, стекло и т.п.).
 * Не защищают: листва, заборы, калитки, плиты, ступени, люки, панели, паутина, ковры и прочие неполные блоки.
 */
public final class Shelter {

    /** Максимум блоков вверх, которые проверяем (дальше считаем, что перекрыто). */
    private static final int MAX_CHECK = 64;

    private Shelter() {}

    /** Блок, который защищает от метели. */
    public static boolean blocksStorm(BlockGetter level, BlockPos pos, BlockState state) {
        return state.isCollisionShapeFullBlock(level, pos) && !state.is(BlockTags.LEAVES);
    }

    /** true - над точкой нет сплошного перекрытия, метель достаёт. */
    public static boolean isExposed(Level level, BlockPos from) {
        int top = Math.min(level.getHeight(Heightmap.Types.MOTION_BLOCKING, from.getX(), from.getZ()),
                level.getMaxBuildHeight());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(from.getX(), from.getY() + 1, from.getZ());
        int steps = 0;
        for (int y = from.getY() + 1; y < top; y++) {
            pos.setY(y);
            if (blocksStorm(level, pos, level.getBlockState(pos))) {
                return false;
            }
            if (++steps > MAX_CHECK) {
                return false;
            }
        }
        return true;
    }
}
