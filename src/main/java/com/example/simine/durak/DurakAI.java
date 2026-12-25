package com.example.simine.durak;

import com.example.simine.durak.DurakGame.Move;

import java.util.List;
import java.util.Random;

import static com.example.simine.durak.DurakGame.*;

/** Компьютерные игроки: демон и четыре гостя. Манера игры задаётся характером (Profile). */
public final class DurakAI {

    /**
     * Характер игрока, все числа в процентах.
     * aggression - как охотно подкидывает карты; mercyToHuman - шанс пощадить человека и не подкидывать ему;
     * saveTrumps - как неохотно тратит козыри; transfer - как часто переводит; bigHold - как часто придерживает
     * крупные карты вместо подкидывания; takeBias - как охотно берёт карты, лишь бы не тратить козырь;
     * chaos - шанс сыграть случайный допустимый ход.
     */
    public record Profile(int aggression, int mercyToHuman, int saveTrumps, int transfer, int bigHold, int takeBias, int chaos) { }

    public static final Profile DEMON_PROFILE = new Profile(75, 0, 90, 75, 55, 35, 0);
    /** Чёрный Цилиндр: расчётливый и жестокий, редко ошибается. */
    public static final Profile GENTLEMAN = new Profile(85, 0, 80, 60, 30, 20, 3);
    /** Барашек: добрая, не добивает человека, чаще берёт карты сама. */
    public static final Profile SHEEP = new Profile(30, 70, 60, 20, 70, 45, 10);
    /** Мясник: подкидывает всё, что можно, и не жалеет козырей. */
    public static final Profile BUTCHER = new Profile(100, 0, 55, 40, 0, 10, 0);
    /** Господин Трость: артист, играет непредсказуемо. */
    public static final Profile DANDY = new Profile(60, 20, 50, 50, 40, 30, 30);

    /** Профиль по номеру гостя (0 - Цилиндр, 1 - Барашек, 2 - Мясник, 3 - Трость). */
    public static Profile guestProfile(int guest) {
        return switch (guest) {
            case 0 -> GENTLEMAN;
            case 1 -> SHEEP;
            case 2 -> BUTCHER;
            default -> DANDY;
        };
    }

    private DurakAI() {}

    private static int cost(DurakGame g, int card) {
        return DurakGame.rank(card) + (g.isTrump(card) ? 20 : 0);
    }

    public static Move decide(DurakGame g, int who, Random r) {
        return decide(g, who, DEMON_PROFILE, r);
    }

    public static Move decide(DurakGame g, int who, Profile p, Random r) {
        List<Move> moves = g.legalMoves(who);
        if (moves.isEmpty()) return null;
        if (p.chaos() > 0 && r.nextInt(100) < p.chaos()) return moves.get(r.nextInt(moves.size()));
        if (g.phase == PHASE_DEFEND && who == g.defender) return defend(g, who, moves, p, r);
        if (who == g.thrower) return attack(g, who, moves, p, r);
        return moves.get(0);
    }

    private static Move defend(DurakGame g, int who, List<Move> moves, Profile p, Random r) {
        // перевод: дешёвой некозырной картой того же ранга
        Move transfer = null;
        for (Move m : moves) {
            if (m.type() == M_TRANSFER && (transfer == null || cost(g, m.card()) < cost(g, transfer.card()))) transfer = m;
        }
        if (transfer != null && (!g.isTrump(transfer.card()) || g.deck.size() < 3) && r.nextInt(100) < p.transfer()) return transfer;
        // первая непокрытая карта; ищем самую дешёвую бьющую
        int target = -1;
        for (int i = 0; i < g.table.size(); i++) if (g.table.get(i)[1] < 0) { target = i; break; }
        Move best = null;
        for (Move m : moves) {
            if (m.type() == M_DEFEND && m.idx() == target && (best == null || cost(g, m.card()) < cost(g, best.card()))) best = m;
        }
        Move take = moves.stream().filter(m -> m.type() == M_TAKE).findFirst().orElse(null);
        if (best == null) return take;
        // иногда выгоднее взять, чем тратить козырь на мелочь
        int attackRank = DurakGame.rank(g.table.get(target)[0]);
        if (g.isTrump(best.card()) && !g.isTrump(g.table.get(target)[0]) && attackRank <= 8 && g.deck.size() > 6
                && g.table.size() <= 2 && r.nextInt(100) < p.takeBias()) return take;
        return best;
    }

    private static Move attack(DurakGame g, int who, List<Move> moves, Profile p, Random r) {
        Move done = moves.stream().filter(m -> m.type() == M_DONE).findFirst().orElse(null);
        boolean throwing = !g.table.isEmpty();
        // подкидывать необязательно: добрые щадят человека, осторожные не любят лишнего
        if (throwing && done != null) {
            if (g.defender == PLAYER && r.nextInt(100) < p.mercyToHuman()) return done;
            if (r.nextInt(100) >= p.aggression()) return done;
        }
        Move best = null;
        for (Move m : moves) {
            if (m.type() != M_ATTACK) continue;
            if (g.isTrump(m.card()) && throwing && g.deck.size() > 3 && g.phase == PHASE_ATTACK
                    && r.nextInt(100) < p.saveTrumps()) continue;
            if (best == null || score(g, who, m.card()) < score(g, who, best.card())) best = m;
        }
        if (best == null) return done != null ? done : moves.get(0);
        // крупное без нужды придерживаем
        if (throwing && g.phase == PHASE_ATTACK && done != null && DurakGame.rank(best.card()) >= 11
                && r.nextInt(100) < p.bigHold()) return done;
        return best;
    }

    /** Чем меньше, тем охотнее выкладываем: мелкие, не козыри, парные ранги в приоритете. */
    private static int score(DurakGame g, int who, int card) {
        int pairs = 0;
        for (int c : g.hands[who]) if (c != card && DurakGame.rank(c) == DurakGame.rank(card)) pairs++;
        return cost(g, card) * 3 - pairs * 2;
    }
}
