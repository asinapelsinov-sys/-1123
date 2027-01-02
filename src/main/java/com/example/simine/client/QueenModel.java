package com.example.simine.client;

import com.example.simine.level32.QueenEntity;
import net.minecraft.util.Mth;

/** Королева Скелетов: парит, дышит, красуется от скуки и отвечает на разговор жестами. */
public class QueenModel extends RigModel<QueenEntity> {

    QueenModel() {
        super("/assets/simine/skeleton_queen_model.txt", 0.86F, 0.0F);
    }

    /** Плавный вход и выход: 0..1. */
    private static float envelope(float t, float length) {
        float k = Mth.clamp(Math.min(t / 8.0F, (length - t) / 10.0F), 0.0F, 1.0F);
        return k * k * (3 - 2 * k);
    }

    @Override
    protected void animate(QueenEntity e, float amount, float age, float headYaw, float headPitch) {
        float breath = Mth.sin(age * 0.06F);
        move("body", 0, 2.0F + breath * 1.2F, 0);
        turn("skirt", Mth.sin(age * 0.05F) * 0.05F, Mth.sin(age * 0.037F) * 0.1F, Mth.sin(age * 0.07F) * 0.05F);
        turn("cape", 0.08F + Mth.sin(age * 0.055F) * 0.07F, 0, Mth.sin(age * 0.041F) * 0.05F);
        turn("head", headPitch * Mth.DEG_TO_RAD, -headYaw * Mth.DEG_TO_RAD, Mth.sin(age * 0.031F) * 0.14F);
        move("crown", 0, 0.5F + Mth.sin(age * 0.09F) * 0.4F, 0);
        turn("crown", 0, Mth.sin(age * 0.02F) * 0.12F, 0);
        for (int side = -1; side <= 1; side += 2) {
            String tag = side < 0 ? "R" : "L";
            turn("arm" + tag, -0.12F + Mth.sin(age * 0.045F + side) * 0.12F, 0, side * (0.16F + breath * 0.04F));
            turn("fore" + tag, -0.35F + Mth.sin(age * 0.07F + side * 2) * 0.16F, 0, 0);
        }

        QueenEntity.Emote emote = e.emote();
        float t = age - e.emoteStart;
        if (emote != QueenEntity.Emote.IDLE && t >= 0 && t < emote.length) {
            gesture(emote, t, envelope(t, emote.length));
        } else {
            bored(age);
        }
    }

    /** Когда никто не тревожит: по очереди разглядывает кисть, поправляет корону, склоняет череп, щёлкает челюстью. */
    private void bored(float age) {
        int which = (int) (age / 180) % 4;
        float t = age % 180 - 100;
        if (t < 0) return;
        float k = envelope(t, 80);
        switch (which) {
            case 0 -> {
                turn("armR", -0.7F * k, 0, 0.1F * k);
                turn("foreR", -1.3F * k, Mth.sin(t * 0.12F) * 0.8F * k, 0);
                turn("head", 0.3F * k, -0.35F * k, 0);
            }
            case 1 -> {
                turn("armL", -2.2F * k, 0, -0.15F * k);
                turn("foreL", -1.0F * k + Mth.sin(t * 0.3F) * 0.1F * k, 0, -0.3F * k);
                turn("crown", 0, 0, Mth.sin(t * 0.3F) * 0.12F * k);
                turn("head", -0.15F * k, 0, 0);
            }
            case 2 -> turn("head", 0, 0, Mth.sin(t * 0.08F) * 0.55F * k);
            default -> turn("jaw", Math.max(0, Mth.sin(t * 0.9F)) * 0.3F * k, 0, 0);
        }
    }

    private void chatter(float t, float k) {
        turn("jaw", Math.abs(Mth.sin(t * 0.55F) * Mth.sin(t * 0.17F + 1)) * 0.45F * k, 0, 0);
    }

