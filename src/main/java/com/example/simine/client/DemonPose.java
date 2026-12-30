package com.example.simine.client;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.example.simine.DemonTimeline.*;

/**
 * Поза демона в момент t. Для каждой кости считается мировой поворот и положение точки вращения
 * (в пикселях модели). Руки и ноги решаются инверсной кинематикой.
 */
public final class DemonPose {

    public final Quaternionf[] rot;
    public final Vector3f[] pos;
    /** Где ладонь держит голову жертвы. */
    public final Vector3f headGrip = new Vector3f();

    private final String[] names;
    private final int[] parents;
    private final Vector3f[] pivots;

    public DemonPose(String[] names, int[] parents, Vector3f[] pivots) {
        this.names = names;
        this.parents = parents;
        this.pivots = pivots;
        this.rot = new Quaternionf[names.length];
        this.pos = new Vector3f[names.length];
        for (int i = 0; i < names.length; i++) {
            rot[i] = new Quaternionf();
            pos[i] = new Vector3f();
        }
    }

    // ------------------------------------------------------------------ ключевые кадры ладоней {t, x, y, z}
    private static final float[][] RIGHT = {
            {0, -12.5F, 17, 1}, {44, -12.5F, 17, 1}, {66, -10, 34, 11}, {90, -15, 36, 8}, {114, -9, 32, 12},
            {146, -12.5F, 18, 2}, {WALK_START, -12.5F, 17, 1}, {WALK_END, -12.5F, 18, 3},
            {236, -8, 40, 15}, {GRAB_END, 0, 35.9F, 20.7F}, {TEAR - 12, 0, 35.5F, 20.7F}, {TEAR, 0, 35.7F, 20.7F},
            {TEAR + 12, -5, 47, 19}, {TEAR + 34, -15, 45, 15}, {END, -15, 44.4F, 15}};
    private static final float[][] LEFT = {
            {0, 12.5F, 17, 1}, {50, 12.5F, 17, 1}, {80, 14, 24, 8}, {120, 13, 21, 6}, {146, 12.5F, 17, 1},
            {WALK_END, 12.5F, 18, 3}, {240, 11, 33, 16}, {GRAB_END + 4, 6, 27, 20}, {TEAR, 6, 27, 20},
            {TEAR + 18, 14, 25, 9}, {TEAR + 40, 16, 27, 7}, {END, 16, 26.5F, 7}};

    /** Плавная кривая (Эрмит) через ключевые кадры. */
    private static Vector3f curve(float[][] keys, float t) {
        int n = keys.length;
        if (t <= keys[0][0]) return new Vector3f(keys[0][1], keys[0][2], keys[0][3]);
        if (t >= keys[n - 1][0]) return new Vector3f(keys[n - 1][1], keys[n - 1][2], keys[n - 1][3]);
        int i = 0;
        while (t > keys[i + 1][0]) i++;
        float t0 = keys[i][0], t1 = keys[i + 1][0], span = t1 - t0;
        float u = (t - t0) / span, u2 = u * u, u3 = u2 * u;
        float[] out = new float[3];
        for (int c = 1; c <= 3; c++) {
            float p0 = keys[i][c], p1 = keys[i + 1][c];
            float m0 = tangent(keys, i, c) * span, m1 = tangent(keys, i + 1, c) * span;
            out[c - 1] = (2 * u3 - 3 * u2 + 1) * p0 + (u3 - 2 * u2 + u) * m0
                    + (-2 * u3 + 3 * u2) * p1 + (u3 - u2) * m1;
        }
        return new Vector3f(out[0], out[1], out[2]);
    }

    private static float tangent(float[][] k, int i, int c) {
        if (i == 0 || i == k.length - 1) return 0;
        float before = k[i][c] - k[i - 1][c], after = k[i + 1][c] - k[i][c];
        if (before * after <= 0) return 0; // пауза или разворот: без перелёта
        return (k[i + 1][c] - k[i - 1][c]) / (k[i + 1][0] - k[i - 1][0]);
    }

    // ------------------------------------------------------------------ вспомогательное
    private static float deg(float d) {
        return d * (float) Math.PI / 180.0F;
    }

