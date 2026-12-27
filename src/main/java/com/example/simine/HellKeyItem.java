package com.example.simine;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Адский ключик: правый клик по земле открывает Адские врата. */
public class HellKeyItem extends Item {

    /** Сколько тиков врата стоят открытыми (30 секунд после раскрытия). */
    private static final int GATE_LIFE = 140 + 600;

    public HellKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ServerLevel server = (ServerLevel) level;
        if (server.dimension() == HellTravel.DIM) {
            player.displayClientMessage(Component.translatable("message.simine.gate.casino_forbidden"), true);
            return InteractionResult.FAIL;
        }
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        AABB near = new AABB(at, at).inflate(6.0, 5.0, 6.0);
        if (!server.getEntitiesOfClass(HellGate.class, near).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.simine.gate.too_close"), true);
            return InteractionResult.FAIL;
        }
        HellGate gate = new HellGate(ModEntities.HELL_GATE, server);
        gate.begin(at.x, at.y, at.z, player.getYRot() + 180.0F, 0, GATE_LIFE);
        server.addFreshEntity(gate);
        ItemStack stack = context.getItemInHand();
        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        player.getCooldowns().addCooldown(this, 60);
        return InteractionResult.CONSUME;
    }
}
