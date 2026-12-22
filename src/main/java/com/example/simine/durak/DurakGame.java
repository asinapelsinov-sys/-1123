package com.example.simine.durak;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Дурак подкидной переводной на двоих (колода 52 карты). Чистая логика без классов Minecraft.
 * Карта кодируется числом 0..51: масть = id / 13 (0 пики, 1 червы, 2 бубны, 3 крести), ранг = 2 + id % 13
 * (2..10, 11 валет, 12 дама, 13 король, 14 туз). Игроки: 0 - человек, 1 - демон.
 */
public final class DurakGame {

    public static final int PLAYER = 0;
    public static final int DEMON = 1;

    public static final int PHASE_ATTACK = 0;   // атакующий ходит: выкладывает или подкидывает, или говорит "бито"
    public static final int PHASE_DEFEND = 1;   // защитник бьёт, переводит или берёт
    public static final int PHASE_TAKING = 2;   // защитник берёт, атакующий может подкинуть ещё
    public static final int PHASE_OVER = 3;

    public static final int M_ATTACK = 0;
    public static final int M_DEFEND = 1;
    public static final int M_TRANSFER = 2;
    public static final int M_TAKE = 3;
    public static final int M_DONE = 4;

    /** Ход: тип, карта, номер атакующей карты на столе (для защиты). */
    public record Move(int type, int card, int idx) { }

    public final List<Integer>[] hands;
    public final List<Integer> deck = new ArrayList<>();      // с начала берут карты, в конце - козырь
    public final List<int[]> table = new ArrayList<>();       // {атака, защита или -1}
    public final List<Integer> discard = new ArrayList<>();
    public int trumpSuit;
    public int trumpCard;
    public int attacker;
    public int defender;
    public int phase = PHASE_ATTACK;
    public int limit;
    /** -2 игра идёт, -1 ничья, 0 выиграл человек, 1 выиграл демон. */
    public int winner = -2;
    /** События для реплик и анимаций: код и кто сделал (очищает вызывающий). */
    public final List<int[]> events = new ArrayList<>();

    public static final int E_ATTACK = 0, E_DEFEND = 1, E_TRANSFER = 2, E_TAKE = 3, E_BEATEN = 4, E_TOOK = 5, E_START = 6, E_END = 7;

    @SuppressWarnings("unchecked")
    public DurakGame(Random random) {
        hands = new List[]{new ArrayList<Integer>(), new ArrayList<Integer>()};
        for (int i = 0; i < 52; i++) deck.add(i);
        Collections.shuffle(deck, random);
        for (int k = 0; k < 6; k++) {
            hands[PLAYER].add(deck.remove(0));
            hands[DEMON].add(deck.remove(0));
        }
        trumpCard = deck.get(deck.size() - 1);
        trumpSuit = suit(trumpCard);
        int lowP = lowestTrump(PLAYER), lowD = lowestTrump(DEMON);
        if (lowP < 0 && lowD < 0) attacker = random.nextBoolean() ? PLAYER : DEMON;
        else if (lowD < 0 || (lowP >= 0 && lowP < lowD)) attacker = PLAYER;
        else attacker = DEMON;
        defender = 1 - attacker;
        startBout();
        events.add(new int[]{E_START, attacker});
    }

    public static int suit(int card) { return card / 13; }
    public static int rank(int card) { return 2 + card % 13; }

    private int lowestTrump(int who) {
        int best = -1;
        for (int c : hands[who]) {
            if (suit(c) == trumpSuit && (best < 0 || rank(c) < rank(best))) best = c;
        }
        return best;
    }

    public boolean isTrump(int card) { return suit(card) == trumpSuit; }

    /** Бьёт ли карта защиты карту атаки. */
    public boolean beats(int defense, int attack) {
        if (suit(defense) == suit(attack)) return rank(defense) > rank(attack);
        return isTrump(defense) && !isTrump(attack);
    }

    private void startBout() {
        table.clear();
        phase = PHASE_ATTACK;
        limit = Math.min(6, hands[defender].size());
    }

    private boolean allBeaten() {
        for (int[] p : table) if (p[1] < 0) return false;
        return !table.isEmpty();
    }

    private int uncovered() {
        int n = 0;
        for (int[] p : table) if (p[1] < 0) n++;
        return n;
    }

