package com.example.simine;

/** Расписание адских врат (в тиках). Без классов Minecraft: общая математика для сервера и клиента. */
public final class GateTimeline {

    /** С этого тика врата открыты и пускают игроков. */
    public static final int OPEN_AT = 140;
    /** Сколько тиков длится закрытие. */
    public static final int CLOSE_LEN = 75;

    private GateTimeline() {}

    public static float clamp(float v) {
        return v < 0.0F ? 0.0F : Math.min(v, 1.0F);
    }

    public static float ease(float from, float to, float t) {
        float u = clamp((t - from) / (to - from));
        return u * u * u * (u * (u * 6.0F - 15.0F) + 10.0F);
    }

    /** Плавный подход с небольшим перелётом, как у тяжёлого предмета, который встаёт на место. */
    public static float back(float from, float to, float t) {
        float u = clamp((t - from) / (to - from));
        float s = 1.25F;
        float k = u - 1.0F;
        return 1.0F + k * k * ((s + 1.0F) * k + s);
    }
}
