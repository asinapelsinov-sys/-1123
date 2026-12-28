package com.example.simine.client;

/** Пролёты камеры по бару: каждый кадр - откуда и куда летит камера и куда она при этом смотрит. */
final class Shots {

    record Shot(double[] from, double[] to, double[] lookFrom, double[] lookTo, float weight) { }

    /** Вступление партии: зал, бар, гости, купол, стол, демон. Последний кадр стыкуется с камерой стола. */
    static final Shot[] GAME = {
            shot(0.5, 71.0, 16.0,  0.5, 68.0, 8.0,     0.5, 66.0, -8.0,   0.5, 66.0, -10.0,  1.3F),
            shot(-9.0, 67.5, -8.0, 9.0, 67.5, -8.0,    -5.0, 66.5, -16.0, 6.0, 66.5, -16.0,  1.0F),
            shot(-6.0, 67.0, 14.0, -7.0, 67.0, -3.0,   -13.5, 65.5, 10.5, -13.5, 65.5, -2.5, 1.0F),
            shot(8.0, 67.5, -5.0,  7.0, 66.5, 11.0,    14.5, 65.5, -2.5,  14.5, 65.5, 10.5,  1.0F),
            shot(9.0, 73.0, 11.0,  -9.0, 72.0, 7.0,    0.5, 64.0, 0.0,    0.5, 65.0, -2.0,   1.3F),
            shot(4.5, 66.6, 5.0,   2.5, 66.0, 0.0,     0.0, 65.2, 1.0,    0.5, 65.2, -1.5,   1.0F),
            shot(3.0, 66.2, 0.8,   0.5, 66.6, 0.4,     0.5, 66.0, -3.7,   0.5, 66.2, -3.7,   1.0F),
            shot(0.5, 67.8, 4.4,   0.5, 67.1, 0.8,     0.5, 65.9, -3.7,   0.5, 65.9, -3.7,   1.2F),
    };

    /** Вход в бар: три кадра, по одному на каждую надпись. */
    static final Shot[] ENTRY = {
            shot(0.5, 66.5, 15.0,  0.5, 68.5, 7.0,     0.5, 66.0, -6.0,   0.5, 67.0, -14.0,  1.0F),
            shot(-8.0, 67.0, -7.0, 8.0, 67.0, -7.0,    -3.0, 66.5, -16.0, 5.0, 66.5, -16.0,  1.0F),
            shot(10.0, 72.0, 12.0, -10.0, 72.0, 12.0,  0.5, 65.0, -2.0,   0.5, 65.0, -2.0,   1.0F),
    };

    private Shots() {}

    private static Shot shot(double x0, double y0, double z0, double x1, double y1, double z1,
                             double a0, double b0, double c0, double a1, double b1, double c1, float weight) {
        return new Shot(new double[]{x0, y0, z0}, new double[]{x1, y1, z1},
                new double[]{a0, b0, c0}, new double[]{a1, b1, c1}, weight);
    }

    /** Номер кадра и доля внутри него для общей доли k (0..1). */
    static float[] locate(Shot[] shots, float k) {
        float total = 0;
        for (Shot s : shots) total += s.weight();
        float left = Math.max(0.0F, Math.min(1.0F, k)) * total;
        for (int i = 0; i < shots.length; i++) {
            if (left <= shots[i].weight() || i == shots.length - 1) {
                return new float[]{i, Math.min(1.0F, left / shots[i].weight())};
            }
            left -= shots[i].weight();
        }
        return new float[]{0, 0};
    }

    static double[] point(double[] a, double[] b, float t) {
        float s = t * t * (3 - 2 * t) * 0.8F + t * 0.2F;   // мягкий разгон, но камера не замирает
        return new double[]{a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s, a[2] + (b[2] - a[2]) * s};
    }

    /** Насколько затемнить экран на стыке кадров (0..1). */
    static float fade(Shot[] shots, float k, float duration) {
        float total = 0;
        for (Shot s : shots) total += s.weight();
        float edge = 0, best = 0;
        for (int i = 0; i < shots.length - 1; i++) {
            edge += shots[i].weight();
            float ticks = Math.abs(k - edge / total) * duration;
            best = Math.max(best, 1.0F - ticks / 7.0F);
        }
        return best;
    }
}
