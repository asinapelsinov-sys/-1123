package com.example.simine;

import com.example.simine.network.BlastPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Руна взрыва на нагруднике: отбрасывает всех вокруг, урон маленький, блоки целы. */
public class BlastHandler {

    private static final int COOLDOWN = 300;      // 15 секунд
    private static final double RADIUS = 5.0;
    private static final Map<UUID, Long> READY_AT = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(BlastPayload.TYPE,
                (payload, context) -> blast(context.player()));
    }

    private static void blast(ServerPlayer player) {
        if (player.isSpectator() || !player.getItemBySlot(EquipmentSlot.CHEST).has(ModComponents.BLAST_RUNE)) return;
        ServerLevel level = player.serverLevel();
        long now = level.getServer().getTickCount();
        long ready = READY_AT.getOrDefault(player.getUUID(), 0L);
        // ready далеко в будущем бывает только после перезахода в мир: счётчик тиков начался заново
        if (now < ready && ready - now <= COOLDOWN) {
            player.displayClientMessage(Component.translatable("message.simine.blast.cooldown",
                    (ready - now + 19) / 20), true);
            return;
        }
        READY_AT.put(player.getUUID(), now + COOLDOWN);

        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(RADIUS), e -> e != player && e.isAlive() && !e.isSpectator())) {
            if (other.distanceTo(player) > RADIUS) continue;
            Vec3 away = other.position().subtract(player.position()).multiply(1, 0, 1).normalize();
            other.hurt(level.damageSources().explosion(player, player), 2.0F);
            other.setDeltaMovement(away.x * 1.8, 0.7, away.z * 1.8);
            other.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 1.0, player.getZ(),
                1, 0, 0, 0, 0);
        level.playSound(null, player.blockPosition(), Sfx.of("entity.generic.explode"),
                SoundSource.PLAYERS, 1.0F, 1.1F);
    }
}
