package com.example.simine.durak;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Дурак подкидной переводной на двоих или на четверых (колода 52 карты). Чистая логика без классов Minecraft.
 * Карта кодируется числом 0..51: масть = id / 13 (0 пики, 1 червы, 2 бубны, 3 крести), ранг = 2 + id % 13
 * (2..10, 11 валет, 12 дама, 13 король, 14 туз).
 * Места: 0 - человек, 1 - демон, 2 и 3 - гости. За столом сидят по кругу: человек, гость 2, демон, гость 3
 * (при игре вдвоём - человек и демон). Ходят по часовой стрелке.
 */
public final class DurakGame {

    public static final int PLAYER = 0;
    public static final int DEMON = 1;
    public static final int GUEST_A = 2;
    public static final int GUEST_B = 3;

    public static final int PHASE_ATTACK = 0;   // подкидывающий ходит: выкладывает или подкидывает, или говорит "бито"
    public static final int PHASE_DEFEND = 1;   // защитник бьёт, переводит или берёт
    public static final int PHASE_TAKING = 2;   // защитник берёт, остальные могут подкинуть ещё
    public static final int PHASE_OVER = 3;

    public static final int M_ATTACK = 0;
    public static final int M_DEFEND = 1;
    public static final int M_TRANSFER = 2;
    public static final int M_TAKE = 3;
    public static final int M_DONE = 4;

    /** Ход: тип, карта, номер атакующей карты на столе (для защиты). */
    public record Move(int type, int card, int idx) { }

    public final int players;
    /** Круг рассадки (индексы мест). */
    public final int[] order;
    public final List<Integer>[] hands;
    public final List<Integer> deck = new ArrayList<>();      // с начала берут карты, в конце - козырь
    public final List<int[]> table = new ArrayList<>();       // {атака, защита или -1}
    public final List<Integer> discard = new ArrayList<>();
    public final boolean[] active = new boolean[4];           // ещё в игре
    public final int[] place = new int[4];                    // место, с которым игрок вышел (0 - ещё играет)
    public int finished;
    public int trumpSuit;
    public int trumpCard;
    /** Главный атакующий (с него начинается раунд). */
    public int attacker;
    public int defender;
    /** Кто сейчас может выкладывать или подкидывать (при игре вдвоём всегда равен атакующему). */
    public int thrower;
    public int phase = PHASE_ATTACK;
    public int limit;
    private int passes;
    /** -2 игра идёт, -1 ничья или «ничего не происходит», 0 выиграл человек, 1 проиграл человек (остался дураком). */
    public int winner = -2;
    /** События для реплик и анимаций: код и кто сделал (очищает вызывающий). */
    public final List<int[]> events = new ArrayList<>();

    public static final int E_ATTACK = 0, E_DEFEND = 1, E_TRANSFER = 2, E_TAKE = 3, E_BEATEN = 4, E_TOOK = 5,
            E_START = 6, E_END = 7, E_EXIT = 8;

    public DurakGame(Random random) {
        this(random, 2);
    }

