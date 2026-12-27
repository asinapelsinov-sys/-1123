package com.example.simine;

/** Расписание сцены с демоном. Без классов Minecraft: общая математика для сервера и клиента. */
public final class DemonTimeline {

    public static final int APPEAR_END = 40;
    public static final int WALK_START = 150;
    public static final int WALK_END = 220;
    public static final int GRAB_END = 252;
    public static final int TEAR = 285;
    public static final int KILL = 345;
    public static final int END = 380;
    /** Длительность одного шага в тиках (шагов семь, последний - приставной). */
    public static final int STEP = 10;

    public static final float FAR = 4.5F;
    public static final float NEAR = 1.1F;
    /** Размер пикселя модели в блоках. */
    public static final float UNIT = 0.85F / 16.0F;

    public static float clamp(float v) {
        return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
    }

    public static float ease(float from, float to, float t) {
        float u = clamp((t - from) / (to - from));
        return u * u * u * (u * (u * 6.0F - 15.0F) + 10.0F);
    }

    /** Пройденный путь от 0 до 6 (в длинах шага). */
    public static float body(float t) {
        float u = clamp((t - WALK_START) / (float) (WALK_END - WALK_START));
        return 6.0F * (0.65F * u + 0.35F * u * u * (3.0F - 2.0F * u));
    }

    /** Расстояние от демона до жертвы. */
    public static float distanceAt(float t) {
        return FAR - (FAR - NEAR) * body(t) / 6.0F;
    }
}
