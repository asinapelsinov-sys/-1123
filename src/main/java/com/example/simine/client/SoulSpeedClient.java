package com.example.simine.client;

import com.example.simine.ModComponents;
import com.example.simine.network.SpinPayload;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.lwjgl.glfw.GLFW;

/** Меч с руной скорости душ: V (держать) - крутить, G - осмотреть. */
public class SoulSpeedClient {

    private static KeyMapping spinKey;
    private static KeyMapping inspectKey;
    private static boolean spinning = false;
    private static int sinceSend = 0;

    public static void init() {
        spinKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.simine.spin", GLFW.GLFW_KEY_V, "key.categories.simine"));
        inspectKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.simine.inspect", GLFW.GLFW_KEY_G, "key.categories.simine"));
    }

    public static void reset() {
        spinning = false;
        sinceSend = 0;
        SwordAnimations.reset();
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        ItemStack main = mc.player.getMainHandItem();
        boolean rune = main.getItem() instanceof SwordItem && main.has(ModComponents.SOUL_SPEED_RUNE);
        boolean want = rune && mc.screen == null && !SwordBlockClient.blocking && spinKey.isDown();
        while (inspectKey.consumeClick()) {
            if (rune) SwordAnimations.startInspect();
        }
        sinceSend++;
        if (want != spinning || (want && sinceSend >= 10)) {
            ClientPlayNetworking.send(new SpinPayload(want));
            spinning = want;
            sinceSend = 0;
        }
        SwordAnimations.tick(SwordBlockClient.blocking, spinning, rune);
    }
}
