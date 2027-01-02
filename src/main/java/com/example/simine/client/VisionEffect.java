package com.example.simine.client;

import com.example.simine.AdminPanel;
import com.example.simine.Sfx;
import com.example.simine.SiMine;
import com.example.simine.network.AdminPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Нуар-зрение: всё чёрно-белое, красное - кроваво-красное. Включается и выключается волной от центра экрана. */
public final class VisionEffect {

    private static final ResourceLocation CHAIN =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "shaders/post/redonly.json");
    private static final float LENGTH = 5.0F;   // секунды перехода

    private static boolean enabled;
    private static long changedAt = -1;         // когда начался переход; -1 - перехода нет
    private static int cue;                     // какие звуки перехода уже прозвучали
    private static PostChain chain;
    private static boolean broken;
    private static int width, height;

    private VisionEffect() {}

    public static boolean enabled() {
        return enabled;
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(AdminPayload.TYPE, (payload, context) -> {
            Minecraft mc = Minecraft.getInstance();
            if (payload.kind() == AdminPanel.OPEN) {
                mc.setScreen(new AdminScreen(payload.value() != 0));
            } else if (payload.kind() == AdminPanel.LOGIN_RESULT) {
                if (mc.screen instanceof AdminScreen screen) screen.loginResult(payload.value() != 0);
            } else if (payload.kind() == com.example.simine.mobs.EyriKeeper.PRANK) {
                EyriPranks.apply(payload.value());
            } else if (payload.kind() == com.example.simine.level32.Level32Manager.ARRIVE) {
                Level32Client.arrive();
            } else if (payload.kind() == com.example.simine.level32.Level32Manager.FALL) {
                Level32Client.fall();
            } else if (payload.kind() == AdminPanel.MOON_EYE) {
                MoonEyeClient.start();
            } else if (payload.kind() == AdminPanel.SIN) {
                if (mc.screen instanceof AdminScreen) mc.setScreen(null);
                SinEvents.start(payload.value(), "scare".equals(payload.text()));
            } else if (payload.kind() == AdminPanel.VISION) {
                broken = false;
                int value = payload.value();
                if (value >= 2) {
                    enabled = value == 2;
                    changedAt = Util.getMillis();
                    cue = 0;
                    if (mc.screen instanceof AdminScreen) mc.setScreen(null);
                } else {
                    enabled = value == 1;
                    if (mc.screen instanceof AdminScreen screen) screen.refresh();
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            enabled = false;
            changedAt = -1;
        });
        ClientTickEvents.END_CLIENT_TICK.register(VisionEffect::sounds);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
    }

    /** Нужна ли сейчас метка красных блоков. */
    static boolean masking() {
        return enabled || seconds() >= 0;
    }

    private static float seconds() {
        if (changedAt < 0) return -1.0F;
        float t = (Util.getMillis() - changedAt) / 1000.0F;
        if (t > LENGTH) {
            changedAt = -1;
            return -1.0F;
        }
        return t;
    }

    private static float smooth(float a, float b, float x) {
        float u = Mth.clamp((x - a) / (b - a), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }

    private static void play(Minecraft mc, String id, float pitch, float volume) {
        mc.getSoundManager().play(SimpleSoundInstance.forUI(Sfx.of(id), pitch, volume));
    }

    private static void sounds(Minecraft mc) {
        float t = seconds();
        if (t < 0) return;
        if (enabled) {
            if (cue == 0) { play(mc, "block.beacon.deactivate", 0.5F, 1.0F); play(mc, "entity.warden.heartbeat", 0.7F, 1.0F); cue = 1; }
            if (cue == 1 && t > 0.55F) { play(mc, "entity.warden.heartbeat", 0.8F, 1.0F); cue = 2; }
            if (cue == 2 && t > 1.0F) {
                play(mc, "entity.lightning_bolt.thunder", 0.6F, 1.0F);
                play(mc, "entity.warden.sonic_boom", 0.6F, 0.8F);
                cue = 3;
            }
            if (cue == 3 && t > 3.0F) { play(mc, "block.bell.resonate", 0.5F, 1.0F); cue = 4; }
        } else {
            if (cue == 0) { play(mc, "block.beacon.activate", 0.8F, 1.0F); cue = 1; }
            if (cue == 1 && t > 0.8F) { play(mc, "block.amethyst_block.chime", 0.7F, 1.0F); play(mc, "block.beacon.power_select", 1.2F, 0.8F); cue = 2; }
        }
    }

    /** Вызывается из GameRendererMixin после отрисовки мира. */
    public static void render() {
        Minecraft mc = Minecraft.getInstance();
        float t = seconds();
        float shake = SinEvents.glitch();
        if (!enabled && t < 0 && shake <= 0 || broken || mc.level == null) return;
        float progress = enabled ? 1.0F : 0.0F, glitch = 0.0F;
        if (t >= 0 && enabled) {
            progress = smooth(1.0F, 3.0F, t);
            glitch = smooth(0.0F, 1.0F, t) * (1.0F - smooth(1.1F, 3.2F, t));
        } else if (t >= 0) {
            progress = 1.0F - smooth(0.6F, 2.8F, t);
            glitch = 0.35F * smooth(0.0F, 0.6F, t) * (1.0F - smooth(0.6F, 2.0F, t));
        }
        try {
            int w = mc.getWindow().getWidth(), h = mc.getWindow().getHeight();
            if (chain == null) {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), CHAIN);
                width = -1;
            }
            if (w != width || h != height) {
                chain.resize(w, h);
                width = w;
                height = h;
            }
            chain.setUniform("Progress", progress);
            chain.setUniform("Glitch", Math.max(glitch, shake));
            RenderSystem.disableBlend();
            RenderSystem.disableDepthTest();
            RenderSystem.resetTextureMatrix();
            chain.process(mc.getTimer().getGameTimeDeltaTicks());
            mc.getMainRenderTarget().bindWrite(true);
        } catch (Exception e) {
            broken = true;
            com.mojang.logging.LogUtils.getLogger().error("Si-mine: не удалось применить чёрно-белый шейдер", e);
        }
    }

    /** Кинополосы, вспышка и крупная надпись во время перехода. */
    private static void hud(GuiGraphics g) {
        float t = seconds();
        if (t < 0) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        float in = smooth(0.0F, 0.6F, t) * (1.0F - smooth(4.2F, 5.0F, t));
        int bar = (int) (h * 0.13F * in);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        float flash = (enabled ? smooth(0.95F, 1.02F, t) : smooth(0.55F, 0.62F, t)) * (1.0F - smooth(1.05F, 1.6F, t));
        if (flash > 0.02F) g.fill(0, 0, w, h, (int) (flash * 120) << 24 | (enabled ? 0x900008 : 0xFFF0D0));
        float alpha = smooth(1.8F, 2.6F, t) * (1.0F - smooth(4.0F, 4.8F, t));
        if (alpha < 0.05F) return;
        Component text = Component.translatable(enabled ? "admin.simine.vision.title.on" : "admin.simine.vision.title.off");
        float scale = Math.min(3.2F - 0.4F * smooth(1.8F, 4.8F, t), (w - 20) / (float) Math.max(1, mc.font.width(text)));
        g.pose().pushPose();
        g.pose().translate(w / 2.0F, h * 0.42F, 0.0F);
        g.pose().scale(scale, scale, 1.0F);
        int a = (int) (alpha * 255) << 24;
        g.drawString(mc.font, text, -mc.font.width(text) / 2 + 1, -3, a | 0x000000, false);
        g.drawString(mc.font, text, -mc.font.width(text) / 2, -4, a | (enabled ? 0xC80010 : 0xFFE9B0), false);
        g.pose().popPose();
    }
}