    private void gesture(QueenEntity.Emote emote, float t, float k) {
        switch (emote) {
            case APPEAR -> {   // поднимается из-под земли и раскрывает руки
                float rise = Mth.clamp(t / 35.0F, 0.0F, 1.0F);
                float left = (1 - rise) * (1 - rise);
                float open = envelope(t - 15, 45);
                move("root", 0, -50 * left, 0);
                turn("root", 0, left * Mth.TWO_PI, 0);
                turn("head", 0.6F * left - 0.3F * open, 0, 0);
                turn("armR", -0.4F * open, 0, -1.9F * open);
                turn("armL", -0.4F * open, 0, 1.9F * open);
                turn("cape", 0.6F * open, 0, 0);
                move("crown", 0, 5 * open, 0);
            }
            case GREET -> {   // реверанс и приглашающий жест
                float bow = envelope(t, 35);
                float call = envelope(t - 22, 38);
                turn("body", 0.4F * bow, 0, 0);
                move("body", 0, -2 * bow, 0);
                turn("head", 0.25F * bow, 0, 0);
                turn("armL", 0.3F * bow, 0, 0.9F * bow);
                turn("armR", -1.2F * call, 0, -0.3F * call);
                turn("foreR", -Math.max(0, Mth.sin(t * 0.25F)) * call, 0, 0);
                if (t > 20) chatter(t, k);
            }
            case TALK -> {
                turn("armR", (-0.75F + Mth.sin(t * 0.14F) * 0.3F) * k, 0, -0.25F * k);
                turn("foreR", (-0.6F + Mth.sin(t * 0.22F) * 0.4F) * k, Mth.sin(t * 0.18F) * 0.5F * k, 0);
                turn("armL", -0.3F * k, 0, (0.3F + Mth.sin(t * 0.11F) * 0.2F) * k);
                turn("head", Mth.sin(t * 0.16F) * 0.08F * k, 0, 0);
                chatter(t, k);
            }
            case NOD -> {   // довольно кивает, ладонь к груди
                turn("head", Math.max(0, Mth.sin(t * 0.3F)) * 0.35F * envelope(t, 22), 0, 0);
                turn("armR", -0.55F * k, 0, 0.35F * k);
                turn("foreR", -1.5F * k, 0, 0.6F * k);
                if (t > 18) chatter(t, k);
            }
            case LAUGH -> {   // запрокинутый череп, трясущиеся плечи
                float shake = Mth.sin(t * 1.3F);
                turn("head", -0.55F * k + shake * 0.07F * k, 0, 0);
                turn("jaw", (0.35F + shake * 0.2F) * k, 0, 0);
                move("body", 0, shake * 0.6F * k, 0);
                turn("armL", -0.6F * k, 0, 0.2F * k);
                turn("foreL", -1.9F * k, 0, -0.5F * k);   // прикрывает рот
                turn("armR", 0.1F * k, 0, -0.5F * k);
            }
            case DISPLEASED -> {   // наклон черепа и грозящий палец
                turn("head", 0.15F * k, 0, 0.4F * k);
                turn("body", -0.08F * k, 0, 0);
                turn("armR", -1.4F * k, 0, 0.1F * k);
                turn("foreR", -0.5F * k, 0, Mth.sin(t * 0.45F) * 0.45F * k);
                turn("armL", 0.2F * k, 0, 0.5F * k);
                chatter(t, k);
            }
            case ANGRY -> {   // взлетает, вскидывает руки, корона срывается с головы
                float jitter = Mth.sin(t * 2.1F) * 0.05F * k;
                move("root", 0, 9 * k, 0);
                turn("body", -0.2F * k, 0, jitter);
                turn("head", -0.3F * k, jitter * 2, 0);
                turn("jaw", 0.65F * k, 0, 0);
                turn("armR", -0.4F * k + jitter, 0, -2.5F * k);
                turn("armL", -0.4F * k - jitter, 0, 2.5F * k);
                turn("foreR", -0.4F * k, 0, -0.4F * k);
                turn("foreL", -0.4F * k, 0, 0.4F * k);
                turn("cape", 0.9F * k + Mth.sin(t * 0.8F) * 0.15F * k, 0, 0);
                turn("skirt", jitter * 3, 0, 0);
                move("crown", 0, 7 * k, 0);
                turn("crown", 0, t * 0.35F * k, 0);
            }
            case SWEEP -> {   // широкий взмах: «беги»
                float p = Mth.clamp((t - 10) / 20.0F, 0.0F, 1.0F);
                p = p * p * (3 - 2 * p);
                turn("body", 0, (-0.6F + 1.2F * p) * k, 0);
                turn("armR", -1.5F * k, (-1.0F + 2.0F * p) * k, -0.3F * k);
                turn("foreR", -0.2F * k, 0, 0);
                turn("head", -0.2F * k, 0, 0);
                turn("jaw", 0.3F * k, 0, 0);
            }
            case FAREWELL -> {   // машет вслед, потом склоняет голову
                float wave = envelope(t, 65);
                float bow = envelope(t - 55, 45);
                turn("armR", -0.3F * wave, 0, -2.3F * wave);
                turn("foreR", 0, 0, Mth.sin(t * 0.3F) * 0.5F * wave);
                turn("body", 0.3F * bow, 0, 0);
                turn("head", 0.3F * bow, 0, 0);
                turn("armL", -0.4F * bow, 0, -0.3F * bow);
                if (t < 45) chatter(t, k);
            }
            default -> { }
        }
    }
}
