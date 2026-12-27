package com.example.simine.client;

import com.example.simine.DemonTimeline;
import com.example.simine.GamblerDemon;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/** Клиентская часть сцены: блокировка управления, камера, кинополосы, реплика, частицы. */
public class DemonClient {

    private static GamblerDemon demon;

    public static void init() {
        GamblerDemon.clientTicker = DemonClient::demonTick;
        ClientTickEvents.START_CLIENT_TICK.register(DemonClient::lock);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> demon = null);
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    /** Идёт ли сцена для локального игрока. */
    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return demon != null && !demon.isRemoved() && demon.level() == mc.level && mc.player != null
                && demon.targetId() == mc.player.getId() && demon.tickCount < DemonTimeline.KILL
                && !mc.player.isDeadOrDying();
    }

    /** Голова этого существа уже оторвана (прячем её на модели). */
    public static boolean headless(LivingEntity entity) {
        return demon != null && !demon.isRemoved() && demon.level() == entity.level()
                && demon.targetId() == entity.getId()
                && demon.tickCount >= DemonTimeline.TEAR && demon.tickCount <= DemonTimeline.KILL + 20;
    }

    private static Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, demon.getYRot());
    }

    /** Где сейчас стоит демон (с учётом его шагов). */
    private static Vec3 demonPos(float age) {
        return demon.position().add(forward().scale(DemonTimeline.FAR - DemonTimeline.distanceAt(age)));
    }

    private static void lock(Minecraft mc) {
        if (!active()) return;
        KeyMapping.releaseAll();
        if (mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
        Vec3 face = demonPos(demon.tickCount).add(0.0, 2.6, 0.0).subtract(mc.player.getEyePosition());
        float yaw = (float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(face.y, face.horizontalDistance()) * Mth.RAD_TO_DEG);
        mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * 0.3F);
        mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) * 0.3F);
        mc.player.setDeltaMovement(Vec3.ZERO);
    }

    private static void demonTick(GamblerDemon entity) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && entity.targetId() == mc.player.getId()) demon = entity;
        var level = entity.level();
        var random = level.random;
        int age = entity.tickCount;
        Vec3 f = Vec3.directionFromRotation(0.0F, entity.getYRot());
        Vec3 at = entity.position().add(f.scale(DemonTimeline.FAR - DemonTimeline.distanceAt(age)));

        boolean appearing = age < DemonTimeline.APPEAR_END || age > DemonTimeline.END - 25;
        for (int i = 0; i < (appearing ? 8 : 1); i++) {
            double angle = age * 0.4 + i * Mth.TWO_PI / 8;
            double radius = appearing ? 1.3 : 0.9;
            double h = appearing ? random.nextDouble() * 3.0 : 0.1;
            level.addParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.LARGE_SMOKE,
                    at.x + Math.cos(angle) * radius, at.y + h, at.z + Math.sin(angle) * radius, 0.0, 0.04, 0.0);
        }
        if (age >= DemonTimeline.TEAR && age < DemonTimeline.KILL + 10 && level.getEntity(entity.targetId()) != null) {
            var target = level.getEntity(entity.targetId());
            DustParticleOptions blood = new DustParticleOptions(new Vector3f(0.55F, 0.0F, 0.02F), 1.6F);
            for (int i = 0; i < (age < DemonTimeline.TEAR + 4 ? 60 : 8); i++) {
                level.addParticle(blood, target.getX() + random.nextGaussian() * 0.15,
                        target.getY() + 1.5 + random.nextDouble() * 0.6, target.getZ() + random.nextGaussian() * 0.15,
                        random.nextGaussian() * 0.2, 0.3, random.nextGaussian() * 0.2);
            }
        }
    }

    /** Кинокамера сбоку с момента захвата. Возвращает null, пока вид обычный (от первого лица). */
    public static Vec3 cameraPos(float partial) {
        if (!active()) return null;
        float age = demon.tickCount + partial;
        if (age < DemonTimeline.WALK_END) return null;
        Vec3 look = cameraTarget(partial);
        Vec3 f = forward();
        Vec3 side = new Vec3(-f.z, 0.0, f.x);
        float zoom = DemonTimeline.ease(DemonTimeline.WALK_END, DemonTimeline.TEAR, age);
        Vec3 wanted = look.add(side.scale(4.3 - 0.8 * zoom)).add(f.scale(1.3)).add(0.0, 0.4, 0.0);
        HitResult hit = demon.level().clip(new ClipContext(look, wanted, ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, demon));
        if (hit.getType() != HitResult.Type.MISS) wanted = hit.getLocation().lerp(look, 0.1);
        return Minecraft.getInstance().player.getEyePosition(partial).lerp(wanted, travel(age));
    }

    /** Насколько камера уже отъехала от глаз игрока. */
    private static float travel(float age) {
        return DemonTimeline.ease(DemonTimeline.WALK_END, DemonTimeline.WALK_END + 24, age);
    }

    /** Пора рисовать самого игрока (камера уже вышла из его головы). */
    public static boolean showPlayer(float partial) {
        return active() && travel(demon.tickCount + partial) > 0.3F;
    }

    public static Vec3 cameraTarget(float partial) {
        float age = demon.tickCount + partial;
        Vec3 d = demonPos(age);
        Vec3 face = d.add(0.0, 2.6, 0.0);
        Vec3 middle = Minecraft.getInstance().player.position().add(d).scale(0.5).add(0.0, 2.0, 0.0);
        return face.lerp(middle, travel(age));
    }

    /** Тряска камеры на шагах и при рывке. */
    public static float shake(float partial) {
        if (!active()) return 0.0F;
        float age = demon.tickCount + partial;
        float power = 0.0F;
        if (age > DemonTimeline.WALK_START && age <= DemonTimeline.WALK_END) {
            float since = (age - DemonTimeline.WALK_START) % DemonTimeline.STEP;
            power = Math.max(0.0F, 1.0F - since / 5.0F) * 0.4F;
        }
        if (age >= DemonTimeline.TEAR) {
            power = Math.max(0.0F, 1.0F - (age - DemonTimeline.TEAR) / 10.0F) * 0.9F;
        }
        return Mth.sin(age * 2.1F) * power;
    }

    private static void hud(GuiGraphics g, float partial) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        float age = demon.tickCount + partial;
        int w = g.guiWidth();
        int h = g.guiHeight();

        float in = Mth.clamp(age / 20.0F, 0.0F, 1.0F);
        int bar = (int) (h * 0.13F * in);
        // пульсирующая красная виньетка
        int alpha = (int) (in * (60 + 30 * Mth.sin(age * 0.2F)));
        g.fillGradient(0, 0, w, h / 3, alpha << 24 | 0x500008, 0x00500008);
        g.fillGradient(0, h * 2 / 3, w, h, 0x00500008, alpha << 24 | 0x500008);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);

        if (age >= DemonTimeline.APPEAR_END && age < DemonTimeline.WALK_END) {
            String text = Component.translatable("demon.simine.phrase." + (demon.phrase() + 1)).getString();
            int shown = Mth.clamp((int) ((age - DemonTimeline.APPEAR_END) * 1.6F), 0, text.length());
            List<FormattedCharSequence> lines = mc.font.split(Component.literal(text.substring(0, shown)),
                    Math.min(320, w - 40));
            int y = h - bar - 12 - lines.size() * 11;
            g.drawCenteredString(mc.font, Component.translatable("entity.simine.gambler_demon"), w / 2, y - 14, 0xFFD01828);
            for (FormattedCharSequence line : lines) {
                g.drawCenteredString(mc.font, line, w / 2, y, 0xFFF5E8E0);
                y += 11;
            }
        }
        if (age >= DemonTimeline.TEAR) {
            int flash = (int) (120 * Math.max(0.0F, 1.0F - (age - DemonTimeline.TEAR) / 14.0F));
            if (flash > 3) g.fill(0, 0, w, h, flash << 24 | 0x8A0010);
            float dark = Mth.clamp((age - DemonTimeline.TEAR - 40) / (DemonTimeline.KILL - DemonTimeline.TEAR - 40), 0.0F, 1.0F);
            if (dark > 0.02F) g.fill(0, 0, w, h, (int) (255 * dark) << 24);
        }
    }
}
