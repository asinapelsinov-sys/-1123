package com.example.simine.client;

import com.example.simine.HellTravel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Короткая катсцена при перемещении в бар: три пролёта камеры и три надписи. */
public final class BarEntry {

    private static final int CAPTION = 90;
    private static final int LENGTH = CAPTION * 3;
    private static ResourceKey<Level> lastDimension;
    private static int time = -1;

    private BarEntry() {}

    public static boolean active() {
        return time >= 0;
    }

    static void skip() {
        time = -1;
    }

    static void reset() {
        lastDimension = null;
        time = -1;
    }

    static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) return;
        ResourceKey<Level> now = mc.level.dimension();
        // только переход из другого мира: при заходе в игру прямо в баре катсцены нет
        if (lastDimension != null && lastDimension != HellTravel.DIM && now == HellTravel.DIM) time = 0;
        lastDimension = now;
        if (now != HellTravel.DIM) time = -1;
        if (time >= 0 && mc.screen == null && !mc.isPaused() && ++time >= LENGTH) time = -1;
    }

    private static Shots.Shot current(float partial, float[] local) {
        float[] at = Shots.locate(Shots.ENTRY, (time + partial) / LENGTH);
        local[0] = at[1];
        return Shots.ENTRY[(int) at[0]];
    }

    static Vec3 cameraPos(float partial) {
        float[] local = new float[1];
        Shots.Shot s = current(partial, local);
        double[] p = Shots.point(s.from(), s.to(), local[0]);
        return new Vec3(p[0], p[1], p[2]);
    }

    static Vec3 cameraTarget(float partial) {
        float[] local = new float[1];
        Shots.Shot s = current(partial, local);
        double[] p = Shots.point(s.lookFrom(), s.lookTo(), local[0]);
        return new Vec3(p[0], p[1], p[2]);
    }

    static void hud(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        float t = time + partial;
        float dark = Math.max(Shots.fade(Shots.ENTRY, t / LENGTH, LENGTH), 1.0F - t / 20.0F);
        if (dark > 0) g.fill(0, 0, w, h, (int) (Mth.clamp(dark, 0.0F, 1.0F) * 255) << 24);
        int bar = (int) (h * 0.12F);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);

        int index = Math.min(2, (int) (t / CAPTION));
        float inside = t - index * CAPTION;
        float alpha = Mth.clamp(Math.min(inside / 18.0F, (CAPTION - inside) / 14.0F), 0.0F, 1.0F);
        if (alpha < 0.05F) return;
        Component text = Component.translatable("casino.simine.entry." + (index + 1));
        float scale = Math.min(index == 2 ? 2.4F : 1.8F, (w - 30) / (float) Math.max(1, mc.font.width(text)));
        g.pose().pushPose();
        g.pose().translate(w / 2.0F, h * 0.70F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        int color = index == 2 ? 0xFFC840 : 0xF5E8E0;
        g.drawCenteredString(mc.font, text, 0, -4, (int) (alpha * 255) << 24 | color);
        g.pose().popPose();
    }
}
