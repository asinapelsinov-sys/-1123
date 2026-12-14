package com.example.simine.client;

import com.example.simine.ModComponents;
import com.example.simine.network.BlastPayload;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import org.lwjgl.glfw.GLFW;

/** Кнопка руны взрыва (B). */
public class BlastClient {

    private static KeyMapping key;

    public static void init() {
        key = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.simine.blast", GLFW.GLFW_KEY_B, "key.categories.simine"));
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        while (key.consumeClick()) {
            if (mc.player.getItemBySlot(EquipmentSlot.CHEST).has(ModComponents.BLAST_RUNE)) {
                ClientPlayNetworking.send(new BlastPayload(true));
            }
        }
    }
}
