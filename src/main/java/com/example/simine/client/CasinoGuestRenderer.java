package com.example.simine.client;

import com.example.simine.CasinoGuest;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Гости казино. Модели собраны из блоков так же, как демон (файлы guest_N_model.txt), поза считается прямо здесь:
 * гость всегда сидит, дышит, смотрит на ближайшего игрока, жестикулирует, когда говорит, и кидает карты.
 */
public class CasinoGuestRenderer extends EntityRenderer<CasinoGuest> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[4];
    private static final String[] MODELS = new String[4];
    static {
        for (int i = 0; i < 4; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/guest_" + i + ".png");
            MODELS[i] = "/assets/simine/guest_" + i + "_model.txt";
        }
    }

    /** Сглаженный взгляд по сущностям: yaw, pitch, время последнего кадра. */
    private final Map<Integer, float[]> look = new HashMap<>();

    public CasinoGuestRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(CasinoGuest guest) {
        return TEXTURES[guest.variant()];
    }

    private static Quaternionf xyz(float x, float y, float z) {
        float r = (float) Math.PI / 180.0F;
        return new Quaternionf().rotationXYZ(x * r, y * r, z * r);
    }

    @Override
    public void render(CasinoGuest guest, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        if (guest.hiddenNow()) return;
        int variant = guest.variant();
        DemonModel model = DemonModel.get(MODELS[variant]);
        int n = model.names.length;
        float t = guest.level().getGameTime() + partial;

        // --- взгляд на ближайшего игрока (плавно догоняем) ---
        float[] st = look.computeIfAbsent(guest.getId(), id -> new float[]{0, 0, t});
        float dt = Mth.clamp(t - st[2], 0.0F, 3.0F);
        st[2] = t;
        float targetYaw = 0, targetPitch = 0;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.level() == guest.level()) {
            double dx = player.getX() - guest.getX(), dz = player.getZ() - guest.getZ();
            double dy = guest.getY() + 1.7 - player.getEyeY();
            double h = Math.sqrt(dx * dx + dz * dz);
            if (h < 14.0 && h > 0.01) {
                float rel = Mth.wrapDegrees((float) (Math.atan2(dx, dz) * Mth.RAD_TO_DEG) + guest.getYRot());
                float w = 1.0F - DemonTimeline.ease(70, 130, Math.abs(rel));
                targetYaw = rel * w;
                targetPitch = (float) (Math.atan2(dy, h) * Mth.RAD_TO_DEG) * w;
            }
        }
        float k = 1.0F - (float) Math.pow(0.85, dt);
        st[0] += (targetYaw - st[0]) * k;
        st[1] += (targetPitch - st[1]) * k;

        float speakAge = t - guest.speakAt();
        float speak = speakAge < 0 ? 0 : DemonTimeline.ease(0, 6, speakAge) * (1.0F - DemonTimeline.ease(56, 80, speakAge));
        float flickAge = t - guest.flickAt();
        float flick = flickAge >= 0 && flickAge < 14 ? DemonTimeline.ease(0, 5, flickAge) * (1.0F - DemonTimeline.ease(5, 14, flickAge)) : 0.0F;
        float breath = (float) Math.sin(t * 0.07F);

        // --- кости: положение и поворот по цепочке родителей ---
        Vector3f[] pos = new Vector3f[n];
        Quaternionf[] rot = new Quaternionf[n];
        for (int i = 0; i < n; i++) {
            Quaternionf local = localRotation(model.names[i], i, t, st[0], st[1], speak, flick, breath, variant);
            int p = model.parents[i];
            if (p < 0) {
                pos[i] = new Vector3f(model.pivots[i]);
                rot[i] = local;
            } else {
                pos[i] = new Vector3f(model.pivots[i]).sub(model.pivots[p]).rotate(rot[p]).add(pos[p]);
                rot[i] = new Quaternionf(rot[p]).mul(local);
            }
        }
        pos[indexOf(model, "hips")].y += 0.12F * breath;

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-guest.getYRot()));
        pose.scale(UNIT, UNIT, UNIT);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURES[variant]));
        for (int bone = 0; bone < n; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            Vector3f at = pos[bone];
            Vector3f pivot = model.pivots[bone];
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(rot[bone]);
            pose.translate(-pivot.x, -pivot.y, -pivot.z);
            model.draw(out, pose.last(), bone, light);
            pose.popPose();
        }
        pose.popPose();
    }

    private static int indexOf(DemonModel model, String name) {
        for (int i = 0; i < model.names.length; i++) if (model.names[i].equals(name)) return i;
        return 0;
    }

    /** Поворот кости относительно родителя: дыхание, взгляд, жесты, покачивание одежды. */
    private static Quaternionf localRotation(String name, int index, float t, float lookYaw, float lookPitch,
                                             float speak, float flick, float breath, int variant) {
        float side = name.endsWith("L") ? 1.0F : name.endsWith("R") ? -1.0F : 0.0F;
        float sway = (float) Math.sin(t * 0.08F + index * 1.7F);
        float sway2 = (float) Math.sin(t * 0.06F + index * 2.3F);
        switch (name) {
            case "spine":
                return xyz(2.0F + 1.0F * breath + 4.0F * speak, 0, 0);
            case "chest":
                return xyz(1.0F * breath, lookYaw * 0.2F, 0.5F * sway2);
            case "neck":
                return xyz(0, lookYaw * 0.2F, 0);
            case "head": {
                float scan = (float) Math.sin(t * 0.021F) * 8.0F * (1.0F - Math.min(1.0F, Math.abs(lookYaw) / 8.0F));
                float nod = (float) Math.sin(t * 0.55F) * 3.0F * speak;
                return xyz(lookPitch * 0.7F + nod + 1.5F * breath, Mth.clamp(lookYaw * 0.55F + scan, -60, 60), 2.0F * (float) Math.sin(t * 0.033F));
            }
            case "armL":
                return xyz(-34.0F + 1.5F * breath, 0, -3.0F);
            case "foreL":
                return xyz(-52.0F - 2.0F * sway, 0, 0);
            case "handL":
                return xyz(8.0F, 0, 0);
            case "armR": {
                float gesture = speak * (-30.0F + 10.0F * (float) Math.sin(t * 0.5F));
                return xyz(-34.0F + gesture - 26.0F * flick + 1.5F * breath, -10.0F * speak, 3.0F + 8.0F * speak);
            }
            case "foreR": {
                float gesture = speak * (-34.0F + 18.0F * (float) Math.sin(t * 0.5F + 1.0F));
                return xyz(-52.0F + gesture - 30.0F * flick - 2.0F * sway, 0, 0);
            }
            case "handR":
                return xyz(8.0F - 34.0F * flick - 10.0F * speak * (float) Math.sin(t * 0.6F), 0, 0);
            default:
                break;
        }
        if (name.startsWith("ear")) {
            return xyz(0, 0, side * (3.0F * sway + 8.0F * speak * (float) Math.sin(t * 0.7F)) + 0.0F);
        }
        if (name.startsWith("wing")) {
            return xyz(0, side * 4.0F * sway, side * (6.0F * (float) Math.sin(t * 0.12F) + 12.0F * speak));
        }
        if (name.startsWith("sway")) {
            float amp = name.contains("Braid") || name.contains("Tip") || name.contains("Cape") ? 5.0F : 3.0F;
            return xyz(amp * sway, 0, 0.6F * amp * sway2);
        }
        if (name.equals("tie") || name.equals("hat")) return xyz(1.2F * sway, 0, 0.8F * sway2);
        return new Quaternionf();
    }
}
