package com.example.simine.client;

import com.example.simine.GateTimeline;
import com.example.simine.HellGate;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Частицы Адских врат: розовые, фиолетовые и красные искры. */
public class GateClient {

    private static final Vector3f PINK = new Vector3f(1.0F, 0.42F, 0.8F);
    private static final Vector3f VIOLET = new Vector3f(0.7F, 0.38F, 1.0F);
    private static final Vector3f RED = new Vector3f(1.0F, 0.18F, 0.34F);

    public static void init() {
        HellGate.clientTicker = GateClient::tick;
    }

    private static Vector3f color(int k) {
        return k % 3 == 0 ? PINK : k % 3 == 1 ? VIOLET : RED;
    }

    private static void tick(HellGate gate) {
        Level level = gate.level();
        RandomSource random = level.random;
        int t = gate.tickCount;
        int close = gate.closeAt();
        Vec3 f = gate.front();
        Vec3 side = new Vec3(f.z, 0.0, -f.x);
        Vec3 base = gate.position();

        // руна на земле: искры по окружности
        if (t < close + 60) {
            float grow = GateTimeline.ease(0, 30, t) * (1.0F - GateTimeline.ease(close + 40, close + 70, t));
            for (int i = 0; i < 2; i++) {
                double a = random.nextDouble() * Math.PI * 2;
                double r = 2.6 * grow * (0.4 + random.nextDouble() * 0.6);
                level.addParticle(new DustParticleOptions(color(random.nextInt(3)), 1.0F),
                        base.x + Math.cos(a) * r, base.y + 0.1, base.z + Math.sin(a) * r, 0.0, 0.03, 0.0);
            }
        }
        // колонны вырастают: пыль и дым у оснований
        if (t >= 15 && t <= 48) {
            for (int s = -1; s <= 1; s += 2) {
                Vec3 p = base.add(side.scale(s * 1.25));
                level.addParticle(ParticleTypes.LARGE_SMOKE, p.x + random.nextGaussian() * 0.3, base.y + 0.2,
                        p.z + random.nextGaussian() * 0.3, 0.0, 0.05, 0.0);
            }
        }
        // открытые врата: искры вращаются вокруг проёма и тянутся внутрь
        float open = GateTimeline.ease(112, 150, t) * (1.0F - GateTimeline.ease(close, close + 26, t));
        if (open > 0.1F) {
            for (int i = 0; i < 3; i++) {
                double a = t * 0.22 + i * Math.PI * 2 / 3 + random.nextDouble() * 0.3;
                Vec3 p = base.add(side.scale(Math.cos(a) * 1.05 * open)).add(f.scale(0.05)).add(0.0, 1.55 + Math.sin(a) * 1.5 * open, 0.0);
                Vec3 in = base.add(0.0, 1.55, 0.0).subtract(p).scale(0.03);
                level.addParticle(new DustParticleOptions(color(t + i), 0.9F), p.x, p.y, p.z, in.x, in.y, in.z);
            }
            if (t % 3 == 0) {
                Vec3 p = base.add(side.scale((random.nextDouble() - 0.5) * 1.6)).add(0.0, 0.4 + random.nextDouble() * 2.4, 0.0);
                level.addParticle(ParticleTypes.REVERSE_PORTAL, p.x, p.y, p.z, f.x * 0.1, 0.0, f.z * 0.1);
            }
        }
        // открывается глаз и створки: короткая вспышка
        if (t >= 104 && t <= 112) {
            for (int i = 0; i < 6; i++) {
                level.addParticle(new DustParticleOptions(RED, 1.3F), base.x + side.x * (random.nextDouble() - 0.5) * 2.0,
                        base.y + 1.5 + random.nextDouble() * 1.5, base.z + side.z * (random.nextDouble() - 0.5) * 2.0,
                        0.0, 0.05, 0.0);
            }
        }
    }
}
