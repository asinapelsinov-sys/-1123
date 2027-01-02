package com.example.simine.client;

import com.example.simine.level32.PitPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Зрелище провала: столб света, кувыркающиеся куски пола, воронка душ на дне и дрожь камеры. */
public final class PitClient {

    private static final int DEBRIS_LIFE = 55;

    private static final class Debris {
        Vec3 pos, old, speed;
        final BlockState state;
        final float spinX, spinZ;
        int age;

        Debris(Vec3 pos, Vec3 speed, BlockState state, float spinX, float spinZ) {
            this.pos = this.old = pos;
            this.speed = speed;
            this.state = state;
            this.spinX = spinX;
            this.spinZ = spinZ;
        }
    }

    private static final class Pit {
        int age;
        int collapsed = -1;   // тиков с начала обрушения
        int open;             // сколько ещё ждать новостей об открытой яме
        boolean ritual;
    }

    private static final List<Debris> DEBRIS = new ArrayList<>();
    private static final Map<BlockPos, Pit> PITS = new HashMap<>();
    private static Object world;

    private PitClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(PitPayload.TYPE, (payload, context) -> receive(payload));
        ClientTickEvents.END_CLIENT_TICK.register(PitClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(PitClient::render);
    }

    private static void receive(PitPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (world != mc.level) {
            world = mc.level;
            PITS.clear();
            DEBRIS.clear();
        }
        if (payload.stage() == PitPayload.CLOSE) {
            PITS.remove(payload.center());
            return;
        }
        Pit pit = PITS.computeIfAbsent(payload.center(), c -> new Pit());
        pit.ritual = payload.ritual();
        pit.open = 100;
        if (payload.stage() == PitPayload.OPEN && pit.collapsed < 0) pit.collapsed = 100;
        if (payload.stage() != PitPayload.COLLAPSE) return;
        if (pit.collapsed < 0) pit.collapsed = 0;
        Vec3 mid = Vec3.atCenterOf(payload.center());
        var random = mc.level.random;
        for (PitPayload.Piece piece : payload.pieces()) {
            BlockState state = Block.stateById(piece.state());
            Vec3 at = Vec3.atCenterOf(piece.pos());
            Vec3 in = mid.subtract(at).multiply(0.02, 0, 0.02);
            if (state.getRenderShape() == RenderShape.MODEL) {
                // кусок слегка подбрасывает, а потом засасывает к середине
                DEBRIS.add(new Debris(at, in.add(0, 0.12 + random.nextDouble() * 0.22, 0), state,
                        (random.nextFloat() - 0.5F) * 24, (random.nextFloat() - 0.5F) * 24));
            }
        }
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.level != world) {
            PITS.clear();
            DEBRIS.clear();
            return;
        }
        if (mc.isPaused()) return;
        DEBRIS.removeIf(d -> {
            d.old = d.pos;
            d.pos = d.pos.add(d.speed);
            d.speed = d.speed.add(0, -0.028, 0);
            return ++d.age > DEBRIS_LIFE;
        });
        var random = mc.level.random;
        PITS.entrySet().removeIf(entry -> {
            BlockPos c = entry.getKey();
            Pit pit = entry.getValue();
            pit.age++;
            if (pit.collapsed >= 0) {
                pit.collapsed++;
                if (pit.ritual) {   // искры душ спиралью уходят вниз
                    for (int i = 0; i < 2; i++) {
                        double a = pit.age * 0.3 + i * Math.PI;
                        double r = 2.2 - (pit.age % 30) / 16.0;
                        mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, c.getX() + 0.5 + Math.cos(a) * r,
                                c.getY() + 0.6, c.getZ() + 0.5 + Math.sin(a) * r, 0, -0.08, 0);
                    }
                    if (random.nextInt(3) == 0) {
                        mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, c.getX() + random.nextDouble() * 3 - 1,
                                c.getY() - 5, c.getZ() + random.nextDouble() * 3 - 1, 0, 0.12, 0);
                    }
                }
            }
            return --pit.open <= 0;
        });
    }

    /** Дрожь камеры рядом с проваливающимся полом, в градусах. */
    public static float shake(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return 0;
        float most = 0;
        for (Map.Entry<BlockPos, Pit> entry : PITS.entrySet()) {
            Pit pit = entry.getValue();
            float power = pit.collapsed < 0 ? Math.min(1.0F, pit.age / 70.0F) * 0.5F
                    : Math.max(0.0F, 1.0F - pit.collapsed / 35.0F) * 2.2F;
            double far = Math.sqrt(entry.getKey().distSqr(mc.player.blockPosition()));
            most = Math.max(most, power * (float) Math.max(0, 1 - far / 20));
        }
        return most * Mth.sin((mc.player.tickCount + partial) * 2.7F);
    }

    private static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level != world || (PITS.isEmpty() && DEBRIS.isEmpty()) || context.consumers() == null) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 cam = context.camera().getPosition();
        PoseStack stack = context.matrixStack();
        for (Debris d : DEBRIS) {
            Vec3 at = d.old.lerp(d.pos, partial);
            float age = d.age + partial;
            float size = 0.9F * Mth.clamp((DEBRIS_LIFE - age) / 20.0F, 0.0F, 1.0F);
            stack.pushPose();
            stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            stack.mulPose(Axis.XP.rotationDegrees(d.spinX * age));
            stack.mulPose(Axis.ZP.rotationDegrees(d.spinZ * age));
            stack.scale(size, size, size);
            stack.translate(-0.5, -0.5, -0.5);
            mc.getBlockRenderer().renderSingleBlock(d.state, stack, context.consumers(), 0x00A000A0, OverlayTexture.NO_OVERLAY);
            stack.popPose();
        }
        for (Map.Entry<BlockPos, Pit> entry : PITS.entrySet()) {
            Pit pit = entry.getValue();
            if (!pit.ritual) continue;
            Vec3 c = Vec3.atBottomCenterOf(entry.getKey()).subtract(cam);
            float time = pit.age + partial;
            Glow glow = new Glow(stack.last().pose());
            if (pit.collapsed < 0) {   // печать на полу
                float k = Mth.clamp(time / 55.0F, 0.0F, 1.0F);
                glow.ring(c.add(0, 1.04, 0), 2.35F * k, 2.5F * k, time * 0.04F, 0x66DDFF, (int) (200 * k));
                glow.ring(c.add(0, 1.05, 0), 1.35F * k, 1.45F * k, -time * 0.07F, 0xB070FF, (int) (220 * k));
                for (int i = 0; i < 4; i++) {
                    glow.strip(c.add(0, 1.06, 0), i * Mth.HALF_PI + time * 0.02F, 1.4F * k, 0.05F, 0xB070FF, (int) (180 * k));
                }
            } else {
                for (int i = 0; i < 6; i++) {   // воронка
                    float deep = (i + (time * 0.04F) % 1.0F) / 6.0F;
                    float r = 2.0F * (1 - deep * 0.75F);
                    glow.ring(c.add(0, 0.6 - deep * 5.4, 0), r - 0.28F, r, time * (0.08F + i * 0.015F), i % 2 == 0 ? 0x7A3CE0 : 0x3CC8E0,
                            (int) (170 * (1 - deep * 0.5F)));
                }
                float beam = Math.max(0.0F, 1.0F - (pit.collapsed + partial) / 50.0F);
                if (beam > 0) glow.beam(c.add(0, -4, 0), 1.3F * beam, 30, 0x9FE8FF, (int) (110 * beam));
            }
            glow.draw();
        }
    }
}
