package com.example.simine.client;

import com.example.simine.RuneTableBlockEntity;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Живые части рунного стола.
 * Глаз: радужка скользит по глазному яблоку за игроком, на ударах зубов он сжимается.
 * Зубы: лениво жуют, а во время наложения руны кусают глаз синхронно, раз в 12 тиков.
 */
public class RuneTableRenderer implements BlockEntityRenderer<RuneTableBlockEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/block/rune_table_atlas.png");
    private static final String MODEL = "/assets/simine/table_model.txt";

    /** Укус повторяется каждые 12 тиков (сервер играет звук в том же ритме). */
    public static final int BITE_PERIOD = 12;
    public RuneTableRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0.0F, 1.0F);
        return x * x * (3.0F - 2.0F * x);
    }

    /** Смещение зуба к глазу по фазе укуса u (0..1): замах, быстрый удар, возврат. */
    private static float strike(float u) {
        if (u < 0.4F) return -1.2F * (float) Math.sin(u / 0.4F * Math.PI / 2);
        if (u < 0.52F) return Mth.lerp(smooth((u - 0.4F) / 0.12F), -1.2F, 2.0F);
        if (u < 0.6F) return 2.0F;
        return 2.0F * (1.0F - smooth((u - 0.6F) / 0.4F));
    }

    /** Сила удара: резко вспыхивает и за несколько тиков гаснет. */
    private static float impact(float u) {
        return u < 0.5F ? 0.0F : (float) Math.exp(-(u - 0.5F) * 6.0F);
    }

    @Override
    public void render(RuneTableBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        if (be.getLevel() == null) return;
        DemonModel model = DemonModel.get(MODEL);
        float t = be.getLevel().getGameTime() + partial;
        light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());
        float seed = (be.getBlockPos().hashCode() & 255) * 0.37F;

        // работа: плавно нарастает и затухает
        float amp = 0.0F;
        float p = 0.0F;
        if (be.workStart >= 0) {
            p = t - be.workStart;
            amp = smooth(p / 6.0F);
            if (be.workEnd >= 0) amp *= 1.0F - smooth((t - be.workEnd) / 8.0F);
        }

        // зубы: слева и справа бьют одновременно, ряды идут волной с задержкой в 1 тик
        float[] offsets = new float[6];
        float bite = 0.0F;
        for (int k = 0; k < 6; k++) {
            float idle = 0.3F + 0.3F * Mth.sin(t * 0.07F + (k % 3) * 1.3F + seed);
            float u = 0.0F;
            if (amp > 0.0F) {
                u = ((p - (k % 3)) % BITE_PERIOD + BITE_PERIOD) % BITE_PERIOD / BITE_PERIOD;
                bite = Math.max(bite, impact(u) * amp);
            }
            offsets[k] = Mth.lerp(amp, idle, strike(u));
        }

        // куда смотрит радужка: скользит по глазному яблоку в сторону игрока
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos()).add(0.0, 0.8, 0.0);
        LocalPlayer player = Minecraft.getInstance().player;
        float lookX = Mth.sin(t * 0.021F + seed) * 0.5F;
        float lookZ = Mth.cos(t * 0.017F + seed) * 0.5F;
        if (player != null && player.getEyePosition(partial).distanceToSqr(centre) < 20 * 20) {
            Vec3 d = player.getEyePosition(partial).subtract(centre).normalize();
            double h = Math.sqrt(d.x * d.x + d.z * d.z);
            double reach = Math.min(1.0, h * 1.8);
            lookX = h > 1.0e-3 ? (float) (d.x / h * reach) : 0.0F;
            lookZ = h > 1.0e-3 ? (float) (d.z / h * reach) : 0.0F;
        }
        float irisX = lookX * 1.0F;
        float irisZ = lookZ * 1.0F;

        float squash = 0.12F * bite;
        float dilate = 1.0F + 0.8F * amp * (1.0F - bite);

        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutout(TEXTURE));
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            String name = model.names[bone];
            if (name.equals("irisHot") && bite < 0.15F) continue;   // красная вспышка радужки на ударе
            Vector3f pv = model.pivots[bone];
            pose.pushPose();
            pose.translate(pv.x, pv.y, pv.z);
            switch (name) {
                case "eye" -> {
                    float breathe = 1.0F + 0.01F * Mth.sin(t * 0.1F);
                    pose.scale(breathe + squash * 0.5F, breathe - squash, breathe + squash * 0.5F);
                }
                case "iris", "irisHot", "pupil", "shine" -> {
                    pose.translate(irisX, -squash * 1.5F, irisZ);
                    if (name.equals("pupil")) pose.scale(dilate, 1.0F, 1.0F);
                }
                default -> {
                    if (name.startsWith("tooth")) {
                        int side = name.charAt(5) == 'W' ? 1 : -1;
                        int k = (name.charAt(5) == 'W' ? 0 : 3) + (name.charAt(6) - '0');
                        pose.translate(side * offsets[k], 0.0F, 0.0F);
                        pose.mulPose(Axis.ZP.rotationDegrees(-side * 4.0F * offsets[k]));
                    }
                }
            }
            pose.translate(-pv.x, -pv.y, -pv.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
