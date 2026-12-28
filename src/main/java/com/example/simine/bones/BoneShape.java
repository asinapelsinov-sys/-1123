package com.example.simine.bones;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Формы костей богов. Одни и те же отрезки используются и для картинки, и для коллизии. */
public final class BoneShape {

    public static final int FEMUR = 0, RIB = 1, SKULL = 2, VERTEBRA = 3;

    /** Сужающийся отрезок кости: от a (радиус ra) до b (радиус rb). dark - глазницы. */
    public record Part(Vec3 a, Vec3 b, double ra, double rb, boolean dark) { }

    private BoneShape() {}

    private static void add(List<Part> list, double ax, double ay, double az, double bx, double by, double bz,
                            double ra, double rb) {
        list.add(new Part(new Vec3(ax, ay, az), new Vec3(bx, by, bz), ra, rb, false));
    }

    public static List<Part> parts(int kind) {
        List<Part> p = new ArrayList<>();
        if (kind == FEMUR) {
            add(p, -6, 0, 0, 0, 0, 0, 1.25, 0.9);
            add(p, 0, 0, 0, 6, 0, 0, 0.9, 1.3);
            add(p, -6, 0, 0, -7.2, 0.3, 0.9, 1.3, 1.45);
            add(p, -6, 0, 0, -7.3, -0.1, -0.9, 1.3, 1.35);
            add(p, 6, 0, 0, 7.3, 0.3, 0.8, 1.35, 1.7);
            add(p, 6, 0, 0, 7.1, 0, -0.9, 1.35, 1.4);
        } else if (kind == RIB) {
            int steps = 14;
            for (int i = 0; i < steps; i++) {
                double t0 = i / (double) steps, t1 = (i + 1) / (double) steps;
                double s0 = Math.sin(Math.PI * t0), s1 = Math.sin(Math.PI * t1);
                add(p, -9 + 18 * t0, 3 * s0, 2.5 * s0, -9 + 18 * t1, 3 * s1, 2.5 * s1,
                        0.45 + 0.75 * s0, 0.45 + 0.75 * s1);
            }
        } else if (kind == SKULL) {
            add(p, -0.6, 0, 0, 0.8, 0, 0, 2.7, 2.6);
            add(p, 2.0, -0.7, 0, 3.2, -1.0, 0, 1.6, 1.15);
            for (int side = -1; side <= 1; side += 2) {
                add(p, 0.2, -1.8, side * 1.6, 3.6, -2.5, side * 0.7, 0.65, 0.55);   // челюсть
                add(p, 0, 1.9, side * 1.7, -1.4, 3.8, side * 2.9, 0.8, 0.55);       // рога
                add(p, -1.4, 3.8, side * 2.9, -3.6, 4.7, side * 3.0, 0.55, 0.12);
                Vec3 eye = new Vec3(3.0, 0.3, side * 1.1);
                p.add(new Part(eye, eye, 0.72, 0.72, true));
            }
        } else {
            add(p, -1, 0, 0, 1, 0, 0, 1.7, 1.7);
            add(p, 0, 0.5, 0, -0.9, 3.4, 0, 0.85, 0.3);
            add(p, 0, 0, 0, 0, 0.7, 3.4, 0.85, 0.35);
            add(p, 0, 0, 0, 0, 0.7, -3.4, 0.85, 0.35);
        }
        return p;
    }

    /** Локальная точка -> смещение от центра кости: крен вокруг X, наклон вокруг Z, поворот вокруг Y. */
    public static Vec3 rotate(Vec3 v, double yaw, double tilt, double roll) {
        double y = v.y * Math.cos(roll) - v.z * Math.sin(roll);
        double z = v.y * Math.sin(roll) + v.z * Math.cos(roll);
        double x = v.x * Math.cos(tilt) - y * Math.sin(tilt);
        y = v.x * Math.sin(tilt) + y * Math.cos(tilt);
        return new Vec3(x * Math.cos(yaw) - z * Math.sin(yaw), y, x * Math.sin(yaw) + z * Math.cos(yaw));
    }

    public static List<Part> placed(int kind, double yaw, double tilt) {
        List<Part> out = new ArrayList<>();
        for (Part p : parts(kind)) {
            out.add(new Part(rotate(p.a(), yaw, tilt, 0), rotate(p.b(), yaw, tilt, 0), p.ra(), p.rb(), p.dark()));
        }
        return out;
    }

    public static boolean contains(List<Part> parts, double x, double y, double z) {
        for (Part p : parts) {
            double dx = p.b().x - p.a().x, dy = p.b().y - p.a().y, dz = p.b().z - p.a().z;
            double len = dx * dx + dy * dy + dz * dz;
            double t = len < 1.0E-6 ? 0 : ((x - p.a().x) * dx + (y - p.a().y) * dy + (z - p.a().z) * dz) / len;
            t = Math.max(0, Math.min(1, t));
            double ex = x - p.a().x - dx * t, ey = y - p.a().y - dy * t, ez = z - p.a().z - dz * t;
            double r = p.ra() + (p.rb() - p.ra()) * t;
            if (ex * ex + ey * ey + ez * ez <= r * r) return true;
        }
        return false;
    }
}
