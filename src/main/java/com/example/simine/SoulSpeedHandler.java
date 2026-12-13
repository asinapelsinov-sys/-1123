package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import com.example.simine.network.SpinPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Меч с руной скорости душ: в руке - Скорость I, пока крутим - Скорость III. */
public class SoulSpeedHandler {

    private static final int EXPIRE_TICKS = 25;
    private static final Map<UUID, Long> SPINNING = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(SpinPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            if (payload.spinning()) {
                SPINNING.put(player.getUUID(), player.level().getGameTime());
            } else {
                SPINNING.remove(player.getUUID());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                ItemStack main = player.getMainHandItem();
                if (!(main.getItem() instanceof SwordItem) || !main.has(ModComponents.SOUL_SPEED_RUNE)) continue;
                Long last = SPINNING.get(player.getUUID());
                boolean spin = last != null && player.level().getGameTime() - last <= EXPIRE_TICKS;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 10, spin ? 2 : 0,
                        false, false, true));
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SPINNING.clear());
    }
}
