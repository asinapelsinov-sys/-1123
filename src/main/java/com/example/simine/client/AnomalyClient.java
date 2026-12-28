package com.example.simine.client;

import com.example.simine.Sfx;
import com.example.simine.network.AnomalyPayload;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Временная аномалия. Пока игрок стоит в круге радиусом 4 блока, записывается каждый его тик. Через 5 секунд
 * появляется копия и повторяет записанное: движения, повороты, удары, приседания, предметы в руках и броню.
 * Ещё через 5 секунд она пропадает, и появляется новая - уже из другого отрезка времени.
 */
public final class AnomalyClient {

    private static final double RADIUS = 4.0;
    private static final int SEGMENT = 100;       // 5 секунд
    private static final int MEMORY = 20 * 60;    // помним последнюю минуту

    private record Frame(double x, double y, double z, float yaw, float pitch, float head, float body, Pose pose,
                         boolean swinging, int swingTime, InteractionHand arm, float attack, int hurt,
                         ItemStack[] gear) { }

    /** Запись одного игрока и его нынешняя копия. */
    private static final class Echo {
        final List<Frame> memory = new ArrayList<>();
        List<Frame> playing;
        RemotePlayer ghost;
        int at;
        int lastStart = -1;
        boolean inside;
    }

    private static final Map<UUID, Echo> ECHOES = new HashMap<>();
    private static List<AnomalyPayload.Spot> spots = List.of();
    private static ClientLevel lastLevel;

    private AnomalyClient() {}

    static int count() {
        return spots.size();
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(AnomalyPayload.TYPE, (payload, context) -> {
            spots = payload.spots();
            if (Minecraft.getInstance().screen instanceof AdminScreen screen) screen.refresh();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            spots = List.of();
            ECHOES.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(AnomalyClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(AnomalyClient::render);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
    }

    private static boolean within(ClientLevel level, Vec3 at) {
        for (AnomalyPayload.Spot s : spots) {
            if (!s.dimension().equals(level.dimension().location())) continue;
            double dx = at.x - s.x(), dz = at.z - s.z();
            if (dx * dx + dz * dz <= RADIUS * RADIUS && Math.abs(at.y - s.y()) <= RADIUS) return true;
        }
        return false;
    }

    private static void tick(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            ECHOES.clear();
        }
        if (mc.level == null || mc.isPaused()) return;
        if (spots.isEmpty()) {
            ECHOES.clear();
            return;
        }
        edge(mc);
        for (Player player : mc.level.players()) {
            boolean inside = !player.isSpectator() && player.isAlive() && within(mc.level, player.position());
            Echo echo = ECHOES.get(player.getUUID());
            if (echo == null) {
                if (!inside) continue;
                echo = new Echo();
                ECHOES.put(player.getUUID(), echo);
            }
            echo.inside = inside;
            if (inside) {
                echo.memory.add(capture(player));
                if (echo.memory.size() > MEMORY) echo.memory.remove(0);
                if (echo.playing == null && echo.memory.size() >= SEGMENT) spawn(mc, player, echo);
            } else {
                echo.memory.clear();   // вышел из круга - копия доиграет своё и новых не будет
                echo.lastStart = -1;
            }
            if (echo.playing != null) play(mc, echo);
        }
    }

    private static Frame capture(Player p) {
        EquipmentSlot[] slots = EquipmentSlot.values();
        ItemStack[] gear = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) gear[i] = p.getItemBySlot(slots[i]).copy();
        return new Frame(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.yHeadRot, p.yBodyRot, p.getPose(),
                p.swinging, p.swingTime, p.swingingArm, p.attackAnim, p.hurtTime, gear);
    }

    /** Новая копия из очередного отрезка: сначала самый первый, дальше - случайный, не похожий на прошлый. */
    private static void spawn(Minecraft mc, Player source, Echo echo) {
        int spare = echo.memory.size() - SEGMENT;
        int start = 0;
        if (echo.lastStart >= 0 && spare > 0) {
            for (int attempt = 0; attempt < 8; attempt++) {
                start = mc.level.random.nextInt(spare + 1);
                if (Math.abs(start - echo.lastStart) >= 40) break;
            }
        }
        echo.lastStart = start;
        echo.playing = new ArrayList<>(echo.memory.subList(start, start + SEGMENT));
        echo.at = 0;
        GameProfile profile = source.getGameProfile();
        UUID id = source.getUUID();
        echo.ghost = new RemotePlayer(mc.level, profile) {
            @Override
            public boolean isModelPartShown(PlayerModelPart part) {
                Player original = mc.level.getPlayerByUUID(id);
                return original == null || original.isModelPartShown(part);
            }
        };
        Frame first = echo.playing.get(0);
        apply(echo.ghost, first);
        echo.ghost.xo = echo.ghost.xOld = first.x();
        echo.ghost.yo = echo.ghost.yOld = first.y();
        echo.ghost.zo = echo.ghost.zOld = first.z();
        echo.ghost.yRotO = first.yaw();
        echo.ghost.xRotO = first.pitch();
        echo.ghost.yHeadRotO = first.head();
        echo.ghost.yBodyRotO = first.body();
        burst(mc, first);
    }

    private static void apply(RemotePlayer ghost, Frame f) {
        ghost.setPos(f.x(), f.y(), f.z());
        ghost.setYRot(f.yaw());
        ghost.setXRot(f.pitch());
        ghost.yHeadRot = f.head();
        ghost.yBodyRot = f.body();
        ghost.setPose(f.pose());
        ghost.setShiftKeyDown(f.pose() == Pose.CROUCHING);
        ghost.swinging = f.swinging();
        ghost.swingTime = f.swingTime();
        ghost.swingingArm = f.arm();
        ghost.attackAnim = f.attack();
        ghost.hurtTime = f.hurt();
        EquipmentSlot[] slots = EquipmentSlot.values();
        for (int i = 0; i < slots.length; i++) ghost.setItemSlot(slots[i], f.gear()[i]);
    }

    /** Копия не тикает сама: каждый тик переносим на неё следующий кадр записи. */
    private static void play(Minecraft mc, Echo echo) {
        if (++echo.at >= echo.playing.size()) {
            burst(mc, echo.playing.get(echo.playing.size() - 1));
            echo.playing = null;
            echo.ghost = null;
            return;
        }
        RemotePlayer g = echo.ghost;
        g.xo = g.xOld = g.getX();
        g.yo = g.yOld = g.getY();
        g.zo = g.zOld = g.getZ();
        g.yRotO = g.getYRot();
        g.xRotO = g.getXRot();
        g.yHeadRotO = g.yHeadRot;
        g.yBodyRotO = g.yBodyRot;
        g.oAttackAnim = g.attackAnim;
        apply(g, echo.playing.get(echo.at));
        g.tickCount++;
        float moved = (float) Math.sqrt((g.getX() - g.xo) * (g.getX() - g.xo) + (g.getZ() - g.zo) * (g.getZ() - g.zo));
        g.walkAnimation.update(Math.min(moved * 4.0F, 1.0F), 0.4F);
        if (mc.level.random.nextInt(3) == 0) {
            mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, g.getX() + mc.level.random.nextGaussian() * 0.25,
                    g.getY() + mc.level.random.nextDouble() * 1.8, g.getZ() + mc.level.random.nextGaussian() * 0.25, 0, 0, 0);
        }
    }

