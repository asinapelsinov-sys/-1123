package com.example.simine;

import com.example.simine.network.AdminPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Наваждения грехов. Пока включено нуар-зрение, к каждому игроку изредка приходит одно из десяти.
 * Команда (нужны права оператора): /sisin - случайное себе, /sisin 4 - конкретное, /sisin 4 @a - всем.
 */
public final class SinManager {

    private static final int COUNT = 20;
    private static final int SCARE_EVERY = 10;   // скример - только в конце каждого десятого видения
    private static final int MIN_WAIT = 20 * 60 * 4, SPREAD = 20 * 60 * 6;   // раз в 4-10 минут

    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private SinManager() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("sisin")
                        .requires(source -> source.hasPermission(2))
                        .executes(c -> trigger(c.getSource(), 0, List.of(c.getSource().getPlayerOrException())))
                        .then(Commands.argument("number", IntegerArgumentType.integer(1, COUNT))
                                .executes(c -> trigger(c.getSource(), IntegerArgumentType.getInteger(c, "number"),
                                        List.of(c.getSource().getPlayerOrException())))
                                .then(Commands.argument("players", EntityArgument.players())
                                        .executes(c -> trigger(c.getSource(), IntegerArgumentType.getInteger(c, "number"),
                                                EntityArgument.getPlayers(c, "players")))))));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            if (!AdminPanel.visionOn(server)) {
                NEXT.clear();
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                long now = server.getTickCount();
                Long due = NEXT.get(player.getUUID());
                if (due == null || due - now > MIN_WAIT + SPREAD) {
                    NEXT.put(player.getUUID(), now + MIN_WAIT + RANDOM.nextInt(SPREAD));
                } else if (due <= now && player.isAlive()) {
                    send(player, 1 + RANDOM.nextInt(COUNT));
                    NEXT.remove(player.getUUID());
                }
            }
        });
    }

    private static int trigger(CommandSourceStack source, int number, Collection<ServerPlayer> players) {
        for (ServerPlayer player : players) send(player, number == 0 ? 1 + RANDOM.nextInt(COUNT) : number);
        return players.size();
    }

    private static void send(ServerPlayer player, int number) {
        Scoreboard board = player.getScoreboard();
        Objective objective = board.getObjective("simine_sins");
        if (objective == null) {
            objective = board.addObjective("simine_sins", ObjectiveCriteria.DUMMY, Component.literal("simine_sins"),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
        }
        ScoreAccess seen = board.getOrCreatePlayerScore(player, objective);
        seen.set(seen.get() + 1);
        boolean scare = seen.get() % SCARE_EVERY == 0;
        ServerPlayNetworking.send(player, new AdminPayload(AdminPanel.SIN, number, scare ? "scare" : ""));
    }
}
