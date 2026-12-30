package com.example.simine.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.example.simine.MirrorBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import com.example.simine.SiMine;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Настоящее отражение: блоки и сущности перед зеркалом «рисуются» в перехватчик вершин, затем каждая грань
 * отражается за стекло, обрезается по проёму и укладывается в тонкий слой на стекле (см. MirrorMath).
 */
public final class MirrorReflection {

    private static final int DEPTH = 14, SIDE = 10;       // насколько далеко видно в отражении (в блоках)
    private static final float GLASS = 0.4355F;           // чуть перед стеклом модели
    private static final float HALF_W = 0.374F, Y0 = 0.126F, Y1 = 1.874F;

    private MirrorReflection() {}

    /**
     * Рисует отражение прямо в обычный проход игры, без отдельного буфера, поэтому работает и с шейдерами.
     * Вызывается из рендерера зеркала: out - буфер игры, pose - система координат зеркала
     * (начало в центре пола блока, стекло смотрит в -Z).
     */
    static void draw(BlockPos mirror, Direction facing, PoseStack.Pose pose, MultiBufferSource out, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 n = new Vec3(facing.getStepX(), 0, facing.getStepZ());     // из стекла в комнату
        Vec3 right = new Vec3(-n.z, 0, n.x);                            // локальная ось +X
        Vec3 origin = new Vec3(mirror.getX() + 0.5, mirror.getY(), mirror.getZ() + 0.5);
        Vec3 eyeWorld = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 rel = eyeWorld.subtract(origin);
        float[] eye = {(float) rel.dot(right), (float) rel.y, (float) -rel.dot(n)};
        float dist = GLASS - eye[2];
        if (dist < 0.06F || dist > 20.0F) return;

        // «зазеркальный» глаз - только чтобы отсечь всё, чего в отражении не видно
        Vec3 virtual = eyeWorld.subtract(n.scale(2.0 * (eyeWorld.subtract(origin).dot(n) + GLASS)));
        Vec3 centre = origin.add(0.0, 1.0, 0.0).subtract(n.scale(GLASS)).subtract(virtual);
        float cx = (float) centre.dot(right), cy = (float) centre.y;
        Frustum frustum = new Frustum(virtual, n, right, dist, cx - HALF_W, cx + HALF_W, cy - 0.875F, cy + 0.875F);

        sky(mc, mirror, facing, n, right, eye, pose, out, partial);

        Capture capture = new Capture(new Emitter(origin, n, right, eye, pose, out));
        scene(mc, mirror, frustum, capture, partial);
        capture.finish();
    }

    private static final ResourceLocation WHITE =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/entity/mirror_white.png");
    private static final ResourceLocation SUN = ResourceLocation.withDefaultNamespace("textures/environment/sun.png");
    private static final ResourceLocation MOON = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");
    private static final ResourceLocation CLOUDS = ResourceLocation.withDefaultNamespace("textures/environment/clouds.png");

    /** Небо с солнцем, луной и облаками - самым дальним слоем: всё, что ближе, рисуется поверх. */
    private static void sky(Minecraft mc, BlockPos mirror, Direction facing, Vec3 n, Vec3 right, float[] eye,
                            PoseStack.Pose pose, MultiBufferSource out, float partial) {
        if (!mc.level.dimensionType().hasSkyLight()) return;
        boolean open = false;
        for (int d = 1; d <= 8 && !open; d++) open = mc.level.canSeeSky(mirror.relative(facing, d).above());
        if (!open) return;   // в комнате с крышей небу в зеркале взяться неоткуда

        Vec3 top = mc.level.getSkyColor(mc.gameRenderer.getMainCamera().getPosition(), partial);
        Vec3 low = top.scale(0.55).add(mc.level.getCloudColor(partial).scale(0.45));
        VertexConsumer back = out.getBuffer(RenderType.entitySolid(WHITE));
        float z = GLASS - 0.0001F;
        point(back, pose, -HALF_W, Y0, z, 0, 0, low, 255);
        point(back, pose, -HALF_W, Y1, z, 0, 1, top, 255);
        point(back, pose, HALF_W, Y1, z, 1, 1, top, 255);
        point(back, pose, HALF_W, Y0, z, 1, 0, low, 255);

        float angle = mc.level.getTimeOfDay(partial) * Mth.TWO_PI;
        Vec3 sun = new Vec3(-Mth.sin(angle), Mth.cos(angle), 0);
        float clear = 1.0F - mc.level.getRainLevel(partial);
        int phase = mc.level.getMoonPhase();
        body(out.getBuffer(RenderType.eyes(SUN)), pose, sun, n, right, eye, 0.3F, 0, 0, 1, 1, (int) (255 * clear));
        body(out.getBuffer(RenderType.eyes(MOON)), pose, sun.scale(-1), n, right, eye, 0.2F,
                (phase % 4) / 4.0F, (phase / 4 % 2) / 2.0F, (phase % 4 + 1) / 4.0F, (phase / 4 % 2 + 1) / 2.0F,
                (int) (255 * clear));
        clouds(mc, mirror, n, right, eye, pose, out, partial);
    }

