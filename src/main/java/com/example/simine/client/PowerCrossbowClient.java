package com.example.simine.client;

import com.example.simine.ModItems;
import com.example.simine.PowerCrossbowItem;
import com.example.simine.network.PowerCrossbowActionPayload;
import com.example.simine.network.ReloadPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

/**
 * Управление мощным арбалетом на клиенте:
 * ЛКМ - выстрел, ПКМ - прицел (повторно - ближе, третий раз - выкл), R - перезарядка.
 * Здесь же прогресс анимаций для моделей (предикаты simine:reload и simine:cycle).
 */
public class PowerCrossbowClient {

    private static KeyMapping reloadKey;

    private static long reloadStartMs = 0;
    private static long reloadDurationMs = 1;

    private static boolean aiming = false;
    /** 0 - без прицела, 1 - прицел, 2 - увеличенный прицел. */
    private static int scopeLevel = 0;
    private static float zoom = 0.0F;

    public static void init() {
        reloadKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.simine.reload", GLFW.GLFW_KEY_R, "key.categories.simine"));
        ClientTickEvents.START_CLIENT_TICK.register(PowerCrossbowClient::startTick);
        ClientPlayNetworking.registerGlobalReceiver(ReloadPayload.TYPE,
                (payload, context) -> setReload(payload.ticks()));
    }

    public static void reset() {
        reloadStartMs = 0;
        aiming = false;
        scopeLevel = 0;
        zoom = 0.0F;
    }

    private static void setReload(int ticks) {
        if (ticks <= 0) {
            reloadStartMs = 0;
        } else {
            reloadStartMs = System.currentTimeMillis();
            reloadDurationMs = ticks * 50L;
        }
    }

    private static boolean holds(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof PowerCrossbowItem;
    }

    /**
     * Вызывается в начале тика клиента - раньше, чем Minecraft обработает клики мыши,
     * поэтому клики ЛКМ/ПКМ "съедаются" здесь и не ломают блоки и не используют предметы.
     */
    private static void startTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }
        boolean holding = holds(mc) && mc.screen == null;

        if (holding) {
            while (mc.options.keyAttack.consumeClick()) {          // ЛКМ - выстрел
                ClientPlayNetworking.send(new PowerCrossbowActionPayload(
                        com.example.simine.PowerCrossbowHandler.ACTION_SHOOT, aiming));
            }
            while (mc.options.keyUse.consumeClick()) {             // ПКМ: прицел -> ближе -> выкл
                scopeLevel = (scopeLevel + 1) % 3;
            }
            while (reloadKey.consumeClick()) {                     // R - перезарядка
                ClientPlayNetworking.send(new PowerCrossbowActionPayload(
                        com.example.simine.PowerCrossbowHandler.ACTION_RELOAD, aiming));
            }
        } else {
            while (reloadKey.consumeClick()) { /* не держим арбалет - игнор */ }
        }

        if (!holding) scopeLevel = 0;
        aiming = scopeLevel > 0;
        float target = scopeLevel;
        zoom += (target - zoom) * 0.35F;
        if (Math.abs(target - zoom) < 0.01F) zoom = target;
    }

    /** Множитель угла обзора для зума (используется миксином GameRendererMixin). */
    public static float fovFactor() {
        // 0 -> обычный обзор, 1 -> x2.5, 2 -> x6
        return zoom <= 1.0F ? 1.0F - 0.6F * zoom : 0.4F - 0.24F * (zoom - 1.0F);
    }

    /** Смотрим в оптику: руку с оружием и обычный прицел не рисуем. */
    public static boolean scoped() {
        return scopeLevel > 0;
    }

    // ------------------------------------------------------------------ прогресс анимаций

    /** 0 - не перезаряжаем, иначе 0..1 - стадия перезарядки (для simine:reload). */
    public static float reloadProgress(LivingEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        if (entity != mc.player || reloadStartMs == 0) return 0.0F;
        float p = (System.currentTimeMillis() - reloadStartMs) / (float) reloadDurationMs;
        return (p <= 0.0F || p >= 1.0F) ? 0.0F : Math.max(p, 0.012F);
    }

    /** 0 - готов к выстрелу, иначе 0..1 - стадия цикла затвора после выстрела (для simine:cycle). */
    public static float cycleProgress(LivingEntity entity) {
        if (!(entity instanceof Player player)) return 0.0F;
        float percent = player.getCooldowns().getCooldownPercent(ModItems.POWER_CROSSBOW, 0.0F);
        if (percent <= 0.07F) return 0.0F;
        return Mth.clamp(1.0F - percent, 0.0F, 1.0F) + 0.002F;
    }

    // ------------------------------------------------------------------ прицел

    private static int argb(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    public static void render(GuiGraphics g) {
        if (zoom < 0.05F) return;
        int w = g.guiWidth();
        int h = g.guiHeight();
        int cx = w / 2;
        int cy = h / 2;
        int r = (int) (Math.min(w, h) * 0.46F);
        int alpha = (int) (255 * Math.min(1.0F, zoom * 1.2F));
        int black = argb(alpha, 0x000000);

        // чёрная маска вокруг круглого окна прицела
        for (int y = 0; y < h; y++) {
            int dy = y - cy;
            if (Math.abs(dy) >= r) {
                g.fill(0, y, w, y + 1, black);
            } else {
                int half = (int) Math.sqrt((double) r * r - (double) dy * dy);
                g.fill(0, y, cx - half, y + 1, black);
                g.fill(cx + half, y, w, y + 1, black);
            }
        }
        // бронзовое кольцо оптики
        for (int deg = 0; deg < 360; deg++) {
            double a = Math.toRadians(deg);
            int px = cx + (int) Math.round(Math.cos(a) * r);
            int py = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(px - 1, py - 1, px + 1, py + 1, argb(alpha, 0xC89848));
        }
        // перекрестие с насечками
        int line = argb(alpha * 3 / 4, 0x080808);
        g.fill(cx - r + 3, cy, cx - 5, cy + 1, line);
        g.fill(cx + 5, cy, cx + r - 3, cy + 1, line);
        g.fill(cx, cy - r + 3, cx + 1, cy - 5, line);
        g.fill(cx, cy + 5, cx + 1, cy + r - 3, line);
        for (int i = 1; i <= 4; i++) {
            int d = i * (r / 6);
            g.fill(cx + d, cy - 2, cx + d + 1, cy + 3, line);
            g.fill(cx - d, cy - 2, cx - d + 1, cy + 3, line);
            g.fill(cx - 2, cy + d, cx + 3, cy + d + 1, line);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, argb(alpha, 0x46FF8C)); // зелёная точка-руна
    }
}
