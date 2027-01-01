package com.example.simine.client;

import com.example.simine.level32.QueenChoicePayload;
import com.example.simine.level32.QueenSayPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Окно разговора с Королевой: реплика печатается по буквам, ниже - ответы. */
public class QueenScreen extends Screen {

    private final QueenSayPayload said;
    private int shown;
    private boolean asked;

    QueenScreen(QueenSayPayload said) {
        super(Component.literal("Королева Скелетов"));
        this.said = said;
    }

    private int wide() {
        return Math.min(380, width - 20);
    }

    private List<FormattedCharSequence> lines(String text) {
        return font.split(Component.literal(text), wide() - 20);
    }

    private int top() {
        return height - 40 - lines(said.text()).size() * 11 - Math.max(1, said.options().size()) * 22;
    }

    @Override
    protected void init() {
        int x = (width - wide()) / 2;
        int y = top() + 24 + lines(said.text()).size() * 11;
        if (said.options().isEmpty()) {
            addRenderableWidget(Button.builder(Component.literal("..."), b -> onClose()).bounds(x + 10, y, wide() - 20, 20).build());
            return;
        }
        for (int i = 0; i < said.options().size(); i++) {
            int choice = i;
            addRenderableWidget(Button.builder(Component.literal(said.options().get(i)), b -> {
                if (asked) return;
                asked = true;
                ClientPlayNetworking.send(new QueenChoicePayload(choice));
            }).bounds(x + 10, y + i * 22, wide() - 20, 20).build());
        }
    }

    @Override
    public void tick() {
        shown += 2;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = (width - wide()) / 2, y = top();
        g.drawString(font, title, x + 10, y + 6, 0xFFC9A8FF);
        int row = 0;
        String typed = said.text().substring(0, Math.min(shown, said.text().length()));
        for (FormattedCharSequence line : lines(typed)) {
            g.drawString(font, line, x + 10, y + 19 + row++ * 11, 0xFFEDE6F5);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int x = (width - wide()) / 2, y = top();
        g.fill(x, y, x + wide(), height - 8, 0xE60A0710);
        g.renderOutline(x, y, wide(), height - 8 - y, 0xFF6A3C92);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
