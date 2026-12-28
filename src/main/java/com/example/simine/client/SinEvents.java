package com.example.simine.client;

import com.example.simine.Sfx;
import com.example.simine.SiMine;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/** Двадцать наваждений грехов. Всё происходит только на экране того, к кому они пришли. */
public final class SinEvents {

    private static final float LENGTH = 9.0F;   // секунды
    private static final ResourceLocation CROSS = tex("cross"), FACE = tex("face"), FIGURE = tex("figure"), FIGURE_EYES = tex("figure_eyes"),
            EYE = tex("eye"), IRIS = tex("eye_iris"), HAND = tex("hand");
    private static final String[] NAMES = {"pride", "greed", "lust", "envy", "gluttony", "wrath", "sloth", "lie",
            "judgement", "betrayal", "double", "graves", "dark", "rain", "hand", "whispers", "cracks", "masks", "watchers", "parade"};

    private static int sin;                     // 1..20, 0 - ничего
    private static boolean scary;               // в конце будет скример
    private static long startedAt;
    private static Vec3 origin = Vec3.ZERO;     // где стоял игрок и куда смотрел в начале
    private static Vec3 ahead = new Vec3(0, 0, 1);
    private static int cue;
    private static float vanishedAt = -1;       // когда игрок обернулся на «зависть»

