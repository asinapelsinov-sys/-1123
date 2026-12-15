package com.example.simine.client;

import com.example.simine.ModComponents;
import com.example.simine.network.BlastPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;

/** Руна взрыва: двойное нажатие Shift (клавиша приседания), как взлёт по двойному пробелу. */
public class BlastClient {

    /** Сколько тиков можно ждать второго нажатия. */
    private static final int WINDOW = 7;

    private static boolean wasDown = false;
    private static int timer = 0;

    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        boolean down = mc.screen == null && mc.options.keyShift.isDown();
        if (timer > 0) timer--;
        if (down && !wasDown) {
            boolean ready = !mc.player.getAbilities().flying && !mc.player.isPassenger()
                    && mc.player.getItemBySlot(EquipmentSlot.CHEST).has(ModComponents.BLAST_RUNE);
            if (timer > 0 && ready) {
                ClientPlayNetworking.send(new BlastPayload(true));
                timer = 0;
            } else {
                timer = WINDOW;
            }
        }
        wasDown = down;
    }
}
