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
            float t = s - TimeEaterEntity.RITUAL;
            // сначала только лапы, потом рывками вылезает туша
            float body = 0.35F * ease(t, 35, 60) + 0.25F * ease(t, 70, 82) + 0.4F * ease(t, 90, 110);
            bodyY += -48.0F * (1 - body);
            bodyPitch -= 0.45F * ease(t, 35, 60) * (1 - ease(t, 92, 112));
            float digging = 1 - ease(t, 100, 114);
            for (int i = 0; i < 2; i++) {
                float out = ease(t, i == 0 ? 6 : 28, i == 0 ? 16 : 38);
                move("leg" + (i == 0 ? "FL" : "FR"), 0, 34.0F * out * (1 - body) * digging, 0);
                leg[i] = (-1.7F * out + Mth.sin(t * 0.25F + i * Mth.PI) * 0.6F) * digging;
            }
            float shakeOff = ease(t, 106, 112) * (1 - ease(t, 126, 132));
            bodyRoll += Mth.sin(t * 1.8F) * 0.2F * shakeOff;
            headTurn += Mth.sin(t * 1.8F + 1.2F) * 0.35F * shakeOff;
            headTurn += 0.55F * (ease(t, 128, 131) - 2 * ease(t, 131, 135) + ease(t, 135, 138));   // оглядывает пришедших
            float rear = ease(t, 137, 150) * (1 - ease(t, 174, 182));   // встаёт на дыбы и ревёт
            bodyPitch -= 0.6F * rear;
            bodyY += 7.0F * rear;
            head -= 0.3F * rear;
            jaw += rear * (1.0F + Mth.sin(t * 2.0F) * 0.08F);
            for (int i = 0; i < 2; i++) leg[i] += (-0.9F + Mth.sin(t * 0.7F + i * Mth.PI) * 0.4F) * rear;
            float slam = ease(t, 180, 183) * (1 - ease(t, 188, 200));
            bodyY -= 3.5F * slam;
            head += 0.3F * slam;
            for (int i = 0; i < 4; i++) spread[i] += 0.4F * slam;
        } else if (state == TimeEaterEntity.DYING) {
            float kneel = ease(s, 46, 58) * (1 - ease(s, 84, 100));
            float rise = ease(s, 90, 130) * (1 - ease(s, 176, 184));
            float down = ease(s, 180, 184);
            float stagger = (1 - ease(s, 44, 56));
            bodyRoll += Mth.sin(s * 0.45F) * 0.22F * stagger + Mth.sin(s * 2.3F) * 0.05F;
            headTurn += Mth.sin(s * 0.3F) * 0.7F * stagger;
            jaw += 0.9F * ease(s, 8, 24) * (1 - down) + 0.6F * down;
            head += 0.5F * kneel - 0.7F * rise + 0.25F * down;
            bodyY += -7.0F * kneel + TimeEaterEntity.deathLift(s) * 16.0F / 1.7F - 8.0F * down - 34.0F * ease(s, 244, 278);
            bodyPitch += 0.25F * kneel - 0.35F * rise + 0.6F * ease(s, 168, 176) * (1 - down);
            float spin = ease(s, 95, 182);
            turn("body", 0, spin * Mth.TWO_PI, Mth.sin(s * 0.17F) * 0.25F * rise);
            for (int i = 0; i < 4; i++) {
                bend[i] = 1.1F * kneel;
                leg[i] = rise * (0.5F + Mth.sin(s * 0.5F + i * 1.6F) * 0.55F) + Mth.sin(s * 0.45F + i * 2) * 0.2F * stagger;
                spread[i] = 0.25F * rise + 0.95F * down;
                if (i < 2) leg[i] -= 0.6F * down;
                else leg[i] += 0.6F * down;
            }
            float twitch = ease(s, 205, 207) * (1 - ease(s, 209, 213)) + ease(s, 228, 230) * (1 - ease(s, 232, 236));
            leg[0] -= 0.5F * twitch;
            jaw += 0.25F * twitch;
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
        float mane = (e.phase() - 1) * -0.14F + Mth.sin(age * 0.19F) * 0.04F;
        float tailLift = Mth.sin(age * 0.09F) * 0.1F, tailSway = Mth.sin(age * 0.13F + walk) * (0.2F + stride * 0.2F);
        head += Mth.sin(walk * 2) * stride * 0.07F;   // кивает в такт шагам
        if (state == TimeEaterEntity.FIGHT) {
            if (e.attack() == TimeEaterEntity.NONE && stride < 0.1F) {   // стоит: принюхивается, отряхивается, зевает
                float c = age % 260;
                float sniff = ease(c, 10, 22) * (1 - ease(c, 52, 64));
                head += sniff * (0.45F + Mth.sin(c * 1.4F) * 0.08F);
                bodyPitch += sniff * 0.12F;
                float shakeOff = ease(c, 110, 116) * (1 - ease(c, 134, 144));
                bodyRoll += Mth.sin(c * 1.9F) * 0.14F * shakeOff;
                headTurn += Mth.sin(c * 1.9F + 1.0F) * 0.25F * shakeOff;
                mane -= 0.35F * shakeOff;
                float yawn = ease(c, 185, 200) * (1 - ease(c, 222, 236));
                jaw += 1.0F * yawn;
                head -= 0.3F * yawn;
            }
            if (e.hurtTime > 0) {   // вздрагивает от удара
                float flinch = Mth.sin((e.hurtTime - partial) / 10.0F * Mth.PI);
                bodyY -= flinch * 1.6F;
                head -= flinch * 0.22F;
                bodyRoll += flinch * 0.07F * (e.getId() % 2 == 0 ? 1 : -1);
                jaw += flinch * 0.3F;
                mane -= flinch * 0.3F;
            }
            if (e.phase() == 3) {   // в ярости дрожит и клацает зубами
                headTurn += Mth.sin(age * 2.7F) * 0.035F;
                jaw += Math.max(0, Mth.sin(age * 0.9F)) * 0.18F;
            }
            if (e.attack() == TimeEaterEntity.BITE) {   // после укуса жуёт
                float t = e.attackAge(partial);
                jaw += Math.max(0, Mth.sin(t * 1.6F)) * 0.3F * ease(t, 22, 25) * (1 - ease(t, 31, 34));
            }
            if (e.attack() == TimeEaterEntity.BEAM) {   // отдача луча
                float t = e.attackAge(partial);
                if (t > 30 && t < 66) bodyY += Mth.sin(t * 3.1F) * 0.35F;
                tailLift += 0.45F * ease(t, 10, 30) * (1 - ease(t, 66, 73));
            }
            if (e.attack() == TimeEaterEntity.DASH) tailLift += 0.5F * ease(e.attackAge(partial), 5, 20);
            if (e.attack() == TimeEaterEntity.LEAP) tailLift += Mth.sin(e.attackAge(partial) * 0.3F) * 0.4F;
        }
        turn("mane", mane, 0, 0);
        for (int i = 1; i <= 3; i++) turn("tail" + i, tailLift + Mth.sin(age * 0.11F - i) * 0.08F,
                tailSway * Mth.sin(age * 0.08F - i * 0.9F + 1.5F) , 0);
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