    @SuppressWarnings("unchecked")
    public DurakGame(Random random, int players) {
        this.players = players == 4 ? 4 : 2;
        this.order = this.players == 4 ? new int[]{PLAYER, GUEST_A, DEMON, GUEST_B} : new int[]{PLAYER, DEMON};
        hands = new List[]{new ArrayList<Integer>(), new ArrayList<Integer>(), new ArrayList<Integer>(), new ArrayList<Integer>()};
        for (int i = 0; i < 52; i++) deck.add(i);
        Collections.shuffle(deck, random);
        for (int p : order) active[p] = true;
        for (int k = 0; k < 6; k++) {
            for (int p : order) hands[p].add(deck.remove(0));
        }
        trumpCard = deck.get(deck.size() - 1);
        trumpSuit = suit(trumpCard);
        int first = -1, lowest = -1;
        for (int p : order) {
            int low = lowestTrump(p);
            if (low >= 0 && (lowest < 0 || rank(low) < rank(lowest))) {
                lowest = low;
                first = p;
            }
        }
        attacker = first >= 0 ? first : order[random.nextInt(order.length)];
        defender = nextActive(attacker);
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

    // ------------------------------------------------------------------ круг игроков
    private int seatIndex(int who) {
        for (int i = 0; i < order.length; i++) if (order[i] == who) return i;
        return 0;
    }

    /** Следующий по кругу игрок, который ещё в игре (сам who не считается, пока есть другие). */
    public int nextActive(int who) {
        int i = seatIndex(who);
        for (int k = 1; k <= order.length; k++) {
            int p = order[(i + k) % order.length];
            if (active[p] && p != who) return p;
        }
        return who;
    }

    public int activeCount() {
        int n = 0;
        for (int p : order) if (active[p]) n++;
        return n;
    }

    /** Кто сейчас должен сделать ход. */
    public int actor() {
        if (phase == PHASE_OVER) return -1;
        return phase == PHASE_DEFEND ? defender : thrower;
    }

    private int throwerCount() {
        int n = 0;
        for (int p : order) if (active[p] && p != defender) n++;
        return n;
    }

    private int nextThrower(int from) {
        int p = from;
        for (int k = 0; k < order.length; k++) {
            p = nextActive(p);
            if (p != defender) return p;
        }
        return from;
    }

    private void startBout() {
        table.clear();
        phase = PHASE_ATTACK;
        thrower = attacker;
        passes = 0;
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
    /** Можно ли подкинуть эту карту (без проверки, чья очередь). */
    private boolean couldThrow(int card) {
        if (table.isEmpty()) return true;
        return table.size() < limit && rankOnTable(rank(card))
                && (phase == PHASE_TAKING || uncovered() < hands[defender].size());
    }

    private boolean canThrowAny(int who) {
        if (!active[who] || who == defender) return false;
        if (table.isEmpty()) return who == attacker && !hands[who].isEmpty();
        for (int c : hands[who]) if (couldThrow(c)) return true;
        return false;
    }

    private boolean anyoneCanThrow() {
        for (int p : order) if (canThrowAny(p)) return true;
        return false;
    }

    public boolean canAttack(int who, int card) {
        if (winner != -2 || who != thrower || !hands[who].contains(card)) return false;
        if (phase == PHASE_ATTACK) {
            if (table.isEmpty()) return who == attacker;
            if (!allBeaten()) return false;
        } else if (phase != PHASE_TAKING) {
            return false;
        }
        return couldThrow(card);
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
        int next = nextActive(defender);
        if (next == defender) return false;
        int after = table.size() + 1;
        return after <= 6 && after <= hands[next].size();
    }

    public boolean canTake(int who) {
        return winner == -2 && who == defender && phase == PHASE_DEFEND && uncovered() > 0;
    }

    public boolean canDone(int who) {
        if (winner != -2 || who != thrower) return false;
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
        passes = 0;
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
            if (hands[defender].isEmpty() || table.size() >= limit || !anyoneCanThrow()) {
                events.add(new int[]{E_BEATEN, defender});
                finishBout(false);
            } else {
                phase = PHASE_ATTACK;
                passes = 0;
                settleThrower();
            }
        }
        return true;
    }

    public boolean transfer(int who, int card) {
        if (!canTransfer(who, card)) return false;
        hands[who].remove(Integer.valueOf(card));
        table.add(new int[]{card, -1});
        events.add(new int[]{E_TRANSFER, who, card});
        int old = defender;
        attacker = old;
        defender = nextActive(old);
        thrower = attacker;
        passes = 0;
        limit = Math.min(6, hands[defender].size());
        phase = PHASE_DEFEND;
        return true;
    }

    public boolean take(int who) {
        if (!canTake(who)) return false;
        events.add(new int[]{E_TAKE, who});
        phase = PHASE_TAKING;
        thrower = attacker;
        passes = 0;
        checkTakingAuto();
        return true;
    }

    public boolean done(int who) {
        if (!canDone(who)) return false;
        passes++;
        if (passes >= throwerCount()) {
            endThrowing();
        } else {
            thrower = nextThrower(thrower);
            settleThrower();
        }
        return true;
    }

    /** Подкидывать больше никто не хочет или не может: раунд заканчивается. */
    private void endThrowing() {
        if (phase == PHASE_TAKING) {
            finishBout(true);
        } else {
            events.add(new int[]{E_BEATEN, defender});
            finishBout(false);
        }
    }

    /** Пропускает подкидывающих, которым нечего подкинуть. */
    private void settleThrower() {
        int guard = 0;
        while (winner == -2 && (phase == PHASE_ATTACK || phase == PHASE_TAKING) && guard++ < 8) {
            if (canThrowAny(thrower)) return;
            passes++;
            if (passes >= throwerCount()) {
                endThrowing();
                return;
            }
            thrower = nextThrower(thrower);
        }
    }

    /** Если подкидывать больше нечего, защитник сразу забирает карты. */
    private void checkTakingAuto() {
        if (phase != PHASE_TAKING) return;
        if (!anyoneCanThrow()) finishBout(true);
        else settleThrower();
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
        }
        table.clear();
        // добор: сначала атакующий и остальные по кругу, защитник - последним
        int p = oldAttacker;
        for (int k = 0; k < order.length; k++) {
            if (active[p] && p != oldDefender) refill(p);
            p = nextActive(p);
            if (p == oldAttacker) break;
        }
        if (active[oldDefender]) refill(oldDefender);
        updateExits(oldAttacker);
        if (winner != -2) {
            phase = PHASE_OVER;
            events.add(new int[]{E_END, winner});
            return;
        }
        attacker = taken ? nextActive(oldDefender) : (active[oldDefender] ? oldDefender : nextActive(oldDefender));
        if (!active[attacker]) attacker = nextActive(attacker);
        defender = nextActive(attacker);
        startBout();
    }

    private void refill(int who) {
        while (hands[who].size() < 6 && !deck.isEmpty()) hands[who].add(deck.remove(0));
    }

    /** Кто остался без карт при пустой колоде - выходит из игры; определяем итог для человека. */
    private void updateExits(int startFrom) {
        if (!deck.isEmpty()) return;
        if (players == 2) {
            boolean p = hands[PLAYER].isEmpty(), d = hands[DEMON].isEmpty();
            if (p && d) winner = -1;
            else if (p) winner = PLAYER;
            else if (d) winner = 1;
            return;
        }
        int who = startFrom;
        for (int k = 0; k < order.length; k++) {
            if (active[who] && hands[who].isEmpty()) {
                active[who] = false;
                place[who] = ++finished;
                events.add(new int[]{E_EXIT, who, place[who]});
            }
            who = order[(seatIndex(who) + 1) % order.length];
        }
        if (!active[PLAYER]) {
            winner = place[PLAYER] <= 2 ? PLAYER : -1;   // 1-2 место: выигрыш, 3-4: ничего не происходит
        } else if (activeCount() <= 1) {
            winner = 1;                                   // остался один человек: он дурак
        }
    }

    /** Сколько карт всего (для проверки: всегда 52). */
    public int totalCards() {
        int n = deck.size() + discard.size();
        for (List<Integer> h : hands) n += h.size();
        for (int[] p : table) n += p[1] >= 0 ? 2 : 1;
        return n;
    }
}
