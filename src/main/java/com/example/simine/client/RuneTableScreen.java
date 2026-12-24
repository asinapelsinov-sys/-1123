package com.example.simine.client;

import com.example.simine.RuneTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public class RuneTableScreen extends AbstractContainerScreen<RuneTableMenu> {

    private Button applyButton;

    public RuneTableScreen(RuneTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 7;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 73;
    }

    @Override
    protected void init() {
        super.init();
        this.applyButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.simine.apply"),
                                b -> this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0))
                        .bounds(this.leftPos + 48, this.topPos + 56, 80, 14)
                        .build());
        this.applyButton.active = false;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.applyButton != null) {
            int st = this.menu.getStatus();
            boolean repair = st == RuneTableMenu.STATUS_REPAIR_READY || st == RuneTableMenu.STATUS_REPAIR_NO_XP
                    || st == RuneTableMenu.STATUS_NOT_DAMAGED;
            boolean combine = st == RuneTableMenu.STATUS_COMBINE_READY;
            this.applyButton.setMessage(Component.translatable(repair ? "gui.simine.repair"
                    : combine ? "gui.simine.combine" : "gui.simine.apply"));
            this.applyButton.active = (st == RuneTableMenu.STATUS_READY || st == RuneTableMenu.STATUS_REPAIR_READY
                    || combine)
                    && this.menu.getProgress() == 0;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }

    // ------------------------------------------------------------------ фон и анимация

    private static void slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF09100C);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF27382D);
        g.fill(x + 1, y + 17, x + 17, y + 18, 0xFF5E8F70);
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFF5E8F70);
    }

    private static int argb(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // панель
        g.fill(x, y, x + 176, y + 166, 0xFF0F1611);
        g.fill(x + 2, y + 2, x + 174, y + 164, 0xFF1C2820);
        g.fillGradient(x + 3, y + 3, x + 173, y + 72, 0xFF2F4A38, 0xFF1C2820);
        g.fill(x + 3, y + 3, x + 173, y + 4, 0xFF6FD39A);   // ледяной блик сверху
        g.fill(x + 3, y + 72, x + 173, y + 73, 0xFF0F1611);

        // слоты предмета, руны, результата
        slotFrame(g, x + 36, y + 26);
        slotFrame(g, x + 76, y + 26);
        slotFrame(g, x + 130, y + 26);

        // инвентарь игрока
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slotFrame(g, x + 7 + col * 18, y + 83 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            slotFrame(g, x + 7 + col * 18, y + 141);
        }

        // плюс между предметом и руной
        g.fill(x + 58, y + 34, x + 68, y + 36, 0xFF8FD9AE);
        g.fill(x + 62, y + 30, x + 64, y + 40, 0xFF8FD9AE);

        // шкала-стрелка к результату
        int progress = this.menu.getProgress();
        float p = progress > 0 ? Mth.clamp((progress + partialTick) / RuneTableMenu.DURATION, 0.0F, 1.0F) : 0.0F;
        g.fill(x + 100, y + 31, x + 126, y + 39, 0xFF09100C);
        g.fill(x + 101, y + 32, x + 125, y + 38, 0xFF22352A);
        int w = (int) (24 * p);
        if (w > 0) {
            g.fill(x + 101, y + 32, x + 101 + w, y + 38, 0xFF3CEB78);
            g.fill(x + 101, y + 32, x + 101 + w, y + 34, 0xFF9CFFBD);
        }
        // наконечник стрелки
        g.fill(x + 126, y + 33, x + 128, y + 37, 0xFF8FD9AE);

        if (progress > 0) {
            float t = progress + partialTick;

            // пульсирующее свечение руны
            int glow = (int) (70 + 60 * Math.sin(t * 0.5));
            g.fill(x + 74, y + 24, x + 96, y + 46, argb(glow, 0x3CEB78));

            // зелёные искры летят от руны к предмету, закручиваясь
            for (int i = 0; i < 16; i++) {
                float u = (t * 0.035F + i / 16.0F) % 1.0F;
                float px = Mth.lerp(u, x + 85.0F, x + 45.0F);
                float py = y + 35.0F + (float) Math.sin(u * Math.PI * 4 + i * 1.7) * (10.0F * (1.0F - u * 0.5F));
                int a = (int) (255 * Math.sin(u * Math.PI));
                g.fill((int) px, (int) py, (int) px + 2, (int) py + 2, argb(a, 0x7CFFA8));
            }
            // руны-символы поднимаются над предметом
            for (int i = 0; i < 6; i++) {
                float u = (t * 0.03F + i / 6.0F) % 1.0F;
                float px = x + 38 + (i % 3) * 6 + (float) Math.sin(t * 0.2 + i) * 2;
                float py = y + 26 - u * 20;
                g.fill((int) px, (int) py, (int) px + 1, (int) py + 3, argb((int) (200 * (1 - u)), 0x3CEB78));
                g.fill((int) px, (int) py + 1, (int) px + 3, (int) py + 2, argb((int) (200 * (1 - u)), 0x3CEB78));
            }
            // свечение предмета нарастает, в конце - вспышка
            int itemGlow = (int) (110 * p);
            g.fill(x + 34, y + 24, x + 56, y + 46, argb(itemGlow, 0x9CFFBD));
            if (progress > RuneTableMenu.DURATION - 6) {
                int flash = (int) (255 * (progress - (RuneTableMenu.DURATION - 6)) / 6.0F);
                g.fill(x + 34, y + 24, x + 56, y + 46, argb(flash, 0xFFFFFF));
            }
        } else if (this.menu.getStatus() == RuneTableMenu.STATUS_TAKE) {
            // результат готов - мягкое мерцание
            int pulse = (int) (60 + 40 * Math.sin((this.minecraft.level == null ? 0 : this.minecraft.level.getGameTime()
                    + partialTick) * 0.3));
            g.fill(x + 128, y + 24, x + 150, y + 46, argb(pulse, 0x3CEB78));
        }

        // статус
        int status = this.menu.getStatus();
        int color = switch (status) {
            case RuneTableMenu.STATUS_READY, RuneTableMenu.STATUS_REPAIR_READY, RuneTableMenu.STATUS_COMBINE_READY -> 0xFF7CFFA8;
            case RuneTableMenu.STATUS_INCOMPATIBLE, RuneTableMenu.STATUS_ALREADY,
                 RuneTableMenu.STATUS_REPAIR_NO_XP, RuneTableMenu.STATUS_CONFLICT,
                 RuneTableMenu.STATUS_MAX, RuneTableMenu.STATUS_CANT_COMBINE -> 0xFFFF9090;
            default -> 0xFFA9D0B8;
        };
        Component text = progress > 0
                ? Component.translatable("gui.simine.status.working")
                : Component.translatable("gui.simine.status." + status, this.menu.getCost());
        g.drawCenteredString(this.font, text, x + 88, y + 46, color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE3EEFF, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF9FB2CC, false);
    }
}
