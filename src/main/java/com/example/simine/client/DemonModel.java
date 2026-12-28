package com.example.simine.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Кости и блоки демона из assets/simine/demon_model.txt. */
final class DemonModel {

    /** Порядок углов граней: индекс = x + 2*y + 4*z (0 - минимум, 1 - максимум). */
    private static final int[][] CORNERS = {
            {6, 7, 5, 4}, {3, 2, 0, 1}, {2, 6, 4, 0}, {7, 3, 1, 5}, {2, 3, 7, 6}, {4, 5, 1, 0}};
    private static final float[][] NORMALS = {
            {0, 0, 1}, {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

    /** Грань: 4 вершины по 5 чисел (x, y, z, u, v) и нормаль. */
    record Face(float[] v, Vector3f normal) { }
    record Cube(boolean glow, Face[] faces) { }

    final String[] names;
    final int[] parents;
    final Vector3f[] pivots;
    final List<List<Cube>> cubes = new ArrayList<>();

    private static final java.util.Map<String, DemonModel> CACHE = new java.util.HashMap<>();

    static DemonModel get(String path) {
        return CACHE.computeIfAbsent(path, DemonModel::load);
    }

    /** Рисует все блоки одной кости. */
    void draw(com.mojang.blaze3d.vertex.VertexConsumer out, com.mojang.blaze3d.vertex.PoseStack.Pose pose,
              int bone, int light) {
        for (Cube cube : cubes.get(bone)) {
            int lit = cube.glow() ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light;
            for (Face face : cube.faces()) {
                float[] v = face.v();
                Vector3f n = face.normal();
                // углы в порядке против часовой стрелки, если смотреть снаружи (для отсечения задних граней)
                for (int i : new int[]{0, 15, 10, 5}) {
                    out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(255, 255, 255, 255)
                            .setUv(v[i + 3], v[i + 4])
                            .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                            .setLight(lit).setNormal(pose, n.x, n.y, n.z);
                }
            }
        }
    }

    private DemonModel(int bones) {
        names = new String[bones];
        parents = new int[bones];
        pivots = new Vector3f[bones];
        for (int i = 0; i < bones; i++) cubes.add(new ArrayList<>());
    }

    private static DemonModel load(String path) {
        try (InputStream in = DemonModel.class.getResourceAsStream(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String[] head = reader.readLine().split(" ");
            int bones = Integer.parseInt(head[0]);
            int count = Integer.parseInt(head[1]);
            float atlas = head.length > 2 ? Float.parseFloat(head[2]) : 1024.0F;
            DemonModel model = new DemonModel(bones);
            for (int i = 0; i < bones; i++) {
                String[] s = reader.readLine().split(" ");
                model.names[i] = s[0];
                model.parents[i] = Integer.parseInt(s[1]);
                model.pivots[i] = new Vector3f(Float.parseFloat(s[2]), Float.parseFloat(s[3]), Float.parseFloat(s[4]));
            }
            for (int i = 0; i < count; i++) {
                String[] s = reader.readLine().split(" ");
                float[] n = new float[s.length];
                for (int k = 0; k < s.length; k++) n[k] = Float.parseFloat(s[k]);
                model.cubes.get((int) n[0]).add(cube(n, atlas));
            }
            return model;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** n: кость, свечение, min xyz, max xyz, поворот xyz, затем u v w h для шести граней. */
    private static Cube cube(float[] n, float atlas) {
        float rad = (float) Math.PI / 180.0F;
        Quaternionf q = new Quaternionf().rotationXYZ(n[8] * rad, n[9] * rad, n[10] * rad);
        Vector3f mid = new Vector3f((n[2] + n[5]) / 2, (n[3] + n[6]) / 2, (n[4] + n[7]) / 2);
        Vector3f[] p = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            p[i] = new Vector3f((i & 1) == 0 ? n[2] : n[5], (i & 2) == 0 ? n[3] : n[6], (i & 4) == 0 ? n[4] : n[7])
                    .sub(mid).rotate(q).add(mid);
        }
        Face[] faces = new Face[6];
        for (int f = 0; f < 6; f++) {
            float u = n[11 + f * 4], v = n[12 + f * 4], w = n[13 + f * 4], h = n[14 + f * 4];
            float[][] uv = {{u, v}, {u + w, v}, {u + w, v + h}, {u, v + h}};
            float[] data = new float[20];
            for (int k = 0; k < 4; k++) {
                Vector3f c = p[CORNERS[f][k]];
                data[k * 5] = c.x;
                data[k * 5 + 1] = c.y;
                data[k * 5 + 2] = c.z;
                data[k * 5 + 3] = uv[k][0] / atlas;
                data[k * 5 + 4] = uv[k][1] / atlas;
            }
            faces[f] = new Face(data, new Vector3f(NORMALS[f][0], NORMALS[f][1], NORMALS[f][2]).rotate(q));
        }
        return new Cube(n[1] > 0, faces);
    }
}
