package com.example.simine.client;

import com.example.simine.level32.QueenEntity;
import net.minecraft.util.Mth;

/** Королева Скелетов: парит над землёй, рваные юбки колышутся, руки живут своей жизнью. */
public class QueenModel extends RigModel<QueenEntity> {

    QueenModel() {
        super("/assets/simine/skeleton_queen_model.txt", 0.86F, 0.0F);
    }

    @Override
    protected void animate(QueenEntity e, float amount, float age, float headYaw, float headPitch) {
        float breath = Mth.sin(age * 0.06F);
        move("body", 0, 2.0F + breath * 1.2F, 0);
        turn("skirt", Mth.sin(age * 0.05F) * 0.05F, Mth.sin(age * 0.037F) * 0.1F, Mth.sin(age * 0.07F) * 0.05F);
        turn("head", headPitch * Mth.DEG_TO_RAD, -headYaw * Mth.DEG_TO_RAD, Mth.sin(age * 0.031F) * 0.14F);
        for (int side = -1; side <= 1; side += 2) {
            String tag = side < 0 ? "R" : "L";
            turn("arm" + tag, -0.12F + Mth.sin(age * 0.045F + side) * 0.12F, 0, side * (0.16F + breath * 0.04F));
            turn("fore" + tag, -0.35F + Mth.sin(age * 0.07F + side * 2) * 0.16F, 0, 0);
        }
    }
}
