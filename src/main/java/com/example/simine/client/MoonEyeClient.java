package com.example.simine.client;

import com.example.simine.Sfx;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Событие «Глаз луны»: луна вырастает, открывает глаз, оглядывается и закрывает его. */
public final class MoonEyeClient {

    private static final int LENGTH = 200;   // 10 секунд
    private static final int GRID = 64;
    private static int age = -1;
    private static Vec3 fallback;            // где показать луну днём

    private MoonEyeClient() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(MoonEyeClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> age = -1);
        WorldRenderEvents.AFTER_ENTITIES.register(MoonEyeClient::render);
    }

    static void start() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Vec3 look = Vec3.directionFromRotation(-35.0F, mc.player.getYRot());
        fallback = look.normalize();
        age = 0;
    }

    private static void tick(Minecraft mc) {
        if (age < 0 || mc.isPaused()) return;
        if (mc.level == null || ++age > LENGTH) {
            age = -1;
            return;
        }
        if (age == 1) sound(mc, "ambient.cave", 1.0F, 0.6F);
        if (age == 36 || age == 60 || age == 110 || age == 140) sound(mc, "entity.warden.heartbeat", 1.0F, 0.7F);
        if (age == 40) sound(mc, "entity.elder_guardian.curse", 0.5F, 0.5F);
    }

    private static void sound(Minecraft mc, String id, float volume, float pitch) {
        if (mc.player != null) mc.player.playSound(Sfx.of(id), volume, pitch);
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }

    /** Насколько открыт глаз: открытие, одно моргание в середине, закрытие. */
    private static float openness(float t) {
        float open = smooth((t - 36) / 24.0F) * (1.0F - smooth((t - 150) / 22.0F));
        float blink = Math.max(0.0F, 1.0F - Math.abs(t - 108) / 5.0F);
        return open * (1.0F - blink);
    }

    /** Взгляд: влево, вправо, вниз и прямо на зрителя. */
    private static float gazeX(float t) {
        return -0.24F * smooth((t - 66) / 6.0F) + 0.48F * smooth((t - 86) / 7.0F) - 0.24F * smooth((t - 114) / 8.0F);
    }

    private static float gazeY(float t) {
        return -0.09F * (smooth((t - 100) / 5.0F) - smooth((t - 126) / 8.0F));
    }

    private static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (age < 0 || mc.level == null || !mc.level.dimensionType().hasSkyLight()) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        float t = age + partial;
        float fade = smooth(t / 15.0F) * (1.0F - smooth((t - 178) / 22.0F));

        // настоящая луна: та же дуга, что и в небе игры
        double angle = mc.level.getTimeOfDay(partial) * Math.PI * 2;
        Vec3 dir = new Vec3(Math.sin(angle), -Math.cos(angle), 0);
        Vec3 right = new Vec3(0, 0, 1);
        if (dir.y < 0.2) {
            dir = fallback;
            right = dir.cross(new Vec3(0, 1, 0)).normalize();
        }
        Vec3 up = right.cross(dir).normalize();
        if (up.y < 0) up = up.scale(-1);

        float distance = mc.options.getEffectiveRenderDistance() * 16.0F;
        float size = distance * (0.055F + 0.13F * smooth(t / 36.0F) * (1.0F - smooth((t - 172) / 28.0F)));
        Matrix4f m = context.matrixStack().last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Sky sky = new Sky(out, m, dir.scale(distance), right.scale(size), up.scale(size));
        float open = openness(t), gx = gazeX(t), gy = gazeY(t);
        float cell = 2.0F / GRID;
        for (int i = -16; i < GRID + 16; i++) {
            for (int j = -16; j < GRID + 16; j++) {
                float x = -1 + i * cell, y = -1 + j * cell;
                float cx = x + cell / 2, cy = y + cell / 2;
                float r = Mth.sqrt(cx * cx + cy * cy);
                if (r > 1.0F) {   // свечение вокруг
                    if (r < 1.5F) sky.cell(x, y, cell, 0x9060D0, (int) (70 * fade * open * (1.5F - r) * 2));
                    continue;
                }
                sky.cell(x, y, cell, pixel(i, j, cx, cy, r, open, gx, gy), (int) (255 * fade));
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static int pixel(int i, int j, float x, float y, float r, float open, float gx, float gy) {
        // поверхность луны: крупные пятна кратеров и мелкая зернистость
        int grain = ((i / 2 * 73856093) ^ (j / 2 * 19349663)) >>> 4 & 15;
        float crater = Mth.sin(x * 7 + 1) * Mth.sin(y * 6 + 2) + Mth.sin((x + y) * 11);
        int shade = Mth.clamp((int) (215 - grain - (crater > 0.7F ? 45 : 0) - r * r * 35), 0, 255);
        int moon = rgb(shade, shade, Math.min(255, shade + 14));

        float across = x / 0.82F;
        if (Math.abs(across) >= 1) return moon;
        float arc = 1 - across * across;
        float lid = 0.52F * open * arc;
        float crease = Math.abs(y) - lid;
        if (crease > 0) {   // веки: тёмный контур по разрезу глаза
            if (crease < 0.07F) return open > 0.02F ? 0x241530 : 0x5A5468;
            return moon;
        }
        float ix = x - gx, iy = y - gy;
        float iris = Mth.sqrt(ix * ix + iy * iy);
        if (Math.abs(ix) < 0.055F && Math.abs(iy) < 0.24F * (1 - Math.abs(ix) / 0.07F)) return 0x050008;   // зрачок
        if ((ix + 0.11F) * (ix + 0.11F) + (iy - 0.12F) * (iy - 0.12F) < 0.0032F) return 0xFFFFFF;          // блик
        if (iris < 0.31F) {
            if (iris > 0.27F) return 0x2A0848;
            int ray = (int) ((Mth.atan2(iy, ix) + Math.PI) * 9) & 1;
            return rgb(120 + ray * 50 + (int) (iris * 250), 30 + ray * 10, 190 + ray * 30);
        }
        float vein = Mth.sin(y * 31 + Mth.sin(x * 9) * 3);
        if (Math.abs(x) > 0.42F && vein > 0.9F) return 0xC04050;
        int white = 240 - (int) (Math.abs(across) * 60) - (lid - Math.abs(y) < 0.08F ? 50 : 0);
        return rgb(white, white - 12, white - 8);
    }

    private static int rgb(int r, int g, int b) {
        return Mth.clamp(r, 0, 255) << 16 | Mth.clamp(g, 0, 255) << 8 | Mth.clamp(b, 0, 255);
    }

    private record Sky(BufferBuilder out, Matrix4f m, Vec3 center, Vec3 right, Vec3 up) {
        void cell(float x, float y, float size, int color, int alpha) {
            if (alpha <= 0) return;
            corner(x, y, color, alpha);
            corner(x + size, y, color, alpha);
            corner(x + size, y + size, color, alpha);
            corner(x, y + size, color, alpha);
        }

        private void corner(float x, float y, int color, int alpha) {
            out.addVertex(m, (float) (center.x + right.x * x + up.x * y), (float) (center.y + right.y * x + up.y * y),
                            (float) (center.z + right.z * x + up.z * y))
                    .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, Math.min(255, alpha));
        }
    }
}
