package com.example.simine.client;

import com.example.simine.ModComponents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import org.lwjgl.glfw.GLFW;

/** Меч с руной скорости душ: G - осмотреть. */
public class SoulSpeedClient {

    private static KeyMapping inspectKey;

    public static void init() {
        inspectKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.simine.inspect", GLFW.GLFW_KEY_G, "key.categories.simine"));
    }

    public static void reset() {
        SwordAnimations.reset();
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        ItemStack main = mc.player.getMainHandItem();
        boolean rune = main.getItem() instanceof SwordItem && main.has(ModComponents.SOUL_SPEED_RUNE);
        while (inspectKey.consumeClick()) {
            if (rune && !SwordBlockClient.blocking) SwordAnimations.startInspect();
        }
        SwordAnimations.tick(SwordBlockClient.blocking, main, mc.screen == null && mc.options.keyAttack.isDown());
    }
}
