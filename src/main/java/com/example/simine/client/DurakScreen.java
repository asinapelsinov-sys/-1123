package com.example.simine.client;

import com.example.simine.durak.DurakGame;
import com.example.simine.network.CasinoActionPayload;
import com.example.simine.network.GameViewPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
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

/** Стол "Дурака подкидного переводного": карты демона, колода и козырь, стол, твоя рука, кнопки. */
public class DurakScreen extends Screen {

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

    /** Пришло новое состояние стола. */
    public void refresh() {
        v = CasinoClient.view();
        if (v == null) return;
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
        if (selTarget < 0 && v.phase() == DurakGame.PHASE_DEFEND && v.attacker() == DurakGame.DEMON) {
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
        int k = height >= 480 ? 2 : 1;
        cw = CardArt.CELL_W * k;
        ch = CardArt.CELL_H * k;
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
        for (int i = 0; i < n; i++) handRects.add(new int[]{x0 + i * spacing, y, cw, ch, hand.get(i)});

        int pairs = v.attacks().length;
        int pw = cw + cw / 3 + 6;
        int ph = ch + ch / 4 + 8;
        int tableLeft = 14 + cw * 3 / 2 + 14;
        int regionW = region - tableLeft;
        int cols = Math.max(1, Math.min(Math.max(1, pairs), regionW / pw));
        int rows = Math.max(1, (pairs + cols - 1) / cols);
        int top = 8 + ch * 3 / 5 + 52;                 // ниже руки демона и его реплики
        int bottom = height - ch - 44;                 // выше строки подсказки
        int gy = top + Math.max(0, (bottom - top - rows * ph) / 2);
        int gx = tableLeft + (regionW - Math.min(pairs, cols) * pw) / 2;
        for (int i = 0; i < pairs; i++) {
            tableRects.add(new int[]{gx + (i % cols) * pw, gy + (i / cols) * ph, cw, ch, i});
        }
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
            if (v.phase() == DurakGame.PHASE_DEFEND && v.attacker() == DurakGame.DEMON) {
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
        if (v.phase() == DurakGame.PHASE_DEFEND && v.attacker() == DurakGame.DEMON) {
            List<Integer> targets = defendMoves.getOrDefault(card, List.of());
            if (selTarget >= 0 && targets.contains(selTarget)) { move(DurakGame.M_DEFEND, card, selTarget); return; }
            if (transferCards.contains(card)) { move(DurakGame.M_TRANSFER, card, -1); return; }
            if (!targets.isEmpty()) { move(DurakGame.M_DEFEND, card, targets.get(0)); return; }
            return;
        }
        if (attackCards.contains(card)) move(DurakGame.M_ATTACK, card, -1);
    }

    // ------------------------------------------------------------------ рисование
    /** Фон рисуется здесь: Screen.render сам вызывает этот метод первым, поэтому всё остальное идёт после super.render. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, height, 0xFF18061E, 0xFF2C0A22);
        g.fill(10, 70, width - 124, height - 66, 0x30000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);   // фон и кнопки
        layout();
        if (v == null) return;

        // рука демона: рубашки веером (поменьше)
        int dw = cw * 3 / 5;
        int dh = ch * 3 / 5;
        int dn = v.demonCount();
        int dsp = dn <= 1 ? 0 : Math.min(dw / 2 + 2, (width - 300) / (dn - 1));
        int dx0 = (width - 130 - (dw + dsp * Math.max(0, dn - 1))) / 2;
        for (int i = 0; i < dn; i++) CardArt.back(g, dx0 + i * dsp, 8, dw, dh);
        g.drawString(font, Component.translatable("casino.simine.ui.game.cards", dn), dx0, 8 + dh + 3, 0xFFB090B8, false);
        CasinoClient.renderSpeech(g, (width - 130) / 2, 8 + dh + 16, Math.min(380, width - 200));

        // колода и козырь
        int deckX = 14;
        int deckY = height / 2 - ch / 2;
        if (v.trumpCard() >= 0) {
            CardArt.face(g, deckX + cw / 2 + 4, deckY + ch / 6, cw, ch, v.trumpCard(), false, 0xFFFFD060);
        }
        if (v.deckCount() > 0) CardArt.back(g, deckX, deckY, cw, ch);
        g.drawString(font, Component.translatable("casino.simine.ui.game.deck", v.deckCount()), deckX, deckY + ch + 6, 0xFFE8C0F0, false);
        int labelW = font.width(Component.translatable("casino.simine.ui.game.trump"));
        g.drawString(font, Component.translatable("casino.simine.ui.game.trump"), deckX, deckY - 22, 0xFFFFD060, false);
        CardArt.suit(g, v.trumpSuit(), deckX + labelW + 12, deckY - 19, 2,
                CardArt.suitColor(v.trumpSuit()) == 0xFF1E1E26 ? 0xFFE8E8F0 : 0xFFFF5060);

        // стол: атака, а поверх неё карта защиты
        for (int[] r : tableRects) {
            int i = r[4];
            boolean sel = i == selTarget;
            CardArt.face(g, r[0], r[1], cw, ch, v.attacks()[i], false, sel ? 0xFFFFD060 : 0);
            if (v.defenses()[i] >= 0) CardArt.face(g, r[0] + cw / 3 + 4, r[1] + ch / 4, cw, ch, v.defenses()[i], false, 0);
        }

        // твоя рука
        boolean live = v.winner() == -2;
        for (int[] r : handRects) {
            int card = r[4];
            boolean hover = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] - 14 && mouseY < r[1] + r[3];
            boolean playable = live && (attackCards.contains(card) || transferCards.contains(card) || defendMoves.containsKey(card));
            int y = r[1] - (hover && playable ? 12 : 0) - (playable ? 5 : 0);
            CardArt.face(g, r[0], y, cw, ch, card, !playable, playable ? 0xFF40E070 : 0);
        }

        g.drawCenteredString(font, status(), (width - 130) / 2, height - ch - 34, 0xFFF5E8E0);

        if (!live) {
            g.fill(0, height / 2 - 30, width, height / 2 + 30, 0xC0000000);
            String key = v.winner() == DurakGame.PLAYER ? "casino.simine.ui.game.you_win"
                    : v.winner() == DurakGame.DEMON ? "casino.simine.ui.game.you_lose" : "casino.simine.ui.game.draw";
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
