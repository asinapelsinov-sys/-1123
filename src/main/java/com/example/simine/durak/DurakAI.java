package com.example.simine.durak;

import com.example.simine.durak.DurakGame.Move;

import java.util.List;
import java.util.Random;

import static com.example.simine.durak.DurakGame.*;

/** Игрок-демон: осторожный, но не идеальный. */
public final class DurakAI {

    private DurakAI() {}

    private static int cost(DurakGame g, int card) {
        return DurakGame.rank(card) + (g.isTrump(card) ? 20 : 0);
    }

    public static Move decide(DurakGame g, int who, Random r) {
        List<Move> moves = g.legalMoves(who);
        if (moves.isEmpty()) return null;
        if (g.phase == PHASE_DEFEND && who == g.defender) return defend(g, who, moves, r);
        if (who == g.attacker) return attack(g, who, moves, r);
        return moves.get(0);
    }

    private static Move defend(DurakGame g, int who, List<Move> moves, Random r) {
        // перевод: дешёвой некозырной картой того же ранга
        Move transfer = null;
        for (Move m : moves) {
            if (m.type() == M_TRANSFER && (transfer == null || cost(g, m.card()) < cost(g, transfer.card()))) transfer = m;
        }
        if (transfer != null && (!g.isTrump(transfer.card()) || g.deck.size() < 3) && r.nextInt(100) < 75) return transfer;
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
                && g.table.size() <= 2 && r.nextInt(100) < 35) return take;
        return best;
    }

    private static Move attack(DurakGame g, int who, List<Move> moves, Random r) {
        Move done = moves.stream().filter(m -> m.type() == M_DONE).findFirst().orElse(null);
        Move best = null;
        for (Move m : moves) {
            if (m.type() != M_ATTACK) continue;
            if (g.isTrump(m.card()) && g.table.size() > 0 && g.deck.size() > 3 && g.phase == PHASE_ATTACK) continue;
            if (best == null || score(g, who, m.card()) < score(g, who, best.card())) best = m;
        }
        if (best == null) return done != null ? done : moves.get(0);
        // подкидывать крупное без нужды не станем
        if (!g.table.isEmpty() && g.phase == PHASE_ATTACK && done != null && DurakGame.rank(best.card()) >= 11 && r.nextInt(100) < 55) return done;
        return best;
    }

    /** Чем меньше, тем охотнее выкладываем: мелкие, не козыри, парные ранги в приоритете. */
    private static int score(DurakGame g, int who, int card) {
        int pairs = 0;
        for (int c : g.hands[who]) if (c != card && DurakGame.rank(c) == DurakGame.rank(card)) pairs++;
        return cost(g, card) * 3 - pairs * 2;
    }
}
