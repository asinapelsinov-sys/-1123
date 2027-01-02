package com.example.simine;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/** Трофей за десять сыгранных партий. Счётчики лежат в таблице очков мира и переживают перезаход. */
public final class GoldenDeck {

    private static final int GAMES = 10;

    private GoldenDeck() {}

    private static ScoreAccess score(ServerPlayer player, String name) {
        Scoreboard board = player.getScoreboard();
        Objective objective = board.getObjective(name);
        if (objective == null) {
            objective = board.addObjective(name, ObjectiveCriteria.DUMMY, Component.literal(name),
                    ObjectiveCriteria.RenderType.INTEGER, false, null);
        }
        return board.getOrCreatePlayerScore(player, objective);
    }

    static void countGame(ServerPlayer player) {
        ScoreAccess games = score(player, "simine_games");
        games.set(games.get() + 1);
    }

    /** Выдаётся после катсцены и только живому: иначе трофей выпал бы при смерти за проигрыш. */
    static void reward(ServerPlayer player) {
        if (!player.isAlive() || CasinoSessions.inSession(player) || score(player, "simine_games").get() < GAMES) return;
        ScoreAccess given = score(player, "simine_trophy");
        if (given.get() != 0) return;
        given.set(1);
        ItemStack deck = new ItemStack(ModItems.GOLDEN_DECK_ITEM);
        if (!player.getInventory().add(deck)) player.drop(deck, false);
        Achievements.grant(player, "true_gambler");
    }
}
