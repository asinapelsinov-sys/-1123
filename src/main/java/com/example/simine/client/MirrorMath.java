package com.example.simine.client;

/**
 * Геометрия отражения в координатах зеркала: стекло лежит в плоскости z = glass, зритель при z &lt; glass,
 * отражённый мир - при z &gt; glass. Чистая математика без классов игры.
 *
 * Отражённый многоугольник обрезается по проёму (глазами зрителя), а затем каждая его точка сдвигается
 * вдоль луча зрения в тонкий слой перед стеклом. На экране она остаётся там же, а порядок по глубине
 * сохраняется: что было ближе к стеклу, то и в слое ближе к зрителю.
 */
final class MirrorMath {

    /** Вершина: x, y, z, u, v, r, g, b, a, nx, ny, nz. */
    static final int STRIDE = 12;
    private static final float SLAB = 0.03F;
    private static final float SOFT = 1.5F;

    private MirrorMath() {}

    /**
     * Обрезает многоугольник по пирамиде «глаз - проём» и по плоскости стекла.
     * in/out - по STRIDE чисел на вершину; out и tmp должны вмещать не меньше 16 вершин.
     * Возвращает число вершин результата.
     */
    static int clip(float[] in, int count, float[] out, float[] tmp, float[] eye, float glass,
                    float halfW, float y0, float y1) {
        float depth = glass - eye[2];
        // плоскости через глаз и края проёма: a*(x-ex) + b*(y-ey) + c*(z-ez) >= 0
        float[][] planes = {
                {depth, 0, -(-halfW - eye[0])},
                {-depth, 0, halfW - eye[0]},
                {0, depth, -(y0 - eye[1])},
                {0, -depth, y1 - eye[1]},
        };
        System.arraycopy(in, 0, out, 0, count * STRIDE);
        int n = count;
        for (int i = 0; i < 5 && n > 0; i++) {
            System.arraycopy(out, 0, tmp, 0, n * STRIDE);
            int m = 0;
            for (int k = 0; k < n; k++) {
                int a = k * STRIDE, b = ((k + 1) % n) * STRIDE;
                float da = i < 4 ? side(planes[i], tmp, a, eye) : tmp[a + 2] - glass;
                float db = i < 4 ? side(planes[i], tmp, b, eye) : tmp[b + 2] - glass;
                if (da >= 0) System.arraycopy(tmp, a, out, STRIDE * m++, STRIDE);
                if ((da >= 0) != (db >= 0)) {
                    float t = da / (da - db);
                    for (int j = 0; j < STRIDE; j++) out[STRIDE * m + j] = tmp[a + j] + (tmp[b + j] - tmp[a + j]) * t;
                    m++;
                }
            }
            n = m;
        }
        return n;
    }

    private static float side(float[] p, float[] v, int at, float[] eye) {
        return p[0] * (v[at] - eye[0]) + p[1] * (v[at + 1] - eye[1]) + p[2] * (v[at + 2] - eye[2]);
    }

    /** Сдвигает вершину вдоль луча зрения в слой [glass - SLAB, glass]. */
    static void flatten(float[] v, int at, float[] eye, float glass) {
        float behind = Math.max(0.0F, v[at + 2] - glass);
        float target = glass - SLAB * SOFT / (SOFT + behind);
        float dz = v[at + 2] - eye[2];
        float k = dz > 1.0e-4F ? (target - eye[2]) / dz : 1.0F;
        v[at] = eye[0] + (v[at] - eye[0]) * k;
        v[at + 1] = eye[1] + (v[at + 1] - eye[1]) * k;
        v[at + 2] = target;
    }
}
