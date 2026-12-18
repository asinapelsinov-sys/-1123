package com.example.simine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Рунный стол: помнит, когда началось и кончилось наложение руны (для анимации зубов и глаза). */
public class RuneTableBlockEntity extends BlockEntity {

    /** Тик начала работы или -1. */
    public long workStart = -1;
    /** Тик окончания работы или -1, пока работа идёт. */
    public long workEnd = -1;

    public RuneTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RUNE_TABLE, pos, state);
    }

    public void setWork(Level level, boolean on) {
        if (on) {
            workStart = level.getGameTime();
            workEnd = -1;
        } else if (workStart >= 0 && workEnd < 0) {
            workEnd = level.getGameTime();
        } else {
            return;
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RuneTableBlockEntity be) {
        if (be.workStart < 0 || !(level instanceof ServerLevel server)) return;
        long now = level.getGameTime();
        if (be.workEnd < 0 && now - be.workStart > 120) { // меню закрыли аварийно
            be.setWork(level, false);
            return;
        }
        if (be.workEnd >= 0) {
            if (now - be.workEnd > 30) {
                be.workStart = -1;
                be.workEnd = -1;
                level.sendBlockUpdated(pos, state, state, 3);
            }
            return;
        }
        long p = now - be.workStart;
        if (p % 12 == 6) { // зубы ударили по глазу (ритм как в рендере: укус раз в 12 тиков)
            level.playSound(null, pos, Sfx.of("block.bone_block.hit"), SoundSource.BLOCKS, 0.9F, 0.6F + (p / 12) * 0.05F);
            level.playSound(null, pos, Sfx.of("block.stone.hit"), SoundSource.BLOCKS, 0.6F, 0.7F);
            server.sendParticles(ParticleTypes.ENCHANTED_HIT, pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                    7, 0.22, 0.1, 0.22, 0.05);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        workStart = tag.contains("work") ? tag.getLong("work") : -1;
        workEnd = tag.contains("workEnd") ? tag.getLong("workEnd") : -1;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putLong("work", workStart);
        tag.putLong("workEnd", workEnd);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