    /** Светило в направлении dir (мировом), отражённое в стекле. */
    private static void body(VertexConsumer vc, PoseStack.Pose pose, Vec3 dir, Vec3 n, Vec3 right, float[] eye,
                             float size, float u0, float v0, float u1, float v1, int bright) {
        // отражение: то, что было «за спиной» стекла (по нормали в комнату), видно в глубине зеркала
        float dx = (float) dir.dot(right), dy = (float) dir.y, dz = (float) dir.dot(n);
        if (dz < 0.08F || dy < -0.1F || bright < 8) return;
        float k = (GLASS - eye[2]) / dz;
        float x = eye[0] + dx * k, y = eye[1] + dy * k, half = size * k;
        float l = Math.max(-HALF_W, x - half), r = Math.min(HALF_W, x + half);
        float b = Math.max(Y0, y - half), t = Math.min(Y1, y + half);
        if (l >= r || b >= t) return;
        float z = GLASS - 0.0003F;
        Vec3 tint = new Vec3(bright / 255.0, bright / 255.0, bright / 255.0);
        float ul = u0 + (u1 - u0) * (l - x + half) / (2 * half), ur = u0 + (u1 - u0) * (r - x + half) / (2 * half);
        float vb = v1 - (v1 - v0) * (b - y + half) / (2 * half), vt = v1 - (v1 - v0) * (t - y + half) / (2 * half);
        point(vc, pose, l, b, z, ul, vb, tint, 255);
        point(vc, pose, l, t, z, ul, vt, tint, 255);
        point(vc, pose, r, t, z, ur, vt, tint, 255);
        point(vc, pose, r, b, z, ur, vb, tint, 255);
    }

