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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Живые части рунного стола: глаз следит за игроком и моргает, три пары зубов жуют,
 * а при наложении руны бьются об глаз (сам корпус - обычная json-модель).
 */
public class RuneTableRenderer implements BlockEntityRenderer<RuneTableBlockEntity> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/block/rune_table_atlas.png");
    private static final String MODEL = "/assets/simine/table_model.txt";
    private static final float[] STAGGER = {0.0F, 1.7F, 3.4F, 5.1F, 6.8F, 8.5F};

    public RuneTableRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Смещение зуба вдоль оси и "вспышка удара" по фазе удара u (0..1). */
    private static float strike(float u) {
        if (u < 0.4F) return -1.2F * (float) Math.sin(u / 0.4F * Math.PI / 2);
        if (u < 0.52F) {
            float k = (u - 0.4F) / 0.12F;
            return Mth.lerp(k * k, -1.2F, 2.0F);
        }
        if (u < 0.6F) return 2.0F;
        float k = (u - 0.6F) / 0.4F;
        return 2.0F * (1.0F - k * k * (3.0F - 2.0F * k));
    }

    private static float impact(float u) {
        return u < 0.5F ? 0.0F : (float) Math.exp(-(u - 0.5F) * 7.0F);
    }

    @Override
    public void render(RuneTableBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        if (be.getLevel() == null) return;
        DemonModel model = DemonModel.get(MODEL);
        float t = be.getLevel().getGameTime() + partial;
        light = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above());
        float seed = (be.getBlockPos().hashCode() & 255) * 0.37F;

        // сила работы: плавно нарастает и затухает
        float amp = 0.0F;
        float p = 0.0F;
        if (be.workStart >= 0) {
            p = t - be.workStart;
            amp = Mth.clamp(p / 5.0F, 0.0F, 1.0F);
            if (be.workEnd >= 0) amp *= 1.0F - Mth.clamp((t - be.workEnd) / 8.0F, 0.0F, 1.0F);
        }
        float[] offsets = new float[6];
        float flinch = 0.0F;
        for (int k = 0; k < 6; k++) {
            float idle = 0.3F + 0.3F * Mth.sin(t * 0.07F + k * 1.3F + seed);
            float u = amp > 0 ? (((p - STAGGER[k]) % 10.0F) + 10.0F) % 10.0F / 10.0F : 0.0F;
            offsets[k] = Mth.lerp(amp, idle, strike(u));
            if (amp > 0) flinch = Math.max(flinch, impact(u) * amp);
        }

        // глаз: смотрит на ближайшего игрока, иначе блуждает
        Vec3 centre = Vec3.atCenterOf(be.getBlockPos()).add(0.0, 0.7, 0.0);
        LocalPlayer player = Minecraft.getInstance().player;
        Vector3f look = new Vector3f(Mth.sin(t * 0.02F + seed) * 0.6F, 1.0F, Mth.cos(t * 0.017F + seed) * 0.6F);
        if (player != null && player.getEyePosition(partial).distanceToSqr(centre) < 24 * 24) {
            Vec3 d = player.getEyePosition(partial).subtract(centre).normalize();
            look.set((float) d.x, (float) d.y, (float) d.z);
        }
        look.normalize();
        float angle = Math.min((float) Math.acos(Mth.clamp(look.y, -1.0F, 1.0F)), 0.46F);
        Vector3f axis = new Vector3f(0, 1, 0).cross(look);
        Quaternionf tilt = new Quaternionf();
        if (axis.lengthSquared() > 1.0e-5F) tilt.rotationAxis(angle, axis.normalize());

        // моргание: короткое, раз в ~4 секунды
        float phase = (t + seed * 7.0F) % 85.0F;
        float blink = phase < 5.0F ? Mth.sin(phase / 5.0F * Mth.PI) : 0.0F;
        float close = Math.max(blink, 0.75F * flinch);
        float squash = 0.15F * flinch;
        float dilate = 1.0F + 0.9F * amp * (1.0F - flinch);

        pose.pushPose();
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            String name = model.names[bone];
            Vector3f pv = model.pivots[bone];
            pose.pushPose();
            pose.translate(pv.x, pv.y, pv.z);
            if (name.equals("irisHot") && flinch < 0.12F) {   // красная вспышка радужки на ударе
                pose.popPose();
                continue;
            }
            if (name.equals("eye") || name.equals("pupil") || name.equals("shine") || name.equals("irisHot")) {
                pose.mulPose(tilt);
                float breathe = 1.0F + 0.012F * Mth.sin(t * 0.1F);
                pose.scale(breathe + squash * 0.6F, breathe - squash, breathe + squash * 0.6F);
                if (name.equals("pupil")) pose.scale(dilate, 1.0F, 1.0F);
            } else if (name.equals("lidN")) {
                pose.translate(0.0F, 0.0F, close * 3.2F);
            } else if (name.equals("lidS")) {
                pose.translate(0.0F, 0.0F, -close * 3.2F);
            } else if (name.startsWith("tooth")) {
                int side = name.charAt(5) == 'W' ? 1 : -1;
                int k = (name.charAt(5) == 'W' ? 0 : 3) + (name.charAt(6) - '0');
                pose.translate(side * offsets[k], 0.0F, 0.0F);
                pose.mulPose(Axis.ZP.rotationDegrees(-side * 5.0F * offsets[k]));
            }
            pose.translate(-pv.x, -pv.y, -pv.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
