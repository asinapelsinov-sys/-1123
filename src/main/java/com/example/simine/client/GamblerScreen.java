package com.example.simine.client;

import com.example.simine.GamblerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Колесо удачи (руна лудомана) в зимнем стиле: ледяная панель, сосульки, падающий снег,
 * кольцо шанса со стрелкой, кнопки множителей.
 */
public class GamblerScreen extends AbstractContainerScreen<GamblerMenu> {

    // геометрия (относительно левого верхнего угла окна)
    private static final int CX = 88;
    private static final int CY = 62;
    private static final int R_OUT = 40;
    private static final int R_IN = 32;
    private static final int BTN_Y = 110;
    private static final int BTN_W = 24;
    private static final int BTN_H = 14;
    private static final int SPIN_X = 38;
    private static final int SPIN_Y = 128;
    private static final int SPIN_W = 100;
    private static final int SPIN_H = 18;

    private int prevProgress = 0;
    private int flash = 0;
    private boolean flashWin = false;

    public GamblerScreen(GamblerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 250;
        this.titleLabelY = 6;
        this.inventoryLabelY = 10000; // подпись "Инвентарь" не нужна
    }

    // ------------------------------------------------------------------ ввод

    private int btnX(int i) { return 11 + i * 26; }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double rx = mouseX - this.leftPos;
        double ry = mouseY - this.topPos;
        if (button == 0 && this.menu.getProgress() == 0) {
            for (int i = 0; i < GamblerMenu.MULTS.length; i++) {
                if (inside(rx, ry, btnX(i), BTN_Y, BTN_W, BTN_H)) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, i);
                    return true;
                }
            }
            if (inside(rx, ry, SPIN_X, SPIN_Y, SPIN_W, SPIN_H)
                    && this.menu.getStatus() == GamblerMenu.STATUS_READY) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, GamblerMenu.BUTTON_SPIN);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int p = this.menu.getProgress();
        if (prevProgress > 0 && p == 0) {
            flash = 40;
            flashWin = !this.menu.getSlot(1).getItem().isEmpty();
        }
        prevProgress = p;
        if (flash > 0) flash--;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ рисование

    private static int argb(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static void slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF0A1830);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF1E3A63);
        g.fill(x + 1, y + 17, x + 17, y + 18, 0xFF6FA8DC);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFF6FA8DC);
    }

    /** Снежная шапка над слотом. */
    private static void snowCap(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 2, x + 19, y, 0xFFF2FAFF);
        g.fill(x + 2, y - 3, x + 8, y - 2, 0xFFFFFFFF);
        g.fill(x + 11, y - 3, x + 16, y - 2, 0xFFFFFFFF);
    }

    private static void fillDisc(GuiGraphics g, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int half = (int) Math.round(Math.sqrt((double) radius * radius - (double) dy * dy));
            g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, color);
        }
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, boolean selected, boolean hover,
                            boolean enabled, Component label) {
        int border = selected ? 0xFFFFFFFF : 0xFF6FA8DC;
        int fill = !enabled ? 0xFF1A2B45 : selected ? 0xFF7FEFFF : hover ? 0xFF2E5A94 : 0xFF1E3A63;
        int text = selected ? 0xFF06203A : enabled ? 0xFFE8F8FF : 0xFF6F86A3;
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        if (enabled && !selected) g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x30FFFFFF); // ледяной блик
        g.drawCenteredString(this.font, label, x + w / 2, y + (h - 8) / 2, text);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        float time = (this.minecraft.level == null ? 0 : this.minecraft.level.getGameTime()) + partialTick;
        int progress = this.menu.getProgress();
        int multIdx = this.menu.getMultIndex();
        int mult = GamblerMenu.MULTS[multIdx];
        int chance10 = GamblerMenu.chanceTenths(mult);
        float half = chance10 / 1000.0F * 360.0F / 2.0F;

        // --- ледяная панель
        g.fill(x, y, x + 176, y + 250, 0xFF06122A);
        g.fillGradient(x + 2, y + 2, x + 174, y + 248, 0xFF1B4373, 0xFF0B1B3A);
        g.fill(x + 2, y + 2, x + 174, y + 3, 0xFFBFEBFF);
        g.fill(x + 2, y + 2, x + 3, y + 248, 0xFF8FCBF0);
        g.fill(x + 173, y + 3, x + 174, y + 248, 0xFF3A6EA5);
        g.fill(x + 3, y + 247, x + 174, y + 248, 0xFF3A6EA5);

        // сосульки по верхней кромке
        for (int i = 0; i < 14; i++) {
            int ix = x + 6 + i * 12 + (i % 3) * 2;
            int len = 3 + (i * 5) % 6;
            g.fill(ix, y + 3, ix + 3, y + 3 + len, 0xFFDDF4FF);
            g.fill(ix + 1, y + 3 + len, ix + 2, y + 4 + len, 0xFFFFFFFF);
        }

        // --- падающий снег
        for (int i = 0; i < 40; i++) {
            float sx = i * 53 + time * (0.25F + (i % 5) * 0.08F) + (float) Math.sin(time * 0.04F + i) * 4.0F;
            float sy = i * 97 + time * (0.5F + (i % 4) * 0.2F);
            int fx = Math.floorMod((int) sx, 174) + 1;
            int fy = Math.floorMod((int) sy, 246) + 2;
            int size = i % 3 == 0 ? 2 : 1;
            g.fill(x + fx, y + fy, x + fx + size, y + fy + size, argb(120 + (i % 5) * 25, 0xFFFFFF));
        }

        // --- слоты: слева вход, справа результат
        slotFrame(g, x + 17, y + 51);
        slotFrame(g, x + 141, y + 51);
        snowCap(g, x + 17, y + 51);
        snowCap(g, x + 141, y + 51);
        // стрелочки к колесу
        g.fill(x + 38, y + 60, x + 46, y + 62, 0xFF8FCBF0);
        g.fill(x + 44, y + 58, x + 46, y + 64, 0xFF8FCBF0);
        g.fill(x + 130, y + 60, x + 138, y + 62, 0xFF8FCBF0);
        g.fill(x + 136, y + 58, x + 138, y + 64, 0xFF8FCBF0);

        // --- колесо
        int cx = x + CX;
        int cy = y + CY;
        for (int deg = 0; deg < 360; deg++) {
            double rad = Math.toRadians(deg);
            double s = Math.sin(rad);
            double c = Math.cos(rad);
            float d = deg <= 180 ? deg : deg - 360;
            boolean win = Math.abs(d) <= half;
            int color = win ? 0xFF7FEFFF : (deg % 30 < 2 ? 0xFF1B3F70 : 0xFF2B5C9E);
            for (int r = R_IN; r <= R_OUT; r += 2) {
                int px = cx + (int) Math.round(s * r) - 1;
                int py = cy - (int) Math.round(c * r) - 1;
                g.fill(px, py, px + 2, py + 2, color);
            }
            int ox = cx + (int) Math.round(s * (R_OUT + 2));
            int oy = cy - (int) Math.round(c * (R_OUT + 2));
            g.fill(ox, oy, ox + 1, oy + 1, 0xFFBFEBFF);
        }
        fillDisc(g, cx, cy, R_IN - 3, 0xFF0C1E3F);
        fillDisc(g, cx, cy, R_IN - 5, 0xFF12305C);

        // текст в центре: шанс
        String pct = (chance10 % 10 == 0 ? String.valueOf(chance10 / 10) : String.valueOf(chance10 / 10.0F)) + "%";
        g.drawCenteredString(this.font, pct, cx, cy - 9, 0xFFE8F8FF);
        g.drawCenteredString(this.font, Component.translatable("gui.simine.gambler.chance"), cx, cy + 3, 0xFF8FB4D9);

        // --- стрелка
        float angle;
        if (progress > 0) {
            angle = GamblerMenu.angleAt(Math.max(0.0F, progress - 1 + partialTick),
                    this.menu.getStartAngle(), this.menu.getTarget());
        } else {
            angle = this.menu.getTarget();
        }
        double ar = Math.toRadians(angle);
        double as = Math.sin(ar);
        double ac = Math.cos(ar);
        for (int r = 4; r <= R_OUT - 1; r++) {
            int px = cx + (int) Math.round(as * r);
            int py = cy - (int) Math.round(ac * r);
            g.fill(px - 1, py - 1, px + 1, py + 1, r > R_OUT - 6 ? 0xFFFFFFFF : 0xFFCFEFFF);
        }
        int tx = cx + (int) Math.round(as * (R_OUT - 1));
        int ty = cy - (int) Math.round(ac * (R_OUT - 1));
        g.fill(tx - 2, ty - 2, tx + 2, ty + 2, 0xFFFFFFFF);
        fillDisc(g, cx, cy, 3, 0xFFFFFFFF);

        // --- эффекты результата
        if (flash > 0) {
            if (flashWin) {
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12.0;
                    double rr = R_OUT + 4 + (40 - flash) * 0.9 + (i % 3) * 2;
                    int px = cx + (int) Math.round(Math.sin(a) * rr);
                    int py = cy - (int) Math.round(Math.cos(a) * rr);
                    g.fill(px, py, px + 2, py + 2, argb(flash * 6, 0xFFF4B0));
                }
            } else {
                fillDisc(g, cx, cy, R_OUT + 2, argb(flash * 2, 0x10203A));
            }
        }

        // --- кнопки множителей
        boolean idle = progress == 0;
        for (int i = 0; i < GamblerMenu.MULTS.length; i++) {
            int bx = x + btnX(i);
            int by = y + BTN_Y;
            boolean hover = idle && mouseX >= bx && mouseX < bx + BTN_W && mouseY >= by && mouseY < by + BTN_H;
            drawButton(g, bx, by, BTN_W, BTN_H, i == multIdx, hover, idle,
                    Component.literal("x" + GamblerMenu.MULTS[i]));
        }

        // --- кнопка запуска
        boolean canSpin = idle && this.menu.getStatus() == GamblerMenu.STATUS_READY;
        int sx = x + SPIN_X;
        int sy = y + SPIN_Y;
        boolean spinHover = canSpin && mouseX >= sx && mouseX < sx + SPIN_W && mouseY >= sy && mouseY < sy + SPIN_H;
        g.fill(sx, sy, sx + SPIN_W, sy + SPIN_H, canSpin ? 0xFFFFFFFF : 0xFF3A5A85);
        g.fillGradient(sx + 1, sy + 1, sx + SPIN_W - 1, sy + SPIN_H - 1,
                canSpin ? (spinHover ? 0xFF6FD2FF : 0xFF3AA0E8) : 0xFF22364F,
                canSpin ? (spinHover ? 0xFF2F8FD8 : 0xFF1F6FB8) : 0xFF182739);
        g.drawCenteredString(this.font,
                Component.translatable(progress > 0 ? "gui.simine.gambler.spinning" : "gui.simine.gambler.spin"),
                sx + SPIN_W / 2, sy + (SPIN_H - 8) / 2, canSpin ? 0xFFFFFFFF : 0xFF6F86A3);

        // --- статус
        if (progress == 0) {
            int st = this.menu.getStatus();
            g.drawCenteredString(this.font, Component.translatable("gui.simine.gambler.status." + st),
                    x + 88, y + 151, st == GamblerMenu.STATUS_READY ? 0xFF9FEFFF : 0xFFA9C4E0);
        }

        // --- инвентарь игрока
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slotFrame(g, x + 7 + col * 18, y + 167 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            slotFrame(g, x + 7 + col * 18, y + 225);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawCenteredString(this.font, this.title, 88, this.titleLabelY + 4, 0xFFE8F8FF);
    }
}
