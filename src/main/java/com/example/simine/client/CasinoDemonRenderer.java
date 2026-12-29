package com.example.simine.client;

import com.example.simine.CasinoDemon;
import com.example.simine.DemonTimeline;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Демон азарта в казино. Время берётся из времени мира (одинаково у всех игроков),
 * взгляд и эффекты сцен сглажены, чтобы ничего не дёргалось.
 */
public class CasinoDemonRenderer extends EntityRenderer<CasinoDemon> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/gambler_demon.png");
    private DemonPose animation;
    /** Сглаженные значения по сущностям: взгляд по горизонтали и вертикали, шоу, злость, время последнего кадра. */
    private final Map<Integer, float[]> smooth = new HashMap<>();

    public CasinoDemonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(CasinoDemon demon) {
        return TEXTURE;
    }

    private static float ease(float a, float b, float t) {
        return DemonTimeline.ease(a, b, t);
    }

    @Override
    public void render(CasinoDemon demon, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        if (demon.mode() == CasinoDemon.MODE_HIDDEN) return;
        DemonModel model = DemonModel.get("/assets/simine/demon_model.txt");
        if (animation == null) animation = new DemonPose(model.names, model.parents, model.pivots);
        float gt = demon.level().getGameTime() + partial;

        if (demon.mode() == CasinoDemon.MODE_KICK) {
            animation.updateKick(Math.max(0.0F, gt - demon.sceneAt()));
        } else {
            float[] st = smooth.computeIfAbsent(demon.getId(), id -> new float[]{0, 0, 0, 0, gt, 0, 0});
            float dt = Mth.clamp(gt - st[4], 0.0F, 3.0F);
            st[4] = gt;
            float k = 1.0F - (float) Math.pow(0.82, dt);   // чем больше времени прошло, тем быстрее догоняем

            float targetYaw = 0.0F;
            float targetPitch = 0.0F;
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && player.level() == demon.level()) {
                double dx = player.getX() - demon.getX();
                double dz = player.getZ() - demon.getZ();
                double dy = demon.getY() + 2.0 - player.getEyeY();
                double horizontal = Math.sqrt(dx * dx + dz * dz);
                if (horizontal < 18.0 && horizontal > 0.01) {
                    float rel = Mth.wrapDegrees((float) (Math.atan2(dx, dz) * Mth.RAD_TO_DEG) + demon.getYRot());
                    float weight = 1.0F - ease(100, 140, Math.abs(rel));   // сзади не смотрит, а плавно возвращается
                    targetYaw = rel * weight;
                    targetPitch = (float) (Math.atan2(dy, horizontal) * Mth.RAD_TO_DEG) * weight;
                }
            }
            long sceneAge = (long) (gt - demon.sceneAt());
            float show = demon.scene() == CasinoDemon.SCENE_SHUFFLE ? ease(0, 14, gt - demon.sceneAt()) : 0.0F;
            float sulk = demon.scene() == CasinoDemon.SCENE_SULK ? ease(0, 10, gt - demon.sceneAt()) : 0.0F;
            st[0] += (targetYaw - st[0]) * k;
            st[1] += (targetPitch - st[1]) * k;
            st[2] += (show - st[2]) * (1.0F - (float) Math.pow(0.88, dt));
            st[3] += (sulk - st[3]) * (1.0F - (float) Math.pow(0.88, dt));

            float since = demon.reactAt() < 0 ? -1.0F : gt - demon.reactAt();
            float bow = since < 0 ? 0.0F : ease(0, 10, since) * (1.0F - ease(26, 46, since));
            float flickAge = gt - demon.flickAt();
            float flick = flickAge >= 0 && flickAge < 14 ? ease(0, 5, flickAge) * (1.0F - ease(5, 14, flickAge)) : 0.0F;
            // реакции тоже сглаживаем: без этого поклон и щелчок «дёргают» позу
            st[5] += (bow - st[5]) * (1.0F - (float) Math.pow(0.80, dt));
            st[6] += (flick - st[6]) * (1.0F - (float) Math.pow(0.72, dt));
            animation.updateSeated(gt, st[0], st[1], st[5], st[2], st[3], st[6]);
        }

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-demon.getYRot()));
        float size = DemonTimeline.UNIT;
        pose.scale(size, size, size);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        boolean seated = demon.mode() == CasinoDemon.MODE_SEATED;
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            if (!seated && model.names[bone].equals("glass")) continue;
            Vector3f at = animation.pos[bone];
            Vector3f pivot = model.pivots[bone];
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(animation.rot[bone]);
            pose.translate(-pivot.x, -pivot.y, -pivot.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }
}
