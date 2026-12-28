package com.example.simine.bones;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Кости из кубиков, как ванильные окаменелости. Одни и те же кубики дают и картинку, и коллизию. */
public final class BoneShape {

    public static final int FEMUR = 0, RIB = 1, SKULL = 2, VERTEBRA = 3;
    public static final int BONE = 0, DARK = 1, GLOW = 2;

    /** Кубик: центр, половины размеров (в блоках) и материал. */
    public record Box(double x, double y, double z, double hx, double hy, double hz, int look) { }

    private BoneShape() {}

    private static void add(List<Box> list, double x, double y, double z, double hx, double hy, double hz) {
        list.add(new Box(x, y, z, hx, hy, hz, BONE));
    }

    public static List<Box> boxes(int kind) {
        List<Box> b = new ArrayList<>();
        if (kind == FEMUR) {
            add(b, 0, 0, 0, 6, 0.75, 0.75);
            for (int end = -1; end <= 1; end += 2) {
                add(b, end * 5.5, 0, 0, 0.5, 1, 1.25);
                add(b, end * 7, 0, 0.9, 1, 1, 0.75);
                add(b, end * 7, 0, -0.9, 1, 1, 0.75);
            }
        } else if (kind == RIB) {
            double[] heights = {0, 0.5, 1, 1.5, 2, 2.5, 3, 2.5, 2, 1.5, 1, 0.5, 0};
            for (int i = 0; i < heights.length; i++) {
                double wide = i < 2 || i > 10 ? 0.5 : 0.75;   // концы тоньше
                add(b, (i - 6) * 1.5, heights[i], 0, 0.75, 0.6, wide);
            }
        } else if (kind == SKULL) {
            add(b, 0, 0, 0, 2.25, 2, 2.25);
            add(b, 2.5, 1.25, 0, 0.25, 0.375, 2.25);       // надбровье
            add(b, 3.125, -0.75, 0, 0.875, 1, 1.25);       // морда
            add(b, 3.9, -2.5, 0, 0.375, 0.375, 1.75);      // подбородок
            for (int side = -1; side <= 1; side += 2) {
                add(b, 2, -2.5, side * 1.4, 1.875, 0.375, 0.375);
                add(b, 0, 2.5, side * 1.75, 0.5, 0.5, 0.5);        // рога
                add(b, -0.75, 3.25, side * 2.5, 0.5, 0.5, 0.5);
                add(b, -1.75, 3.75, side * 3, 0.75, 0.375, 0.375);
                add(b, -2.75, 4.375, side * 3, 0.375, 0.375, 0.375);
                b.add(new Box(2.27, 0.25, side * 1.1, 0.05, 0.625, 0.625, DARK));    // глазницы
                b.add(new Box(2.34, 0.25, side * 1.1, 0.05, 0.19, 0.19, GLOW));
            }
            for (int tooth = -3; tooth <= 3; tooth += 2) {
                add(b, 3.75, -1.95, tooth * 0.3, 0.19, 0.25, 0.19);
            }
            b.add(new Box(4.02, -0.6, 0, 0.03, 0.375, 0.25, DARK));
        } else {
            add(b, 0, 0, 0, 1, 1.5, 1.5);
            add(b, -0.25, 2.25, 0, 0.5, 0.875, 0.375);
            add(b, -0.625, 3.375, 0, 0.375, 0.375, 0.375);
            for (int side = -1; side <= 1; side += 2) {
                add(b, 0, 0.25, side * 2.25, 0.5, 0.5, 0.875);
                add(b, 0, 0.75, side * 3.25, 0.375, 0.375, 0.375);
            }
        }
        return b;
    }

    /** Локальная точка -> смещение от центра кости: крен вокруг X, наклон вокруг Z, поворот вокруг Y. */
    public static Vec3 rotate(Vec3 v, double yaw, double tilt, double roll) {
        double y = v.y * Math.cos(roll) - v.z * Math.sin(roll);
        double z = v.y * Math.sin(roll) + v.z * Math.cos(roll);
        double x = v.x * Math.cos(tilt) - y * Math.sin(tilt);
        y = v.x * Math.sin(tilt) + y * Math.cos(tilt);
        return new Vec3(x * Math.cos(yaw) - z * Math.sin(yaw), y, x * Math.sin(yaw) + z * Math.cos(yaw));
    }

    /** Все углы всех кубиков уже повёрнутой кости - чтобы найти её границы. */
    public static List<Vec3> corners(int kind, double yaw, double tilt) {
        List<Vec3> out = new ArrayList<>();
        for (Box b : boxes(kind)) {
            for (int i = 0; i < 8; i++) {
                out.add(rotate(new Vec3(b.x() + ((i & 1) == 0 ? -b.hx() : b.hx()),
                        b.y() + ((i & 2) == 0 ? -b.hy() : b.hy()),
                        b.z() + ((i & 4) == 0 ? -b.hz() : b.hz())), yaw, tilt, 0));
            }
        }
        return out;
    }

    /** Точка задана относительно центра повёрнутой кости. */
    public static boolean contains(List<Box> boxes, double yaw, double tilt, double px, double py, double pz) {
        double x = px * Math.cos(yaw) + pz * Math.sin(yaw);
        double z = -px * Math.sin(yaw) + pz * Math.cos(yaw);
        double lx = x * Math.cos(tilt) + py * Math.sin(tilt);
        double ly = -x * Math.sin(tilt) + py * Math.cos(tilt);
        for (Box b : boxes) {
            if (Math.abs(lx - b.x()) <= b.hx() && Math.abs(ly - b.y()) <= b.hy() && Math.abs(z - b.z()) <= b.hz()) {
                return true;
            }
        }
        return false;
    }
}
