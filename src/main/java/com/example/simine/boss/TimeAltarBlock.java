package com.example.simine.boss;

import com.example.simine.Sfx;
import com.example.simine.mobs.ModMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Алтарь времени: принимает сердце моли и призывает Пожирателя. */
public class TimeAltarBlock extends Block {

    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(3, 3, 3, 13, 11, 13),
            Block.box(1, 11, 1, 15, 13, 15));

    public TimeAltarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModMobs.MOTH_HEART)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        if (TimeEaterData.defeated(server.getServer())) {
            player.displayClientMessage(Component.literal("Время уже свободно. Пожиратель больше не вернётся"), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (!server.getEntitiesOfClass(TimeEaterEntity.class, new AABB(pos).inflate(96)).isEmpty()) {
            player.displayClientMessage(Component.literal("Пожиратель уже пробуждён"), true);
            return ItemInteractionResult.SUCCESS;
        }
        // босс вылезает за алтарём, если смотреть со стороны игрока
        Vec3 away = Vec3.directionFromRotation(0, player.getYRot());
        double x = pos.getX() + 0.5 + away.x * 8, z = pos.getZ() + 0.5 + away.z * 8;
        BlockPos.MutableBlockPos ground = BlockPos.containing(x, pos.getY() + 4, z).mutable();
        for (int i = 0; i < 16 && server.getBlockState(ground.below()).getCollisionShape(server, ground.below()).isEmpty(); i++) {
            ground.move(0, -1, 0);
        }
        TimeEaterEntity boss = ModBoss.EATER.create(server);
        if (boss == null) return ItemInteractionResult.FAIL;
        float yaw = player.getYRot() + 180.0F;
        boss.moveTo(x, ground.getY(), z, yaw, 0);
        boss.yBodyRot = yaw;
        boss.yHeadRot = yaw;
        boss.begin(pos.immutable());
        server.addFreshEntity(boss);
        com.example.simine.Advancements.giveNearby(server, boss.position(), 64, "savior_or_destroyer");
        stack.consume(1, player);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean lit = state.getValue(BlockStateProperties.LIT);
        for (int i = 0; i < (lit ? 8 : 1); i++) {
            level.addParticle(lit ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.WITCH, pos.getX() + 0.2 + random.nextDouble() * 0.6,
                    pos.getY() + 1.0 + random.nextDouble() * 0.5, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, lit ? 0.08 : 0.01, 0);
        }
    }
}
