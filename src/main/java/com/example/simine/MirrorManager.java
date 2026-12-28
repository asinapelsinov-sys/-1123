package com.example.simine;

import com.example.simine.network.MirrorPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * «Наваждение» зеркал: лицо скрывается, вместо него крутится уроборос. Включается кнопкой в админ-панели,
 * общее для всех зеркал и не сохраняется после перезапуска сервера.
 */
public final class MirrorManager {

    private static boolean active;

    private MirrorManager() {}

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (active) ServerPlayNetworking.send(handler.getPlayer(), new MirrorPayload(true));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> active = false);
    }

    static void set(MinecraftServer server, boolean on) {
        active = on;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, new MirrorPayload(on));
        }
    }
}