    private boolean rankOnTable(int rank) {
        for (int[] p : table) {
            if (rank(p[0]) == rank) return true;
            if (p[1] >= 0 && rank(p[1]) == rank) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ проверки
    public boolean canAttack(int who, int card) {
        if (winner != -2 || who != attacker || !hands[who].contains(card)) return false;
        if (phase == PHASE_ATTACK) {
            if (table.isEmpty()) return true;
            if (!allBeaten()) return false;
        } else if (phase != PHASE_TAKING) {
            return false;
        }
        return table.size() < limit && rankOnTable(rank(card)) && uncovered() < hands[defender].size() + (phase == PHASE_TAKING ? 99 : 0);
    }

    public boolean canDefend(int who, int card, int idx) {
        if (winner != -2 || who != defender || phase != PHASE_DEFEND || !hands[who].contains(card)) return false;
        if (idx < 0 || idx >= table.size() || table.get(idx)[1] >= 0) return false;
        return beats(card, table.get(idx)[0]);
    }

    public boolean canTransfer(int who, int card) {
        if (winner != -2 || who != defender || phase != PHASE_DEFEND || !hands[who].contains(card) || table.isEmpty()) return false;
        for (int[] p : table) {
            if (p[1] >= 0 || rank(p[0]) != rank(card)) return false;
        }
        int after = table.size() + 1;
        return after <= 6 && after <= hands[attacker].size();
    }

    public boolean canTake(int who) {
        return winner == -2 && who == defender && phase == PHASE_DEFEND && uncovered() > 0;
    }

    public boolean canDone(int who) {
        if (winner != -2 || who != attacker) return false;
        return (phase == PHASE_ATTACK && allBeaten()) || phase == PHASE_TAKING;
    }

    /** Все допустимые ходы игрока (для подсветки в интерфейсе и для ИИ). */
    public List<Move> legalMoves(int who) {
        List<Move> out = new ArrayList<>();
        if (winner != -2) return out;
        for (int c : hands[who]) {
            if (canAttack(who, c)) out.add(new Move(M_ATTACK, c, -1));
            if (canTransfer(who, c)) out.add(new Move(M_TRANSFER, c, -1));
            for (int i = 0; i < table.size(); i++) {
                if (canDefend(who, c, i)) out.add(new Move(M_DEFEND, c, i));
            }
        }
        if (canTake(who)) out.add(new Move(M_TAKE, -1, -1));
        if (canDone(who)) out.add(new Move(M_DONE, -1, -1));
        return out;
    }

    public boolean apply(int who, Move m) {
        return switch (m.type()) {
            case M_ATTACK -> attack(who, m.card());
            case M_DEFEND -> defend(who, m.card(), m.idx());
            case M_TRANSFER -> transfer(who, m.card());
            case M_TAKE -> take(who);
            case M_DONE -> done(who);
            default -> false;
        };
    }

    // ------------------------------------------------------------------ ходы
    public boolean attack(int who, int card) {
        if (!canAttack(who, card)) return false;
        if (table.isEmpty()) limit = Math.min(6, hands[defender].size());
        hands[who].remove(Integer.valueOf(card));
        table.add(new int[]{card, -1});
        events.add(new int[]{E_ATTACK, who, card});
        if (phase == PHASE_ATTACK) phase = PHASE_DEFEND;
        else checkTakingAuto();
        return true;
    }

    public boolean defend(int who, int card, int idx) {
        if (!canDefend(who, card, idx)) return false;
        hands[who].remove(Integer.valueOf(card));
        table.get(idx)[1] = card;
        events.add(new int[]{E_DEFEND, who, card});
        if (allBeaten()) {
            if (hands[defender].isEmpty() || hands[attacker].isEmpty() || table.size() >= limit || !attackerCanThrow()) {
                events.add(new int[]{E_BEATEN, defender});
                finishBout(false);
            } else {
                phase = PHASE_ATTACK;
            }
        }
        return true;
    }

    public boolean transfer(int who, int card) {
        if (!canTransfer(who, card)) return false;
        hands[who].remove(Integer.valueOf(card));
        table.add(new int[]{card, -1});
        events.add(new int[]{E_TRANSFER, who, card});
        int old = attacker;
        attacker = defender;
        defender = old;
        limit = Math.min(6, hands[defender].size());
        phase = PHASE_DEFEND;
        return true;
    }

    public boolean take(int who) {
        if (!canTake(who)) return false;
        events.add(new int[]{E_TAKE, who});
        phase = PHASE_TAKING;
        checkTakingAuto();
        return true;
    }

    public boolean done(int who) {
        if (!canDone(who)) return false;
        if (phase == PHASE_TAKING) {
            finishBout(true);
        } else {
            events.add(new int[]{E_BEATEN, defender});
            finishBout(false);
        }
        return true;
    }

    private boolean attackerCanThrow() {
        if (table.size() >= limit) return false;
        for (int c : hands[attacker]) if (rankOnTable(rank(c))) return true;
        return false;
    }

    /** Если подкидывать больше нечего, защитник сразу забирает карты. */
    private void checkTakingAuto() {
        if (phase == PHASE_TAKING && !attackerCanThrow()) finishBout(true);
    }

    private void finishBout(boolean taken) {
        int oldAttacker = attacker;
        int oldDefender = defender;
        if (taken) {
            for (int[] p : table) {
                hands[oldDefender].add(p[0]);
                if (p[1] >= 0) hands[oldDefender].add(p[1]);
            }
            events.add(new int[]{E_TOOK, oldDefender, table.size()});
        } else {
            for (int[] p : table) {
                discard.add(p[0]);
                if (p[1] >= 0) discard.add(p[1]);
            }
            attacker = oldDefender;
            defender = oldAttacker;
        }
        table.clear();
        refill(oldAttacker);
        refill(oldDefender);
        if (deck.isEmpty()) {
            boolean p = hands[PLAYER].isEmpty(), d = hands[DEMON].isEmpty();
            if (p && d) winner = -1;
            else if (p) winner = PLAYER;
            else if (d) winner = DEMON;
        }
        if (winner != -2) {
            phase = PHASE_OVER;
            events.add(new int[]{E_END, winner});
            return;
        }
        startBout();
    }

    private void refill(int who) {
        while (hands[who].size() < 6 && !deck.isEmpty()) hands[who].add(deck.remove(0));
    }

    /** Сколько карт всего (для проверки: всегда 52). */
    public int totalCards() {
        int n = deck.size() + discard.size() + hands[0].size() + hands[1].size();
        for (int[] p : table) n += p[1] >= 0 ? 2 : 1;
        return n;
    }
}
