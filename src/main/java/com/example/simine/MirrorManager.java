package com.example.simine;

import com.example.simine.network.MirrorPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Команда зеркала: /simine mirror start - зеркала начинают размывать лицо и показывают вращающийся уроборос,
 * /simine mirror stop - всё возвращается, /simine mirror - переключить. Нужны права оператора.
 * Состояние общее для всех зеркал мира и не сохраняется после перезапуска сервера.
 */
public final class MirrorManager {

    private static boolean active;

    private MirrorManager() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("simine")
                        .then(Commands.literal("mirror")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> set(ctx.getSource(), !active))
                                .then(Commands.literal("start").executes(ctx -> set(ctx.getSource(), true)))
                                .then(Commands.literal("stop").executes(ctx -> set(ctx.getSource(), false))))));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (active) ServerPlayNetworking.send(handler.getPlayer(), new MirrorPayload(true));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> active = false);
    }

    private static int set(CommandSourceStack source, boolean on) {
        active = on;
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, new MirrorPayload(on));
        }
        source.sendSuccess(() -> Component.translatable(on ? "message.simine.mirror.start" : "message.simine.mirror.stop"), true);
        return 1;
    }
}
