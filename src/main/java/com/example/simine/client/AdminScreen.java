package com.example.simine.client;

import com.example.simine.AdminPanel;
import com.example.simine.network.AdminActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Окно админ-панели: сначала пароль, потом вкладки с кнопками. */
public class AdminScreen extends Screen {

    /** Вкладки панели: новые добавляются сюда и в addTabContent. */
    private static final String[] TABS = {"admin.simine.tab.effects"};

    private boolean authorized;
    private boolean wrong;
    private int tab;
    private EditBox password;

    public AdminScreen(boolean authorized) {
        super(Component.translatable("admin.simine.title"));
        this.authorized = authorized;
    }

    void loginResult(boolean ok) {
        authorized = ok;
        wrong = !ok;
        rebuildWidgets();
    }

    void refresh() {
        rebuildWidgets();
    }

    @Override
    protected void init() {
        int cx = width / 2, top = height / 2 - 60;
        if (!authorized) {
            password = new EditBox(font, cx - 90, top + 30, 180, 20, Component.translatable("admin.simine.password"));
            password.setMaxLength(64);
            password.setFormatter((text, from) -> FormattedCharSequence.forward("*".repeat(text.length()), net.minecraft.network.chat.Style.EMPTY));
            addRenderableWidget(password);
            setInitialFocus(password);
            addRenderableWidget(Button.builder(Component.translatable("admin.simine.login"), b -> login())
                    .bounds(cx - 60, top + 58, 120, 20).build());
            return;
        }
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button button = Button.builder(Component.translatable(TABS[i]), b -> {
                tab = index;
                rebuildWidgets();
            }).bounds(cx - 120 + i * 82, top, 80, 20).build();
            button.active = tab != i;
            addRenderableWidget(button);
        }
        addTabContent(cx, top + 32);
    }

    private void addTabContent(int cx, int y) {
        if (tab == 0) {
            boolean on = VisionEffect.enabled();
            addRenderableWidget(Button.builder(
                    Component.translatable(on ? "admin.simine.vision.off" : "admin.simine.vision.on"),
                    b -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.SET_VISION, on ? 0 : 1, "")))
                    .bounds(cx - 120, y, 240, 20).build());
        }
    }

    private void login() {
        ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.LOGIN, 0, password.getValue()));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (!authorized && (key == 257 || key == 335)) {   // Enter
            login();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int cx = width / 2, top = height / 2 - 60;
        g.drawCenteredString(font, title, cx, top - 18, 0xE84040);
        if (!authorized) {
            g.drawCenteredString(font, Component.translatable("admin.simine.password"), cx, top + 16, 0xFFFFFF);
            if (wrong) g.drawCenteredString(font, Component.translatable("admin.simine.wrong"), cx, top + 86, 0xFF6060);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
