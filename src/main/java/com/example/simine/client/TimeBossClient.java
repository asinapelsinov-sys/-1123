package com.example.simine.client;

import com.example.simine.boss.TimeEaterEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Катсцены (камера и чёрные полосы) и своя полоса здоровья Пожирателя. */
public final class TimeBossClient {

    private static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath("simine", "textures/gui/eater_bar.png");
    private static final ResourceLocation FILL = ResourceLocation.fromNamespaceAndPath("simine", "textures/gui/eater_fill.png");

    private static TimeEaterEntity boss;
    private static CameraType before;   // не null, пока идёт катсцена
    private static float shown = 1.0F;  // «хвост» урона на полосе
    private static boolean titled;

    private TimeBossClient() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(TimeBossClient::tick);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (before != null) KeyMapping.releaseAll();   // во время катсцены игрок стоит
        });
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics));
    }

    private static boolean cutscene(TimeEaterEntity e) {
        return e.state() == TimeEaterEntity.EMERGE && e.stateAge(0) < TimeEaterEntity.EMERGE_TICKS
                || e.state() == TimeEaterEntity.DYING && e.stateAge(0) < TimeEaterEntity.DEATH_TICKS;
    }

    private static void tick(Minecraft mc) {
        boss = null;
        if (mc.level != null && mc.player != null) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof TimeEaterEntity e && !e.isRemoved() && e.distanceTo(mc.player) < 56) {
                    boss = e;
                    break;
                }
            }
        }
        boolean scene = boss != null && mc.player.isAlive() && cutscene(boss);
        if (scene && before == null) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (!scene && before != null) {
            mc.options.setCameraType(before);
            before = null;
            titled = false;
        }
        if (scene && !titled && boss.state() == TimeEaterEntity.EMERGE && boss.stateAge(0) > 152) {
            titled = true;
            mc.gui.setTimes(8, 34, 10);
            mc.gui.setSubtitle(Component.literal("§7он голоден уже вечность"));
            mc.gui.setTitle(Component.literal("§5§lПОЖИРАТЕЛЬ ВРЕМЕНИ"));
        }
        if (boss == null) shown = 1.0F;
    }

    // ------------------------------------------------------------------ камера

    /** Куда смотрит камера катсцены, или null. */
    public static Vec3 cameraTarget(float partial) {
        if (before == null || boss == null) return null;
        float t = boss.stateAge(partial);
        Vec3 base = boss.getPosition(partial);
        if (boss.state() == TimeEaterEntity.DYING) return base.add(0, 2.0 + Mth.clamp((t - 95) / 55, 0, 1) * 2.0, 0);
        return base.add(0, 0.4 + Mth.clamp((t - 30) / 115, 0, 1) * 1.6, 0);
    }

    public static Vec3 cameraPos(float partial) {
        Vec3 look = cameraTarget(partial);
        if (look == null) return null;
        Minecraft mc = Minecraft.getInstance();
        float t = boss.stateAge(partial);
        double angle = Math.toRadians(boss.getYRot() + 90);   // перед мордой
        double radius, height;
        if (boss.state() == TimeEaterEntity.DYING) {
            angle += -0.7 + t / TimeEaterEntity.DEATH_TICKS * 3.4;
            radius = 9 + Mth.clamp((t - 140) / 30, 0, 1) * 4;
            height = 1.5 + Mth.clamp((t - 60) / 100, 0, 1) * 4;
        } else if (t < 60) {                 // низко у самой земли
            angle += 0.55;
            radius = 8.5 - t / 60 * 1.5;
            height = 0.3;
        } else if (t < 145) {                // облёт по кругу
            angle += 0.55 - (t - 60) / 85 * 1.9;
            radius = 8.5;
            height = 0.5 + (t - 60) / 85 * 2.5;
        } else {                             // наезд на пасть во время рёва
            float k = Mth.clamp((t - 145) / 40, 0, 1);
            radius = 7.5 - k * 2.0;
            height = 0.2 + k * 0.4;
        }
        Vec3 want = look.add(Math.cos(angle) * radius, height, Math.sin(angle) * radius);
        if (t > 148 && t < 185 && boss.state() == TimeEaterEntity.EMERGE) {   // тряска от рёва
            want = want.add(Mth.sin(t * 5.1F) * 0.12, Mth.sin(t * 6.7F) * 0.12, Mth.sin(t * 4.3F) * 0.12);
        }
        HitResult wall = mc.level.clip(new ClipContext(look, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return wall.getType() == HitResult.Type.MISS ? want
                : wall.getLocation().add(look.subtract(wall.getLocation()).normalize().scale(0.4));
    }

    // ------------------------------------------------------------------ интерфейс

    private static void hud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (boss == null) return;
        int width = g.guiWidth(), height = g.guiHeight();
        if (before != null) {
            g.fill(0, 0, width, height / 9, 0xFF000000);
            g.fill(0, height - height / 9, width, height, 0xFF000000);
            return;
        }
        if (mc.options.hideGui || boss.state() != TimeEaterEntity.FIGHT) return;

        float health = Mth.clamp(boss.getHealth() / boss.getMaxHealth(), 0.0F, 1.0F);
        shown = shown < health ? health : Math.max(health, shown - 0.004F);
        int x = width / 2 - 128, y = 6;
        int time = (int) (mc.level.getGameTime() % 256);
        g.fill(x + 28, y + 16, x + 228, y + 26, 0xFF07040D);
        g.fill(x + 28, y + 16, x + 28 + (int) (200 * shown), y + 26, 0xFFE8D8FF);
        // заливка: текстура 456x30, три строки по фазам, переливается по кругу
        g.blit(FILL, x + 28, y + 16, time, (boss.phase() - 1) * 10, (int) (200 * health), 10, 456, 30);
        g.blit(FRAME, x, y, 0, 0, 256, 40, 256, 40);
        for (int mark = 1; mark <= 2; mark++) {   // границы фаз
            int at = x + 28 + 200 * mark / 3;
            g.fill(at, y + 15, at + 1, y + 27, health > mark / 3.0F ? 0xC0FFFFFF : 0x60FFFFFF);
        }
        String name = "Пожиратель Времени · " + "I".repeat(boss.phase());
        g.drawString(mc.font, name, width / 2 - mc.font.width(name) / 2, y + 3, boss.phase() == 3 ? 0xFFFF9CF0 : 0xFFD9B8FF);
    }
}
