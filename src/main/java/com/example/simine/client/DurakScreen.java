package com.example.simine.client;

import com.example.simine.durak.DurakGame;
import com.example.simine.network.CasinoActionPayload;
import com.example.simine.network.GameViewPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Стол "Дурака подкидного переводного". Фон прозрачный: за интерфейсом видно демона и стол (камера сверху стола).
 * Каждая карта - спрайт, который плавно летит на своё место: из колоды в руку, из руки (или руки демона)
 * в центр стола, со стола в руку взявшего или в отбой.
 */
public class DurakScreen extends Screen {

    private static final int HAND = 0, ATK = 1, DEF = 2, TRUMP = 3;

    /** Куда карта должна встать в этом кадре. */
    private static final class Target {
        int card, zone, pair;
        float x, y;
    }

    /** Летящая или лежащая карта. x, y - левый верхний угол в покое; поза считается по времени. */
    private static final class Sprite {
        int card, zone, pair;
        float fx, fy, tx, ty;
        float x, y, rot, rotFrom, rotTo, scale = 1.0F, alpha = 1.0F, u = 1.0F, flip = -1.0F;
        float arc, dur = 300, delay;
        long start;
        boolean flipIn, flipOut, exiting, landed, visible = true;

        void update(long now) {
            float t = (now - start - delay) / dur;
            visible = t >= 0.0F;
            u = Mth.clamp(t, 0.0F, 1.0F);
            float e = 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
            x = Mth.lerp(e, fx, tx);
            y = Mth.lerp(e, fy, ty) - arc * (float) Math.sin(Math.PI * u);
            rot = Mth.lerp(e, rotFrom, rotTo);
            scale = 1.0F + (arc > 0 ? 0.22F * (float) Math.sin(Math.PI * u) : 0.0F);
            float f = Mth.clamp((u - 0.15F) / 0.7F, 0.0F, 1.0F);
            flip = flipIn || flipOut ? f * f * (3.0F - 2.0F * f) : -1.0F;
            float fade = Mth.clamp((u - 0.55F) / 0.45F, 0.0F, 1.0F);
            alpha = exiting ? 1.0F - fade : 1.0F;
        }
    }

    private final Map<Integer, Sprite> sprites = new HashMap<>();
    private final List<Sprite> ghosts = new ArrayList<>();
    private final Map<Integer, Float> hoverAnim = new HashMap<>();
    private final List<Target> targets = new ArrayList<>();
    private int[] prevCounts;
    private int prevDefender = -1;
    private int prevTable;
    /** Кто бросил последнюю новую карту (откуда она летит) и кто забрал карты со стола (-1 - никто, отбой). */
    private int spawnSeat = DurakGame.DEMON;
    private int takeSeat = -1;
    private long lastFrame;
    private int deckX;
    private int deckY;

    private GameViewPayload v;
    private int selTarget = -1;
    private Button take;
    private Button done;
    private Button surrender;

    private final Set<Integer> attackCards = new HashSet<>();
    private final Set<Integer> transferCards = new HashSet<>();
    private final Map<Integer, List<Integer>> defendMoves = new HashMap<>();
    private boolean canTake;
    private boolean canDone;

    private int cw;
    private int ch;
    private final List<int[]> handRects = new ArrayList<>();   // x, y, w, h, карта
    private final List<int[]> tableRects = new ArrayList<>();  // x, y, w, h, номер пары

    public DurakScreen() {
        super(Component.translatable("casino.simine.ui.game.demon"));
        this.v = CasinoClient.view();
    }

