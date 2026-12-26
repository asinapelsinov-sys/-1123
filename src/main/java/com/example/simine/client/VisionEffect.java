package com.example.simine.client;

import com.example.simine.AdminPanel;
import com.example.simine.SiMine;
import com.example.simine.network.AdminPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;

/** Чёрно-белое зрение, в котором цвет остаётся только у красного. Накладывается на мир, интерфейс не трогает. */
public final class VisionEffect {

    private static final ResourceLocation CHAIN =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "shaders/post/redonly.json");
    private static boolean enabled;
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
            } else if (payload.kind() == AdminPanel.VISION) {
                enabled = payload.value() != 0;
                broken = false;
                if (mc.screen instanceof AdminScreen screen) screen.refresh();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> enabled = false);
    }

    /** Вызывается из GameRendererMixin после отрисовки мира. */
    public static void render() {
        Minecraft mc = Minecraft.getInstance();
        if (!enabled || broken || mc.level == null) return;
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
}
