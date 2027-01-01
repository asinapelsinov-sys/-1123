package com.example.simine.client;

import com.example.simine.mobs.DarkMothEntity;
import net.minecraft.util.Mth;

/** Тёмный Мотылёк: узорные крылья с жилками и бахромой, меховой воротник, перистые усики, шесть лап. */
public class MothModel extends RigModel<DarkMothEntity> {

    MothModel() {
        super("/assets/simine/dark_moth_model.txt", 1.1F, 0.0F);
    }

    @Override
    protected void animate(DarkMothEntity e, float amount, float age, float headYaw, float headPitch) {
        // 0 - летит, 1 - обнял хозяина крыльями (переход занимает секунду)
        float grip = e.isPassenger() ? Mth.clamp((e.latchedTicks() + Mth.frac(age)) / 20.0F, 0.0F, 1.0F) : 0.0F;
        grip = grip * grip * (3 - 2 * grip);
        float free = 1.0F - grip;
        float beat = Mth.sin(age * 0.42F), lag = Mth.sin(age * 0.42F - 0.9F);

        move("body", 0, Mth.sin(age * 0.42F + 1.6F) * 2.0F * free - grip * 8.0F, 0);
        turn("body", -free * 0.12F, 0, 0);

        float fore = free * (beat * 0.8F + 0.12F) + grip * (-0.95F + Mth.sin(age * 0.12F) * 0.08F);
        float hind = free * (lag * 0.65F + 0.05F) + grip * (-1.15F + Mth.sin(age * 0.12F - 0.6F) * 0.08F);
        for (int side = -1; side <= 1; side += 2) {
            String tag = side < 0 ? "R" : "L";
            turn("fore" + tag, lag * 0.1F * free, side * grip * 0.35F, side * fore);
            turn("hind" + tag, 0, side * grip * 0.15F, side * hind);
            turn("antenna" + tag, Mth.sin(age * 0.11F) * 0.12F, 0, side * Mth.sin(age * 0.17F + side) * 0.14F);
            for (int k = 0; k < 3; k++) {
                float stir = Mth.sin(age * 0.2F + k * 1.7F + side) * 0.12F * free;
                turn("leg" + tag + k, stir, 0, -side * grip * 0.55F);
                turn("shin" + tag + k, -stir, 0, -side * grip * 0.8F);
            }
        }
        turn("head", headPitch * Mth.DEG_TO_RAD * free + Mth.sin(age * 0.09F) * 0.08F + grip * 0.35F,
                -headYaw * Mth.DEG_TO_RAD * free, 0);
        for (int k = 0; k < 5; k++) {
            turn("abdomen" + k, Mth.sin(age * (0.42F - grip * 0.3F) - k * 0.7F) * 0.07F - grip * 0.14F - 0.03F, 0, 0);
        }
    }
}
