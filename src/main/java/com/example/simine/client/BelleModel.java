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
        if (e.spinning()) {   // вальс перед превращением: кружится всё быстрее и взлетает
            float k = Mth.clamp((age - e.spinStart) / 50.0F, 0.0F, 1.0F);
            turn("root", 0, k * k * Mth.TWO_PI * 5, 0);
            move("root", 0, k * k * 12, 0);
            turn("skirt", -k * 0.18F, 0, Mth.sin(age * 0.9F) * 0.15F * k);
            turn("head", -0.5F * k, 0, 0);
            turn("armR", -0.3F * k, 0, -2.4F * k);
            turn("armL", -0.3F * k, 0, 2.4F * k);
            return;
        }
        // на ходу подол отлетает назад, а иногда она оглядывается через плечо
        float walk = e.beckoning() ? 0.0F : 1.0F;
        turn("body", 0.1F * walk, 0, Mth.sin(age * 0.12F) * 0.05F * walk);
        turn("skirt", 0.12F * walk, 0, 0);
        float look = Mth.clamp(Mth.sin(age * 0.045F) * 4 - 3, 0.0F, 1.0F) * walk;
        turn("head", -0.1F * look, 2.3F * look, 0.15F * look);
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