    private static Quaternionf xyz(float x, float y, float z) {
        return new Quaternionf().rotationXYZ(deg(x), deg(y), deg(z));
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private int index(String name) {
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(name)) return i;
        }
        throw new IllegalStateException("нет кости " + name);
    }

    /** Положение точки вращения кости по положению родителя. */
    private void place(int i) {
        int p = parents[i];
        if (p < 0) {
            pos[i].set(pivots[i]);
        } else {
            new Vector3f(pivots[i]).sub(pivots[p]).rotate(rot[p]).add(pos[p], pos[i]);
        }
    }

    /** Кость с обычным поворотом относительно родителя. */
    private void local(int i, Quaternionf q) {
        place(i);
        int p = parents[i];
        if (p < 0) rot[i].set(q);
        else rot[p].mul(q, rot[i]);
    }

    /** Двухзвенная конечность: upper -> lower -> конец в точке target. */
    private void limb(int upper, int lower, Vector3f target, Vector3f pole, float bindPoleZ) {
        place(upper);
        float a = pivots[upper].distance(pivots[lower]);
        int end = -1;
        for (int i = 0; i < names.length && end < 0; i++) {
            if (parents[i] == lower) end = i;
        }
        float b = pivots[lower].distance(pivots[end]);
        Vector3f s = pos[upper];
        Vector3f n = new Vector3f(target).sub(s);
        float len = Math.max(1.0F, Math.min(n.length(), a + b - 0.02F));
        n.normalize();
        Vector3f p = new Vector3f(pole).sub(new Vector3f(n).mul(pole.dot(n))).normalize();
        float x = (a * a - b * b + len * len) / (2 * len);
        float y = (float) Math.sqrt(Math.max(0.0F, a * a - x * x));
        Vector3f joint = new Vector3f(n).mul(x).add(new Vector3f(p).mul(y)).add(s);
        Vector3f tip = new Vector3f(n).mul(len).add(s);
        Vector3f hinge = new Vector3f(p).cross(n).normalize();
        Vector3f bindHinge = new Vector3f(0, 0, bindPoleZ).cross(new Vector3f(0, -1, 0)).normalize();
        aim(new Vector3f(joint).sub(s).normalize(), hinge, bindHinge, rot[upper]);
        place(lower);
        aim(tip.sub(pos[lower]).normalize(), hinge, bindHinge, rot[lower]);
    }

    /** Поворот, переводящий (вниз, ось сустава) из позы покоя в заданные направления. */
    private static void aim(Vector3f dir, Vector3f hinge, Vector3f bindHinge, Quaternionf out) {
        Vector3f down = new Vector3f(0, -1, 0);
        Matrix3f now = new Matrix3f(dir, hinge, new Vector3f(dir).cross(hinge).normalize());
        Matrix3f bind = new Matrix3f(down, bindHinge, new Vector3f(down).cross(bindHinge));
        now.mul(bind.transpose()).getNormalizedRotation(out);
    }

    // ------------------------------------------------------------------ поза
    public void update(float t) {
        float appear = ease(0, APPEAR_END + 6, t);
        float talk = ease(APPEAR_END, APPEAR_END + 20, t) * (1 - ease(WALK_START - 18, WALK_START, t));
        float walk = ease(WALK_START - 6, WALK_START + 8, t) * (1 - ease(WALK_END - 6, WALK_END + 8, t));
        float grab = ease(WALK_END, GRAB_END, t);
        float strain = ease(GRAB_END, TEAR, t) * (1 - ease(TEAR, TEAR + 5, t));
        float tear = ease(TEAR - 1, TEAR + 14, t);
        float show = ease(TEAR + 14, TEAR + 40, t);
        float breath = sin(t * 0.09F);
        float phase = (t - WALK_START) / STEP * (float) Math.PI;

        // корпус
        int root = index("root");
        local(root, new Quaternionf());
        int hips = index("hips");
        local(hips, xyz(0, sin(phase) * 5 * walk, sin(phase) * 2 * walk));
        float drop = 0.8F + walk * (1.8F + 0.5F * (float) Math.cos(phase * 2)) + 0.8F * grab * (1 - tear);
        pos[hips].y -= drop;
        local(index("spine"), xyz(4 * walk + 8 * grab - 14 * tear + 7 * show + breath, -sin(phase) * 4 * walk, 0));
        local(index("chest"), xyz(1.2F * breath + 8 * grab - 9 * tear + 4 * show, -sin(phase) * 5 * walk - 6 * show, 0));
        local(index("neck"), xyz(5 * grab - 6 * tear, 0, 0));
        local(index("head"), xyz(12 * grab - 16 * tear + 14 * show - 4 * talk * sin(t * 0.07F),
                8 * talk * sin(t * 0.045F) - 18 * show, 11 * talk * sin(t * 0.033F + 1) - 7 * show));

        // волосы, галстук, полы пиджака
        float sway = sin(t * 0.11F);
        local(index("hairL"), xyz(3 * sway - 6 * grab, 0, 2 * sway + 10 * tear * (1 - show)));
        local(index("hairR"), xyz(-3 * sway - 6 * grab, 0, -2 * sway - 10 * tear * (1 - show)));
        local(index("hairB"), xyz(3 * sway + 6 * walk + 14 * tear * (1 - show), 0, sin(t * 0.07F) * 3));
        local(index("bangs"), xyz(-2 * sway - 4 * grab, 0, sway));
        local(index("tie"), xyz(-12 * grab * (1 - tear) - 3 * walk * (1 + sin(phase * 2)), 0, 3 * sin(phase) * walk + sway));
        local(index("coatL"), xyz(9 * walk + 7 * walk * sin(phase) + 2 * sway - 5 * grab, 0, 2 * sway));
        local(index("coatR"), xyz(9 * walk - 7 * walk * sin(phase) - 2 * sway - 5 * grab, 0, -2 * sway));
        local(index("coatB"), xyz(14 * walk + 3 * sway + 8 * tear * (1 - show), 0, 0));

        // венец
        local(index("halo"), xyz(-7 * grab + 3 * breath, 0, 0));
        local(index("ring"), xyz(0, 0, 9 * sin(t * 0.035F) + 20 * ease(TEAR, TEAR + 30, t)));
        String[] stars = {"starT", "starL", "starR"};
        for (int k = 0; k < 3; k++) {
            int i = index(stars[k]);
            local(i, xyz(0, 14 * sin(t * 0.06F + k * 2), 8 * sin(t * 0.045F + k)));
            pos[i].y += 0.9F * sin(t * 0.08F + k * 2.1F) + (k == 0 ? 2.0F * tear : 0);
            pos[i].x += (k == 1 ? 1 : k == 2 ? -1 : 0) * 1.6F * tear;
        }

        // крылья: волна бежит от основания к кончику
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            float open = 16 * grab + 16 * tear - 4 * show - 58 * (1 - appear);
            local(index("wing" + s + "1"), xyz(0, side * (12 - 10 * grab + 4 * sin(t * 0.1F)),
                    side * (open + 6 * sin(t * 0.11F))));
            local(index("wing" + s + "2"), xyz(0, side * 6 * sin(t * 0.11F - 0.8F),
                    side * (8 * sin(t * 0.11F - 0.9F) - 35 * (1 - appear))));
            local(index("wing" + s + "3"), xyz(0, side * 7 * sin(t * 0.11F - 1.6F),
                    side * (11 * sin(t * 0.11F - 1.8F) - 30 * (1 - appear) + 6 * tear)));
        }

        // руки
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            float gripping = side > 0 ? ease(232, GRAB_END, t) * (1 - ease(TEAR + 2, TEAR + 22, t))
                    : ease(228, GRAB_END - 2, t);
            Vector3f grip = curve(side > 0 ? LEFT : RIGHT, t);
            grip.z += side * sin(phase) * 6 * walk;
            grip.y += breath * 0.5F * (1 - gripping) + (float) Math.abs(sin(phase)) * 1.2F * walk;
            grip.x += strain * 0.18F * sin(t * 2.1F) * side;

            // ладонью вниз, пальцы вперёд
            Quaternionf hold = new Quaternionf().rotationZ(deg(side * 90)).rotateX(deg(-90));
            Vector3f offset = new Vector3f(-side * 1.2F, -3.0F, 0);
            Vector3f shift = new Vector3f(offset).lerp(new Vector3f(offset).rotate(hold), gripping);
            Vector3f wrist = new Vector3f(grip).sub(shift);

            int arm = index("arm" + s), fore = index("fore" + s), hand = index("hand" + s);
            limb(arm, fore, wrist, new Vector3f(side * 1.0F, -0.35F, -0.8F).normalize(), -1);
            place(hand);
            rot[fore].mul(xyz(0, 0, side * 4 * breath), rot[hand]);
            rot[hand].slerp(hold, gripping);
            if (side < 0) new Vector3f(offset).rotate(rot[hand]).add(pos[hand], headGrip);

            float curl = 12 + 6 * sin(t * 0.13F + side) + 26 * gripping + 26 * talk * Math.max(0, sin(t * 0.09F)) * (side < 0 ? 1 : 0);
            for (int f = 0; f < 4; f++) {
                local(index("f" + s + f + "a"), xyz((1.5F - f) * 5 * gripping, 0, -side * (curl + f * 2)));
                local(index("f" + s + f + "b"), xyz(0, 0, -side * (curl * 0.9F + 4)));
            }
            local(index("th" + s + "a"), xyz(-18 * gripping, 0, -side * curl * 0.5F));
            local(index("th" + s + "b"), xyz(0, 0, -side * curl * 0.6F));
        }

        // ноги: опорная ступня стоит на земле, переносимая идёт по дуге
        float[] foot = {0, 0};          // 0 - левая, 1 - правая (в длинах шага)
        float[] lift = {0, 0};
        float local = (t - WALK_START) / STEP;
        for (int k = 0; k < 7 && local > k; k++) {
            int who = k % 2;
            float land = k >= 5 ? 6 : Math.min(6, body(WALK_START + (k + 1) * STEP) + 0.45F);
            float u = clamp(local - k);
            float e = u * u * (3 - 2 * u);
            if (land - foot[who] > 0.05F) lift[who] = sin(u * (float) Math.PI) * 3.5F;
            foot[who] += (land - foot[who]) * e;
        }
        float stepLength = (FAR - NEAR) / 6 / UNIT;
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            int who = side > 0 ? 0 : 1;
            int thigh = index("thigh" + s), shin = index("shin" + s), end = index("foot" + s);
            Vector3f target = new Vector3f(pivots[end]);
            target.x += side * 0.9F * grab;
            target.z += (foot[who] - body(t)) * stepLength + side * 1.6F * grab;
            target.y += lift[who];
            limb(thigh, shin, target, new Vector3f(side * 0.08F, 0, 1).normalize(), 1);
            place(end);
            rot[end].set(xyz(lift[who] * 6, side * 6, 0));
        }

        // карты кружат и кувыркаются
        for (int k = 0; k < 6; k++) {
            int i = index("card" + k);
            Quaternionf orbit = xyz(0, t * 1.8F + 70 * ease(TEAR, TEAR + 40, t), 0);
            local(i, orbit);
            pos[i].y += 2.5F * sin(t * 0.07F + k * 1.7F) - 16 * grab;   // не заслоняют захват
        }
    }

    // ------------------------------------------------------------------ сидячая поза за столом казино
    /** Ладонь правой руки за цикл в 480 тиков: тасует карты, берёт бокал, пьёт, ставит обратно. */
    private static final float[][] RIGHT_SEAT = {{0, -8.5F, 19.8F, 27}, {480, -8.5F, 19.8F, 27}};

    /** Ножка бокала на столе (центр ножки) и точка хвата в системе кисти: ладонь к ножке, пальцы вперёд. */
    private static final Vector3f STEM_REST = new Vector3f(-22.1F, 23.7F, 27.15F);
    private static final Vector3f STEM_IN_HAND = new Vector3f(1.6F, -5.5F, 0.0F);
    /** Ножка от основания бокала до своей середины. */
    private static final float STEM_MID = 3.6F;
    /** Высота края бокала над серединой ножки. */
    private static final float RIM = 8.4F;
    /** Обходная точка: рука подходит к бокалу сбоку, по дуге, а не напрямик сквозь чашу. */
    private static final Vector3f REACH_ARC = new Vector3f(0.07F, 2.38F, -5.36F);

    /** Очень плавный переход (нулевые скорость и ускорение на концах). */
    private static float sstep(float a, float b, float x) {
        float u = clamp((x - a) / (b - a));
        return u * u * u * (u * (u * 6 - 15) + 10);
    }

    public static final int SEAT_CYCLE = 480;

    /**
     * Демон сидит на троне. lookYaw и lookPitch - куда повернуть голову (в градусах, относительно его лица),
     * bow - поклон (0..1), например после того, как с ним заговорили.
     */
    public void updateSeated(float t, float lookYaw, float lookPitch, float bow) {
        updateSeated(t, lookYaw, lookPitch, bow, 0.0F, 0.0F, 0.0F);
    }

    /**
     * То же, но с эффектами сцен: show - показательное тасование колоды, sulk - злость после проигрыша,
     * flick - бросок карты на стол (0..1).
     */
    public void updateSeated(float t, float lookYaw, float lookPitch, float bow, float show, float sulk, float flick) {
        float cyc = t % SEAT_CYCLE;
        float breath = sin(t * 0.07F);
        // смех начинается, когда бокал уже стоит на столе и рука вернулась
        float laugh = sstep(318, 334, cyc) * (1 - sstep(368, 384, cyc));
        float shake = sin(t * 0.55F) * laugh + sin(t * 2.3F) * sulk * 0.7F;
        // бокал: потянулся -> взял -> поднёс ко рту -> глоток -> поставил обратно
        float approach = sstep(158, 192, cyc) * (1 - sstep(290, 308, cyc));
        float lift = sstep(206, 242, cyc) * (1 - sstep(262, 288, cyc));
        float sip = sstep(240, 250, cyc) * (1 - sstep(252, 264, cyc));
        float closure = sstep(186, 202, cyc) * (1 - sstep(288, 300, cyc));
        float shuffle = (1 - Math.max(approach, bow)) * (1 - show);
        float drinkK = 0.0F;
        Quaternionf drinkRot = null;
        float yaw = Math.max(-60, Math.min(60, lookYaw));
        float pitch = Math.max(-25, Math.min(20, lookPitch));

        local(index("root"), new Quaternionf());
        int hips = index("hips");
        local(hips, xyz(0, 0, 0));
        pos[hips].y -= 12.5F;                       // сел на трон
        local(index("spine"), xyz(9 + 24 * bow + 14 * sulk - 5 * laugh + 3 * lift + breath, yaw * 0.2F, 0));
        local(index("chest"), xyz(2 + 1.2F * breath - 6 * laugh + 1.2F * shake, yaw * 0.25F, 0.8F * shake));
        local(index("neck"), xyz(0, yaw * 0.2F, 0));
        float scan = sin(t * 0.021F) * 10 * (1 - Math.min(1, Math.abs(yaw) / 8.0F));
        local(index("head"), xyz(pitch * 0.7F + 14 * bow + 22 * sulk - 7 * lift - 8 * sip - 12 * laugh,
                yaw * 0.55F + scan, 3 * sin(t * 0.033F) + 1.5F * shake));

        float sway = sin(t * 0.11F);
        local(index("hairL"), xyz(3 * sway, 0, 2 * sway));
        local(index("hairR"), xyz(-3 * sway, 0, -2 * sway));
        local(index("hairB"), xyz(3 * sway - 4 * laugh, 0, sin(t * 0.07F) * 3));
        local(index("bangs"), xyz(-2 * sway - 4 * lift, 0, sway));
        local(index("tie"), xyz(-8 * bow - 4 * laugh, 0, sway));
        local(index("coatL"), xyz(55 + 2 * sway, 0, 2 * sway));     // полы пиджака свисают за троном
        local(index("coatR"), xyz(55 - 2 * sway, 0, -2 * sway));
        local(index("coatB"), xyz(48 + 3 * sway, 0, 0));

        local(index("halo"), xyz(-4 + 3 * breath, 0, 0));
        local(index("ring"), xyz(0, 0, 9 * sin(t * 0.035F) + 8 * laugh));
        String[] stars = {"starT", "starL", "starR"};
        for (int k = 0; k < 3; k++) {
            int i = index(stars[k]);
            local(i, xyz(0, 14 * sin(t * 0.06F + k * 2), 8 * sin(t * 0.045F + k)));
            pos[i].y += 0.9F * sin(t * 0.08F + k * 2.1F) + 2.5F * laugh;
        }
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            float flare = 10 + 10 * laugh + 6 * bow + 20 * sulk + 8 * show;
            local(index("wing" + s + "1"), xyz(0, side * (20 + 4 * sin(t * 0.1F)), side * (flare + 5 * sin(t * 0.11F))));
            local(index("wing" + s + "2"), xyz(0, side * 6 * sin(t * 0.11F - 0.8F), side * 8 * sin(t * 0.11F - 0.9F)));
            local(index("wing" + s + "3"), xyz(0, side * 7 * sin(t * 0.11F - 1.6F), side * 11 * sin(t * 0.11F - 1.8F)));
        }

        // руки: ладони на столе
        Vector3f rightGrip = new Vector3f();
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            Vector3f grip;
            if (side < 0) {
                grip = curve(RIGHT_SEAT, cyc);
                grip.x += 3 * sin(t * 0.11F) * shuffle;
                grip.z += 4 * (float) Math.cos(t * 0.13F) * shuffle;
                grip.y += 0.7F * Math.max(0, sin(t * 0.22F)) * shuffle;
                grip.lerp(new Vector3f(-3, 30, 11), bow);
            } else {
                grip = new Vector3f(8.5F, 19.8F, 27);
                grip.x += 5 * sin(t * 0.12F + 1.3F) * shuffle;
                grip.z += 4 * (float) Math.cos(t * 0.1F) * shuffle;
                grip.y += 0.7F * Math.max(0, sin(t * 0.2F + 2)) * shuffle;
                grip.lerp(new Vector3f(11, 22, 20), bow);
            }
            if (flick > 0.0F && side < 0) grip.lerp(new Vector3f(-2, 21 + 4 * flick, 38), flick);
            if (show > 0.0F) {   // широкие взмахи над столом: карты летят дугой из руки в руку
                float spread = 10 + 5 * sin(t * 0.09F);
                Vector3f target = new Vector3f(side * spread, 31 + 3 * sin(t * 0.18F + side), 22 + 2 * sin(t * 0.11F));
                grip.lerp(target, show);
            }
            if (sulk > 0.0F) grip.lerp(new Vector3f(side * 9, 20.5F + 2 * Math.abs(sin(t * 0.9F)), 25), sulk);   // кулаки бьют по столу
            float gripping = 0.75F;
            Quaternionf hold = new Quaternionf().rotationZ(deg(side * 90)).rotateX(deg(-90));
            Vector3f offset = new Vector3f(-side * 1.2F, -3.0F, 0);
            Vector3f shift = new Vector3f(offset).lerp(new Vector3f(offset).rotate(hold), gripping);
            Vector3f wrist = new Vector3f(grip).sub(shift);
            int arm = index("arm" + s), fore = index("fore" + s), hand = index("hand" + s);
            if (side < 0) {
                // правая рука тянется к бокалу, берёт за ножку и подносит ко рту
                drinkK = approach * (1 - Math.max(Math.max(bow, show), Math.max(sulk, flick)));
                if (drinkK > 0.001F) {
                    int headI = index("head");
                    Vector3f mouth = new Vector3f(0, 46.9F, 4.5F).sub(pivots[headI]).rotate(rot[headI]).add(pos[headI]);
                    float phi = 55 * sstep(0.45F, 1.0F, lift) + 15 * sip;
                    Quaternionf tiltQ = new Quaternionf().rotationX(deg(-phi));
                    // край бокала касается губ: ножка ниже и впереди рта
                    Vector3f stemAtMouth = new Vector3f(mouth).sub(new Vector3f(0, RIM, -1.6F).rotate(tiltQ));
                    Vector3f stem = new Vector3f(STEM_REST).lerp(stemAtMouth, lift);
                    stem.y += 2.5F * sin(lift * (float) Math.PI);
                    drinkRot = new Quaternionf(tiltQ).mul(new Quaternionf().rotationX(deg(-90)));
                    Vector3f wristG = new Vector3f(stem).sub(new Vector3f(STEM_IN_HAND).rotate(drinkRot));
                    // дуга Безье: от стола к бокалу через обходную точку
                    Vector3f via = new Vector3f(wristG).add(REACH_ARC);
                    float back = 1 - drinkK;
                    wrist.mul(back * back).add(via.mul(2 * back * drinkK)).add(wristG.mul(drinkK * drinkK));
                }
            }
            limb(arm, fore, wrist, new Vector3f(side * 1.0F, -0.35F, -0.8F).normalize(), -1);
            place(hand);
            rot[fore].mul(xyz(0, 0, side * 4 * breath), rot[hand]);
            rot[hand].slerp(hold, gripping);
            if (side < 0 && drinkRot != null && drinkK > 0.001F) rot[hand].slerp(drinkRot, drinkK);
            float curl = 14 + 5 * sin(t * 0.13F + side) + 22 * gripping + (side < 0 ? 40 * closure : 0);
            for (int f = 0; f < 4; f++) {
                local(index("f" + s + f + "a"), xyz((1.5F - f) * 4 * gripping, 0, -side * (curl + f * 2)));
                local(index("f" + s + f + "b"), xyz(0, 0, -side * (curl * 0.9F + 4)));
            }
            local(index("th" + s + "a"), xyz(-14 * gripping, 0, -side * curl * 0.5F));
            local(index("th" + s + "b"), xyz(0, 0, -side * curl * 0.6F));
        }

        // ноги: сидит, ступни стоят на помосте, правая иногда отбивает ритм
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            int thigh = index("thigh" + s), shin = index("shin" + s), end = index("foot" + s);
            Vector3f target = new Vector3f(pivots[end]);
            target.x += side * 1.4F;
            target.z += 10.5F;
            if (side < 0) target.y += 1.4F * Math.max(0, sin(t * 0.16F)) * ease(60, 80, cyc) * (1 - ease(140, 160, cyc));
            limb(thigh, shin, target, new Vector3f(side * 0.08F, 0, 1).normalize(), 1);
            place(end);
            rot[end].set(xyz(0, side * 8, 0));
        }

        // карты кружат над столом
        for (int k = 0; k < 6; k++) {
            int i = index("card" + k);
            local(i, xyz(0, t * 1.0F + 40 * laugh * sin(t * 0.3F), 0));
            pos[i].y += 14 + 2.5F * sin(t * 0.07F + k * 1.7F) + 4 * laugh;
        }

        if (show > 0.0F) {
            for (int k = 0; k < 6; k++) {
                int i = index("card" + k);
                float a = (float) (Math.PI * 2 * k / 6);
                Vector3f center = new Vector3f(21 * (float) Math.cos(a), 33 + 5 * sin(k * 2.1F), 21 * (float) Math.sin(a));
                float phase = (t * 0.07F + k / 6.0F) % 1.0F;
                float spread = 10 + 5 * sin(t * 0.09F);
                Vector3f target = new Vector3f((phase * 2 - 1) * -spread, 31 + 10 * sin(phase * (float) Math.PI) + 3 * sin(t * 0.18F), 22 + 2 * sin(phase * 6.28F));
                Quaternionf face = new Quaternionf().rotationY(a - (float) Math.PI / 2).mul(new Quaternionf().rotationX(deg(360 * phase * (k % 2 == 0 ? 1 : -1))));
                Quaternionf mixed = new Quaternionf(rot[i]).slerp(face, show);
                Vector3f offset = new Vector3f(center).sub(pivots[i]).rotate(mixed);
                Vector3f flying = new Vector3f(target).sub(offset);
                rot[i].set(mixed);
                pos[i].lerp(flying, show);
            }
        }

        // бокал: стоит на столе или в правой руке (держится за ножку, наклон повторяет кисть)
        int g = index("glass");
        Vector3f restPos = new Vector3f(STEM_REST).sub(0, STEM_MID, 0);
        // бокал двигается только вместе с рукой, которая его уже взяла, и не тянется к ней навстречу
        float held = cyc >= GLASS_TAKE && cyc < GLASS_PUT ? sstep(0.9F, 1.0F, drinkK) : 0.0F;
        if (held > 0.0F) {
            int rh = index("handR");
            Quaternionf rotG = new Quaternionf(rot[rh]).mul(new Quaternionf().rotationX(deg(-90)).invert());
            Vector3f stemNow = new Vector3f(STEM_IN_HAND).rotate(rot[rh]).add(pos[rh]);
            Vector3f inHand = new Vector3f(stemNow).sub(new Vector3f(0, STEM_MID, 0).rotate(rotG));
            local(g, new Quaternionf().slerp(rotG, held));
            pos[g].set(restPos).lerp(inHand, held);
        } else {
            local(g, new Quaternionf());
            pos[g].set(restPos);
        }
    }

    private static final float GLASS_TAKE = 192;
    private static final float GLASS_PUT = 290;

    // ------------------------------------------------------------------ пинок
    /** Демон стоит, замахивается и бьёт ногой вперёд (t - тиков от начала сцены, удар на 28-м). */
    public void updateKick(float t) {
        float breath = sin(t * 0.09F);
        float wind = ease(12, 24, t) * (1 - ease(24, 28, t));
        float strike = ease(24, 30, t) * (1 - ease(40, 58, t));
        float stance = ease(0, 10, t);

        local(index("root"), new Quaternionf());
        int hips = index("hips");
        local(hips, xyz(0, 0, 0));
        pos[hips].y -= 1.2F + 1.5F * wind;
        local(index("spine"), xyz(-12 * strike + 5 * wind + breath, 0, 0));
        local(index("chest"), xyz(-6 * strike + 1.2F * breath, 0, 0));
        local(index("neck"), xyz(0, 0, 0));
        local(index("head"), xyz(10 * stance - 6 * strike, 0, 0));
        float sway = sin(t * 0.11F);
        local(index("hairL"), xyz(3 * sway + 10 * strike, 0, 2 * sway));
        local(index("hairR"), xyz(-3 * sway + 10 * strike, 0, -2 * sway));
        local(index("hairB"), xyz(3 * sway + 14 * strike, 0, 0));
        local(index("bangs"), xyz(-2 * sway, 0, sway));
        local(index("tie"), xyz(10 * strike - 4 * wind, 0, 0));
        local(index("coatL"), xyz(14 * strike + 2 * sway, 0, 2 * sway));
        local(index("coatR"), xyz(14 * strike - 2 * sway, 0, -2 * sway));
        local(index("coatB"), xyz(20 * strike + 3 * sway, 0, 0));
        local(index("halo"), xyz(-4 * strike, 0, 0));
        local(index("ring"), xyz(0, 0, 9 * sin(t * 0.035F)));
        String[] stars = {"starT", "starL", "starR"};
        for (int k = 0; k < 3; k++) {
            int i = index(stars[k]);
            local(i, xyz(0, 14 * sin(t * 0.06F + k * 2), 8 * sin(t * 0.045F + k)));
        }
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            local(index("wing" + s + "1"), xyz(0, side * 10, side * (6 + 22 * strike + 5 * sin(t * 0.1F))));
            local(index("wing" + s + "2"), xyz(0, side * 6 * sin(t * 0.11F - 0.8F), side * 8 * sin(t * 0.11F - 0.9F)));
            local(index("wing" + s + "3"), xyz(0, side * 7 * sin(t * 0.11F - 1.6F), side * 11 * sin(t * 0.11F - 1.8F)));
            // руки: для баланса разведены в стороны, при ударе назад
            Vector3f grip = new Vector3f(side * (14 + 10 * strike), 24 + 6 * wind + 4 * strike, 4 - 8 * strike);
            int arm = index("arm" + s), fore = index("fore" + s), hand = index("hand" + s);
            limb(arm, fore, grip, new Vector3f(side * 1.0F, -0.35F, -0.8F).normalize(), -1);
            place(hand);
            rot[fore].mul(xyz(0, 0, 0), rot[hand]);
            for (int f = 0; f < 4; f++) {
                local(index("f" + s + f + "a"), xyz(0, 0, -side * 16));
                local(index("f" + s + f + "b"), xyz(0, 0, -side * 18));
            }
            local(index("th" + s + "a"), xyz(0, 0, -side * 10));
            local(index("th" + s + "b"), xyz(0, 0, -side * 12));
        }
        // ноги: левая стоит, правая замахивается назад и бьёт вперёд на уровне пояса
        for (int side = 1; side >= -1; side -= 2) {
            String s = side > 0 ? "L" : "R";
            int thigh = index("thigh" + s), shin = index("shin" + s), end = index("foot" + s);
            Vector3f target = new Vector3f(pivots[end]);
            if (side < 0) {
                target.y += 3 * wind + 21 * strike;
                target.z += -9 * wind + 22 * strike;
            }
            limb(thigh, shin, target, new Vector3f(side * 0.08F, 0, 1).normalize(), 1);
            place(end);
            rot[end].set(xyz(side < 0 ? -30 * strike : 0, side * 6, 0));
        }
        for (int k = 0; k < 6; k++) {
            int i = index("card" + k);
            local(i, xyz(0, t * 1.4F, 0));
            pos[i].y += 2.5F * sin(t * 0.07F + k * 1.7F);
        }
        // бокал остаётся на столе у трона: в этой позе он не рисуется
        local(index("glass"), new Quaternionf());
    }
}
