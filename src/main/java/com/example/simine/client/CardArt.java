package com.example.simine.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Рисует игральные карты кодом: белая карта с рангом и пиксельной мастью, рубашка с узором. */
final class CardArt {

    // масти: 0 пики, 1 червы, 2 бубны, 3 крести (7x7 пикселей)
    private static final String[][] SUIT = {
            {"...X...", "..XXX..", ".XXXXX.", "XXXXXXX", "XXXXXXX", ".X.X.X.", "..XXX.."},
            {".XX.XX.", "XXXXXXX", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."},
            {"...X...", "..XXX..", ".XXXXX.", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."},
            {"..XXX..", "..XXX..", "XX.X.XX", "XXXXXXX", "XX.X.XX", "...X...", "..XXX.."}};
    static final String[] SUIT_NAME = {"Пики", "Червы", "Бубны", "Крести"};

    private CardArt() {}

    static int suitColor(int suit) {
        return suit == 1 || suit == 2 ? 0xFFC8202C : 0xFF1E1E26;
    }

    static String rankText(int card) {
        int r = 6 + card % 9;
        return switch (r) {
            case 11 -> "В";
            case 12 -> "Д";
            case 13 -> "К";
            case 14 -> "Т";
            default -> Integer.toString(r);
        };
    }

    static void suit(GuiGraphics g, int suit, int cx, int cy, int px, int color) {
        String[] rows = SUIT[suit];
        int x0 = cx - (7 * px) / 2;
        int y0 = cy - (7 * px) / 2;
        for (int y = 0; y < 7; y++) {
            for (int x = 0; x < 7; x++) {
                if (rows[y].charAt(x) == 'X') g.fill(x0 + x * px, y0 + y * px, x0 + (x + 1) * px, y0 + (y + 1) * px, color);
            }
        }
    }

    /** Лицевая сторона. dim - затемнить (недоступная карта), glow - цвет рамки или 0. */
    static void face(GuiGraphics g, int x, int y, int w, int h, int card, boolean dim, int glow) {
        int suit = card / 9;
        int color = suitColor(suit);
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, glow != 0 ? glow : 0xFF2A2430);
        g.fill(x, y, x + w, y + h, 0xFFF2ECDC);
        g.fill(x, y, x + w, y + 1, 0xFFFFFFFF);
        var font = Minecraft.getInstance().font;
        String rank = rankText(card);
        float s = Math.max(1.0F, w / 30.0F);
        g.pose().pushPose();
        g.pose().translate(x + 3, y + 3, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, rank, 0, 0, color, false);
        g.pose().popPose();
        g.pose().pushPose();
        g.pose().translate(x + w - 3 - font.width(rank) * s, y + h - 3 - 8 * s, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, rank, 0, 0, color, false);
        g.pose().popPose();
        int px = Math.max(1, w / 12);
        suit(g, suit, x + w / 2, y + h / 2, px * 2 > w / 5 ? px + 1 : px + 1, color);
        suit(g, suit, x + 3 + (int) (3.5 * px / 2), y + 3 + (int) (10 * s) + 2, Math.max(1, px / 2), color);
        if (dim) g.fill(x, y, x + w, y + h, 0x88000000);
    }

    /** Рубашка: тёмно-фиолетовая, с розово-красным ромбовым узором. */
    static void back(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF14081C);
        g.fill(x, y, x + w, y + h, 0xFF3A1458);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF6A1E88);
        int step = Math.max(4, w / 6);
        for (int j = 0; j < h - 6; j += step) {
            for (int i = 0; i < w - 6; i += step) {
                boolean alt = ((i / step) + (j / step)) % 2 == 0;
                int cx = x + 3 + i + step / 2;
                int cy = y + 3 + j + step / 2;
                g.fill(cx - 1, cy - 1, cx + 1, cy + 1, alt ? 0xFFE8509A : 0xFFB02050);
            }
        }
        // глаз в центре
        int cx = x + w / 2, cy = y + h / 2;
        g.fill(cx - 5, cy - 2, cx + 5, cy + 2, 0xFFF4DCEA);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFE8509A);
        g.fill(cx - 1, cy - 3, cx, cy + 3, 0xFF14081C);
    }
}
