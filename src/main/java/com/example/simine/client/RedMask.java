package com.example.simine.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * Помечает красные БЛОКИ для нуар-шейдера. После отрисовки мира их грани рисуются ещё раз только в
 * альфа-канал картинки (метка 0.5, всё остальное 1.0). Свет, тень и оттенок картинки на это не влияют,
 * а всё, что стоит перед блоком, закрывает метку проверкой глубины.
 */
public final class RedMask {

    private static final int CHUNKS = 5;        // радиус поиска красных блоков в чанках
    private static final int HEIGHT = 40;       // и по высоте в блоках
    private static final int MARK = 128;

    /** x, y, z (от cacheOrigin), u, v - по 4 вершины на грань. */
    private static final List<float[]> FACES = new ArrayList<>();
    private static BlockPos cacheOrigin = BlockPos.ZERO;
    private static Object cacheLevel;
    private static long cacheTime = -100;

    private RedMask() {}

    public static void init() {
        WorldRenderEvents.LAST.register(RedMask::render);
    }

    public static boolean isRed(BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (id.equals("redstone_block") || id.equals("tnt") || id.equals("poppy") || id.equals("rose_bush")
                || id.equals("nether_wart_block") || id.equals("fire")) return true;
        if (id.contains("sandstone") || id.equals("red_sand")) return false;    // это оранжевый, а не красный
        return id.startsWith("red_") || id.contains("_red_");
    }

    private static void render(WorldRenderContext context) {
        boolean noir = VisionEffect.masking();
        boolean sins = SinEvents.active();
        Minecraft mc = Minecraft.getInstance();
        if (!noir && !sins || mc.level == null || mc.player == null) return;
        Camera camera = context.camera();
        Vec3 eye = camera.getPosition();

        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(new Matrix4f().rotation(camera.rotation().conjugate(new Quaternionf())));
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        if (sins) SinEvents.drawWorld(camera, false);

        if (noir) {
            if (mc.level != cacheLevel || mc.level.getGameTime() - cacheTime >= 15) scan(mc);
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 1.0F);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.disableBlend();
            RenderSystem.enablePolygonOffset();
            RenderSystem.polygonOffset(-1.0F, -10.0F);
            drawBlocks(eye);
            drawDisplays(mc, eye, mc.getTimer().getGameTimeDeltaPartialTick(false));
            if (sins) SinEvents.drawWorld(camera, true);
            RenderSystem.polygonOffset(0.0F, 0.0F);
            RenderSystem.disablePolygonOffset();
            RenderSystem.colorMask(true, true, true, true);
        }

        RenderSystem.enableCull();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void scan(Minecraft mc) {
        FACES.clear();
        cacheLevel = mc.level;
        cacheTime = mc.level.getGameTime();
        cacheOrigin = mc.player.blockPosition();
        RandomSource random = RandomSource.create();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        int px = cacheOrigin.getX() >> 4, pz = cacheOrigin.getZ() >> 4;
        for (int cx = px - CHUNKS; cx <= px + CHUNKS; cx++) {
            for (int cz = pz - CHUNKS; cz <= pz + CHUNKS; cz++) {
                if (!mc.level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = mc.level.getChunk(cx, cz);
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    int base = mc.level.getSectionYFromSectionIndex(i) << 4;
                    if (base + 16 < cacheOrigin.getY() - HEIGHT || base > cacheOrigin.getY() + HEIGHT) continue;
                    if (section.hasOnlyAir() || !section.maybeHas(RedMask::isRed)) continue;
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                BlockState state = section.getBlockState(x, y, z);
                                if (!isRed(state)) continue;
                                pos.set((cx << 4) + x, base + y, (cz << 4) + z);
                                add(mc, state, pos, next, random);
                            }
                        }
                    }
                }
            }
        }
    }

    private static void add(Minecraft mc, BlockState state, BlockPos pos, BlockPos.MutableBlockPos next, RandomSource random) {
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        Vec3 offset = state.getOffset(mc.level, pos);
        float ox = (float) (pos.getX() - cacheOrigin.getX() + offset.x);
        float oy = (float) (pos.getY() - cacheOrigin.getY() + offset.y);
        float oz = (float) (pos.getZ() - cacheOrigin.getZ() + offset.z);
        for (int side = 0; side <= 6; side++) {
            Direction direction = side == 6 ? null : Direction.values()[side];
            if (direction != null) {
                next.setWithOffset(pos, direction);
                if (!Block.shouldRenderFace(state, mc.level, pos, direction, next)) continue;
            }
            random.setSeed(state.getSeed(pos));
            for (BakedQuad quad : model.getQuads(state, direction, random)) {
                int[] data = quad.getVertices();
                float[] face = new float[20];
                for (int i = 0; i < 4; i++) {
                    int at = i * (data.length / 4);
                    face[i * 5] = ox + Float.intBitsToFloat(data[at]);
                    face[i * 5 + 1] = oy + Float.intBitsToFloat(data[at + 1]);
                    face[i * 5 + 2] = oz + Float.intBitsToFloat(data[at + 2]);
                    face[i * 5 + 3] = Float.intBitsToFloat(data[at + 4]);
                    face[i * 5 + 4] = Float.intBitsToFloat(data[at + 5]);
                }
                FACES.add(face);
            }
        }
    }

    private static BufferBuilder begin() {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private static void end(BufferBuilder builder) {
        MeshData mesh = builder.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    private static void drawBlocks(Vec3 eye) {
        float dx = (float) (cacheOrigin.getX() - eye.x), dy = (float) (cacheOrigin.getY() - eye.y),
                dz = (float) (cacheOrigin.getZ() - eye.z);
        BufferBuilder builder = begin();
        for (float[] f : FACES) {
            for (int i = 0; i < 20; i += 5) {
                builder.addVertex(f[i] + dx, f[i + 1] + dy, f[i + 2] + dz).setUv(f[i + 3], f[i + 4])
                        .setColor(255, 255, 255, MARK);
            }
        }
        end(builder);
    }

    /** Красные декорации бара - это не блоки, а block_display: их тоже помечаем. */
    private static void drawDisplays(Minecraft mc, Vec3 eye, float partial) {
        BufferBuilder builder = begin();
        Marker marker = new Marker(builder);
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        PoseStack pose = new PoseStack();
        AABB around = mc.player.getBoundingBox().inflate(48.0);
        for (Display.BlockDisplay display : mc.level.getEntitiesOfClass(Display.BlockDisplay.class, around)) {
            if (display.blockRenderState() == null || !isRed(display.blockRenderState().blockState())) continue;
            Vec3 at = display.getPosition(partial);
            pose.pushPose();
            dispatcher.render(display, at.x - eye.x, at.y - eye.y, at.z - eye.z, display.getYRot(), partial,
                    pose, type -> marker, 0xF000F0);
            pose.popPose();
        }
        end(builder);
    }

    /** Принимает вершины от рендера сущности и кладёт в маску только позицию и текстурные координаты. */
    private static final class Marker implements VertexConsumer {
        private final BufferBuilder builder;
        private float x, y, z;

        private Marker(BufferBuilder builder) {
            this.builder = builder;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            builder.addVertex(x, y, z).setUv(u, v).setColor(255, 255, 255, MARK);
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
