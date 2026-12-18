package com.example.simine.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.example.simine.GateTimeline.*;

/**
 * Поза адских врат в момент t. Кости не вложены друг в друга: у каждой свой сдвиг,
 * поворот вокруг своей оси и масштаб (в пикселях модели).
 */
public final class GatePose {

    public final String[] names;
    public final Vector3f[] offset;
    public final Quaternionf[] rot;
    public final Vector3f[] scale;

    public GatePose(String[] names) {
        this.names = names;
        offset = new Vector3f[names.length];
        rot = new Quaternionf[names.length];
        scale = new Vector3f[names.length];
        for (int i = 0; i < names.length; i++) {
            offset[i] = new Vector3f();
            rot[i] = new Quaternionf();
            scale[i] = new Vector3f(1, 1, 1);
        }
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

    private void set(String name, float ox, float oy, float oz, Quaternionf q, float sx, float sy, float sz) {
        int i = index(name);
        offset[i].set(ox, oy, oz);
        rot[i].set(q);
        scale[i].set(Math.max(sx, 0.001F), Math.max(sy, 0.001F), Math.max(sz, 0.001F));
    }

    private static Quaternionf deg(float x, float y, float z) {
        float r = (float) Math.PI / 180.0F;
        return new Quaternionf().rotationXYZ(x * r, y * r, z * r);
    }

    /** t - тик с появления, closeAt - тик, когда врата начинают закрываться (очень большой, если никогда). */
    public void update(float t, float closeAt) {
        Quaternionf none = new Quaternionf();

        // руны на земле
        float ringA = ease(0, 30, t) * (1 - ease(closeAt + 40, closeAt + 70, t));
        float ringB = ease(8, 36, t) * (1 - ease(closeAt + 35, closeAt + 65, t));
        set("ringA", 0, 0, 0, deg(0, t * 2.2F + (1 - ringA) * 180, 0), ringA, 1, ringA);
        set("ringB", 0, 0, 0, deg(0, -t * 3.4F, 0), ringB, 1, ringB);

        // колонны вырастают из земли и уходят обратно
        float rise = back(15, 45, t);
        float sink = ease(closeAt + 30, closeAt + 70, t);
        float shake = rise > 0.0F && rise < 0.99F ? sin(t * 3.1F) * 0.7F : 0.0F;
        float pillarY = -52 * (1 - rise) - 52 * sink;
        for (String side : new String[]{"L", "R"}) {
            int sg = side.equals("L") ? -1 : 1;
            set("pillar" + side, shake * sg, pillarY, 0, none, 1, 1, 1);

            // арка слетается к колоннам сверху и снаружи
            float arch = ease(38, 68, t) * (1 - ease(closeAt + 10, closeAt + 45, t));
            set("arch" + side, sg * 30 * (1 - arch), 16 * (1 - arch) - 52 * sink, 0,
                    deg(0, 0, sg * (1 - arch) * 28), Math.min(1, arch * 1.5F), Math.min(1, arch * 1.5F), Math.min(1, arch * 1.5F));

            // рога вырастают
            float horn = back(62, 90, t) * (1 - ease(closeAt, closeAt + 30, t));
            float hs = Math.max(0, horn);
            set("horn" + side, 0, -52 * sink, 0, deg(0, 0, sin(t * 0.05F + sg) * 2.0F * Math.min(1, hs)),
                    0.4F + 0.6F * hs, hs, 0.4F + 0.6F * hs);

            // створки: распахиваются наружу с лёгким перелётом
            float door = 100 * back(104, 140, t) * (1 - ease(closeAt + 8, closeAt + 40, t));
            float doorVis = Math.min(1, Math.max(0, rise) * 3) * (1 - ease(closeAt + 40, closeAt + 60, t));
            set("door" + side, 0, pillarY, 0, deg(0, -sg * door, 0), doorVis, doorVis, doorVis);
        }

        // замковый камень падает сверху и встаёт на место
        float crown = back(52, 76, t);
        float crownVis = Math.min(1, Math.max(0, crown) * 4) * (1 - ease(closeAt + 30, closeAt + 48, t));
        float crownY = 44 * (1 - crown) - 52 * sink;
        set("crown", 0, crownY, 0, none, crownVis, crownVis, crownVis);

        // глаз открывается, потом дрожит живыми веками-ресничками яблока
        float open = ease(86, 104, t) * (1 - ease(closeAt, closeAt + 14, t));
        float flutter = open > 0.95F ? 1 + 0.05F * sin(t * 0.35F) : open;
        float drift = sin(t * 0.07F) * 0.8F * open;
        set("ball", 0, crownY, 0, none, crownVis, crownVis * (0.15F + 0.85F * open), crownVis);
        set("iris", drift, crownY, 0, none, crownVis * Math.min(1, open * 1.1F), crownVis * flutter * open, crownVis);
        set("pupil", drift, crownY, 0, none, crownVis * (1 + 0.5F * (1 - open)), crownVis * flutter * open, crownVis);

        // кристаллы: выскакивают и пульсируют
        String[] shards = {"shardA", "shardB", "shardC", "shardD"};
        float shard = back(70, 92, t) * (1 - ease(closeAt + 20, closeAt + 45, t));
        for (int k = 0; k < 4; k++) {
            float pulse = shard > 0.95F ? 1 + 0.06F * sin(t * 0.2F + k * 1.7F) : Math.max(0, shard);
            set(shards[k], 0, 0, 0, none, Math.max(0, shard), pulse, Math.max(0, shard));
        }

        // вихрь: раскручивается и схлопывается; растягиваем по высоте после вращения
        float portal = ease(112, 150, t) * (1 - ease(closeAt, closeAt + 26, t));
        float sx = portal;
        float sy = 1.5F * portal;
        set("portal0", 0, 0, 0, deg(0, 0, t * 0.6F), sx, sy, 1);
        set("portal1", 0, 0, 0, deg(0, 0, t * 5.0F + (1 - portal) * 300), sx, sy, 1);
        set("portal2", 0, 0, 0, deg(0, 0, -t * 7.5F), sx, sy, 1);
        float core = (0.8F + 0.25F * sin(t * 0.3F)) * portal;
        set("core", 0, 0, 0, none, core, 1.5F * core, 1);
    }
}
