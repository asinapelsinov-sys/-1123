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
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Клиент Уровня 32: беззвёздное небо с полумесяцем, катсцена прибытия и разговор с Королевой. */
public final class Level32Client {

    private static final int LENGTH = 230;

    private static final int FALL_LIMIT = 80;

    private static int age = -1;
    private static int falling = -1;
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
        PitClient.init();
        WorldRenderEvents.AFTER_TRANSLUCENT.register(Level32Client::mist);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (before != null) KeyMapping.releaseAll();
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    static void arrive() {
        age = 0;
        falling = -1;
    }

    /** Провалился в яму: темнота, несущиеся мимо огни и свист ветра. */
    static void fall() {
        falling = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.playSound(Sfx.of("item.elytra.flying"), 1.0F, 0.6F);
        mc.player.playSound(Sfx.of("block.portal.trigger"), 0.6F, 0.6F);
    }

    private static void tick(Minecraft mc) {
        if (falling >= 0 && (++falling > FALL_LIMIT || mc.player == null || !mc.player.isAlive())) falling = -1;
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
        if (age == 1) {   // удар о землю
            mc.player.playSound(Sfx.of("entity.generic.explode"), 0.7F, 0.5F);
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI / 24;
                mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, mc.player.getX(), mc.player.getY() + 0.15,
                        mc.player.getZ(), Math.cos(a) * 0.25, 0.01, Math.sin(a) * 0.25);
            }
        }
        if (age == 20 || age == 38 || age == 56) mc.player.playSound(Sfx.of("entity.warden.heartbeat"), 1.0F, 0.8F);
        if (age > 55 && age < 200) {   // огоньки кружат вокруг и поднимаются
            for (int i = 0; i < 2; i++) {
                double a = age * 0.14 + i * Math.PI;
                double up = (age % 60) / 25.0;
                mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, mc.player.getX() + Math.cos(a) * 1.4,
                        mc.player.getY() + up, mc.player.getZ() + Math.sin(a) * 1.4, 0, 0.015, 0);
            }
        }
        if (age == 5) mc.player.playSound(Sfx.of("ambient.cave"), 1.0F, 0.6F);
        if (age == 175) mc.player.playSound(Sfx.of("block.bell.resonate"), 1.0F, 0.5F);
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
        if (t < 22) {   // тряска после удара
            float power = (1 - t / 22.0F) * 0.18F;
            want = want.add(Mth.sin(t * 4.1F) * power, Math.abs(Mth.sin(t * 2.7F)) * power, Mth.cos(t * 3.3F) * power);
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
        Vec3 dir = before != null ? moonDirection() : Level32.MOON;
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
        if (falling >= 0) tunnel(g, falling + partial);
        if (age < 0 || before == null) return;
        Minecraft mc = Minecraft.getInstance();
        float t = age + partial;
        int w = g.guiWidth(), h = g.guiHeight(), bar = (int) (h / 9 * ease(t, 0, 18) * (1 - ease(t, 215, 230)));
        int black = (int) (255 * (1 - ease(t, 5, 45)));
        if (black > 3) g.fill(0, 0, w, h, black << 24);   // пробуждение из темноты
        int flash = (int) (200 * (1 - ease(t, 0, 12)));
        if (flash > 3) g.fill(0, 0, w, h, flash << 24 | 0xA890FF);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        String line = t > 45 && t < 100 ? "Пол остался где-то очень высоко."
                : t > 110 && t < 165 ? "Здесь всегда полночь." : null;
        if (line != null) {   // печатается по буквам
            float from = t < 105 ? 45 : 110;
            String typed = line.substring(0, Math.min(line.length(), (int) ((t - from) * 1.2F)));
            g.drawString(mc.font, typed, (w - mc.font.width(line)) / 2, h - h / 18 - 4, 0xFFB8B0D0);
        }
        title(g, mc, t);
    }

    /** Крупное название уровня с расходящимися чертами. */
    private static void title(GuiGraphics g, Minecraft mc, float t) {
        float shown = ease(t, 170, 190) * (1 - ease(t, 212, 228));
        int alpha = (int) (255 * shown);
        if (alpha < 8) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 3;
        String name = "УРОВЕНЬ 32", sub = "лес, где не наступает утро";
        float scale = 3.0F + 0.35F * (1 - ease(t, 170, 228));
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(mc.font, name, -mc.font.width(name) / 2, -4, alpha << 24 | 0xE6DCFF);
        g.pose().popPose();
        int half = (int) (110 * ease(t, 172, 200));
        g.fill(cx - half, cy + 18, cx + half, cy + 19, alpha << 24 | 0x8F6CD0);
        g.drawString(mc.font, sub, cx - mc.font.width(sub) / 2, cy + 25, alpha << 24 | 0x9C93B8);
    }

    /** Полёт вниз: тьма и огни, несущиеся из середины экрана. */
    private static void tunnel(GuiGraphics g, float t) {
        int w = g.guiWidth(), h = g.guiHeight();
        int dark = (int) (255 * ease(t, 0, 14));
        if (dark > 3) g.fill(0, 0, w, h, dark << 24 | 0x05020A);
        float reach = Mth.sqrt(w * w + h * h) / 2.0F;
        for (int i = 0; i < 90; i++) {
            float angle = i * 2.39996F + t * 0.012F;
            float k = (i * 0.137F + t * (0.025F + (i % 5) * 0.006F)) % 1.0F;
            for (int tail = 0; tail < 5; tail++) {
                float d = Math.max(0, k * k - tail * 0.018F) * reach;
                int x = (int) (w / 2.0F + Mth.cos(angle) * d), y = (int) (h / 2.0F + Mth.sin(angle) * d);
                int alpha = (int) (220 * k * (1 - tail / 5.0F) * ease(t, 3, 16));
                int size = k > 0.6F ? 3 : 2;
                if (alpha > 8) g.fill(x, y, x + size, y + size, alpha << 24 | (i % 3 == 0 ? 0x6FE6F0 : 0xA070E8));
            }
        }
        if (t > 14) {
            Minecraft mc = Minecraft.getInstance();
            String text = "Пол забыл, что он пол...";
            g.drawString(mc.font, text, (w - mc.font.width(text)) / 2, h / 2 - 4, 0xFFD8CCF0);
        }
    }

    // ------------------------------------------------------------------ туман

    /** Клочья тумана, медленно плывущие над самой землёй. */
    private static void mist(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level32.DIM) return;
        Vec3 cam = context.camera().getPosition();
        float time = (mc.level.getGameTime() % 240000) + mc.getTimer().getGameTimeDeltaPartialTick(false);
        int cell = 7, range = 5;
        int baseX = Mth.floor(cam.x / cell), baseZ = Mth.floor(cam.z / cell);
        Glow glow = new Glow(context.matrixStack().last().pose());
        for (int i = -range; i <= range; i++) {
            for (int j = -range; j <= range; j++) {
                int cx = baseX + i, cz = baseZ + j;
                int seed = Math.floorMod(cx * 734287 + cz * 912931, 1000);
                for (int layer = 0; layer < 2; layer++) {
                    float phase = time * 0.006F + seed + layer * 2.1F;
                    double x = (cx + 0.5) * cell + Mth.sin(phase) * 3;
                    double z = (cz + 0.5) * cell + Mth.cos(phase * 0.8F) * 3;
                    double y = Level32.GROUND + 0.25 + layer * 0.65 + Mth.sin(phase * 1.7F) * 0.15;
                    double far = Math.sqrt((x - cam.x) * (x - cam.x) + (z - cam.z) * (z - cam.z));
                    int alpha = (int) ((layer == 0 ? 70 : 40) * Mth.clamp(1 - far / (cell * range), 0, 1));
                    if (alpha > 2) glow.puff(new Vec3(x - cam.x, y - cam.y, z - cam.z), 4.5F + seed % 3, 0x8A90B8, alpha);
                }
            }
        }
        glow.draw();
    }
}