    /** Вспышка там, где копия появляется или исчезает. */
    private static void burst(Minecraft mc, Frame f) {
        for (int i = 0; i < 40; i++) {
            mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, f.x(), f.y() + 1.0, f.z(),
                    mc.level.random.nextGaussian() * 0.08, mc.level.random.nextGaussian() * 0.12,
                    mc.level.random.nextGaussian() * 0.08);
        }
        mc.level.playLocalSound(f.x(), f.y() + 1.0, f.z(), Sfx.of("block.respawn_anchor.deplete"), SoundSource.PLAYERS,
                0.6F, 1.6F, false);
    }

    /** Граница круга: два огонька бегут по ней в разные стороны, как стрелки часов. */
    private static void edge(Minecraft mc) {
        long time = mc.level.getGameTime();
        for (AnomalyPayload.Spot s : spots) {
            if (!s.dimension().equals(mc.level.dimension().location())) continue;
            if (mc.player.distanceToSqr(s.x(), s.y(), s.z()) > 48 * 48) continue;
            for (int hand = -1; hand <= 1; hand += 2) {
                double a = time * 0.08 * hand;
                mc.level.addParticle(ParticleTypes.END_ROD, s.x() + Math.cos(a) * RADIUS, s.y() + 0.15,
                        s.z() + Math.sin(a) * RADIUS, 0, 0.01, 0);
            }
            double a = mc.level.random.nextDouble() * Math.PI * 2, r = Math.sqrt(mc.level.random.nextDouble()) * RADIUS;
            mc.level.addParticle(ParticleTypes.REVERSE_PORTAL, s.x() + Math.cos(a) * r,
                    s.y() + mc.level.random.nextDouble() * 2.5, s.z() + Math.sin(a) * r, 0, 0.02, 0);
            if (time % 20 == 0 && within(mc.level, mc.player.position())) {
                mc.level.playLocalSound(s.x(), s.y(), s.z(), Sfx.of("block.note_block.hat"), SoundSource.BLOCKS,
                        0.7F, time % 40 == 0 ? 0.6F : 0.8F, false);
            }
        }
    }

    private static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ECHOES.isEmpty()) return;
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        Vec3 eye = context.camera().getPosition();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        for (Echo echo : ECHOES.values()) {
            RemotePlayer g = echo.ghost;
            if (g == null) continue;
            Vec3 at = g.getPosition(partial);
            dispatcher.render(g, at.x - eye.x, at.y - eye.y, at.z - eye.z, Mth.rotLerp(partial, g.yRotO, g.getYRot()),
                    partial, context.matrixStack(), context.consumers(), dispatcher.getPackedLightCoords(g, partial));
        }
    }

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Echo echo = ECHOES.get(mc.player.getUUID());
        if (echo == null || !echo.inside) return;
        Component text = echo.memory.size() < SEGMENT
                ? Component.translatable("casino.simine.anomaly.wait", (SEGMENT - echo.memory.size()) / 20 + 1)
                : Component.translatable("casino.simine.anomaly.echo");
        g.drawCenteredString(mc.font, text, g.guiWidth() / 2, g.guiHeight() - 62, 0xFFC8A0FF);
    }
}
