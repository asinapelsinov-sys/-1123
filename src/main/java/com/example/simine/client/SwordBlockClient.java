package com.example.simine.client;

import com.example.simine.ModComponents;
import com.example.simine.network.BlockingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/** Блок мечом с руной защиты: пока зажата ПКМ, сообщаем серверу и рисуем ледяную рамку по краям экрана. */
public class SwordBlockClient {

    public static boolean blocking = false;
    private static int sinceSend = 0;

    public static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        boolean want = false;
        if (player != null && mc.screen == null && mc.options.keyUse.isDown()) {
            ItemStack main = player.getMainHandItem();
            want = main.getItem() instanceof SwordItem && main.has(ModComponents.PROTECTION_RUNE);
        }
        sinceSend++;
        if (want != blocking || (want && sinceSend >= 10)) {
            ClientPlayNetworking.send(new BlockingPayload(want));
            blocking = want;
            sinceSend = 0;
        }
    }

    public static void reset() {
        blocking = false;
        sinceSend = 0;
    }

    /** Ледяной рамки больше нет: поза блока показывается моделью меча (предикат simine:blocking). */
    public static void render(GuiGraphics g) {
        // намеренно пусто
    }
}
