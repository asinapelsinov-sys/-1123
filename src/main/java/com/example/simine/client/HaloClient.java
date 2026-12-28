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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Нимбы на клиенте: появление с небес, укоры после убийств, кровавая катсцена смерти. */
public final class HaloClient {

    private static final float DESCENT = 3.0F;    // секунды спуска нимба
    static final float BITE = 2.0F;               // с этой секунды катсцены зубы вгрызаются
    static final float HEAD_GONE = 6.0F;          // а здесь головы уже нет
    private static final float SCENE = 9.5F;

    static final class Halo {
        int stage;
        long changedAt;
        long eatingAt = -1;
        long appearAt = -1;
        long headlessUntil;
        float shownDepth = -1;   // плавно догоняет нужную высоту
    }

    private static final Map<UUID, Halo> HALOS = new HashMap<>();
    private static int taunt = -1;
    private static long tauntAt;

    private HaloClient() {}

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(HaloPayload.TYPE, (payload, context) -> {
            if (payload.stage() == 0) {
                HALOS.remove(payload.player());
                return;
            }
            long now = Util.getMillis();
            Halo halo = HALOS.computeIfAbsent(payload.player(), k -> new Halo());
            if (halo.stage != payload.stage()) halo.changedAt = now;
            halo.stage = payload.stage();
            if (payload.appear()) halo.appearAt = now;
            if (!payload.eating()) {
                // труп не должен отрастить голову обратно во время падения
                if (eatingSeconds(halo) > HEAD_GONE) halo.headlessUntil = now + 1500;
                halo.eatingAt = -1;
            } else if (halo.eatingAt < 0) {
                halo.eatingAt = now;
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null && mc.player.getUUID().equals(payload.player())) mc.setScreen(null);
            }
            if (payload.taunt() >= 0) {
                taunt = payload.taunt();
                tauntAt = now;
            }
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer playerRenderer) helper.register(new HaloLayer(playerRenderer));
        });
        ClientTickEvents.END_CLIENT_TICK.register(HaloClient::tick);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            HALOS.clear();
            taunt = -1;
        });
    }

    static Halo of(UUID player) {
        return HALOS.get(player);
    }

    static float eatingSeconds(Halo halo) {
        return halo.eatingAt < 0 ? -1.0F : (Util.getMillis() - halo.eatingAt) / 1000.0F;
    }

    /** 0..1 - насколько нимб уже спустился после появления. */
    static float descent(Halo halo) {
        if (halo.appearAt < 0) return 1.0F;
        float u = Mth.clamp((Util.getMillis() - halo.appearAt) / 1000.0F / DESCENT, 0.0F, 1.0F);
        return 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
    }

    public static boolean headless(LivingEntity entity) {
        if (!(entity instanceof Player)) return false;
        Halo halo = HALOS.get(entity.getUUID());
        return halo != null && (eatingSeconds(halo) > HEAD_GONE || Util.getMillis() < halo.headlessUntil);
    }

    // ------------------------------------------------------------------ катсцена смерти (только у самой жертвы)
    static boolean sceneActive() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isAlive()) return false;
        Halo halo = HALOS.get(mc.player.getUUID());
        if (halo == null) return false;
        float t = eatingSeconds(halo);
        return t >= 0 && t < SCENE + 2.0F;
    }

    private static float sceneTime() {
        Halo halo = HALOS.get(Minecraft.getInstance().player.getUUID());
        return halo == null ? 0.0F : Math.max(0.0F, eatingSeconds(halo));
    }

    static Vec3 cameraTarget(float partial) {
        Minecraft mc = Minecraft.getInstance();
        float t = sceneTime();
        double drop = t < 7.5F ? 0.0 : Math.min(1.0, (t - 7.5F) / 1.5F);
        return mc.player.getPosition(partial).add(0, 1.62 - drop * 0.8, 0);
    }

    static Vec3 cameraPos(float partial) {
        Minecraft mc = Minecraft.getInstance();
        float t = sceneTime();
        Vec3 head = mc.player.getPosition(partial).add(0, 1.62, 0);
        float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
        double angle, radius, height;
        if (t < BITE) {              // крупный план лица: зубы смыкаются
            angle = 0.25 - t * 0.12;
            radius = 2.1 - t * 0.35;
            height = -0.15 + t * 0.12;
        } else if (t < HEAD_GONE) {  // облёт вокруг, всё быстрее и ближе
            float k = (t - BITE) / (HEAD_GONE - BITE);
            angle = 0.6 + k * k * Math.PI * 2.0;
            radius = 2.3 - 0.9 * k;
            height = 0.5 - 0.4 * k;
        } else {                     // камера отъезжает вверх
            float k = Math.min(1.0F, (t - HEAD_GONE) / 3.0F);
            angle = 0.6 + Math.PI * 2.0 + k * 0.9;
            radius = 1.4 + 3.0 * k;
            height = 0.1 + 2.0 * k;
        }
        double a = yaw + angle;
        Vec3 wanted = head.add(-Math.sin(a) * radius, height, Math.cos(a) * radius);
        if (t > 3.0F && t < HEAD_GONE + 0.5F) {   // дрожь от укусов
            wanted = wanted.add(Math.sin(t * 71) * 0.04, Math.cos(t * 57) * 0.04, Math.sin(t * 43) * 0.04);
        }
        Vec3 hit = mc.level.clip(new ClipContext(head, wanted, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player))
                .getLocation();
        return hit.distanceTo(wanted) < 0.05 ? wanted : head.add(hit.subtract(head).scale(0.85));
    }

    static void sceneHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        float t = sceneTime();
        int w = g.guiWidth(), h = g.guiHeight();
        int bar = (int) (h * 0.13F * Math.min(1.0F, t * 2.0F));
        // кровь на объективе: брызги появляются одна за другой и стекают
        for (int i = 0; i < 46; i++) {
            float at = BITE + i * 0.11F;
            if (t < at) break;
            boolean left = i % 2 == 0;
            int x = left ? (i * 53) % (w / 4) : w - (i * 67) % (w / 4) - 12;
            int y = (i * 97 + 31) % h;
            int size = 3 + i * 7 % 9;
            int run = (int) Math.min(h * 0.3F, (t - at) * (6 + i % 7));
            g.fill(x - size / 2, y - size / 3, x + size / 2, y + size / 3, 0xD08A0006);
            g.fill(x - size / 3, y - size / 2, x + size / 3, y + size / 2, 0xD0780004);
            g.fill(x - 1, y, x + 1, y + size / 2 + run, 0xC06E0004);
            g.fill(x + size, y - size, x + size + 2, y - size + 2, 0xD0900008);
        }
        float punch = t > HEAD_GONE ? 1.0F - Mth.clamp((t - HEAD_GONE) / 0.9F, 0.0F, 1.0F) : 0.0F;
        if (punch > 0.02F) g.fill(0, 0, w, h, (int) (punch * 235) << 24 | 0x5A0000);
        float dark = Mth.clamp((t - 8.4F) / 1.0F, 0.0F, 1.0F);
        if (dark > 0.02F) g.fill(0, 0, w, h, (int) (dark * 255) << 24 | 0x0A0000);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        if (t > 0.6F && t < HEAD_GONE) shout(g, Component.translatable("casino.simine.halo.scene.1"), h * 0.78F, 2.0F, t);
        if (t > HEAD_GONE + 1.0F) shout(g, Component.translatable("casino.simine.halo.scene.2"), h * 0.45F, 2.8F, t);
        Component hint = Component.translatable("casino.simine.skip");
        g.drawString(mc.font, hint, w - mc.font.width(hint) - 8, h - 14, 0x90FFFFFF);
    }

    private static void shout(GuiGraphics g, Component text, float y, float size, float t) {
        Minecraft mc = Minecraft.getInstance();
        float scale = Math.min(size, (g.guiWidth() - 16) / (float) Math.max(1, mc.font.width(text)));
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2.0F + Mth.sin(t * 53) * 1.2F, y + Mth.cos(t * 41) * 1.2F, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawCenteredString(mc.font, text, 0, -4, 0xFFE0101A);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ мир: частицы и звуки
    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.isPaused()) return;
        long time = mc.level.getGameTime();
        for (Player player : mc.level.players()) {
            Halo halo = HALOS.get(player.getUUID());
            if (halo == null) continue;
            if (halo.appearAt >= 0) appear(mc, player, halo);
            float t = eatingSeconds(halo);
            if (t >= 0 && t < SCENE) gore(mc, player, t, time);
        }
    }

    private static void sound(Minecraft mc, Player p, String id, float volume, float pitch) {
        mc.level.playLocalSound(p.getX(), p.getY() + 1.6, p.getZ(), Sfx.of(id), SoundSource.PLAYERS, volume, pitch, false);
    }

    private static void spawn(Minecraft mc, ParticleOptions type, double x, double y, double z, double vx, double vy, double vz) {
        mc.level.addParticle(type, x, y, z, vx, vy, vz);
    }

    /** Нимб сходит с неба: столб света, золотая спираль, колокола и взрыв в конце. */
    private static void appear(Minecraft mc, Player p, Halo halo) {
        float t = (Util.getMillis() - halo.appearAt) / 1000.0F;
        int frame = (int) (t * 20);
        double x = p.getX(), y = p.getY(), z = p.getZ();
        if (frame <= 1) {
            sound(mc, p, "block.beacon.activate", 2.0F, 0.7F);
            sound(mc, p, "block.bell.resonate", 2.0F, 0.6F);
        }
        if (frame % 6 == 0 && t < DESCENT) sound(mc, p, "block.amethyst_block.chime", 1.5F, 0.6F + t * 0.35F);
        if (t < DESCENT) {
            for (int i = 0; i < 6; i++) spawn(mc, ParticleTypes.END_ROD, x + mc.level.random.nextGaussian() * 0.12,
                    y + 2.0 + mc.level.random.nextDouble() * 8.0, z + mc.level.random.nextGaussian() * 0.12, 0, -0.08, 0);
            for (int arm = 0; arm < 2; arm++) {
                double a = t * 7.0 + arm * Math.PI, r = 1.6 - t * 0.35;
                spawn(mc, ParticleTypes.WAX_ON, x + Math.cos(a) * r, y + t * 0.75, z + Math.sin(a) * r, 0, 0.1, 0);
                spawn(mc, ParticleTypes.END_ROD, x + Math.cos(a) * r, y + t * 0.75, z + Math.sin(a) * r, 0, 0.01, 0);
            }
        } else {
            sound(mc, p, "item.totem.use", 1.2F, 0.8F);
            sound(mc, p, "entity.lightning_bolt.impact", 1.0F, 1.6F);
            for (int i = 0; i < 90; i++) {
                double a = i * Math.PI * 2 / 90;
                spawn(mc, ParticleTypes.END_ROD, x, y + 2.15, z, Math.cos(a) * 0.3, 0.0, Math.sin(a) * 0.3);
                spawn(mc, ParticleTypes.TOTEM_OF_UNDYING, x, y + 2.0, z, mc.level.random.nextGaussian() * 0.25,
                        mc.level.random.nextDouble() * 0.5, mc.level.random.nextGaussian() * 0.25);
            }
            halo.appearAt = -1;
        }
    }

    /** Пожирание: хруст, брызги, осколки, а после - фонтан из шеи. */
    private static void gore(Minecraft mc, Player p, float t, long time) {
        double x = p.getX(), y = p.getY() + 1.6, z = p.getZ();
        DustParticleOptions blood = new DustParticleOptions(new Vector3f(0.5F, 0.0F, 0.0F), 1.6F);
        BlockParticleOption chunk = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState());
        if (t < BITE) {
            if (time % 12 == 0) sound(mc, p, "entity.warden.heartbeat", 1.5F, 0.8F + t * 0.2F);
            return;
        }
        if (t < HEAD_GONE) {
            if (time % 5 == 0) {
                sound(mc, p, "entity.generic.eat", 1.5F, 0.5F);
                sound(mc, p, "entity.player.hurt", 0.9F, 0.7F);
                sound(mc, p, time % 10 == 0 ? "entity.zombie.break_wooden_door" : "block.honey_block.break", 0.8F, 0.6F);
            }
            int amount = 6 + (int) ((t - BITE) * 5);
            for (int i = 0; i < amount; i++) {
                spawn(mc, i % 3 == 0 ? chunk : blood, x + mc.level.random.nextGaussian() * 0.22,
                        y + mc.level.random.nextGaussian() * 0.16, z + mc.level.random.nextGaussian() * 0.22,
                        mc.level.random.nextGaussian() * 0.12, mc.level.random.nextDouble() * 0.2,
                        mc.level.random.nextGaussian() * 0.12);
            }
            return;
        }
        if (t < HEAD_GONE + 0.1F) {
            sound(mc, p, "entity.zombie.break_wooden_door", 2.0F, 0.6F);
            sound(mc, p, "entity.player.big_fall", 2.0F, 0.5F);
            sound(mc, p, "entity.warden.sonic_boom", 0.8F, 0.6F);
            for (int i = 0; i < 160; i++) {
                spawn(mc, i % 2 == 0 ? chunk : blood, x, y, z, mc.level.random.nextGaussian() * 0.3,
                        mc.level.random.nextDouble() * 0.5, mc.level.random.nextGaussian() * 0.3);
            }
        }
        // фонтан бьёт толчками, как пульс
        float pulse = Math.max(0.0F, Mth.sin((t - HEAD_GONE) * 9.0F));
        for (int i = 0; i < (int) (4 + pulse * 18); i++) {
            spawn(mc, i % 4 == 0 ? blood : chunk, x, y - 0.25, z, mc.level.random.nextGaussian() * 0.05,
                    0.25 + pulse * 0.35, mc.level.random.nextGaussian() * 0.05);
        }
        for (int i = 0; i < 6; i++) {   // лужа под ногами
            spawn(mc, blood, x + mc.level.random.nextGaussian() * 0.6, p.getY() + 0.05,
                    z + mc.level.random.nextGaussian() * 0.6, 0, 0, 0);
        }
        if (time % 8 == 0) sound(mc, p, "block.honey_block.fall", 1.0F, 0.5F);
    }

    // ------------------------------------------------------------------ интерфейс вне катсцены
    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Halo halo = HALOS.get(mc.player.getUUID());
        int w = g.guiWidth(), h = g.guiHeight();
        float since = (Util.getMillis() - tauntAt) / 1000.0F;
        if (taunt >= 0 && since < 4.0F) {
            float y = sceneActive() ? h * 0.22F : h * 0.3F;
            shout(g, Component.translatable("casino.simine.halo.taunt." + taunt), y, 2.2F, since);
        }
        if (halo == null || sceneActive()) return;
        if (halo.appearAt >= 0) {   // появление: золотое сияние и титр
            float t = (Util.getMillis() - halo.appearAt) / 1000.0F;
            float glow = Mth.clamp(Math.min(t / 0.6F, (DESCENT + 0.3F - t) / 0.8F), 0.0F, 1.0F);
            for (int i = 0; i < 12; i++) {
                int edge = (int) (h * 0.3F * glow * (12 - i) / 12.0F);
                g.fill(0, 0, w, edge, 0x14FFD860);
                g.fill(0, h - edge, w, h, 0x14FFD860);
            }
            if (glow > 0.05F) {
                Component title = Component.translatable("casino.simine.halo.appear");
                float scale = Math.min(2.6F, (w - 16) / (float) Math.max(1, mc.font.width(title)));
                g.pose().pushPose();
                g.pose().translate(w / 2.0F, h * 0.24F, 0);
                g.pose().scale(scale, scale, 1.0F);
                g.drawCenteredString(mc.font, title, 0, -4, (int) (glow * 255) << 24 | 0xFFE070);
                g.pose().popPose();
            }
        }
        // свой нимб от первого лица не видно: после пятого убийства сверху торчат зубы
        int kills = halo.stage >= HaloManager.DEVOURED ? 5 : halo.stage - 1;
        float fresh = 1.0F - Mth.clamp((Util.getMillis() - halo.changedAt) / 2000.0F, 0.0F, 1.0F);
        float reach = (kills >= 5 ? 0.05F + (kills - 5) * 0.03F : 0.0F) + (halo.appearAt < 0 ? fresh * kills * 0.025F : 0.0F);
        if (reach <= 0.001F) return;
        int tooth = Math.max(10, w / 20);
        int length = (int) (h * 0.55F * reach);
        g.fill(0, 0, w, 3, 0xE0500008);
        for (int i = 0; i <= w / tooth; i++) {
            int len = (int) (length * (i % 3 == 0 ? 1.0F : 0.65F));
            for (int row = 0; row < len; row++) {
                int half = (int) ((tooth / 2.0F - 2) * (1.0F - row / (float) len));
                g.fill(i * tooth - half, row, i * tooth, row + 1, 0xE0D8CCB0);
                g.fill(i * tooth, row, i * tooth + half, row + 1, 0xE0A89878);
            }
            g.fill(i * tooth - tooth / 4, 0, i * tooth + tooth / 4, 5, 0xE06A0006);
        }
    }
}
