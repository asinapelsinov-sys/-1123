package com.example.simine.client;

import com.example.simine.boss.TimeEaterEntity;
import net.minecraft.util.Mth;

/** Пожиратель Времени: ходьба, дыхание и отдельная анимация на каждую атаку, выход из земли и смерть. */
public class TimeEaterModel extends RigModel<TimeEaterEntity> {

    TimeEaterModel() {
        super("/assets/simine/time_eater_model.txt", 1.7F, 0.0F);
    }

    /** 0..1 плавно между тиками a и b. */
    private static float ease(float t, float a, float b) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return k * k * (3 - 2 * k);
    }

    @Override
    protected void animate(TimeEaterEntity e, float amount, float age, float headYaw, float headPitch) {
        float partial = age - e.tickCount;
        float breath = Mth.sin(age * 0.07F);
        float walk = e.walkAnimation.position(partial) * 0.55F;
        float stride = Math.min(1.0F, e.walkAnimation.speed(partial)) * 0.75F;

        float bodyY = breath * 0.35F, bodyPitch = 0, bodyRoll = 0, head = breath * 0.03F, headTurn = 0;
        float jaw = 0.08F + Math.max(0, Mth.sin(age * 0.11F)) * 0.1F;
        float[] leg = new float[4];    // передняя левая, передняя правая, задняя левая, задняя правая
        float[] bend = new float[4];
        float[] spread = new float[4];

        for (int i = 0; i < 4; i++) {
            float phase = walk + (i == 0 || i == 3 ? 0.0F : Mth.PI);
            leg[i] = Mth.sin(phase) * stride;
            bend[i] = Math.max(0, Mth.cos(phase)) * stride * 0.8F;
        }
        bodyY += Math.abs(Mth.sin(walk)) * stride * 1.6F;
        bodyRoll += Mth.sin(walk) * stride * 0.06F;

        int state = e.state();
        float s = e.stateAge(partial);
        if (state == TimeEaterEntity.EMERGE) {
            float up = ease(s, 30, 145);
            bodyY += -46.0F * (1 - up);
            bodyRoll += Mth.sin(s * 0.5F) * 0.12F * (1 - ease(s, 120, 150));
            for (int i = 0; i < 2; i++) {   // выгребается передними лапами
                leg[i] = Mth.sin(s * 0.22F + i * Mth.PI) * 1.0F * (1 - ease(s, 130, 155)) - 0.5F * (1 - up);
            }
            float roar = ease(s, 148, 156) * (1 - ease(s, 184, 198));
            jaw += roar * (0.85F + Mth.sin(s * 2.0F) * 0.08F);
            head -= roar * 0.45F;
            bodyPitch -= roar * 0.22F;
        } else if (state == TimeEaterEntity.DYING) {
            float fall = ease(s, 0, 60), rise = ease(s, 95, 150);
            float shake = Mth.sin(s * 2.3F) * 0.07F * (1 - rise * 0.5F);
            bodyRoll += shake;
            headTurn += Mth.sin(s * 0.35F) * 0.6F * (1 - rise);
            bodyY += -5.0F * fall + rise * 22.0F;
            jaw += 0.9F * ease(s, 10, 30);
            head -= 0.5F * rise;
            for (int i = 0; i < 4; i++) {
                spread[i] = 0.5F * fall * (1 - rise);
                bend[i] += 0.6F * fall;
                leg[i] += rise * Mth.sin(s * 0.6F + i) * 0.7F;
            }
        } else {
            float t = e.attackAge(partial);
            switch (e.attack()) {
                case TimeEaterEntity.DASH -> {
                    float wind = ease(t, 0, 14) * (1 - ease(t, 19, 22));
                    float run = ease(t, 19, 22) * (1 - ease(t, 36, 44));
                    bodyY -= 4.0F * wind;
                    bodyPitch += 0.18F * wind - 0.1F * run;
                    head += 0.3F * wind - 0.1F * run;
                    jaw += 0.7F * run + 0.25F * wind;
                    for (int i = 0; i < 4; i++) {
                        bend[i] += 0.8F * wind;
                        leg[i] = leg[i] * (1 - run) + Mth.sin(t * 1.1F + (i < 2 ? 0 : Mth.PI)) * 1.0F * run;
                    }
                    leg[1] += Mth.sin(t * 1.3F) * 0.4F * wind;   // роет землю лапой
                }
                case TimeEaterEntity.SWIPE -> {
                    float raise = ease(t, 0, 10) * (1 - ease(t, 11, 14));
                    float swing = ease(t, 11, 14) * (1 - ease(t, 18, 25));
                    bodyRoll += 0.2F * raise - 0.16F * swing;
                    headTurn += 0.3F * raise - 0.35F * swing;
                    leg[1] = -1.9F * raise - 0.6F * swing;
                    spread[1] = 1.0F * raise - 0.7F * swing;
                    bend[1] = 0.9F * raise;
                    jaw += 0.4F * swing;
                }
                case TimeEaterEntity.BITE -> {
                    float open = ease(t, 0, 13) * (1 - ease(t, 17, 19));
                    float snap = ease(t, 17, 19) * (1 - ease(t, 24, 33));
                    head += -0.45F * open + 0.35F * snap;
                    bodyPitch += -0.16F * open + 0.14F * snap;
                    jaw += 1.0F * open - 0.08F * snap;
                    bodyY += 2.5F * open - 2.0F * snap;
                }
                case TimeEaterEntity.BEAM -> {
                    float charge = ease(t, 0, 26) * (1 - ease(t, 66, 73));
                    jaw += 0.95F * charge + (t > 30 && t < 66 ? Mth.sin(t * 2.4F) * 0.06F : 0);
                    head += headPitch * Mth.DEG_TO_RAD * 0.3F + e.beamPitch() * Mth.DEG_TO_RAD * charge * 0.6F;
                    bodyY -= 2.5F * charge;
                    for (int i = 0; i < 4; i++) {
                        spread[i] = 0.3F * charge;
                        bend[i] += 0.35F * charge;
                    }
                }
                case TimeEaterEntity.CLONES -> {
                    float up = ease(t, 0, 16) * (1 - ease(t, 30, 39));
                    bodyPitch -= 0.45F * up;
                    head -= 0.3F * up;
                    jaw += 0.6F * up + Mth.sin(t * 1.7F) * 0.1F * up;
                    leg[0] -= 1.3F * up + Mth.sin(t * 0.8F) * 0.3F * up;
                    leg[1] -= 1.3F * up - Mth.sin(t * 0.8F) * 0.3F * up;
                }
                case TimeEaterEntity.LEAP -> {
                    float crouch = ease(t, 0, 12) * (1 - ease(t, 13, 16));
                    float air = ease(t, 13, 17) * (1 - ease(t, 54, 57));
                    float land = ease(t, 54, 57) * (1 - ease(t, 66, 78));
                    bodyY -= 5.0F * crouch + 5.5F * land;
                    bodyPitch += air * (t < 30 ? -0.3F : 0.4F);
                    jaw += 0.5F * air + 0.3F * land;
                    for (int i = 0; i < 4; i++) {
                        bend[i] += 0.9F * crouch + 0.8F * land;
                        leg[i] += air * (i < 2 ? -1.0F : 1.0F);
                        spread[i] += 0.55F * land;
                    }
                }
                case TimeEaterEntity.FIRE -> {
                    float on = ease(t, 0, 14) * (1 - ease(t, 76, 89));
                    bodyPitch -= 0.2F * on;
                    head += (-0.55F + Mth.sin(t * 0.25F) * 0.1F) * on;
                    headTurn += Mth.sin(t * 0.18F) * 0.45F * on;
                    jaw += (0.8F + Mth.sin(t * 1.5F) * 0.12F) * on;
                    leg[0] += Math.max(0, Mth.sin(t * 0.45F)) * -0.8F * on;
                    leg[1] += Math.max(0, -Mth.sin(t * 0.45F)) * -0.8F * on;
                }
                case TimeEaterEntity.ROAR -> {
                    float on = ease(t, 0, 10) * (1 - ease(t, 40, 49));
                    bodyPitch -= 0.3F * on;
                    head -= 0.4F * on;
                    jaw += 1.1F * on;
                    bodyRoll += Mth.sin(t * 2.6F) * 0.06F * on;
                    leg[0] -= 0.7F * on;
                    leg[1] -= 0.7F * on;
                }
                default -> {
                    head += headPitch * Mth.DEG_TO_RAD * 0.4F;
                    headTurn += -headYaw * Mth.DEG_TO_RAD * 0.4F;
                }
            }
        }

        move("body", 0, bodyY, 0);
        turn("body", bodyPitch, 0, bodyRoll);
        turn("head", head, headTurn, 0);
        turn("jaw", jaw, 0, 0);
        String[] names = {"FL", "FR", "BL", "BR"};
        for (int i = 0; i < 4; i++) {
            float side = i % 2 == 0 ? 1.0F : -1.0F;   // чётные - на стороне +x
            turn("leg" + names[i], leg[i] - bodyPitch, 0, side * spread[i] - bodyRoll);
            turn("shin" + names[i], bend[i] * (i < 2 ? -0.6F : 0.6F), 0, 0);
            turn("paw" + names[i], -(leg[i] + bend[i] * (i < 2 ? -0.6F : 0.6F)) * 0.6F, 0, -side * spread[i]);
        }
        // трещины спрятаны внутри туши, пока не наступила их фаза
        if (e.phase() < 2) move("cracksA", 0, -4.5F, 0);
        if (e.phase() < 3) move("cracksB", 0, -7.0F, 0);
    }
}