    @Override
    protected void init() {
        int x = width - 112;
        take = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.game.take"), b -> move(DurakGame.M_TAKE, -1, -1))
                .bounds(x, height - 118, 100, 20).build());
        done = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.game.done"), b -> move(DurakGame.M_DONE, -1, -1))
                .bounds(x, height - 92, 100, 20).build());
        surrender = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.game.surrender"),
                b -> ClientPlayNetworking.send(CasinoActionPayload.of(CasinoActionPayload.SURRENDER)))
                .bounds(x, height - 62, 100, 20).build());
        refresh();
    }

    /** Сейчас игрок защищается: нужно выбрать, какую карту бить. */
    private boolean iDefend() {
        return v.phase() == DurakGame.PHASE_DEFEND && v.defender() == DurakGame.PLAYER;
    }

    private boolean four() {
        return v != null && v.players() == 4;
    }

    private Component seatName(int seat) {
        if (seat == DurakGame.DEMON) return Component.translatable("entity.simine.gambler_demon");
        int guest = seat == DurakGame.GUEST_A ? v.guestA() : v.guestB();
        return Component.translatable("entity.simine.guest." + Math.max(0, guest));
    }

    /** Ряд (для демона) или столбец (для гостей по бокам) рубашек: {x, y, w, h, шаг}. */
    private int[] seatRect(int seat, int index, int count) {
        int dw = cw * 3 / 5;
        int dh = ch * 3 / 5;
        if (seat == DurakGame.DEMON) return demonRow(index, count);
        int colTop = Math.max((int) (height * 0.20F), 8 + dh + 28);   // ниже подписи демона
        int colH = Math.max(dh, Math.min((int) (height * 0.30F), (int) (height * 0.62F) - 34 - colTop));
        int sp = count <= 1 ? 0 : Math.min(dh / 2 + 2, Math.max(2, (colH - dh) / (count - 1)));
        int x = seat == DurakGame.GUEST_A ? 14 : width - 14 - dw;
        return new int[]{x, colTop + index * sp, dw, dh, sp};
    }

    /** Центр группы карт игрока за столом: оттуда летят его карты и туда уходят забранные. */
    private float[] seatCenter(int seat) {
        int n = Math.max(1, v == null ? 1 : v.counts()[seat]);
        int[] r = seatRect(seat, 0, n);
        if (seat == DurakGame.DEMON) return new float[]{14 + (r[2] + r[4] * (n - 1)) / 2.0F, 8 + r[3] / 2.0F};
        return new float[]{r[0] + r[2] / 2.0F, r[1] + (r[3] + r[4] * (n - 1)) / 2.0F};
    }

    /** Пришло новое состояние стола. */
    public void refresh() {
        v = CasinoClient.view();
        if (v == null) return;
        if (prevCounts != null) {
            // кто выложил карту: у того стало меньше карт; кто забрал стол: стало больше на всю стопку
            int bestDrop = 0;
            for (int seat = 1; seat < 4; seat++) {
                int drop = prevCounts[seat] - v.counts()[seat];
                if (drop > bestDrop) { bestDrop = drop; spawnSeat = seat; }
            }
            if (prevTable > 0 && v.attacks().length == 0 && prevDefender >= 0) {
                boolean took = v.counts()[prevDefender] - prevCounts[prevDefender] >= prevTable;
                takeSeat = took && prevDefender != DurakGame.PLAYER ? prevDefender : -1;
            }
        }
        prevCounts = v.counts().clone();
        prevDefender = v.defender();
        int tableCards = 0;
        for (int i = 0; i < v.attacks().length; i++) tableCards += v.defenses()[i] >= 0 ? 2 : 1;
        prevTable = tableCards;
        attackCards.clear();
        transferCards.clear();
        defendMoves.clear();
        canTake = false;
        canDone = false;
        for (int code : v.legal()) {
            int type = code / 10000;
            int card = (code / 100) % 100 - 1;
            int idx = code % 100 - 1;
            switch (type) {
                case DurakGame.M_ATTACK -> attackCards.add(card);
                case DurakGame.M_TRANSFER -> transferCards.add(card);
                case DurakGame.M_DEFEND -> defendMoves.computeIfAbsent(card, k -> new ArrayList<>()).add(idx);
                case DurakGame.M_TAKE -> canTake = true;
                case DurakGame.M_DONE -> canDone = true;
                default -> { }
            }
        }
        if (selTarget >= v.attacks().length || (selTarget >= 0 && v.defenses()[selTarget] >= 0)) selTarget = -1;
        if (selTarget < 0 && iDefend()) {
            int open = -1;
            int count = 0;
            for (int i = 0; i < v.defenses().length; i++) if (v.defenses()[i] < 0) { open = i; count++; }
            if (count == 1) selTarget = open;   // одна непокрытая карта: выбирать нечего
        }
        if (take != null) {
            boolean over = v.winner() != -2;
            take.active = canTake && !over;
            done.active = canDone && !over;
            surrender.active = !over;
            done.setMessage(Component.translatable(v.phase() == DurakGame.PHASE_TAKING
                    ? "casino.simine.ui.game.enough" : "casino.simine.ui.game.done"));
        }
    }

    private void move(int type, int card, int idx) {
        ClientPlayNetworking.send(new CasinoActionPayload(CasinoActionPayload.MOVE, type, card, idx, new int[0]));
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F));
    }

    // ------------------------------------------------------------------ раскладка
    private int trumpKey(int card) {
        return (card / 13 == v.trumpSuit() ? 1000 : 0) + (card / 13) * 20 + card % 13;
    }

    /** Карты рисуются кратно размеру ячейки текстуры (40x56), чтобы пиксели оставались чёткими. */
    private void layout() {
        handRects.clear();
        tableRects.clear();
        targets.clear();
        int k = height >= 480 ? 2 : 1;
        cw = CardArt.CELL_W * k;
        ch = CardArt.CELL_H * k;
        deckX = 14;
        deckY = v != null && v.players() == 4 ? (int) (height * 0.62F) : height / 2 - ch / 2;
        if (v == null) return;
        List<Integer> hand = new ArrayList<>();
        for (int c : v.hand()) hand.add(c);
        hand.sort((a, b) -> Integer.compare(trumpKey(a), trumpKey(b)));
        int n = hand.size();
        int region = width - 130;
        int spacing = n <= 1 ? 0 : Math.min(cw + 4, (region - cw - 20) / (n - 1));
        int total = cw + spacing * Math.max(0, n - 1);
        int x0 = (region - total) / 2;
        int y = height - ch - 16;
        for (int i = 0; i < n; i++) {
            handRects.add(new int[]{x0 + i * spacing, y, cw, ch, hand.get(i)});
            addTarget(hand.get(i), HAND, -1, x0 + i * spacing, y);
        }

        // стол: пары карт собраны в центре, под тем местом экрана, где камера видит середину стола
        int pairs = v.attacks().length;
        int pw = cw + cw / 3 + 6;
        int ph = ch + ch / 4 + 8;
        int regionW = region - 2 * (deckX + cw * 2);
        int cols = Math.max(1, Math.min(Math.max(1, pairs), Math.max(1, regionW / pw)));
        int rows = Math.max(1, (pairs + cols - 1) / cols);
        int centerY = (int) (height * CasinoClient.TABLE_SCREEN_Y);
        int gy = centerY - rows * ph / 2;
        int gx = region / 2 - Math.min(pairs, cols) * pw / 2;
        for (int i = 0; i < pairs; i++) {
            int px = gx + (i % cols) * pw;
            int py = gy + (i / cols) * ph;
            tableRects.add(new int[]{px, py, cw, ch, i});
            addTarget(v.attacks()[i], ATK, i, px, py);
            if (v.defenses()[i] >= 0) addTarget(v.defenses()[i], DEF, i, px + cw / 3 + 4, py + ch / 4);
        }
        if (v.trumpCard() >= 0) addTarget(v.trumpCard(), TRUMP, -1, deckX + cw / 2 + 4, deckY + ch / 6);
    }

    private void addTarget(int card, int zone, int pair, float x, float y) {
        Target t = new Target();
        t.card = card;
        t.zone = zone;
        t.pair = pair;
        t.x = x;
        t.y = y;
        targets.add(t);
    }

    // ------------------------------------------------------------------ анимация карт
    /** Лёгкий наклон лежащей на столе карты: у каждой карты свой, но всегда один и тот же. */
    private static float tilt(int card, int zone) {
        return ((card * 53 + zone * 17) % 9 - 4) * 0.02F;
    }

    private int[] demonRow(int index, int count) {
        int dw = cw * 3 / 5;
        int dh = ch * 3 / 5;
        int maxW = Math.max(120, width / 2 - 214);
        int sp = count <= 1 ? 0 : Math.min(dw / 2 + 2, (maxW - dw) / (count - 1));
        return new int[]{14 + index * sp, 8, dw, dh, sp};
    }

    /** Центр ряда карт демона (откуда он «бросает» карты и куда они уходят, когда он берёт). */
    private float[] demonCenter() {
        int n = Math.max(1, v == null ? 1 : v.demonCount());
        int[] r = demonRow(0, n);
        return new float[]{14 + (r[2] + r[4] * (n - 1)) / 2.0F, 8 + r[3] / 2.0F};
    }

    private void spawnSprite(Target t, long now, int order) {
        Sprite s = new Sprite();
        s.card = t.card;
        s.zone = t.zone;
        s.pair = t.pair;
        s.tx = t.x;
        s.ty = t.y;
        s.start = now;
        if (t.zone == TRUMP) {   // козырь просто лежит под колодой
            s.fx = t.x;
            s.fy = t.y;
            s.start = now - 10000;
            s.landed = true;
        } else if (t.zone == HAND) {   // раздача: карты по одной вылетают из колоды и переворачиваются
            s.fx = deckX;
            s.fy = deckY;
            s.flipIn = true;
            s.arc = 26;
            s.dur = 460;
            s.delay = order * 95;
            s.rotFrom = -0.35F;
        } else {   // карта демона: летит из его руки в центр стола и переворачивается лицом вверх
            float[] c = seatCenter(spawnSeat);
            s.fx = c[0] - cw / 2.0F;
            s.fy = c[1] - ch / 2.0F;
            s.flipIn = true;
            s.arc = 46;
            s.dur = 430;
            s.rotFrom = (t.card % 2 == 0 ? 0.55F : -0.55F);
            s.rotTo = tilt(t.card, t.zone);
        }
        s.update(now);
        sprites.put(t.card, s);
    }

    private void retarget(Sprite s, Target t, long now) {
        s.update(now);
        boolean toTable = (t.zone == ATK || t.zone == DEF) && s.zone != t.zone;
        s.fx = s.x;
        s.fy = s.y;
        s.rotFrom = s.rot;
        s.tx = t.x;
        s.ty = t.y;
        s.start = now;
        s.delay = 0;
        s.flipIn = false;
        s.flipOut = false;
        s.arc = toTable ? 40 : 0;       // брошенная карта взлетает дугой, а в руке карты просто переезжают
        s.dur = toTable ? 380 : 260;
        s.rotTo = t.zone == ATK || t.zone == DEF ? tilt(t.card, t.zone) : 0.0F;
        if (toTable) s.landed = false;
        s.zone = t.zone;
        s.pair = t.pair;
    }

    /** Сверяет спрайты с тем, что должно лежать на столе и в руке сейчас. */
    private void syncSprites(long now) {
        java.util.Set<Integer> seen = new HashSet<>();
        int order = 0;
        for (Target t : targets) {
            seen.add(t.card);
            Sprite s = sprites.get(t.card);
            if (s == null) {
                spawnSprite(t, now, t.zone == HAND ? order++ : 0);
            } else if (s.tx != t.x || s.ty != t.y || s.zone != t.zone) {
                retarget(s, t, now);
            } else {
                s.pair = t.pair;
            }
        }
        float[] dc = takeSeat >= 0 ? seatCenter(takeSeat) : new float[]{0, 0};
        for (java.util.Iterator<Map.Entry<Integer, Sprite>> it = sprites.entrySet().iterator(); it.hasNext(); ) {
            Sprite s = it.next().getValue();
            if (seen.contains(s.card)) continue;
            it.remove();
            if (s.zone == TRUMP) continue;
            // карта ушла: к демону (рубашкой вверх) или в отбой за край экрана
            s.update(now);
            s.fx = s.x;
            s.fy = s.y;
            s.rotFrom = s.rot;
            s.start = now;
            s.delay = 0;
            s.exiting = true;
            s.arc = 24;
            s.dur = 520;
            s.flipIn = false;
            if (takeSeat >= 0) {
                s.flipOut = true;
                s.tx = dc[0] - cw / 2.0F;
                s.ty = dc[1] - ch / 2.0F;
                s.rotTo = 0.3F;
            } else {
                s.flipOut = false;
                s.tx = width + 90;
                s.ty = height * 0.2F + (s.card % 5) * 14;
                s.rotTo = 1.6F;
            }
            ghosts.add(s);
        }
        takeSeat = -1;
    }

    private void playLanding() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WOOL_PLACE, 1.35F, 0.7F));
        }
    }

    /** Рисует одну карту с наклоном, взлётом и переворотом. */
    private void drawSprite(GuiGraphics g, Sprite s, long now, boolean dim, int glow, int lift) {
        s.update(now);
        if (!s.visible) return;
        if (s.u >= 1.0F && !s.landed && (s.zone == ATK || s.zone == DEF) && !s.exiting) {
            s.landed = true;
            playLanding();
        }
        boolean flying = s.u < 1.0F;
        float cx = s.x + cw / 2.0F;
        float cy = s.y + ch / 2.0F - (flying ? 0 : lift);
        boolean face = true;
        float sx = 1.0F;
        if (s.flip >= 0.0F) {
            boolean firstHalf = s.flip < 0.5F;
            float w = Math.abs(1.0F - 2.0F * s.flip);
            sx = Math.max(0.04F, w);
            face = s.flipIn ? !firstHalf : firstHalf;
        }
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0.0F);
        if (s.rot != 0.0F) g.pose().mulPose(Axis.ZP.rotation(s.rot));
        g.pose().scale(sx * s.scale, s.scale, 1.0F);
        int hw = cw / 2;
        int hh = ch / 2;
        boolean onTable = s.zone == ATK || s.zone == DEF || flying;
        if (onTable) g.fill(-hw + 3, -hh + 4, hw + 3, hh + 4, 0x55000000);   // тень под картой
        if (s.alpha < 1.0F) {
            RenderSystem.enableBlend();
            g.setColor(1.0F, 1.0F, 1.0F, Math.max(0.0F, s.alpha));
        }
        if (glow != 0 && !flying) g.fill(-hw - 2, -hh - 2, hw + 2, hh + 2, glow);
        if (face) CardArt.face(g, -hw, -hh, cw, ch, s.card, dim, 0);
        else CardArt.back(g, -hw, -hh, cw, ch);
        if (s.alpha < 1.0F) g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ ввод
    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (v != null && v.winner() == -2 && button == 0) {
            layout();
            for (int i = handRects.size() - 1; i >= 0; i--) {
                int[] r = handRects.get(i);
                if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] - 14 && my < r[1] + r[3]) {
                    playCard(r[4]);
                    return true;
                }
            }
            if (iDefend()) {
                for (int[] r : tableRects) {
                    if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3] && v.defenses()[r[4]] < 0) {
                        selTarget = selTarget == r[4] ? -1 : r[4];
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private void playCard(int card) {
        if (iDefend()) {
            List<Integer> targets = defendMoves.getOrDefault(card, List.of());
            if (selTarget >= 0 && targets.contains(selTarget)) { move(DurakGame.M_DEFEND, card, selTarget); return; }
            if (transferCards.contains(card)) { move(DurakGame.M_TRANSFER, card, -1); return; }
            if (!targets.isEmpty()) { move(DurakGame.M_DEFEND, card, targets.get(0)); return; }
            return;
        }
        if (attackCards.contains(card)) move(DurakGame.M_ATTACK, card, -1);
    }

    // ------------------------------------------------------------------ рисование
    /** Фон прозрачный: за интерфейсом видно стол и демона. Только мягкие затемнения сверху и снизу для читаемости. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, 64, 0x99000000, 0x00000000);
        g.fillGradient(0, height - (int) (height * 0.34F), width, height, 0x00000000, 0xB8000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);   // фон и кнопки
        layout();
        if (v == null) return;
        long now = Util.getMillis();
        float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        syncSprites(now);
        RenderSystem.enableBlend();

        // руки противников: рубашки (слегка покачиваются) и подписи; ходящий подсвечен
        int seats = four() ? 4 : 2;
        for (int seat = 1; seat < seats; seat++) {
            int cnt = v.counts()[seat];
            int[] first = seatRect(seat, 0, Math.max(1, cnt));
            for (int i = 0; i < cnt; i++) {
                int[] r = seatRect(seat, i, cnt);
                int bob = Math.round((float) Math.sin(now / 600.0 + i * 0.9 + seat) * 1.5F);
                CardArt.back(g, r[0], r[1] + bob, r[2], r[3]);
            }
            boolean turn = v.winner() == -2 && v.actor() == seat;
            int labelY = seat == DurakGame.DEMON ? 8 + first[3] + 3 : first[1] - 12;
            Component label = cnt > 0 || v.deckCount() > 0
                    ? Component.empty().append(seatName(seat)).append(Component.literal(" (" + cnt + ")"))
                    : Component.empty().append(seatName(seat)).append(Component.translatable("casino.simine.ui.game.out"));
            // подпись не выходит за край экрана и читается на любом фоне
            int labelX = Math.max(4, Math.min(first[0], width - 6 - font.width(label)));
            int ly = Math.max(2, labelY);
            g.fill(labelX - 3, ly - 2, labelX + font.width(label) + 3, ly + 10, 0xB0100008);
            g.drawString(font, label, labelX, ly, turn ? 0xFFFFD060 : 0xFFE0C8E8, true);
        }
        CasinoClient.renderSpeech(g, width / 2, 10, Math.max(160, Math.min(340, width - 320)));

        // козырь лежит под колодой
        List<Sprite> draw = new ArrayList<>(sprites.values());
        for (Sprite sp : draw) {
            if (sp.zone == TRUMP) drawSprite(g, sp, now, false, 0xFFFFD060, 0);
        }
        int layers = Math.min(3, 1 + v.deckCount() / 10);
        if (v.deckCount() > 0) {
            for (int i = layers - 1; i >= 0; i--) CardArt.back(g, deckX - i * 2, deckY - i * 2, cw, ch);
        }
        Component deckText = Component.translatable("casino.simine.ui.game.deck", v.deckCount());
        g.fill(deckX - 6, deckY + ch + 3, deckX + font.width(deckText) + 6, deckY + ch + 17, 0xD0100008);
        g.drawString(font, deckText, deckX, deckY + ch + 6, 0xFFFFFFFF, true);
        // крупное число прямо на колоде
        String left = String.valueOf(v.deckCount());
        g.pose().pushPose();
        g.pose().translate(deckX + cw / 2.0F, deckY + ch / 2.0F, 200.0F);
        g.pose().scale(2.0F, 2.0F, 1.0F);
        g.fill(-font.width(left) / 2 - 3, -6, font.width(left) / 2 + 4, 6, 0xE0100008);
        g.drawString(font, left, -font.width(left) / 2, -4, v.deckCount() > 0 ? 0xFFFFD060 : 0xFFFF6070, true);
        g.pose().popPose();
        int labelW = font.width(Component.translatable("casino.simine.ui.game.trump"));
        g.drawString(font, Component.translatable("casino.simine.ui.game.trump"), deckX, deckY - 22, 0xFFFFD060, false);
        CardArt.suit(g, v.trumpSuit(), deckX + labelW + 12, deckY - 19, 2,
                CardArt.suitColor(v.trumpSuit()) == 0xFF1E1E26 ? 0xFFE8E8F0 : 0xFFFF5060);

        // стол и рука: сначала лежащие карты, поверх них летящие
        boolean live = v.winner() == -2;
        Map<Integer, int[]> handByCard = new HashMap<>();
        for (int[] r : handRects) handByCard.put(r[4], r);
        draw.removeIf(sp -> sp.zone == TRUMP);
        draw.sort((x, y) -> {
            int kx = (x.u < 1.0F ? 10 : 0) + (x.zone == HAND ? 3 : x.zone);
            int ky = (y.u < 1.0F ? 10 : 0) + (y.zone == HAND ? 3 : y.zone);
            return kx != ky ? Integer.compare(kx, ky) : Integer.compare(x.pair, y.pair);
        });
        for (Sprite sp : draw) {
            if (sp.zone == HAND) {
                int[] r = handByCard.get(sp.card);
                boolean playable = live && (attackCards.contains(sp.card) || transferCards.contains(sp.card)
                        || defendMoves.containsKey(sp.card));
                boolean hover = r != null && mouseX >= r[0] && mouseX < r[0] + r[2]
                        && mouseY >= r[1] - 14 && mouseY < r[1] + r[3];
                float h = hoverAnim.getOrDefault(sp.card, 0.0F);
                h += ((hover && playable ? 1.0F : 0.0F) - h) * (1.0F - (float) Math.pow(0.0004, dt));
                hoverAnim.put(sp.card, h);
                int lift = playable ? Math.round(5 + 12 * h) : 0;
                drawSprite(g, sp, now, !playable, playable ? 0xFF40E070 : 0, lift);
            } else {
                drawSprite(g, sp, now, false, sp.zone == ATK && sp.pair == selTarget ? 0xFFFFD060 : 0, 0);
            }
        }
        // карты, которые уходят со стола (к демону или в отбой)
        for (java.util.Iterator<Sprite> it = ghosts.iterator(); it.hasNext(); ) {
            Sprite sp = it.next();
            drawSprite(g, sp, now, false, 0, 0);
            if (sp.u >= 1.0F) it.remove();
        }

        g.drawCenteredString(font, status(), (width - 130) / 2, height - ch - 34, 0xFFF5E8E0);

        if (!live) {
            g.fill(0, height / 2 - 30, width, height / 2 + 30, 0xA0000000);
            String key = v.winner() == DurakGame.PLAYER ? "casino.simine.ui.game.you_win"
                    : v.winner() == DurakGame.DEMON ? "casino.simine.ui.game.you_lose"
                    : four() ? "casino.simine.ui.game.third" : "casino.simine.ui.game.draw";
            g.pose().pushPose();
            g.pose().translate(width / 2.0F, height / 2.0F - 9, 0);
            g.pose().scale(2.0F, 2.0F, 1.0F);
            g.drawCenteredString(font, Component.translatable(key), 0, 0,
                    v.winner() == DurakGame.PLAYER ? 0xFF60FF90 : v.winner() == DurakGame.DEMON ? 0xFFFF4060 : 0xFFE0E0E0);
            g.pose().popPose();
        }
    }

    private Component status() {
        boolean tableEmpty = v.attacks().length == 0;
        int actor = v.actor();
        if (four()) {
            if (v.phase() == DurakGame.PHASE_DEFEND) {
                return v.defender() == DurakGame.PLAYER ? Component.translatable("casino.simine.ui.game.your_defend")
                        : Component.translatable("casino.simine.ui.game.x_defends", seatName(v.defender()));
            }
            if (v.phase() == DurakGame.PHASE_TAKING) {
                if (v.defender() == DurakGame.PLAYER) return Component.translatable("casino.simine.ui.game.taking");
                return actor == DurakGame.PLAYER ? Component.translatable("casino.simine.ui.game.x_takes", seatName(v.defender()))
                        : Component.translatable("casino.simine.ui.game.x_turn", seatName(Math.max(1, actor)));
            }
            if (actor == DurakGame.PLAYER) {
                return Component.translatable(tableEmpty ? "casino.simine.ui.game.your_attack" : "casino.simine.ui.game.your_throw");
            }
            return Component.translatable("casino.simine.ui.game.x_turn", seatName(Math.max(1, actor)));
        }
        String key;
        if (v.phase() == DurakGame.PHASE_DEFEND) {
            key = v.attacker() == DurakGame.PLAYER ? "casino.simine.ui.game.demon_defends" : "casino.simine.ui.game.your_defend";
        } else if (v.phase() == DurakGame.PHASE_TAKING) {
            key = v.attacker() == DurakGame.PLAYER ? "casino.simine.ui.game.demon_takes" : "casino.simine.ui.game.taking";
        } else if (v.attacker() == DurakGame.PLAYER) {
            key = tableEmpty ? "casino.simine.ui.game.your_attack" : "casino.simine.ui.game.your_throw";
        } else {
            key = "casino.simine.ui.game.demon_turn";
        }
        return Component.translatable(key);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
