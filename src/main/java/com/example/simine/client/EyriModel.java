package com.example.simine.client;

import com.example.simine.mobs.EyriEntity;
import net.minecraft.util.Mth;

/** Эйри: круглая голова аксолотля, ветвистые жабры, светлый воротник, плавники и длинный тающий хвост. */
public class EyriModel extends RigModel<EyriEntity> {

    EyriModel() {
        super("/assets/simine/eyri_model.txt", 0.42F, 14.0F);
    }

    @Override
    protected void animate(EyriEntity e, float amount, float age, float headYaw, float headPitch) {
        age += e.getId() * 7;   // чтобы стая не махала в такт
        boolean peek = e.peeking();
        move("body", 0, Mth.sin(age * 0.16F) * 1.6F, 0);
        turn("body", Math.min(amount, 1.0F) * 0.35F, 0, Mth.sin(age * 0.09F) * 0.05F);
        move("head", 0, Mth.sin(age * 0.16F - 0.9F) * 0.6F, 0);
        turn("head", headPitch * Mth.DEG_TO_RAD + Mth.sin(age * 0.11F) * 0.06F, -headYaw * Mth.DEG_TO_RAD,
                peek ? Mth.sin(age * 0.45F) * 0.35F : Mth.sin(age * 0.07F) * 0.09F);
        float flap = Mth.sin(age * (peek ? 0.8F : 0.28F));
        for (int side = -1; side <= 1; side += 2) {
            String tag = side < 0 ? "R" : "L";
            for (int k = 0; k < 3; k++) {   // жабры колышутся волной
                float wave = Mth.sin(age * 0.21F - k * 0.85F);
                turn("gill" + tag + k, 0, side * wave * 0.22F, side * wave * 0.13F);
            }
            turn("fin" + tag, 0, side * (0.2F - flap * 0.5F), side * flap * 0.12F);
            float wiggle = peek ? Mth.sin(age * 1.2F + side) * 0.7F : Mth.sin(age * 0.2F + side) * 0.18F;
            turn("arm" + tag, wiggle * 0.4F, 0, side * wiggle);
            turn("fore" + tag, -0.25F - wiggle * 0.3F, 0, side * Mth.sin(age * 0.2F - 1.0F) * 0.2F);
        }
        for (int k = 0; k < 9; k++) {   // по хвосту бежит волна
            turn("tail" + k, 0.035F + Mth.cos(age * 0.13F - k * 0.55F) * 0.07F, 0, Mth.sin(age * 0.19F - k * 0.65F) * 0.11F);
        }
    }
}
