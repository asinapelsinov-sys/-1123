package com.example.simine.bones;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Кости из кубиков, как ванильные окаменелости. Одни и те же кубики дают и картинку, и коллизию. */
public final class BoneShape {

    public static final int FEMUR = 0, RIB = 1, SKULL = 2, VERTEBRA = 3;
    public static final int BONE = 0, DARK = 1, GLOW = 2, OLD = 3, MARROW = 4;

    /** Кубик: центр, половины размеров (в блоках) и материал. */
    public record Box(double x, double y, double z, double hx, double hy, double hz, int look) { }

    private BoneShape() {}

    private static void add(List<Box> list, double x, double y, double z, double hx, double hy, double hz) {
        list.add(new Box(x, y, z, hx, hy, hz, BONE));
    }

    private static void add(List<Box> list, int look, double x, double y, double z, double hx, double hy, double hz) {
        list.add(new Box(x, y, z, hx, hy, hz, look));
    }

    public static List<Box> boxes(int kind) {
        List<Box> b = new ArrayList<>();
        if (kind == FEMUR) {
            add(b, 0, 0, 0, 2.5, 0.625, 0.625);                        // тонкая середина
            add(b, OLD, 0, 0.69, 0, 3.5, 0.12, 0.2);                   // гребень
            for (int end = -1; end <= 1; end += 2) {
                add(b, end * 3.5, 0, 0, 1.0, 0.75, 0.75);
                add(b, end * 5.0, 0, 0, 0.5, 0.94, 0.94);
                add(b, OLD, end * 5.75, 0, 0, 0.25, 1.06, 1.3);        // хрящевой воротник
                for (int side = -1; side <= 1; side += 2) {
                    add(b, end * 7, 0, side * 0.9, 1, 1, 0.75);        // мыщелки
                    add(b, end * 7, 1.13, side * 0.9, 0.625, 0.19, 0.5);
                    add(b, end * 7, -1.13, side * 0.9, 0.625, 0.19, 0.5);
                    add(b, MARROW, end * 8.06, 0, side * 0.9, 0.08, 0.625, 0.44);
                    add(b, GLOW, end * 2.2, 0.1, side * 0.66, 0.5, 0.06, 0.04);
                    add(b, GLOW, end * 2.9, 0.3, side * 0.79, 0.25, 0.06, 0.04);
                }
            }
        } else if (kind == RIB) {
            double[] heights = {0, 0.5, 1, 1.5, 2, 2.5, 3, 2.5, 2, 1.5, 1, 0.5, 0};
            for (int i = 0; i < heights.length; i++) {
                double wide = i < 2 || i > 10 ? 0.5 : 0.75;   // концы тоньше
                double x = (i - 6) * 1.5;
                add(b, x, heights[i], 0, 0.75, 0.6, wide);
                add(b, OLD, x, heights[i] - 0.66, 0, 0.5, 0.14, wide * 0.5);
                if (i % 2 == 1) add(b, OLD, x, heights[i], 0, 0.2, 0.67, wide + 0.12);   // годовые кольца
                if (i % 3 == 0) add(b, GLOW, x, heights[i] + 0.63, 0, 0.3, 0.04, 0.08);
            }
            for (int end = -1; end <= 1; end += 2) {
                add(b, MARROW, end * 10.0, 0, 0, 0.31, 0.45, 0.38);
                add(b, OLD, end * 9.6, -0.1, 0, 0.3, 0.7, 0.62);
            }
        } else if (kind == SKULL) {
            add(b, 0, 0, 0, 2.25, 2, 2.25);
            add(b, -0.25, 2.12, 0, 1.75, 0.19, 1.75);                  // купол
            add(b, -2.37, 0, 0, 0.19, 1.5, 1.75);                      // затылок
            add(b, OLD, -0.1, 2.38, 0, 1.6, 0.14, 0.2);                // шов по темени
            add(b, 2.5, 1.25, 0, 0.3, 0.375, 2.4);                     // надбровье
            add(b, 3.125, -0.75, 0, 0.875, 1, 1.25);                   // морда
            add(b, OLD, 3.5, 0.34, 0, 0.5, 0.12, 0.4);                 // переносица
            add(b, 3.9, -2.5, 0, 0.375, 0.375, 1.75);                  // подбородок
            add(b, GLOW, 2.3, 1.85, 0, 0.06, 0.12, 0.6);               // руна на лбу
            add(b, GLOW, 2.3, 1.85, 0, 0.07, 0.35, 0.12);
            for (int side = -1; side <= 1; side += 2) {
                add(b, 2, -2.5, side * 1.4, 1.875, 0.375, 0.375);      // челюсть
                add(b, -0.2, -2.0, side * 1.7, 0.45, 0.8, 0.3);
                add(b, OLD, 2.1, -0.9, side * 1.9, 0.5, 0.31, 0.5);    // скулы
                add(b, OLD, 0, 0.3, side * 2.34, 1.0, 0.9, 0.12);      // висок
                add(b, 0, 2.5, side * 1.75, 0.55, 0.55, 0.55);         // рога
                add(b, -0.75, 3.25, side * 2.5, 0.5, 0.5, 0.5);
                add(b, OLD, -1.75, 3.75, side * 3, 0.75, 0.375, 0.375);
                add(b, OLD, -2.75, 4.375, side * 3, 0.375, 0.375, 0.375);
                add(b, OLD, -3.25, 5.0, side * 3, 0.19, 0.31, 0.19);
                add(b, -1.0, 4.4, side * 2.6, 0.22, 0.65, 0.22);       // отросток рога
                add(b, DARK, 2.27, 0.25, side * 1.1, 0.05, 0.625, 0.625);
                add(b, GLOW, 2.34, 0.25, side * 1.1, 0.05, 0.19, 0.19);
                add(b, 4.05, -1.95, side * 1.05, 0.16, 0.56, 0.16);    // клыки
            }
            for (int tooth = -3; tooth <= 3; tooth += 2) {
                add(b, 3.75, -1.95, tooth * 0.22, 0.17, 0.25, 0.17);   // верхние
                add(b, 3.95, -1.98, tooth * 0.33, 0.12, 0.18, 0.12);   // нижние
            }
            add(b, DARK, 4.02, -0.6, 0.18, 0.03, 0.375, 0.1);
            add(b, DARK, 4.02, -0.6, -0.18, 0.03, 0.375, 0.1);
        } else {
            add(b, 0, 0, 0, 0.875, 1.375, 1.375);
            for (int end = -1; end <= 1; end += 2) {
                add(b, OLD, end * 1.0, 0, 0, 0.19, 1.6, 1.6);          // диски
                add(b, MARROW, end * 1.22, 0, 0, 0.05, 0.9, 0.9);
            }
            add(b, -0.25, 2.25, 0, 0.5, 0.875, 0.375);
            add(b, OLD, -0.625, 3.375, 0, 0.375, 0.375, 0.375);
            add(b, GLOW, 0.29, 2.25, 0, 0.05, 0.5, 0.08);
            for (int side = -1; side <= 1; side += 2) {
                add(b, 0, 0.25, side * 2.25, 0.5, 0.5, 0.875);
                add(b, OLD, 0, 0.75, side * 3.25, 0.375, 0.375, 0.375);
                add(b, 0, -1.0, side * 1.75, 0.375, 0.31, 0.5);
                add(b, GLOW, 0.3, 0.8, side * 1.42, 0.3, 0.08, 0.05);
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
