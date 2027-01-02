package com.example.simine.client;

import com.example.simine.AdminPanel;
import com.example.simine.network.AdminActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/** Окно админ-панели: сначала пароль, потом вкладки слева и карточки с действиями справа. */
public class AdminScreen extends Screen {

    /** Вкладки панели: новые добавляются сюда и в addTabContent / drawTab. */
    private static final String[] TABS = {"admin.simine.tab.effects", "admin.simine.tab.creatures",
            "admin.simine.tab.events"};
    private static final int ROWS = 5;
    private int page;
    private String chosen;
    private static final int W = 340, H = 232, SIDE = 92;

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

    private int left() { return (width - W) / 2; }

    private int top() { return (height - H) / 2; }

    @Override
    protected void init() {
        int x = left(), y = top();
        if (!authorized) {
            password = new EditBox(font, x + W / 2 - 84, y + 93, 168, 12, Component.translatable("admin.simine.password"));
            password.setBordered(false);
            password.setMaxLength(64);
            password.setFormatter((text, from) -> FormattedCharSequence.forward("*".repeat(text.length()), Style.EMPTY));
            addRenderableWidget(password);
            setInitialFocus(password);
            addRenderableWidget(new RedButton(x + W / 2 - 70, y + 122, 140, 24,
                    Component.translatable("admin.simine.login"), false, this::login));
            return;
        }
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            addRenderableWidget(new RedButton(x + 8, y + 42 + i * 26, SIDE - 16, 22,
                    Component.translatable(TABS[i]), tab == i, () -> {
                        tab = index;
                        rebuildWidgets();
                    }));
        }
        addTabContent(x + SIDE + 10, y + 42);
    }

    private void addTabContent(int x, int y) {
        if (tab == 1) addCreatures(x, y);
        if (tab == 2) {
            int half = (W - SIDE - 46) / 2;
            eventButton(x + 10, y + 44, half, "admin.simine.anomaly.create", true, AdminPanel.ANOMALY_CREATE, false);
            if (AnomalyClient.count() > 0) {
                eventButton(x + 16 + half, y + 44, half, "admin.simine.anomaly.clear", false, AdminPanel.ANOMALY_CLEAR, false);
            }
            eventButton(x + 10, y + 108, half, "admin.simine.rift.open", true, AdminPanel.RIFT_OPEN, true);
            eventButton(x + 16 + half, y + 108, half, "admin.simine.rift.clear", false, AdminPanel.BONES_CLEAR, false);
            eventButton(x + 10, y + 162, W - SIDE - 40, "admin.simine.moon.open", true, AdminPanel.MOON_OPEN, true);
        }
        if (tab == 0) {
            boolean on = VisionEffect.enabled();
            addRenderableWidget(new RedButton(x + 10, y + 70, W - SIDE - 40, 24,
                    Component.translatable(on ? "admin.simine.vision.off" : "admin.simine.vision.on"), !on,
                    () -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.SET_VISION, on ? 0 : 1, ""))));
            boolean mirror = MirrorClient.active();
            addRenderableWidget(new RedButton(x + 10, y + 148, W - SIDE - 40, 24,
                    Component.translatable(mirror ? "admin.simine.mirror.off" : "admin.simine.mirror.on"), !mirror,
                    () -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.SET_MIRROR, mirror ? 0 : 1, ""))));
        }
    }

    /** close - закрыть панель после нажатия, чтобы было видно событие. */
    private void eventButton(int x, int y, int w, String key, boolean accent, int action, boolean close) {
        addRenderableWidget(new RedButton(x, y, w, 20, Component.translatable(key), accent, () -> {
            ClientPlayNetworking.send(new AdminActionPayload(action, 0, ""));
            if (close) onClose();
        }));
    }

    private List<PlayerInfo> players() {
        List<PlayerInfo> list = new ArrayList<>(minecraft.getConnection().getOnlinePlayers());
        list.sort(Comparator.comparing(info -> info.getProfile().getName()));
        return list;
    }

    /** Вкладка «Существа»: выбрать игрока и надеть или снять нимб. */
    private void addCreatures(int x, int y) {
        List<PlayerInfo> list = players();
        int pages = Math.max(1, (list.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        int wide = W - SIDE - 20;
        for (int i = 0; i < ROWS && page * ROWS + i < list.size(); i++) {
            String name = list.get(page * ROWS + i).getProfile().getName();
            addRenderableWidget(new RedButton(x, y + 14 + i * 22, wide, 20, Component.literal(name),
                    name.equals(chosen), () -> {
                        chosen = name;
                        rebuildWidgets();
                    }));
        }
        if (pages > 1) {
            addRenderableWidget(new RedButton(x, y + 126, 24, 18, Component.literal("<"), false, () -> {
                page = Math.max(0, page - 1);
                rebuildWidgets();
            }));
            addRenderableWidget(new RedButton(x + wide - 24, y + 126, 24, 18, Component.literal(">"), false, () -> {
                page = Math.min(pages - 1, page + 1);
                rebuildWidgets();
            }));
        }
        if (chosen == null) return;
        addRenderableWidget(new RedButton(x, y + 148, wide / 2 - 3, 18, Component.translatable("admin.simine.halo.give"), true,
                () -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.SET_HALO, 1, chosen))));
        addRenderableWidget(new RedButton(x + wide / 2 + 3, y + 148, wide - wide / 2 - 3, 18,
                Component.translatable("admin.simine.halo.remove"), false,
                () -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.SET_HALO, 0, chosen))));
        addRenderableWidget(new RedButton(x, y + 169, wide / 2 - 3, 18, Component.translatable("admin.simine.eyri.clear"), false,
                () -> ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.EYRI_CLEAR, 0, chosen))));
        addRenderableWidget(new RedButton(x + wide / 2 + 3, y + 169, wide - wide / 2 - 3, 18,
                Component.translatable("admin.simine.clone.spawn"), true, () -> {
                    ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.CLONE_SPAWN, 0, chosen));
                    onClose();
                }));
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

    private static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int fill, int border) {
        g.fill(x0 + 1, y0, x1 - 1, y1, border);
        g.fill(x0, y0 + 1, x1, y1 - 1, border);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fill);
    }

    /** Фон окна рисуется под кнопками. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int x = left(), y = top();
        g.fill(x - 4, y - 4, x + W + 4, y + H + 4, 0x50000000);
        frame(g, x, y, x + W, y + H, 0xF2120A0C, 0xFF7A1420);
        g.fillGradient(x + 1, y + 1, x + W - 1, y + 32, 0xFF4A0A12, 0xFF1E0A0D);
        g.fill(x + 1, y + 32, x + W - 1, y + 33, 0xFFD8A838);
        g.drawString(font, title, x + 12, y + 8, 0xFFF2D58A);
        g.drawString(font, Component.translatable("admin.simine.subtitle"), x + 12, y + 20, 0xFF9A6A6A, false);
        if (!authorized) {
            g.drawCenteredString(font, Component.translatable("admin.simine.password"), x + W / 2, y + 68, 0xFFE8D8D8);
            frame(g, x + W / 2 - 92, y + 86, x + W / 2 + 92, y + 108, 0xFF080406, wrong ? 0xFFFF3040 : 0xFF7A1420);
            if (wrong) g.drawCenteredString(font, Component.translatable("admin.simine.wrong"), x + W / 2, y + 164, 0xFFFF6060);
            return;
        }
        g.fill(x + 1, y + 33, x + SIDE, y + H - 1, 0xC00A0406);
        g.fill(x + SIDE, y + 33, x + SIDE + 1, y + H - 1, 0xFF4A0E16);
        drawTab(g, x + SIDE + 10, y + 42);
    }

    private void drawTab(GuiGraphics g, int x, int y) {
        if (tab == 1) {
            g.drawString(font, Component.translatable("admin.simine.halo.title"), x, y + 2, 0xFFFFFFFF);
            return;
        }
        if (tab == 2) {
            int edge = left() + W - 10;
            frame(g, x, y, edge, y + 70, 0xFF1A0C10, 0xFF4A0E16);
            g.drawString(font, Component.translatable("admin.simine.anomaly.name"), x + 10, y + 8, 0xFFFFFFFF);
            g.drawString(font, Component.translatable("admin.simine.anomaly.count", AnomalyClient.count()), x + 10, y + 24, 0xFFC8A0FF, false);
            frame(g, x, y + 76, edge, y + 134, 0xFF1A0C10, 0xFF4A0E16);
            g.drawString(font, Component.translatable("admin.simine.rift.name"), x + 10, y + 83, 0xFFFFFFFF);
            g.drawString(font, Component.translatable("admin.simine.rift.hint"), x + 10, y + 96, 0xFFA89898, false);
            frame(g, x, y + 140, edge, y + 186, 0xFF1A0C10, 0xFF4A0E16);
            g.drawString(font, Component.translatable("admin.simine.moon.name"), x + 10, y + 148, 0xFFFFFFFF);
            return;
        }
        if (tab != 0) return;
        boolean on = VisionEffect.enabled();
        int right = left() + W - 10;
        frame(g, x, y, right, y + 104, 0xFF1A0C10, 0xFF4A0E16);
        g.drawString(font, Component.translatable("admin.simine.vision.name"), x + 10, y + 10, 0xFFFFFFFF);
        g.drawString(font, Component.translatable("admin.simine.vision.hint1"), x + 10, y + 28, 0xFFA89898, false);
        g.drawString(font, Component.translatable("admin.simine.vision.hint2"), x + 10, y + 40, 0xFFA89898, false);
        Component state = Component.translatable(on ? "admin.simine.state.on" : "admin.simine.state.off");
        frame(g, x + 10, y + 53, x + 22 + font.width(state), y + 66, on ? 0xFF6A0810 : 0xFF222024, on ? 0xFFFF3040 : 0xFF55505A);
        g.drawString(font, state, x + 16, y + 56, on ? 0xFFFFD0D0 : 0xFFB0B0B8, false);
        frame(g, x, y + 110, right, y + 180, 0xFF1A0C10, 0xFF4A0E16);
        g.drawString(font, Component.translatable("admin.simine.mirror.name"), x + 10, y + 119, 0xFFFFFFFF);
        g.drawString(font, Component.translatable("admin.simine.mirror.hint"), x + 10, y + 133, 0xFFA89898, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Кнопка в стиле панели: светится при наведении, выбранная или главная - залита красным. */
    private static final class RedButton extends AbstractButton {
        private final boolean accent;
        private final Runnable action;

        private RedButton(int x, int y, int w, int h, Component label, boolean accent, Runnable action) {
            super(x, y, w, h, label);
            this.accent = accent;
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            boolean hot = isHoveredOrFocused();
            int x = getX(), y = getY();
            frame(g, x, y, x + width, y + height,
                    accent ? (hot ? 0xFFB01824 : 0xFF82101A) : (hot ? 0xFF3A1018 : 0xFF1C0C10),
                    hot ? 0xFFFFC850 : accent ? 0xFFD8A838 : 0xFF5A1620);
            g.fill(x + 2, y + 2, x + width - 2, y + 3, 0x30FFFFFF);
            g.drawCenteredString(Minecraft.getInstance().font, getMessage(), x + width / 2, y + (height - 8) / 2,
                    hot ? 0xFFFFF0C0 : 0xFFF0E0E0);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
