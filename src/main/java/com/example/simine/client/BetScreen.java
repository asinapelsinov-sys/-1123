package com.example.simine.client;

import com.example.simine.network.CasinoActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.TreeSet;

/** Выбор ставки: кликай по предметам в инвентаре, они лягут на кон. */
public class BetScreen extends Screen {

    private static final int SLOT = 22;
    private final TreeSet<Integer> selected = new TreeSet<>();
    private Button ok;
    private boolean sent;

    public BetScreen() {
        super(Component.translatable("casino.simine.ui.bet.title"));
    }

    private int gridX() { return width / 2 - (9 * SLOT) / 2; }
    private int gridY() { return height / 2 - 40; }

    /** Положение слота инвентаря на экране: основной инвентарь сверху, хотбар отдельной строкой снизу. */
    private int slotX(int slot) { return gridX() + (slot % 9) * SLOT; }
    private int slotY(int slot) { return slot < 9 ? gridY() + 3 * SLOT + 8 : gridY() + ((slot - 9) / 9) * SLOT; }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = gridY() + 4 * SLOT + 40;
        ok = addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.bet.ok"), b -> send())
                .bounds(cx - 110, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("casino.simine.ui.bet.cancel"), b -> cancel())
                .bounds(cx + 10, y, 100, 20).build());
        ok.active = false;
    }

    private void send() {
        if (sent || selected.isEmpty()) return;
        sent = true;
        ClientPlayNetworking.send(new CasinoActionPayload(CasinoActionPayload.BET, 0, 0, 0,
                selected.stream().mapToInt(Integer::intValue).toArray()));
    }

    private void cancel() {
        if (sent) return;
        sent = true;
        ClientPlayNetworking.send(CasinoActionPayload.of(CasinoActionPayload.CANCEL));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!sent && minecraft != null && minecraft.player != null) {
            for (int slot = 0; slot < 36; slot++) {
                int x = slotX(slot), y = slotY(slot);
                if (mx >= x && mx < x + SLOT - 2 && my >= y && my < y + SLOT - 2) {
                    if (!minecraft.player.getInventory().getItem(slot).isEmpty()) {
                        if (!selected.remove(slot)) selected.add(slot);
                        ok.active = !selected.isEmpty();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, width, height, 0xE0140418, 0xF0300818);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);   // фон (Screen.render зовёт renderBackground) и кнопки
        int cx = width / 2;
        g.drawCenteredString(font, title, cx, gridY() - 34, 0xFFF5C0E0);
        g.drawCenteredString(font, Component.translatable("casino.simine.ui.bet.hint"), cx, gridY() - 20, 0xFFB090B8);
        ItemStack hovered = ItemStack.EMPTY;
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = minecraft.player.getInventory().getItem(slot);
            int x = slotX(slot), y = slotY(slot);
            boolean sel = selected.contains(slot);
            g.fill(x - 1, y - 1, x + SLOT - 1, y + SLOT - 1, sel ? 0xFFFFD060 : 0xFF3A1A48);
            g.fill(x, y, x + SLOT - 2, y + SLOT - 2, sel ? 0xFF5A2A38 : 0xFF1C0C26);
            if (!stack.isEmpty()) {
                g.renderItem(stack, x + 1, y + 1);
                g.renderItemDecorations(font, stack, x + 1, y + 1);
                if (sel) total += stack.getCount();
                if (mouseX >= x && mouseX < x + SLOT - 2 && mouseY >= y && mouseY < y + SLOT - 2) hovered = stack;
            }
        }
        g.drawCenteredString(font, Component.translatable("casino.simine.ui.bet.selected", total),
                cx, gridY() + 4 * SLOT + 22, 0xFFFFD060);
        if (!hovered.isEmpty()) g.renderTooltip(font, hovered, mouseX, mouseY);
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