    private SinEvents() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "textures/sin/" + name + ".png");
    }

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(SinEvents::tick);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> sin = 0);
    }

    static void start(int number, boolean scare) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || number < 1 || number > NAMES.length) return;
        sin = number;
        scary = scare;
        startedAt = Util.getMillis();
        origin = mc.player.position();
        float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
        ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        cue = 0;
        vanishedAt = -1;
    }

    private static float time() {
        return (Util.getMillis() - startedAt) / 1000.0F;
    }

    public static boolean active() {
        if (sin != 0 && time() > LENGTH) sin = 0;
        return sin != 0;
    }

    private static float smooth(float a, float b, float x) {
        float u = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    /** Помехи в шейдере: картинку трясёт и рвёт. */
    static float glitch() {
        if (!active()) return 0.0F;
        float t = time();
        float jolt = scary ? smooth(6.6F, 6.7F, t) * (1.0F - smooth(7.2F, 8.0F, t)) : 0.0F;
        float base = sin == 6 ? 0.55F : sin == 7 ? 0.1F : 0.2F;
        return Math.min(1.0F, base * smooth(0.0F, 1.5F, t) * (1.0F - smooth(7.5F, 9.0F, t)) + jolt * 0.8F);
    }

    private static void play(Minecraft mc, String id, float pitch, float volume) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(Sfx.of(id), pitch, volume));
    }

    private static void tick(Minecraft mc) {
        if (!active() || mc.player == null) return;
        float t = time();
        String[] beats = switch (sin) {
            case 1 -> new String[]{"entity.warden.emerge", "entity.warden.roar"};
            case 2 -> new String[]{"block.chain.place", "entity.experience_orb.pickup"};
            case 3 -> new String[]{"entity.warden.heartbeat", "entity.allay.ambient_without_item"};
            case 4 -> new String[]{"ambient.cave", "entity.enderman.stare"};
            case 5 -> new String[]{"entity.generic.eat", "entity.ravager.roar"};
            case 6 -> new String[]{"entity.ravager.roar", "block.anvil.land"};
            case 7 -> new String[]{"block.bell.resonate", "ambient.soul_sand_valley.mood"};
            case 8 -> new String[]{"entity.zombie.attack_wooden_door", "block.wooden_door.open"};
            case 9 -> new String[]{"block.sculk_shrieker.shriek", "entity.warden.heartbeat"};
            case 11 -> new String[]{"entity.enderman.ambient", "entity.player.breath"};
            case 12 -> new String[]{"block.gravel.break", "block.bell.use"};
            case 13 -> new String[]{"entity.player.breath", "block.sculk_sensor.clicking"};
            case 14 -> new String[]{"weather.rain.above", "block.honey_block.fall"};
            case 15 -> new String[]{"block.bell.use", "entity.warden.sniff"};
            case 16 -> new String[]{"entity.vex.ambient", "entity.allay.ambient_without_item"};
            case 17 -> new String[]{"block.glass.break", "block.glass.hit"};
            case 18 -> new String[]{"entity.villager.ambient", "entity.witch.celebrate"};
            case 19 -> new String[]{"block.sculk_shrieker.shriek", "entity.elder_guardian.ambient"};
            case 20 -> new String[]{"entity.zombie.step", "block.chain.step"};
            default -> new String[]{"block.sculk_sensor.clicking", "entity.warden.nearby_close"};
        };
        if (cue == 0) { play(mc, "ambient.cave", 0.6F, 1.0F); play(mc, beats[0], 0.6F, 1.0F); cue = 1; }
        // дальше удары всё чаще
        int due = 1 + (int) (smooth(1.0F, 6.5F, t) * 7.0F);
        if (t > 1.0F && t < 6.5F && cue < due) {
            cue++;
            play(mc, cue % 2 == 0 ? beats[1] : beats[0], 0.55F + cue * 0.05F, 0.8F);
            play(mc, "entity.warden.heartbeat", 0.8F + cue * 0.06F, 1.0F);
        }
        if (scary && t >= 6.6F && cue < 100) {
            cue = 100;
            play(mc, "entity.warden.sonic_boom", 0.8F, 1.0F);
            play(mc, "entity.ghast.scream", 0.5F, 0.9F);
        }
        // «зависть»: стоит за спиной и исчезает, когда на неё смотрят
        if (sin == 4 && vanishedAt < 0 && t > 1.0F) {
            Vec3 to = origin.add(ahead.scale(-2.5)).subtract(mc.player.position()).normalize();
            if (mc.player.getViewVector(1.0F).multiply(1, 0, 1).normalize().dot(to) > 0.75) {
                vanishedAt = t + 0.35F;
                play(mc, "entity.enderman.scream", 0.6F, 1.0F);
            }
        }
    }

    /** Точка в direction от начала, но не за стеной. */
    private static Vec3 place(Vec3 direction, double distance) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 from = origin.add(0, 1.0, 0);
        Vec3 hit = mc.level.clip(new ClipContext(from, from.add(direction.scale(distance)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getLocation();
        double free = Math.max(0.8, hit.distanceTo(from) - 0.4);
        return origin.add(direction.scale(Math.min(distance, free)));
    }

    private static Vec3 turn(Vec3 v, double angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(v.x * c - v.z * s, 0, v.x * s + v.z * c);
    }

    /** Видения в мире. mask = true: второй проход, который делает красными только глаза. */
    static void drawWorld(Camera camera, boolean mask) {
        if (!active()) return;
        float t = time();
        Vec3 eye = camera.getPosition();
        int alpha = mask ? 128 : (int) (255 * smooth(0.0F, 1.2F, t));
        switch (sin) {
            case 1 -> {   // два гигантских глаза открываются в небе
                float open = smooth(0.8F, 2.5F, t);
                for (int side : new int[]{-1, 1}) {
                    Vec3 at = origin.add(ahead.scale(24)).add(turn(ahead, Math.PI / 2).scale(side * 6.5)).add(0, 11, 0);
                    board(camera, mask ? IRIS : EYE, at.subtract(eye), 10.0F, 5.0F * open, alpha);
                }
            }
            case 3 -> {   // глаза вокруг, всё ближе
                for (int i = 0; i < 14; i++) {
                    if (t < 0.6F + i * 0.3F) continue;
                    Vec3 at = place(turn(ahead, i * 2.4), 9.0 - 5.0 * smooth(3.0F, 6.5F, t))
                            .add(0, 0.6 + (i * 37 % 19) / 12.0, 0);
                    board(camera, mask ? IRIS : EYE, at.subtract(eye), 0.7F, 0.35F, alpha);
                }
            }
            case 4 -> {
                if (vanishedAt < 0 || t < vanishedAt) figure(camera, mask, place(turn(ahead, Math.PI), 2.5), 2.6F, alpha);
            }
            case 8 -> {   // мелькает то тут, то там
                int where = (int) (t / 1.3F);
                if (where >= 1 && where <= 4 && t % 1.3F < 0.45F) {
                    figure(camera, mask, place(turn(ahead, where * 1.9), 5.0), 2.8F, alpha);
                }
            }
            case 9 -> {   // кольцо приговаривающих сжимается рывками
                double radius = 9.0 - 1.4 * Math.min(5, (int) (t / 1.2F));
                for (int i = 0; i < 9; i++) figure(camera, mask, place(turn(ahead, i * Math.PI * 2 / 9), radius), 3.0F, alpha);
            }
            case 10 -> {   // далеко впереди, и каждый раз ближе
                if (t < 6.6F && t % 1.5F > 0.18F) {
                    figure(camera, mask, place(ahead, 18.0 - 4.0 * (int) (t / 1.5F)), 3.6F, alpha);
                }
            }
            case 11 -> {   // двойник напротив: идёт к тебе, когда ты идёшь к нему
                Vec3 moved = Minecraft.getInstance().player.position().subtract(origin);
                double forward = moved.dot(ahead);
                Vec3 side = turn(ahead, Math.PI / 2);
                Vec3 at = origin.add(ahead.scale(Math.max(1.5, 7.0 - forward))).add(side.scale(moved.dot(side)));
                figure(camera, mask, at, 2.2F, alpha);
            }
            case 12 -> {   // из земли поднимаются кресты
                if (!mask) {
                    for (int i = 0; i < 12; i++) {
                        float rise = smooth(0.5F + i * 0.3F, 1.8F + i * 0.3F, t);
                        Vec3 at = place(turn(ahead, (i % 6 - 2.5) * 0.45), 4.0 + 3.0 * (i / 6));
                        board(camera, CROSS, at.add(0, rise * 0.75 - 0.75, 0).subtract(eye), 1.0F, 1.5F * rise, alpha);
                    }
                }
            }
            case 15 -> {   // огромная рука опускается с неба
                if (!mask) {
                    double height = 26.0 - 19.0 * smooth(0.8F, 6.5F, t);
                    board(camera, HAND, origin.add(ahead.scale(9)).add(0, height, 0).subtract(eye), 7.0F, -14.0F, alpha);
                }
            }
            case 18 -> {   // маски кружат вокруг
                if (!mask) {
                    for (int i = 0; i < 8; i++) {
                        Vec3 at = place(turn(ahead, i * Math.PI / 4 + t * 0.5), 5.0 - 2.0 * smooth(2.0F, 6.5F, t))
                                .add(0, 1.4 + Math.sin(t * 2 + i) * 0.4, 0);
                        board(camera, FACE, at.subtract(eye), 0.7F, 0.7F, alpha);
                    }
                }
            }
            case 20 -> {   // шествие проходит мимо
                Vec3 side = turn(ahead, Math.PI / 2);
                for (int i = 0; i < 10; i++) {
                    double x = -10.0 + i * 2.2 + t * 1.3 - 6.0;
                    figure(camera, mask, origin.add(ahead.scale(6.0)).add(side.scale(x)), 2.5F, alpha);
                }
            }
            case 7 -> {   // пепельные фигуры стоят поодаль, отвернувшись: без глаз
                if (!mask) {
                    for (int i = 0; i < 5; i++) {
                        board(camera, FIGURE, place(turn(ahead, i * 1.25 - 2.5), 7.0).add(0, 1.0, 0).subtract(eye),
                                0.8F, 2.1F, alpha);
                    }
                }
            }
            default -> { }
        }
    }

    private static void figure(Camera camera, boolean mask, Vec3 feet, float height, int alpha) {
        Vec3 centre = feet.add(0, height / 2, 0).subtract(camera.getPosition());
        if (!mask) board(camera, FIGURE, centre, height / 3, height, alpha);
        // глаза чуть ближе к камере, чтобы не спорить по глубине с самой фигурой
        board(camera, FIGURE_EYES, centre.scale(0.995), height / 3 * 0.995F, height * 0.995F, alpha);
    }

    /** Картинка, всегда повёрнутая к игроку (стоит вертикально). centre - относительно камеры. */
    private static void board(Camera camera, ResourceLocation texture, Vec3 centre, float width, float height, int alpha) {
        if (alpha < 3 || Math.abs(height) <= 0.01F) return;
        Vec3 side = new Vec3(-centre.z, 0, centre.x).normalize().scale(width / 2);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[][] corners = {{-1, -0.5F, 0, 1}, {1, -0.5F, 1, 1}, {1, 0.5F, 1, 0}, {-1, 0.5F, 0, 0}};
        for (float[] c : corners) {
            builder.addVertex((float) (centre.x + side.x * c[0]), (float) (centre.y + height * c[1]),
                    (float) (centre.z + side.z * c[0])).setUv(c[2], c[3]).setColor(255, 255, 255, alpha);
        }
        MeshData mesh = builder.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    private static void image(GuiGraphics g, ResourceLocation texture, float cx, float cy, float w, float h,
                              float angle, int texW, int texH, float alpha) {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(angle));
        g.pose().scale(w / texW, h / texH, 1.0F);
        RenderSystem.enableBlend();
        g.setColor(1.0F, 1.0F, 1.0F, alpha);
        g.blit(texture, -texW / 2, -texH / 2, 0, 0, texW, texH, texW, texH);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        g.pose().popPose();
    }

    private static void hud(GuiGraphics g) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        float t = time();
        int w = g.guiWidth(), h = g.guiHeight();
        float in = smooth(0.0F, 1.5F, t) * (1.0F - smooth(7.8F, 9.0F, t));

        // тьма смыкается от краёв
        float depth = sin == 7 ? 0.42F : 0.22F;
        for (int i = 0; i < 14; i++) {
            int bx = (int) (w * depth * in * (14 - i) / 14.0F), by = (int) (h * depth * in * (14 - i) / 14.0F);
            int shade = 0x1C << 24;
            g.fill(0, 0, w, by, shade);
            g.fill(0, h - by, w, h, shade);
            g.fill(0, 0, bx, h, shade);
            g.fill(w - bx, 0, w, h, shade);
        }

        if (sin == 2 || sin == 3) {   // руки тянутся из-за краёв
            for (int i = 0; i < 10; i++) {
                float reach = smooth(0.8F + i * 0.35F, 2.8F + i * 0.35F, t) * in;
                if (reach <= 0) continue;
                boolean fromSide = i % 3 == 0;
                float hw = h * 0.22F, hh = h * 0.5F, wobble = Mth.sin(t * 4 + i) * 6;
                if (fromSide) {
                    boolean left = i % 2 == 0;
                    float x = left ? -hh / 2 + hh * 0.7F * reach : w + hh / 2 - hh * 0.7F * reach;
                    image(g, HAND, x, h * (0.2F + 0.07F * i), hw, hh, (left ? 90 : -90) + wobble, 32, 64, 1.0F);
                } else {
                    boolean low = i % 2 == 0;
                    float y = low ? h + hh / 2 - hh * 0.7F * reach : -hh / 2 + hh * 0.7F * reach;
                    image(g, HAND, w * (0.08F + 0.093F * i), y, hw, hh, (low ? 0 : 180) + wobble, 32, 64, 1.0F);
                }
            }
        }
        if (sin == 5) {   // челюсти смыкаются всё сильнее
            float chew = in * (0.3F + 0.7F * smooth(1.0F, 6.5F, t)) * (0.55F + 0.45F * Math.abs(Mth.sin(t * 3.2F)));
            int gum = (int) (h * 0.30F * chew);
            g.fill(0, 0, w, gum, 0xFF120004);
            g.fill(0, h - gum, w, h, 0xFF120004);
            int tooth = Math.max(8, w / 16);
            for (int i = 0; i < w / tooth + 1; i++) {
                int len = (int) (h * 0.16F * chew * (i % 3 == 0 ? 1.4F : 1.0F));
                for (int r = 0; r < len; r++) {
                    int half = (int) ((tooth / 2.0F - 1) * (1.0F - r / (float) len));
                    g.fill(i * tooth - half, gum + r, i * tooth + half, gum + r + 1, 0xFFD8CCB0);
                    g.fill(i * tooth + tooth / 2 - half, h - gum - r - 1, i * tooth + tooth / 2 + half, h - gum - r, 0xFFC8BC9C);
                }
            }
        }
        if (sin == 6 || sin == 9) {   // кровь стекает по стеклу
            for (int i = 0; i < 40; i++) {
                int x = (i * 137 + 29) % Math.max(1, w), thick = 2 + i % 5;
                int len = (int) (h * (0.1F + (i * 53 % 60) / 100.0F) * smooth(0.5F + (i % 7) * 0.4F, 6.0F + (i % 4), t));
                int a = (int) (in * 220) << 24;
                g.fill(x, 0, x + thick, len, a | 0x7A0006);
                g.fill(x - 1, len, x + thick + 1, len + thick + 1, a | 0x8E0008);
            }
            g.fill(0, 0, w, (int) (h * 0.05F * in), 0xF07A0006);
        }
        if (sin == 7 || sin == 1) {   // пепел
            for (int i = 0; i < 120; i++) {
                int x = (int) ((i * 97 + t * (6 + i % 9)) % Math.max(1, w));
                int y = (int) ((i * 61 + t * (20 + i % 23)) % Math.max(1, h));
                g.fill(x, y, x + 1 + i % 2, y + 1 + i % 2, (int) (in * 140) << 24 | 0x9A9498);
            }
        }
        if (sin == 8) {   // чужие строки в углу
            String[] lines = {"admin.simine.sin.lie.1", "admin.simine.sin.lie.2", "admin.simine.sin.lie.3", "admin.simine.sin.lie.4"};
            for (int i = 0; i < lines.length; i++) {
                if (t < 1.0F + i * 1.3F) continue;
                Component line = Component.translatable(lines[i], mc.player.getName());
                int y = h - 80 + i * 11;
                g.fill(2, y - 2, 6 + mc.font.width(line), y + 9, 0x80000000);
                g.drawString(mc.font, line, 4, y, i == 0 ? 0xFFFF55 : 0xFFFFFF);
            }
        }

        if (sin == 13) {   // полная темнота, и в ней моргают глаза
            float black = smooth(0.5F, 2.0F, t) * (1.0F - smooth(7.0F, 8.5F, t));
            g.fill(0, 0, w, h, (int) (black * 246) << 24);
            for (int i = 0; i < 6; i++) {
                if (t < 2.0F + i * 0.6F || (t * 1.3F + i * 0.7F) % 2.2F < 0.18F) continue;
                image(g, IRIS, w * (0.12F + (i * 0.31F) % 0.8F), h * (0.15F + (i * 0.47F) % 0.7F), 34 + i * 6, 17 + i * 3, 0, 64, 32, black);
            }
        }
        if (sin == 14) {   // кровавый дождь
            for (int i = 0; i < 170; i++) {
                int x = (i * 83) % Math.max(1, w);
                int y = (int) ((i * 47 + t * (220 + i % 90)) % (h + 30)) - 30;
                g.fill(x, y, x + 1 + i % 2, y + 8 + i % 12, (int) (in * 200) << 24 | 0x8A0008);
            }
            g.fill(0, h - (int) (h * 0.14F * smooth(1.0F, 7.0F, t) * in), w, h, 0xD05A0004);
        }
        if (sin == 16) {   // шёпот лезет со всех сторон
            Component word = Component.translatable("admin.simine.sin.whispers");
            for (int i = 0; i < 60; i++) {
                if (t < 0.5F + i * 0.1F) continue;
                int x = (i * 149 + 11) % Math.max(1, w - 50), y = (i * 71 + 5) % Math.max(1, h - 10);
                int shade = 90 + i * 2;
                g.drawString(mc.font, word, x + (int) (Mth.sin(t * 9 + i) * 2), y, (int) (in * shade) << 24 | 0xE8E0E0, false);
            }
        }
        if (sin == 17) {   // экран идёт трещинами
            for (int i = 0; i < 14; i++) {
                float grown = smooth(0.6F + i * 0.35F, 1.2F + i * 0.35F, t);
                float x = w * 0.5F + (i % 3 - 1) * w * 0.12F, y = h * 0.45F + (i % 2) * h * 0.1F;
                double angle = i * 2.39996;
                for (int step = 0; step < 90 * grown; step++) {
                    angle += Math.sin(step * 0.7 + i * 3) * 0.16;
                    x += (float) Math.cos(angle) * 4;
                    y += (float) Math.sin(angle) * 4;
                    g.fill((int) x, (int) y, (int) x + 2, (int) y + 2, (int) (in * 235) << 24 | 0xF2F0F8);
                    g.fill((int) x + 2, (int) y + 1, (int) x + 3, (int) y + 3, (int) (in * 200) << 24);
                }
            }
        }
        if (sin == 19) {   // глаза открываются по всему экрану
            for (int i = 0; i < 40; i++) {
                float open = smooth(0.6F + i * 0.13F, 0.9F + i * 0.13F, t);
                if (open <= 0) continue;
                float size = 22 + i % 5 * 9;
                image(g, EYE, (i * 127 + 40) % Math.max(1, w), (i * 67 + 20) % Math.max(1, h), size, size / 2 * open, i % 7 * 5 - 15, 64, 32, in);
            }
        }

        // финал: у каждого десятого видения лицо вплотную, потом слова
        float scare = scary ? smooth(6.6F, 6.7F, t) * (1.0F - smooth(7.15F, 7.5F, t)) : 0.0F;
        if (scare > 0.01F) {
            float size = h * (1.15F + (t - 6.6F) * 0.8F);
            float jx = Mth.sin(t * 61) * 6, jy = Mth.cos(t * 47) * 6;
            g.fill(0, 0, w, h, (int) (scare * 235) << 24);
            image(g, FACE, w / 2.0F + jx, h / 2.0F + jy, size, size, Mth.sin(t * 23) * 3, 64, 64, scare);
        }
        float words = smooth(2.0F, 3.5F, t) * (1.0F - smooth(6.3F, 6.6F, t)) + smooth(7.3F, 7.5F, t) * (1.0F - smooth(8.3F, 9.0F, t));
        if (words < 0.05F) return;
        Component text = Component.translatable("admin.simine.sin." + NAMES[sin - 1]);
        float scale = Math.min(2.6F + (t > 7.0F ? 0.6F : 0.0F), (w - 16) / (float) Math.max(1, mc.font.width(text)));
        g.pose().pushPose();
        g.pose().translate(w / 2.0F + Mth.sin(t * 37) * 1.5F, h * 0.3F + Mth.cos(t * 29) * 1.5F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawCenteredString(mc.font, text, 0, -4, (int) (Math.min(1.0F, words) * 255) << 24 | 0xC80010);
        g.pose().popPose();
    }
}
