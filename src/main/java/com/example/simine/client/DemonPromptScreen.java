package com.example.simine.client;

import com.example.simine.network.CasinoActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** "Так ты решил играть по-крупному, да?" - Да или Нет. */
public class DemonPromptScreen extends Screen {

    private int age;
    private boolean answered;
    private Button yes;
    private Button no;

    public DemonPromptScreen() {
        super(Component.translatable("entity.simine.gambler_demon"));
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height / 2 + 34;
        yes = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.yes"), b -> answer(1))
                .bounds(cx - 110, y, 100, 22).build());
        no = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.no"), b -> answer(0))
                .bounds(cx + 10, y, 100, 22).build());
        yes.active = false;
        no.active = false;
    }

    private void answer(int value) {
        if (answered) return;
        answered = true;
        yes.active = false;
        no.active = false;
        ClientPlayNetworking.send(new CasinoActionPayload(CasinoActionPayload.CHOICE, value, 0, 0, new int[0]));
    }

    @Override
    public void tick() {
        age++;
        if (age > 22 && !answered) {
            yes.active = true;
            no.active = true;
        }
    }

    /** Фон и панель рисуются здесь (Screen.render вызывает этот метод сам, до кнопок). */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, height, 0xE0140418, 0xF0300818);
        int cx = width / 2;
        int cy = height / 2;
        g.fill(cx - 170, cy - 56, cx + 170, cy + 66, 0xC0200830);
        g.fill(cx - 170, cy - 56, cx + 170, cy - 54, 0xFFE8509A);
        g.fill(cx - 170, cy + 64, cx + 170, cy + 66, 0xFFB02050);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int cx = width / 2;
        int cy = height / 2;
        g.drawCenteredString(font, Component.translatable("entity.simine.gambler_demon"), cx, cy - 44, 0xFFD01828);
        String text = Component.translatable("casino.simine.ui.prompt").getString();
        int shown = Mth.clamp((int) ((age + delta) * 1.5F), 0, text.length());
        g.pose().pushPose();
        g.pose().translate(cx, cy - 14, 0);
        g.pose().scale(1.4F, 1.4F, 1.0F);
        g.drawCenteredString(font, text.substring(0, shown), 0, 0, 0xFFF5E8E0);
        g.pose().popPose();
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
