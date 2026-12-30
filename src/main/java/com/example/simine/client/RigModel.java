package com.example.simine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * Моб из того же формата, что и Демон азарта: кости и блоки с подробным атласом из текстового файла.
 * Оси модели: y вверх, +z вперёд, 16 единиц = 1 блок при scale = 1.
 */
abstract class RigModel<T extends Entity> extends EntityModel<T> {

    private final String path;
    private final float scale;
    private final float lift;
    private DemonModel model;
    private final Map<String, Integer> index = new HashMap<>();
    private Vector3f[] angle;
    private Vector3f[] shift;
    private Quaternionf[] rot;
    private Vector3f[] pos;

    RigModel(String path, float scale, float lift) {
        super(RenderType::entityTranslucent);
        this.path = path;
        this.scale = scale;
        this.lift = lift;
    }

    /** Задать углы и сдвиги костей на этот кадр. */
    protected abstract void animate(T entity, float swingAmount, float age, float headYaw, float headPitch);

    /** Добавить поворот кости (радианы). */
    protected final void turn(String bone, float x, float y, float z) {
        Integer i = index.get(bone);
        if (i != null) angle[i].add(x, y, z);
    }

    protected final void move(String bone, float x, float y, float z) {
        Integer i = index.get(bone);
        if (i != null) shift[i].add(x, y, z);
    }

    private void load() {
        model = DemonModel.get(path);
        int n = model.names.length;
        angle = new Vector3f[n];
        shift = new Vector3f[n];
        rot = new Quaternionf[n];
        pos = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            index.put(model.names[i], i);
            angle[i] = new Vector3f();
            shift[i] = new Vector3f();
            rot[i] = new Quaternionf();
            pos[i] = new Vector3f();
        }
    }

    @Override
    public void setupAnim(T entity, float swing, float amount, float age, float headYaw, float headPitch) {
        if (model == null) load();
        for (int i = 0; i < angle.length; i++) {
            angle[i].zero();
            shift[i].zero();
        }
        animate(entity, amount, age, headYaw, headPitch);
        // родитель в файле всегда записан раньше ребёнка
        for (int i = 0; i < angle.length; i++) {
            int parent = model.parents[i];
            rot[i].rotationXYZ(angle[i].x, angle[i].y, angle[i].z);
            if (parent < 0) {
                pos[i].set(model.pivots[i]).add(shift[i]);
            } else {
                rot[parent].mul(rot[i], rot[i]);
                pos[i].set(model.pivots[i]).sub(model.pivots[parent]).add(shift[i]);
                rot[parent].transform(pos[i]).add(pos[parent]);
            }
        }
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer out, int light, int overlay, int color) {
        if (model == null) return;
        stack.pushPose();
        stack.translate(0.0F, 1.501F, 0.0F);      // отменяем переворот ванильных моделей
        stack.scale(1.0F, -1.0F, -1.0F);
        stack.scale(scale / 16.0F, scale / 16.0F, scale / 16.0F);
        stack.translate(0.0F, lift, 0.0F);
        for (int bone = 0; bone < model.names.length; bone++) {
            if (model.cubes.get(bone).isEmpty()) continue;
            Vector3f pivot = model.pivots[bone];
            stack.pushPose();
            stack.translate(pos[bone].x, pos[bone].y, pos[bone].z);
            stack.mulPose(rot[bone]);
            stack.translate(-pivot.x, -pivot.y, -pivot.z);
            PoseStack.Pose pose = stack.last();
            for (DemonModel.Cube cube : model.cubes.get(bone)) {
                int lit = cube.glow() ? LightTexture.FULL_BRIGHT : light;
                for (DemonModel.Face face : cube.faces()) {
                    float[] v = face.v();
                    if (v[3] == v[13] && v[4] == v[14]) continue;   // скрытая грань без текстуры
                    Vector3f n = face.normal();
                    for (int i = 0; i < 20; i = i == 0 ? 15 : i == 5 ? 20 : i - 5) {   // углы 0, 3, 2, 1
                        out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(color)
                                .setUv(v[i + 3], v[i + 4])
                                .setOverlay(overlay)
                                .setLight(lit)
                                .setNormal(pose, n.x, n.y, n.z);
                    }
                }
            }
            stack.popPose();
        }
        stack.popPose();
    }
}
