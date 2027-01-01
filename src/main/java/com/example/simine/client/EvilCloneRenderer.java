package com.example.simine.client;

import com.example.simine.boss.EvilCloneEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Копия рисуется ванильным рендером игрока: тот же скин и тип рук, плащ, броня, предметы,
 * приседание и ник над головой. Отличить на глаз нельзя.
 */
public class EvilCloneRenderer extends EntityRenderer<EvilCloneEntity> {

    private static final class Twin {
        RemotePlayer player;
        int tick = -1;
    }

    private final Map<EvilCloneEntity, Twin> twins = new WeakHashMap<>();

    public EvilCloneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5F;
    }

    @Override
    public ResourceLocation getTextureLocation(EvilCloneEntity e) {
        return ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    }

    @Override
    public void render(EvilCloneEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        Minecraft mc = Minecraft.getInstance();
        UUID owner = e.owner();
        if (owner == null || mc.getConnection() == null || !(e.level() instanceof ClientLevel level)) return;
        PlayerInfo info = mc.getConnection().getPlayerInfo(owner);
        if (info == null) return;
        Twin twin = twins.computeIfAbsent(e, key -> new Twin());
        if (twin.player == null) twin.player = create(level, info.getProfile(), owner);
        RemotePlayer p = twin.player;
        if (twin.tick != e.tickCount) {
            twin.tick = e.tickCount;
            float moved = (float) Math.sqrt((e.getX() - e.xo) * (e.getX() - e.xo) + (e.getZ() - e.zo) * (e.getZ() - e.zo));
            p.walkAnimation.update(Math.min(moved * 4.0F, 1.0F), 0.4F);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot != EquipmentSlot.BODY) p.setItemSlot(slot, e.getItemBySlot(slot));
            }
        }
        p.setPos(e.getX(), e.getY(), e.getZ());
        p.xo = p.xOld = e.xo;
        p.yo = p.yOld = e.yo;
        p.zo = p.zOld = e.zo;
        p.xCloak = p.xCloakO = e.getX();   // иначе плащ улетает в начало координат
        p.yCloak = p.yCloakO = e.getY();
        p.zCloak = p.zCloakO = e.getZ();
        p.setYRot(e.getYRot());
        p.yRotO = e.yRotO;
        p.setXRot(e.getXRot());
        p.xRotO = e.xRotO;
        p.yHeadRot = e.yHeadRot;
        p.yHeadRotO = e.yHeadRotO;
        p.yBodyRot = e.yBodyRot;
        p.yBodyRotO = e.yBodyRotO;
        p.tickCount = e.tickCount;
        p.hurtTime = e.hurtTime;
        p.deathTime = e.deathTime;
        p.attackAnim = e.attackAnim;
        p.oAttackAnim = e.oAttackAnim;
        p.swingingArm = e.swingingArm;
        p.setOnGround(e.onGround());
        p.setSharedFlagOnFire(e.isOnFire());
        p.setShiftKeyDown(e.isShiftKeyDown());
        p.setPose(e.isShiftKeyDown() ? Pose.CROUCHING : Pose.STANDING);

        float age = e.portalAge(partial);
        double step = 0;
        if (age < EvilCloneEntity.PORTAL_TICKS + 35) {
            portal(e, age, stack, buffers);
            if (age < 12) return;   // ещё по ту сторону
            double out = Mth.clamp((age - 12) / (EvilCloneEntity.PORTAL_TICKS - 12), 0.0F, 1.0F);
            step = (1 - out) * 0.9;
        }

        var renderer = mc.getEntityRenderDispatcher().getRenderer(p);
        Vec3 offset = renderer.getRenderOffset(p, partial);
        stack.pushPose();
        Vec3 back = Vec3.directionFromRotation(0, e.yBodyRot).scale(-step);
        stack.translate(offset.x + back.x, offset.y, offset.z + back.z);
        renderer.render(p, Mth.rotLerp(partial, e.yRotO, e.getYRot()), partial, stack, buffers, light);
        stack.popPose();
    }

    /** Вертикальный овальный портал с закрученными рукавами за спиной выходящего. */
    private void portal(EvilCloneEntity e, float age, PoseStack stack, MultiBufferSource buffers) {
        float open = Mth.clamp(age / 10.0F, 0, 1) * Mth.clamp((EvilCloneEntity.PORTAL_TICKS + 35 - age) / 14.0F, 0, 1);
        if (open <= 0) return;
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(-e.yBodyRot));
        stack.translate(0.0, 1.1, -0.45);
        Matrix4f m = stack.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        ring(out, m, 0, 1.0F * open, 0.000F, 0xF0140426);
        ring(out, m, 1.0F * open, 1.12F * open, 0.001F, 0xFF8A2CF0);
        ring(out, m, 1.12F * open, 1.30F * open, -0.001F, 0x60B060FF);
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 14; i++) {
                float a0 = arm * 2.094F + i * 0.32F - age * 0.22F, a1 = a0 + 0.3F;
                float r0 = i / 15.0F * open, r1 = (i + 1) / 15.0F * open;
                for (float z : new float[]{0.004F, -0.004F}) {
                    point(out, m, a0, r0, z, 0xB07A20D8);
                    point(out, m, a1, r1, z, 0xB07A20D8);
                    point(out, m, a1 + 0.35F, r1, z, 0x80C080FF);
                    point(out, m, a0 + 0.35F, r0, z, 0x80C080FF);
                }
            }
        }
        stack.popPose();
    }

    private static void ring(VertexConsumer out, Matrix4f m, float inner, float outer, float z, int color) {
        for (int i = 0; i < 28; i++) {
            float a0 = Mth.TWO_PI * i / 28, a1 = Mth.TWO_PI * (i + 1) / 28;
            point(out, m, a0, inner, z, color);
            point(out, m, a1, inner, z, color);
            point(out, m, a1, outer, z, color);
            point(out, m, a0, outer, z, color);
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, float angle, float radius, float z, int color) {
        out.addVertex(m, Mth.cos(angle) * radius * 0.65F, Mth.sin(angle) * radius * 1.15F, z).setColor(color);
    }

    private static RemotePlayer create(ClientLevel level, GameProfile profile, UUID owner) {
        return new RemotePlayer(level, profile) {
            @Override
            public boolean isModelPartShown(PlayerModelPart part) {
                Player original = level.getPlayerByUUID(owner);
                return original == null || original.isModelPartShown(part);
            }
        };
    }
}
