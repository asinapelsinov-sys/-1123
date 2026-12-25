package com.example.simine.client;

import com.example.simine.MirrorBlock;
import com.example.simine.ModItems;
import com.example.simine.SiMine;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Настоящее отражение: комната рисуется ещё раз в отдельную текстуру глазами «зазеркального» наблюдателя
 * (глаз игрока, отражённый за плоскость стекла), с пирамидой видимости ровно по проёму зеркала.
 * Ближняя плоскость совпадает со стеклом, поэтому всё, что за зеркалом, само отсекается.
 */
public final class MirrorReflection {

    private static final int WIDTH = 384, HEIGHT = 896;   // пропорции проёма 0.75 x 1.75
    private static final int DEPTH = 16, SIDE = 12;       // насколько далеко видно в отражении (в блоках)
    private static final int MAX_MIRRORS = 2;

    private static final class Surface {
        final RenderTarget target = new TextureTarget(WIDTH, HEIGHT, true, Minecraft.ON_OSX);
        ResourceLocation id;
        long seen;
        boolean ready;
    }

    private static final Map<BlockPos, Surface> SURFACES = new HashMap<>();
    private static ByteBufferBuilder memory;
    private static long frame;
    private static int nextId;

    private MirrorReflection() {}

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(context -> renderAll());
    }

    /** Вызывается рендерером зеркала: просит отражение и возвращает текстуру, когда она готова. */
    static ResourceLocation request(BlockPos pos) {
        Surface s = SURFACES.get(pos);
        if (s == null) {
            if (SURFACES.size() >= MAX_MIRRORS) return null;
            s = new Surface();
            Surface made = s;
            s.id = ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "mirror_reflection/" + nextId++);
            Minecraft.getInstance().getTextureManager().register(s.id, new AbstractTexture() {
                @Override
                public int getId() {
                    return made.target.getColorTextureId();
                }

                @Override
                public void releaseId() { }

                @Override
                public void load(ResourceManager manager) { }
            });
            SURFACES.put(pos.immutable(), s);
        }
        s.seen = frame;
        return s.ready ? s.id : null;
    }

    private static void renderAll() {
        frame++;
        Minecraft mc = Minecraft.getInstance();
        SURFACES.entrySet().removeIf(e -> {
            if (frame - e.getValue().seen <= 40 && mc.level != null) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue().id);
            e.getValue().target.destroyBuffers();
            return true;
        });
        if (mc.level == null || mc.player == null || SURFACES.isEmpty()) return;
        for (Map.Entry<BlockPos, Surface> e : SURFACES.entrySet()) {
            if (frame - e.getValue().seen > 2) continue;
            BlockState state = mc.level.getBlockState(e.getKey());
            if (state.is(ModItems.MIRROR)) render(mc, e.getKey(), state.getValue(MirrorBlock.FACING), e.getValue());
        }
    }

    private static void render(Minecraft mc, BlockPos mirror, Direction facing, Surface surface) {
        Vec3 n = new Vec3(facing.getStepX(), 0, facing.getStepZ());     // из стекла в комнату
        Vec3 right = new Vec3(-n.z, 0, n.x);                            // «вправо» для зазеркального глаза
        Vec3 center = new Vec3(mirror.getX() + 0.5, mirror.getY() + 1.0, mirror.getZ() + 0.5).subtract(n.scale(0.4375));
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        double dist = eye.subtract(center).dot(n);
        if (dist < 0.06 || dist > 24.0) return;
        Vec3 virtual = eye.subtract(n.scale(2.0 * dist));

        Vec3 rel = center.subtract(virtual);
        float cx = (float) rel.dot(right), cy = (float) rel.y, near = (float) dist;
        float left = cx - 0.375F, rightEdge = cx + 0.375F, bottom = cy - 0.875F, top = cy + 0.875F;

        Matrix4f projection = new Matrix4f().frustum(left, rightEdge, bottom, top, near, near + DEPTH + 8.0F);
        // строки матрицы: right, up, -forward
        Matrix4f view = new Matrix4f(
                (float) right.x, 0, (float) -n.x, 0,
                (float) right.y, 1, 0, 0,
                (float) right.z, 0, (float) -n.z, 0,
                0, 0, 0, 1);

        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(view);
        RenderSystem.applyModelViewMatrix();

        Vec3 sky = mc.level.getSkyColor(virtual, partial);
        surface.target.setClearColor((float) sky.x, (float) sky.y, (float) sky.z, 1.0F);
        surface.target.clear(Minecraft.ON_OSX);
        surface.target.bindWrite(true);
        GL11.glEnable(GL11.GL_DEPTH_TEST);

        if (memory == null) memory = new ByteBufferBuilder(786432);
        MultiBufferSource.BufferSource buffer = MultiBufferSource.immediate(memory);
        try {
            Frustum frustum = new Frustum(virtual, n, right, near, left, rightEdge, bottom, top);
            scene(mc, mirror, frustum, buffer, partial);
            buffer.endBatch();
        } finally {
            mc.getMainRenderTarget().bindWrite(true);
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
        surface.ready = true;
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

    private static void scene(Minecraft mc, BlockPos mirror, Frustum frustum, MultiBufferSource.BufferSource buffer,
                              float partial) {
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
                    if (be != null) {
                        pose.pushPose();
                        translate(pose, frustum.eye(), p.getX(), p.getY(), p.getZ());
                        mc.getBlockEntityRenderDispatcher().render(be, partial, pose, buffer);
                        pose.popPose();
                    }
                    if (state.getRenderShape() != RenderShape.MODEL) continue;
                    if (ItemBlockRenderTypes.getChunkRenderType(state) == net.minecraft.client.renderer.RenderType.translucent()) {
                        translucent.add(p.immutable());
                    } else {
                        block(mc, state, p, frustum.eye(), pose, buffer, random);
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
            dispatcher.render(entity, at.x - frustum.eye().x, at.y - frustum.eye().y, at.z - frustum.eye().z,
                    Mth.rotLerp(partial, entity.yRotO, entity.getYRot()), partial, pose, buffer,
                    dispatcher.getPackedLightCoords(entity, partial));
            pose.popPose();
        }
        dispatcher.setRenderShadow(true);
        buffer.endBatch();
        for (BlockPos t : translucent) block(mc, mc.level.getBlockState(t), t, frustum.eye(), pose, buffer, random);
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
