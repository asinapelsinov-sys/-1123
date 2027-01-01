package com.example.simine.client;

import com.example.simine.level32.BelleEntity;
import net.minecraft.util.Mth;

/** Белль: плывёт в пышном платье и манит рукой. */
public class BelleModel extends RigModel<BelleEntity> {

    BelleModel() {
        super("/assets/simine/belle_model.txt", 1.0F, 0.0F);
    }

    @Override
    protected void animate(BelleEntity e, float amount, float age, float headYaw, float headPitch) {
        move("body", 0, Mth.sin(age * 0.08F) * 0.35F, 0);
        turn("skirt", Mth.sin(age * 0.11F) * 0.03F, 0, Mth.sin(age * 0.09F) * 0.04F);
        turn("head", headPitch * Mth.DEG_TO_RAD, -headYaw * Mth.DEG_TO_RAD, Mth.sin(age * 0.05F) * 0.12F);
        turn("armL", 0.05F, 0, 0.12F);
        if (e.beckoning()) {   // рука вытянута, кисть медленно зовёт к себе
            float call = Math.max(0, Mth.sin(age * 0.17F));
            turn("armR", -1.15F, 0, -0.2F);
            turn("foreR", -0.25F - call * 1.4F, 0, 0);
        } else {
            turn("armR", 0.05F, 0, -0.12F);
        }
    }
}
