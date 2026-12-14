package com.example.simine.client;

import com.example.simine.GamblerDemon;
import com.example.simine.SiMine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

public class DemonRenderer extends EntityRenderer<GamblerDemon> {

    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/white.png");
    /** Размер: пиксель модели в блоках (голова на высоте около 3 блоков). */
    private static final float UNIT = 0.85F / 16.0F;

    public DemonRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(GamblerDemon demon) {
        return WHITE;
    }

    private static float ease(float from, float to, float t) {
        float u = Mth.clamp((t - from) / (to - from), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    @Override
    public void render(GamblerDemon demon, float yaw, float partial, PoseStack pose, MultiBufferSource buffer, int light) {
        float t = demon.tickCount + partial;
        float appear = ease(0, GamblerDemon.APPEAR_END, t);
        float vanish = ease(GamblerDemon.END - 25, GamblerDemon.END, t);
        float walking = ease(GamblerDemon.WALK_START - 4, GamblerDemon.WALK_START + 4, t)
                * (1.0F - ease(GamblerDemon.WALK_END - 4, GamblerDemon.WALK_END + 4, t));
        float talk = ease(GamblerDemon.APPEAR_END, GamblerDemon.APPEAR_END + 15, t)
                * (1.0F - ease(GamblerDemon.WALK_START - 15, GamblerDemon.WALK_START, t));
        float grab = ease(GamblerDemon.WALK_END, GamblerDemon.GRAB_END, t);
        float tear = ease(GamblerDemon.TEAR, GamblerDemon.TEAR + 6, t);
        float squeeze = ease(GamblerDemon.GRAB_END, GamblerDemon.TEAR, t) * (1.0F - tear);
        float stride = Mth.sin((t - GamblerDemon.WALK_START) * Mth.PI / GamblerDemon.STEP);
        float shake = Mth.sin(t * 7.0F) * squeeze;
        float armUp = Mth.lerp(tear, 60.0F * grab, 125.0F);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-demon.getYRot()));
        pose.translate(shake * 0.03F, (appear - 1.0F) * 1.2F + Mth.sin(t * 0.08F) * 0.03F + Math.abs(stride) * 0.1F * walking,
                GamblerDemon.FAR - GamblerDemon.distanceAt(t));

        pose.pushPose();
        float size = UNIT * Math.max(0.001F, appear * (1.0F - vanish));
        pose.scale(size, size, size);
        if (appear < 1.0F) pose.mulPose(Axis.YP.rotationDegrees((1.0F - appear) * 360.0F));

        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE));
        for (int group = 0; group < DemonMesh.PIVOTS.length; group++) {
            float[] pivot = DemonMesh.PIVOTS[group];
            pose.pushPose();
            pose.translate(pivot[0], pivot[1], pivot[2]);
            switch (group) {
                case DemonMesh.HEAD -> {
                    pose.mulPose(Axis.ZP.rotationDegrees(14.0F * talk * Mth.sin(t * 0.05F) + 4.0F * shake));
                    pose.mulPose(Axis.XP.rotationDegrees(14.0F * grab));
                }
                case DemonMesh.HALO -> pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.04F) * 8.0F + tear * (t - GamblerDemon.TEAR) * 9.0F));
                case DemonMesh.WINGL, DemonMesh.WINGR -> {
                    int side = group == DemonMesh.WINGL ? 1 : -1;
                    float open = Mth.sin(t * 0.12F) * 7.0F + 22.0F * grab + 18.0F * tear - 50.0F * (1.0F - appear);
                    pose.mulPose(Axis.ZP.rotationDegrees(side * open));
                    pose.mulPose(Axis.YP.rotationDegrees(side * (10.0F - 12.0F * grab)));
                }
                case DemonMesh.ARML, DemonMesh.ARMR -> {
                    int side = group == DemonMesh.ARML ? 1 : -1;
                    float swing = -side * stride * 22.0F * walking;
                    // правой рукой "аплодирует" своим словам
                    float gesture = side < 0 ? talk * (65.0F + 12.0F * Mth.sin(t * 0.22F)) : 0.0F;
                    pose.mulPose(Axis.XP.rotationDegrees(-(armUp + gesture + swing)));
                    pose.mulPose(Axis.ZP.rotationDegrees(side * (4.0F * (1.0F - grab) - 13.0F * grab + 30.0F * tear) + shake * 2.0F));
                }
                case DemonMesh.LEGL -> pose.mulPose(Axis.XP.rotationDegrees(stride * 28.0F * walking));
                case DemonMesh.LEGR -> pose.mulPose(Axis.XP.rotationDegrees(-stride * 28.0F * walking));
                case DemonMesh.CARDS -> {
                    pose.mulPose(Axis.YP.rotationDegrees(t * (3.0F + 9.0F * tear)));
                    float spread = 1.0F + 0.5F * grab + (1.0F - appear);
                    pose.scale(spread, 1.0F, spread);
                }
                default -> { }
            }
            pose.translate(-pivot[0], -pivot[1], -pivot[2]);
            for (float[] q : DemonMesh.QUADS) {
                if ((int) q[0] == group) prism(out, pose.last(), q, q[1] > 0 ? LightTexture.FULL_BRIGHT : light);
            }
            pose.popPose();
        }
        pose.popPose();

        // оторванная голова остаётся в руках
        Player victim = demon.level().getEntity(demon.targetId()) instanceof Player p ? p : null;
        if (t >= GamblerDemon.TEAR && vanish <= 0.0F && victim != null) {
            float a = armUp * Mth.DEG_TO_RAD;
            ItemStack head = new ItemStack(Items.PLAYER_HEAD);
            head.set(DataComponents.PROFILE, new ResolvableProfile(victim.getGameProfile()));
            pose.pushPose();
            pose.translate(0.0F, 41 * UNIT - 1.12F * Mth.cos(a) + 0.25F, 1.12F * Mth.sin(a));
            Minecraft.getInstance().getItemRenderer().renderStatic(head, ItemDisplayContext.NONE, light,
                    OverlayTexture.NO_OVERLAY, pose, buffer, demon.level(), demon.getId());
            pose.popPose();
        }
        pose.popPose();
    }

    /** Четырёхугольник, выдавленный по Z: шесть граней. */
    private static void prism(VertexConsumer out, PoseStack.Pose pose, float[] q, int light) {
        int r = (int) q[2], g = (int) q[3], b = (int) q[4];
        float z0 = q[5], z1 = q[6];
        float[][] v = new float[8][];
        for (int i = 0; i < 4; i++) {
            v[i] = new float[]{q[7 + i * 2], q[8 + i * 2], z1};
            v[i + 4] = new float[]{q[7 + i * 2], q[8 + i * 2], z0};
        }
        face(out, pose, light, r, g, b, v[0], v[1], v[2], v[3], 0, 0, 1);
        face(out, pose, light, r, g, b, v[5], v[4], v[7], v[6], 0, 0, -1);
        face(out, pose, light, r, g, b, v[4], v[5], v[1], v[0], 0, -1, 0);
        face(out, pose, light, r, g, b, v[3], v[2], v[6], v[7], 0, 1, 0);
        face(out, pose, light, r, g, b, v[4], v[0], v[3], v[7], -1, 0, 0);
        face(out, pose, light, r, g, b, v[1], v[5], v[6], v[2], 1, 0, 0);
    }

    private static void face(VertexConsumer out, PoseStack.Pose pose, int light, int r, int g, int b,
                             float[] a, float[] c, float[] d, float[] e, float nx, float ny, float nz) {
        for (float[] p : new float[][]{a, c, d, e}) {
            out.addVertex(pose, p[0], p[1], p[2]).setColor(r, g, b, 255).setUv(0.5F, 0.5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        }
    }
}
