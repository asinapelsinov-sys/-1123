package com.example.simine.client;

import net.minecraft.Util;

/** Общее состояние всех зеркал на клиенте: идёт ли «наваждение» и насколько оно развилось (0..1). */
public final class MirrorClient {

    /** За сколько секунд лицо размывается и появляется уроборос. */
    private static final float RISE_SECONDS = 5.0F;
    /** За сколько секунд всё затихает после остановки. */
    private static final float FADE_SECONDS = 2.5F;

    private static boolean active;
    private static float progress;
    private static long lastMs = -1;

    private MirrorClient() {}

    public static void setActive(boolean on) {
        active = on;
    }

    public static boolean active() {
        return active;
    }

    public static void reset() {
        active = false;
        progress = 0.0F;
        lastMs = -1;
    }

    /** Двигает прогресс по реальному времени (можно звать сколько угодно раз за кадр). */
    public static void update() {
        long now = Util.getMillis();
        if (lastMs < 0) lastMs = now;
        float dt = Math.min(0.25F, (now - lastMs) / 1000.0F);
        lastMs = now;
        progress += active ? dt / RISE_SECONDS : -dt / FADE_SECONDS;
        progress = Math.max(0.0F, Math.min(1.0F, progress));
    }

    public static float progress() {
        return progress;
    }

    /** Время в секундах для анимации (по часам, а не по тикам - чтобы вращение было плавным). */
    public static float seconds() {
        return (Util.getMillis() % 3_600_000L) / 1000.0F;
    }
}
