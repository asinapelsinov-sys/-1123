package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Блок мечом с руной защиты. Клиент сообщает, что ПКМ зажата (раз в 10 тиков),
 * сервер гасит урон, пришедший спереди, как это делает щит.
 */
public class SwordBlockHandler {

    private static final int EXPIRE_TICKS = 30;
    private static final Map<UUID, Long> BLOCKING = new HashMap<>();

    public static void setBlocking(ServerPlayer player, boolean blocking) {
        if (blocking && hasBlockingSword(player)) {
            BLOCKING.put(player.getUUID(), player.level().getGameTime());
        } else {
            BLOCKING.remove(player.getUUID());
        }
    }

    private static boolean hasBlockingSword(LivingEntity entity) {
        ItemStack stack = entity.getMainHandItem();
        return stack.getItem() instanceof SwordItem && stack.has(ModComponents.PROTECTION_RUNE);
    }

    public static boolean isBlocking(ServerPlayer player) {
        Long last = BLOCKING.get(player.getUUID());
        return last != null && player.level().getGameTime() - last <= EXPIRE_TICKS && hasBlockingSword(player);
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (!(victim instanceof ServerPlayer player) || amount <= 0.0F || !isBlocking(player)) return true;
            if (source.is(DamageTypeTags.BYPASSES_SHIELD)) return true;
            Vec3 from = source.getSourcePosition();
            if (from == null) return true;

            // удар должен прийти спереди (как у щита)
            Vec3 view = player.getViewVector(1.0F);
            Vec3 toPlayer = from.vectorTo(player.position());
            toPlayer = new Vec3(toPlayer.x, 0.0, toPlayer.z).normalize();
            if (toPlayer.dot(view) >= 0.0) return true;

            // блок: меч теряет прочность как щит, нападающего отбрасывает
            Achievements.grant(player, "sword_block");
            ItemStack sword = player.getMainHandItem();
            sword.hurtAndBreak(1 + (int) amount, player, EquipmentSlot.MAINHAND);
            Entity attacker = source.getDirectEntity();
            if (attacker instanceof LivingEntity living) {
                living.knockback(0.5, player.getX() - living.getX(), player.getZ() - living.getZ());
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    Sfx.of("item.shield.block"), SoundSource.PLAYERS, 1.0F, 1.1F);
            if (player.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.CRIT, player.getX() + view.x, player.getEyeY() - 0.3,
                        player.getZ() + view.z, 6, 0.2, 0.2, 0.2, 0.1);
            }
            return false;
        });

        // при блоке слегка замедляемся, устаревшие состояния чистим
        ServerTickEvents.END_SERVER_TICK.register(SwordBlockHandler::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BLOCKING.clear());
    }

    private static void tick(MinecraftServer server) {
        if (BLOCKING.isEmpty()) return;
        Iterator<Map.Entry<UUID, Long>> it = BLOCKING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null || !isBlocking(player)) {
                it.remove();
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 0, false, false, false));
        }
    }
}
