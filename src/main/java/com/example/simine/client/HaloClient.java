package com.example.simine.client;

import com.example.simine.HaloManager;
import com.example.simine.Sfx;
import com.example.simine.network.HaloPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Нимбы на клиенте: стадии всех игроков, звуки, кровь и то, что видит сам обладатель. */
public final class HaloClient {

    static final class Halo {
        int stage;
        long changedAt;
        long eatingAt = -1;
        float shownDepth = -1;   // плавно догоняет нужную высоту
    }

    private static final Map<UUID, Halo> HALOS = new HashMap<>();

    private HaloClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(HaloPayload.TYPE, (payload, context) -> {
            if (payload.stage() == 0) {
                HALOS.remove(payload.player());
                return;
            }
            Halo halo = HALOS.computeIfAbsent(payload.player(), k -> new Halo());
            if (halo.stage != payload.stage()) halo.changedAt = Util.getMillis();
            halo.stage = payload.stage();
            halo.eatingAt = payload.eating() ? Util.getMillis() : -1;
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer playerRenderer) helper.register(new HaloLayer(playerRenderer));
        });
        ClientTickEvents.END_CLIENT_TICK.register(HaloClient::tick);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> HALOS.clear());
    }

    static Halo of(UUID player) {
        return HALOS.get(player);
    }

    static float eatingSeconds(Halo halo) {
        return halo.eatingAt < 0 ? -1.0F : (Util.getMillis() - halo.eatingAt) / 1000.0F;
    }

    /** Головы уже нет: пожирание прошло середину. */
    public static boolean headless(LivingEntity entity) {
        if (!(entity instanceof Player)) return false;
        Halo halo = HALOS.get(entity.getUUID());
        return halo != null && eatingSeconds(halo) > 1.2F;
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) return;
        for (Player player : mc.level.players()) {
            Halo halo = HALOS.get(player.getUUID());
            if (halo == null) continue;
            float t = eatingSeconds(halo);
            if (t < 0 || t > 2.0F) continue;
            double x = player.getX(), y = player.getY() + 1.65, z = player.getZ();
            if (mc.level.getGameTime() % 4 == 0) {
                mc.level.playLocalSound(x, y, z, Sfx.of(t < 1.2F ? "entity.generic.eat" : "entity.zombie.break_wooden_door"),
                        SoundSource.PLAYERS, 1.2F, 0.5F, false);
            }
            for (int i = 0; i < (t < 1.2F ? 3 : 10); i++) {
                mc.level.addParticle(new DustParticleOptions(new Vector3f(0.55F, 0.0F, 0.0F), 1.4F),
                        x + mc.level.random.nextGaussian() * 0.2, y + mc.level.random.nextGaussian() * 0.15,
                        z + mc.level.random.nextGaussian() * 0.2, 0, -0.05, 0);
            }
        }
    }

    /** От первого лица свой нимб не видно: зубы показываются по краям экрана. */
    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Halo halo = HALOS.get(mc.player.getUUID());
        if (halo == null) return;
        float eating = eatingSeconds(halo);
        int kills = halo.stage >= HaloManager.DEVOURED ? 5 : halo.stage - 1;
        float fresh = 1.0F - Mth.clamp((Util.getMillis() - halo.changedAt) / 2000.0F, 0.0F, 1.0F);
        float reach = eating >= 0 ? Mth.clamp(eating / 1.2F, 0.0F, 1.0F) * 1.0F
                : (kills >= 5 ? 0.06F + (kills - 5) * 0.03F : 0.0F) + fresh * kills * 0.025F;
        if (reach <= 0.001F) return;
        int w = g.guiWidth(), h = g.guiHeight();
        int tooth = Math.max(10, w / 20);
        int length = (int) (h * 0.55F * reach);
        for (int i = 0; i <= w / tooth; i++) {
            int len = (int) (length * (i % 3 == 0 ? 1.0F : 0.65F));
            for (int row = 0; row < len; row++) {
                int half = (int) ((tooth / 2.0F - 1) * (1.0F - row / (float) len));
                g.fill(i * tooth - half, row, i * tooth + half, row + 1, 0xFFE4D8BC);
                if (eating >= 0) g.fill(i * tooth + tooth / 2 - half, h - row - 1, i * tooth + tooth / 2 + half, h - row, 0xFFD4C8AC);
            }
        }
        if (eating > 1.1F) g.fill(0, 0, w, h, (int) (Mth.clamp((eating - 1.1F) * 2.5F, 0.0F, 1.0F) * 255) << 24 | 0x1A0000);
    }
}
