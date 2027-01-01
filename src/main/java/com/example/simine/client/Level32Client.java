package com.example.simine.client;

import com.example.simine.Sfx;
import com.example.simine.level32.Level32;
import com.example.simine.level32.QueenSayPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Клиент Уровня 32: беззвёздное небо с полумесяцем, катсцена прибытия и разговор с Королевой. */
public final class Level32Client {

    private static final int LENGTH = 230;

    private static int age = -1;
    private static CameraType before;
    private static float startYaw;

    private Level32Client() {}

    public static void init() {
        DimensionRenderingRegistry.registerDimensionEffects(ResourceLocation.fromNamespaceAndPath("simine", "level32"),
                new DimensionSpecialEffects(Float.NaN, true, DimensionSpecialEffects.SkyType.NONE, false, false) {
                    @Override
                    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
                        return color;
                    }

                    @Override
                    public boolean isFoggyAt(int x, int z) {
                        return false;
                    }
                });
        DimensionRenderingRegistry.registerSkyRenderer(Level32.DIM, Level32Client::sky);
        ClientPlayNetworking.registerGlobalReceiver(QueenSayPayload.TYPE,
                (payload, context) -> context.client().setScreen(new QueenScreen(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(Level32Client::tick);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (before != null) KeyMapping.releaseAll();
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    static void arrive() {
        age = 0;
    }

    private static void tick(Minecraft mc) {
        if (age < 0) return;
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) {
            finish(mc);
            return;
        }
        if (before == null) {
            // ждём, пока новый мир загрузится и закроется экран загрузки
            if (mc.level.dimension() != Level32.DIM || mc.screen != null) {
                if (++age > 600) finish(mc);
                return;
            }
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            startYaw = mc.player.getYRot();
            age = 0;
        }
        if (age == 5) mc.player.playSound(Sfx.of("ambient.cave"), 1.0F, 0.6F);
        if (age == 90 || age == 150) mc.player.playSound(Sfx.of("entity.skeleton.ambient"), 0.8F, 0.5F);
        if (++age > LENGTH || mc.level.dimension() != Level32.DIM) finish(mc);
    }

    private static void finish(Minecraft mc) {
        if (before != null) mc.options.setCameraType(before);
        before = null;
        age = -1;
    }

    private static float ease(float t, float a, float b) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return k * k * (3 - 2 * k);
    }

    // ------------------------------------------------------------------ камера

    public static Vec3 cameraPos(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (before == null || mc.player == null || mc.level == null) return null;
        float t = age + partial;
        Vec3 head = mc.player.getPosition(partial).add(0, 1.4, 0);
        double behind = Math.toRadians(startYaw - 90);
        Vec3 want;
        if (t < 80) {                       // лежит на земле и смотрит в небо
            want = mc.player.getPosition(partial).add(Math.cos(behind) * 0.4, 0.35 + ease(t, 30, 80) * 1.2, Math.sin(behind) * 0.4);
        } else {                            // облёт вверх между деревьями и спуск за спину
            float up = ease(t, 80, 140) * (1 - ease(t, 160, 225));
            double angle = behind + ease(t, 80, 215) * Math.PI * 2;
            double radius = 3.0 + up * 5.0;
            want = head.add(Math.cos(angle) * radius, 0.4 + up * 7.0, Math.sin(angle) * radius);
        }
        HitResult wall = mc.level.clip(new ClipContext(head, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return wall.getType() == HitResult.Type.MISS ? want
                : wall.getLocation().add(head.subtract(wall.getLocation()).normalize().scale(0.35));
    }

    public static Vec3 cameraTarget(float partial) {
        Minecraft mc = Minecraft.getInstance();
        float t = age + partial;
        Vec3 head = mc.player.getPosition(partial).add(0, 1.4, 0);
        Vec3 forward = Vec3.directionFromRotation(0, startYaw);
        Vec3 forest = head.add(forward.scale(20)).add(0, 3, 0);
        if (t < 80) {   // от луны медленно опускаем взгляд на лес
            Vec3 moon = cameraPos(partial).add(moonDirection().scale(40));
            return moon.lerp(forest, ease(t, 40, 80));
        }
        return forest.lerp(head, ease(t, 80, 100));
    }

    private static Vec3 moonDirection() {
        Vec3 forward = Vec3.directionFromRotation(0, startYaw);
        return new Vec3(forward.x, 1.1, forward.z).normalize();
    }

    // ------------------------------------------------------------------ небо и интерфейс

    /** Только полумесяц: ни звёзд, ни облаков. */
    private static void sky(WorldRenderContext context) {
        Matrix4f m = context.positionMatrix();
        Vec3 dir = before != null ? moonDirection() : new Vec3(0.25, 0.72, -0.65).normalize();
        Vec3 right = dir.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(dir).normalize();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int grid = 32;
        float cell = 3.2F / grid;
        for (int i = 0; i < grid; i++) {
            for (int j = 0; j < grid; j++) {
                float x = -1.6F + i * cell, y = -1.6F + j * cell, cx = x + cell / 2, cy = y + cell / 2;
                float r = Mth.sqrt(cx * cx + cy * cy);
                float bite = Mth.sqrt((cx - 0.48F) * (cx - 0.48F) + (cy - 0.22F) * (cy - 0.22F));
                int color, alpha;
                if (r <= 1.0F && bite > 0.92F) {
                    int shade = 232 - (((i * 7 + j * 13) % 5) * 7) - (int) (r * 28);
                    color = shade << 16 | shade << 8 | Math.min(255, shade + 18);
                    alpha = 255;
                } else if (r < 1.6F && bite > 0.75F) {   // холодное сияние
                    color = 0x8890D8;
                    alpha = (int) (Math.max(0, 1.6F - r) * 60);
                } else {
                    continue;
                }
                float[][] corners = {{x, y}, {x + cell, y}, {x + cell, y + cell}, {x, y + cell}};
                for (float[] c : corners) {
                    Vec3 p = dir.scale(100).add(right.scale(c[0] * 7)).add(up.scale(c[1] * 7));
                    out.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                            .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
                }
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void hud(GuiGraphics g, float partial) {
        if (age < 0 || before == null) return;
        Minecraft mc = Minecraft.getInstance();
        float t = age + partial;
        int w = g.guiWidth(), h = g.guiHeight(), bar = h / 9;
        int black = (int) (255 * (1 - ease(t, 5, 45)));
        if (black > 3) g.fill(0, 0, w, h, black << 24);   // пробуждение из темноты
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        String line = t > 45 && t < 100 ? "Пол остался где-то очень высоко."
                : t > 110 && t < 165 ? "Здесь всегда полночь."
                : t > 175 && t < 222 ? "Уровень 32" : null;
        if (line != null) g.drawString(mc.font, line, (w - mc.font.width(line)) / 2, h - bar / 2 - 4, 0xFFB8B0D0);
    }
}
