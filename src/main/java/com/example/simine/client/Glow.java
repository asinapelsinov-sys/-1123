package com.example.simine.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Полупрозрачные светящиеся фигуры в мире. Координаты - относительно камеры. */
final class Glow {

    private final Matrix4f m;
    private final BufferBuilder out;

    Glow(Matrix4f m) {
        this.m = m;
        this.out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private void vertex(double x, double y, double z, int color, int alpha) {
        out.addVertex(m, (float) x, (float) y, (float) z)
                .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, Mth.clamp(alpha, 0, 255));
    }

    /** Рваное кольцо в горизонтальной плоскости. */
    void ring(Vec3 c, float inner, float outer, float turn, int color, int alpha) {
        int parts = 32;
        for (int i = 0; i < parts; i++) {
            if (i % 8 == 7) continue;
            float a = turn + i * Mth.TWO_PI / parts, b = turn + (i + 1) * Mth.TWO_PI / parts;
            vertex(c.x + Mth.cos(a) * inner, c.y, c.z + Mth.sin(a) * inner, color, alpha / 3);
            vertex(c.x + Mth.cos(a) * outer, c.y, c.z + Mth.sin(a) * outer, color, alpha);
            vertex(c.x + Mth.cos(b) * outer, c.y, c.z + Mth.sin(b) * outer, color, alpha);
            vertex(c.x + Mth.cos(b) * inner, c.y, c.z + Mth.sin(b) * inner, color, alpha / 3);
        }
    }

    /** Полоска от центра в сторону. */
    void strip(Vec3 c, float angle, float length, float half, int color, int alpha) {
        double dx = Mth.cos(angle), dz = Mth.sin(angle);
        vertex(c.x - dz * half, c.y, c.z + dx * half, color, alpha);
        vertex(c.x + dx * length - dz * half, c.y, c.z + dz * length + dx * half, color, alpha);
        vertex(c.x + dx * length + dz * half, c.y, c.z + dz * length - dx * half, color, alpha);
        vertex(c.x + dz * half, c.y, c.z - dx * half, color, alpha);
    }

    /** Столб света, тающий кверху. */
    void beam(Vec3 c, float radius, float height, int color, int alpha) {
        int parts = 12;
        for (int i = 0; i < parts; i++) {
            float a = i * Mth.TWO_PI / parts, b = (i + 1) * Mth.TWO_PI / parts;
            vertex(c.x + Mth.cos(a) * radius, c.y, c.z + Mth.sin(a) * radius, color, alpha);
            vertex(c.x + Mth.cos(b) * radius, c.y, c.z + Mth.sin(b) * radius, color, alpha);
            vertex(c.x + Mth.cos(b) * radius, c.y + height, c.z + Mth.sin(b) * radius, color, 0);
            vertex(c.x + Mth.cos(a) * radius, c.y + height, c.z + Mth.sin(a) * radius, color, 0);
        }
    }

    /** Мягкое горизонтальное пятно тумана: плотное в середине, прозрачное по краям. */
    void puff(Vec3 c, float radius, int color, int alpha) {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                vertex(c.x, c.y, c.z, color, alpha);
                vertex(c.x + sx * radius, c.y, c.z, color, 0);
                vertex(c.x + sx * radius, c.y, c.z + sz * radius, color, 0);
                vertex(c.x, c.y, c.z + sz * radius, color, 0);
            }
        }
    }

    void draw() {
        MeshData mesh = out.build();
        if (mesh == null) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(mesh);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