    /** Облачный слой: для клеток стекла считаем, куда на высоте облаков уходит отражённый луч. */
    private static void clouds(Minecraft mc, BlockPos mirror, Vec3 n, Vec3 right, float[] eye, PoseStack.Pose pose,
                               MultiBufferSource out, float partial) {
        float height = mc.level.effects().getCloudHeight();
        if (Float.isNaN(height)) return;
        float rise = height - (mirror.getY() + eye[1]);
        if (rise <= 0) return;
        double drift = (mc.level.getGameTime() % 100000L + partial) * 0.03;
        Vec3 colour = mc.level.getCloudColor(partial);
        VertexConsumer vc = out.getBuffer(RenderType.entityTranslucent(CLOUDS));
        final int cols = 4, rows = 14;
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                float[][] cell = {
                        {-HALF_W + 2 * HALF_W * i / cols, Y0 + (Y1 - Y0) * j / rows},
                        {-HALF_W + 2 * HALF_W * i / cols, Y0 + (Y1 - Y0) * (j + 1) / rows},
                        {-HALF_W + 2 * HALF_W * (i + 1) / cols, Y0 + (Y1 - Y0) * (j + 1) / rows},
                        {-HALF_W + 2 * HALF_W * (i + 1) / cols, Y0 + (Y1 - Y0) * j / rows}};
                float[][] uv = new float[4][];
                boolean sky = true;
                for (int c = 0; c < 4 && sky; c++) {
                    float dx = cell[c][0] - eye[0], dy = cell[c][1] - eye[1], dz = GLASS - eye[2];
                    float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dy / length < 0.06F) {
                        sky = false;
                        break;
                    }
                    float k = rise / dy;
                    double wx = mirror.getX() + 0.5 + right.x * (eye[0] + dx * k) + n.x * dz * k;
                    double wz = mirror.getZ() + 0.5 + right.z * (eye[0] + dx * k) + n.z * dz * k;
                    uv[c] = new float[]{(float) ((wx + drift) / 3072.0), (float) ((wz + 3.96) / 3072.0)};
                }
                if (!sky) continue;
                for (int c = 0; c < 4; c++) {
                    point(vc, pose, cell[c][0], cell[c][1], GLASS - 0.0005F, uv[c][0], uv[c][1], colour, 205);
                }
            }
        }
    }

    private static void point(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                              Vec3 colour, int alpha) {
        vc.addVertex(pose, x, y, z)
                .setColor((int) (Mth.clamp(colour.x, 0, 1) * 255), (int) (Mth.clamp(colour.y, 0, 1) * 255),
                        (int) (Mth.clamp(colour.z, 0, 1) * 255), alpha)
                .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    /** Отражает пойманный четырёхугольник, обрезает по проёму и отдаёт игре. */
    private static final class Emitter {
        private final Vec3 origin, n, right;
        private final float[] eye;
        private final PoseStack.Pose pose;
        private final MultiBufferSource out;
        private final float[] quad = new float[4 * MirrorMath.STRIDE];
        private final float[] clipped = new float[16 * MirrorMath.STRIDE];
        private final float[] tmp = new float[16 * MirrorMath.STRIDE];

        private Emitter(Vec3 origin, Vec3 n, Vec3 right, float[] eye, PoseStack.Pose pose, MultiBufferSource out) {
            this.origin = origin;
            this.n = n;
            this.right = right;
            this.eye = eye;
            this.pose = pose;
            this.out = out;
        }

        /** raw: мировые координаты относительно origin; overlay и light у вершин общие на грань. */
        void quad(RenderType type, float[] raw, int overlay, int light) {
            final int s = MirrorMath.STRIDE;
            for (int i = 0; i < 4; i++) {
                int at = i * s;
                float x = raw[at], y = raw[at + 1], z = raw[at + 2];
                quad[at] = (float) (x * right.x + z * right.z);
                quad[at + 1] = y;
                // впереди стекла было -> за стеклом стало
                quad[at + 2] = 2.0F * GLASS + (float) (x * n.x + z * n.z);
                System.arraycopy(raw, at + 3, quad, at + 3, 6);
                float nx = raw[at + 9], ny = raw[at + 10], nz = raw[at + 11];
                quad[at + 9] = (float) (nx * right.x + nz * right.z);
                quad[at + 10] = ny;
                quad[at + 11] = (float) (nx * n.x + nz * n.z);
            }
            // грани, отвёрнутые от глаза, не рисуем
            float facingEye = (eye[0] - quad[0]) * quad[9] + (eye[1] - quad[1]) * quad[10] + (eye[2] - quad[2]) * quad[11];
            if (facingEye < -0.05F) return;

            // большие близкие грани делим на части, иначе текстура на них «плывёт»
            float ex = quad[s * 2] - quad[0], ey = quad[s * 2 + 1] - quad[1], ez = quad[s * 2 + 2] - quad[2];
            float size = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
            float away = Math.max(0.5F, quad[2] - eye[2]);
            int parts = Mth.clamp((int) Math.ceil(5.0F * size / away), 1, 4);
            if (parts == 1) {
                emit(type, quad, overlay, light);
                return;
            }
            float[] piece = new float[4 * s];
            for (int i = 0; i < parts; i++) {
                for (int j = 0; j < parts; j++) {
                    mix(piece, 0, (float) i / parts, (float) j / parts);
                    mix(piece, s, (float) (i + 1) / parts, (float) j / parts);
                    mix(piece, 2 * s, (float) (i + 1) / parts, (float) (j + 1) / parts);
                    mix(piece, 3 * s, (float) i / parts, (float) (j + 1) / parts);
                    emit(type, piece, overlay, light);
                }
            }
        }

        private void mix(float[] to, int at, float a, float b) {
            final int s = MirrorMath.STRIDE;
            for (int k = 0; k < s; k++) {
                float top = Mth.lerp(a, quad[k], quad[s + k]);
                float bottom = Mth.lerp(a, quad[3 * s + k], quad[2 * s + k]);
                to[at + k] = Mth.lerp(b, top, bottom);
            }
        }

        private void emit(RenderType type, float[] four, int overlay, int light) {
            int count = MirrorMath.clip(four, 4, clipped, tmp, eye, GLASS, HALF_W, Y0, Y1);
            if (count < 3) return;
            for (int i = 0; i < count; i++) MirrorMath.flatten(clipped, i * MirrorMath.STRIDE, eye, GLASS);
            VertexConsumer vc = out.getBuffer(type);
            // веер четырёхугольниками; отражение меняет обход, поэтому вершины идут в обратном порядке
            for (int i = 1; i < count - 1; i += 2) {
                vertex(vc, Math.min(i + 2, count - 1), overlay, light);
                vertex(vc, i + 1, overlay, light);
                vertex(vc, i, overlay, light);
                vertex(vc, 0, overlay, light);
            }
        }

        private void vertex(VertexConsumer vc, int i, int overlay, int light) {
            int at = i * MirrorMath.STRIDE;
            vc.addVertex(pose, clipped[at], clipped[at + 1], clipped[at + 2])
                    .setColor((int) clipped[at + 5], (int) clipped[at + 6], (int) clipped[at + 7], (int) clipped[at + 8])
                    .setUv(clipped[at + 3], clipped[at + 4])
                    .setOverlay(overlay)
                    .setLight(light)
                    .setNormal(pose, clipped[at + 9], clipped[at + 10], clipped[at + 11]);
        }
    }

    /** Вместо буфера игры: собирает всё, что рисуют блоки и сущности, по четыре вершины. */
    private static final class Capture implements MultiBufferSource {
        private final Emitter emitter;
        private final Map<RenderType, Consumer> consumers = new HashMap<>();

        private Capture(Emitter emitter) {
            this.emitter = emitter;
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return consumers.computeIfAbsent(type, Consumer::new);
        }

        void finish() {
            consumers.values().forEach(Consumer::flush);
        }

        private final class Consumer implements VertexConsumer {
            private final RenderType type;
            private final float[] data = new float[4 * MirrorMath.STRIDE];
            private int count;      // начатых вершин в текущей грани
            private int overlay = OverlayTexture.NO_OVERLAY, light = 0xF000F0;

            private Consumer(RenderType type) {
                this.type = type;
            }

            void flush() {
                if (count == 4 && type.mode() == VertexFormat.Mode.QUADS && type.format().contains(VertexFormatElement.UV0)) {
                    emitter.quad(type, data, overlay, light);
                }
                if (count == 4) count = 0;
            }

            private int at() {
                return (count - 1) * MirrorMath.STRIDE;
            }

            @Override
            public VertexConsumer addVertex(float x, float y, float z) {
                flush();                       // предыдущая четвёрка готова
                count++;
                int at = at();
                data[at] = x;
                data[at + 1] = y;
                data[at + 2] = z;
                data[at + 5] = data[at + 6] = data[at + 7] = data[at + 8] = 255;
                data[at + 9] = 0;
                data[at + 10] = 1;
                data[at + 11] = 0;
                return this;
            }

            @Override
            public VertexConsumer setColor(int r, int g, int b, int a) {
                int at = at();
                data[at + 5] = r;
                data[at + 6] = g;
                data[at + 7] = b;
                data[at + 8] = a;
                return this;
            }

            @Override
            public VertexConsumer setUv(float u, float v) {
                data[at() + 3] = u;
                data[at() + 4] = v;
                return this;
            }

            @Override
            public VertexConsumer setUv1(int u, int v) {
                overlay = u & 0xFFFF | v << 16;
                return this;
            }

            @Override
            public VertexConsumer setUv2(int u, int v) {
                light = u & 0xFFFF | v << 16;
                return this;
            }

            @Override
            public VertexConsumer setNormal(float x, float y, float z) {
                int at = at();
                data[at + 9] = x;
                data[at + 10] = y;
                data[at + 11] = z;
                return this;
            }
        }
    }

    /** Грубая проверка «попадает ли в отражение», чтобы не рисовать лишнее. */
    private record Frustum(Vec3 eye, Vec3 forward, Vec3 right, float near, float left, float rightEdge,
                           float bottom, float top) {
        boolean sees(double x, double y, double z, double margin) {
            double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
            double depth = dx * forward.x + dz * forward.z;
            if (depth < near - margin || depth > near + DEPTH) return false;
            double k = Math.max(depth, near) / near;
            double side = dx * right.x + dz * right.z;
            return side > left * k - margin && side < rightEdge * k + margin
                    && dy > bottom * k - margin && dy < top * k + margin;
        }
    }

    private static void scene(Minecraft mc, BlockPos mirror, Frustum frustum, MultiBufferSource buffer,
                              float partial) {
        Vec3 origin = new Vec3(mirror.getX() + 0.5, mirror.getY(), mirror.getZ() + 0.5);
        Direction facing = Direction.getNearest(frustum.forward().x, 0.0, frustum.forward().z);
        Direction side = facing.getClockWise();
        PoseStack pose = new PoseStack();
        RandomSource random = RandomSource.create();
        List<BlockPos> translucent = new ArrayList<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int d = 0; d < DEPTH; d++) {
            for (int s = -SIDE; s <= SIDE; s++) {
                for (int y = -4; y <= 10; y++) {
                    p.set(mirror.getX() + facing.getStepX() * d + side.getStepX() * s, mirror.getY() + y,
                            mirror.getZ() + facing.getStepZ() * d + side.getStepZ() * s);
                    if (p.getX() == mirror.getX() && p.getZ() == mirror.getZ() && (y == 0 || y == 1)) continue;
                    if (!frustum.sees(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1.2)) continue;
                    BlockState state = mc.level.getBlockState(p);
                    if (state.isAir()) continue;
                    BlockEntity be = mc.level.getBlockEntity(p);
                    if (be != null && !(be instanceof MirrorBlockEntity)) {   // зеркало в зеркале ушло бы в рекурсию
                        pose.pushPose();
                        translate(pose, origin, p.getX(), p.getY(), p.getZ());
                        mc.getBlockEntityRenderDispatcher().render(be, partial, pose, buffer);
                        pose.popPose();
                    }
                    if (state.getRenderShape() != RenderShape.MODEL) continue;
                    if (ItemBlockRenderTypes.getChunkRenderType(state) == RenderType.translucent()) {
                        translucent.add(p.immutable());
                    } else {
                        block(mc, state, p, origin, pose, buffer, random);
                    }
                }
            }
        }
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        AABB box = new AABB(mirror).inflate(DEPTH, 10.0, DEPTH);
        for (Entity entity : mc.level.getEntities((Entity) null, box)) {
            Vec3 at = entity.getPosition(partial);
            // декорации (display) крошечные по хитбоксу, поэтому берём запас побольше
            if (!frustum.sees(at.x, at.y + entity.getBbHeight() * 0.5, at.z, 2.5 + entity.getBbHeight())) continue;
            pose.pushPose();
            dispatcher.render(entity, at.x - origin.x, at.y - origin.y, at.z - origin.z,
                    Mth.rotLerp(partial, entity.yRotO, entity.getYRot()), partial, pose, buffer,
                    dispatcher.getPackedLightCoords(entity, partial));
            pose.popPose();
        }
        dispatcher.setRenderShadow(true);
        for (BlockPos t : translucent) block(mc, mc.level.getBlockState(t), t, origin, pose, buffer, random);
    }

    private static void translate(PoseStack pose, Vec3 eye, int x, int y, int z) {
        pose.translate(x - eye.x, y - eye.y, z - eye.z);
    }

    private static void block(Minecraft mc, BlockState state, BlockPos pos, Vec3 eye, PoseStack pose,
                              MultiBufferSource buffer, RandomSource random) {
        pose.pushPose();
        translate(pose, eye, pos.getX(), pos.getY(), pos.getZ());
        random.setSeed(state.getSeed(pos));
        mc.getBlockRenderer().renderBatched(state, pos, mc.level, pose,
                buffer.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(state)), true, random);
        pose.popPose();
    }
}
