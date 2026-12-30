package com.example.simine.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Проделки Эйри, которые можно устроить только на клиенте самого игрока. */
final class EyriPranks {

    private EyriPranks() {}

    static void apply(int trick) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.screen != null) return;   // открытое меню не трогаем
        float side = player.getRandom().nextBoolean() ? 1.0F : -1.0F;
        if (trick == 2) {                 // дёргает камеру
            player.setYRot(player.getYRot() + side * (20 + player.getRandom().nextInt(30)));
            player.setXRot(Mth.clamp(player.getXRot() + side * 12, -90.0F, 90.0F));
        } else if (trick == 3) {          // переключает слот
            player.getInventory().selected = player.getRandom().nextInt(9);
        } else if (trick == 4) {          // толкает вбок
            double yaw = player.getYRot() * Mth.DEG_TO_RAD;
            player.push(Math.cos(yaw) * 0.45 * side, 0.12, Math.sin(yaw) * 0.45 * side);
        } else if (trick == 5 && player.onGround()) {   // заставляет подпрыгнуть
            player.jumpFromGround();
        }
    }
}
