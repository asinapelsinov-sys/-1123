package com.example.simine.client;

import com.example.simine.SiMine;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Карты из текстуры textures/gui/cards.png: 13 столбцов (2..Т) на 4 строки (пики, червы, бубны, крести),
 * в пятой строке рубашка. Номер карты = строка * 13 + столбец. Размер ячейки 40x56.
 */
final class CardArt {

    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/gui/cards.png");
    static final int CELL_W = 40;
    static final int CELL_H = 56;
    private static final int TEX_W = CELL_W * 13;
    private static final int TEX_H = CELL_H * 5;

    // масти 7x7 для подписи козыря: 0 пики, 1 червы, 2 бубны, 3 крести
    private static final String[][] SUIT = {
            {"...X...", "..XXX..", ".XXXXX.", "XXXXXXX", "XXXXXXX", ".X.X.X.", "..XXX.."},
            {".XX.XX.", "XXXXXXX", "XXXXXXX", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."},
            {"...X...", "..XXX..", ".XXXXX.", "XXXXXXX", ".XXXXX.", "..XXX..", "...X..."},
            {"..XXX..", "..XXX..", "XX.X.XX", "XXXXXXX", "XX.X.XX", "...X...", "..XXX.."}};

    private CardArt() {}

    static int suitColor(int suit) {
        return suit == 1 || suit == 2 ? 0xFFC8202C : 0xFF1E1E26;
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

    /** Лицевая сторона. dim - затемнить (недоступная карта), glow - цвет подсветки вокруг карты или 0. */
    static void face(GuiGraphics g, int x, int y, int w, int h, int card, boolean dim, int glow) {
        if (glow != 0) g.fill(x - 2, y - 2, x + w + 2, y + h + 2, glow);
        g.blit(TEXTURE, x, y, w, h, (card % 13) * CELL_W, (card / 13) * CELL_H, CELL_W, CELL_H, TEX_W, TEX_H);
        if (dim) g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x77000000);
    }

    /** Рубашка. */
    static void back(GuiGraphics g, int x, int y, int w, int h) {
        g.blit(TEXTURE, x, y, w, h, 0, 4 * CELL_H, CELL_W, CELL_H, TEX_W, TEX_H);
    }
}
