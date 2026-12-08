package com.example.simine.client;

import com.example.simine.Sfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Клиентская часть 10 галлюцинаций (номера как в HallucinationManager).
 * Всё нарисованное и озвученное здесь существует только у игрока в голове.
 */
public class HallucinationClient {

    private static int kind = -1;
    private static int remaining = 0;
    private static int age = 0;
    private static int flash = 0;

    private record FakeMob(int id, int expireAge) {}

    private static final class Floating {
        String text; int x; int y; int ttl; int rgb;
    }

    private static final List<FakeMob> FAKES = new ArrayList<>();
    private static final List<Floating> TEXTS = new ArrayList<>();
    private static int nextFakeId = -100000;

    private static final EntityType<?>[] FAKE_TYPES = {
            EntityType.CREEPER, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.ENDERMAN
    };
    private static final String[] CREEPY_SOUNDS = {
            "entity.enderman.stare", "ambient.cave", "entity.zombie.ambient", "entity.creeper.primed",
            "block.wooden_door.open", "entity.skeleton.ambient", "entity.ghast.scream", "entity.phantom.ambient"
    };
    private static final String[] PHRASES = {
            "Ты слышишь?", "Они за спиной", "Не смотри", "Всё не по-настоящему", "Тссс...",
            "Беги", "Ещё сахару...", "Земля дышит", "Кто здесь?", "Она улыбается"
    };
    private static final int[] PHRASE_COLORS = {0xFF5555, 0x55FFFF, 0xFFFF55, 0xFF55FF, 0x55FF55, 0xFFFFFF};

    public static boolean active() {
        return kind >= 0 && remaining > 0;
    }

    public static void start(int newKind, int duration) {
        reset();
        kind = Mth.clamp(newKind, 0, 9);
        remaining = duration;
        age = 0;
    }

    /** Полный сброс (выход из мира, конец действия). */
    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (FakeMob f : FAKES) {
                mc.level.removeEntity(f.id(), Entity.RemovalReason.DISCARDED);
            }
        }
        FAKES.clear();
        TEXTS.clear();
        kind = -1;
        remaining = 0;
        age = 0;
        flash = 0;
    }

    private static void sound(ClientLevel level, double x, double y, double z, String id, float vol, float pitch) {
        level.playLocalSound(x, y, z, Sfx.of(id), SoundSource.AMBIENT, vol, pitch, false);
    }

    private static void soundNear(ClientLevel level, LocalPlayer p, RandomSource r, String id, float vol, float pitch) {
        double a = r.nextDouble() * Math.PI * 2.0;
        double d = 6 + r.nextDouble() * 8;
        sound(level, p.getX() + Math.cos(a) * d, p.getY(), p.getZ() + Math.sin(a) * d, id, vol, pitch);
    }

    // ------------------------------------------------------------------ логика (каждый тик)

    public static void tick(Minecraft mc) {
        if (kind < 0) return;
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null) return;
        if (remaining <= 0) {
            reset();
            return;
        }

        age++;
        remaining--;
        if (flash > 0) flash--;
        RandomSource r = level.random;
        double px = p.getX(), py = p.getY(), pz = p.getZ();

        // убираем просроченных призраков и тех, к кому подошли вплотную
        Iterator<FakeMob> it = FAKES.iterator();
        while (it.hasNext()) {
            FakeMob f = it.next();
            Entity e = level.getEntity(f.id());
            if (e == null || age >= f.expireAge() || e.distanceToSqr(p) < 9.0) {
                level.removeEntity(f.id(), Entity.RemovalReason.DISCARDED);
                it.remove();
            }
        }

        switch (kind) {
            case 0 -> { // Радужный мир
                for (int i = 0; i < 4; i++) {
                    level.addParticle(ParticleTypes.NOTE, px + (r.nextDouble() - 0.5) * 6,
                            py + 0.5 + r.nextDouble() * 2.5, pz + (r.nextDouble() - 0.5) * 6,
                            r.nextDouble(), 0.0, 0.0);
                }
            }
            case 1 -> { // Сердцебиение
                if (age % 20 == 1) sound(level, px, py, pz, "entity.warden.heartbeat", 1.0F, 1.0F);
            }
            case 2 -> { // Шёпот во тьме
                if (age % 40 == 10) {
                    soundNear(level, p, r, CREEPY_SOUNDS[r.nextInt(CREEPY_SOUNDS.length)], 1.0F, 0.7F + r.nextFloat() * 0.6F);
                }
            }
            case 3 -> { // Призраки
                if (age % 35 == 5 && FAKES.size() < 3) spawnFake(level, p, r);
                if (age % 90 == 0) soundNear(level, p, r, CREEPY_SOUNDS[r.nextInt(CREEPY_SOUNDS.length)], 0.8F, 1.0F);
            }
            case 5 -> { // Фейерверк в голове
                if (age % 30 == 10 && r.nextBoolean()) fireworkBurst(level, p, r);
            }
            case 6 -> { // Голоса
                if (age % 22 == 0) addText(mc, r);
                if (age % 120 == 30) soundNear(level, p, r, "entity.enderman.stare", 0.6F, 1.4F);
            }
            case 7 -> { // Сахарная лихорадка
                level.addParticle(ParticleTypes.HEART, px + (r.nextDouble() - 0.5) * 2, py + 0.5 + r.nextDouble() * 2,
                        pz + (r.nextDouble() - 0.5) * 2, 0.0, 0.05, 0.0);
                if (age % 15 == 0) sound(level, px, py, pz, "entity.experience_orb.pickup", 0.6F, 0.8F + r.nextFloat());
            }
            case 8 -> { // Бездна
                if (age % 60 == 20) soundNear(level, p, r, "ambient.cave", 1.0F, 0.6F);
                if (age % 140 == 70) soundNear(level, p, r, "entity.warden.nearby_close", 0.8F, 1.0F);
            }
            case 9 -> { // Звёздный дождь
                for (int i = 0; i < 6; i++) {
                    level.addParticle(ParticleTypes.END_ROD, px + (r.nextDouble() - 0.5) * 16, py + 8 + r.nextDouble() * 4,
                            pz + (r.nextDouble() - 0.5) * 16, 0.0, -0.25, 0.0);
                }
                if (age % 30 == 0) sound(level, px, py + 2, pz, "block.note_block.chime", 0.8F, 0.8F + r.nextFloat() * 1.2F);
            }
            default -> { }
        }

        // всплывающие надписи
        Iterator<Floating> tIt = TEXTS.iterator();
        while (tIt.hasNext()) {
            Floating f = tIt.next();
            f.ttl--;
            f.y -= (age % 3 == 0) ? 1 : 0;
            if (f.ttl <= 0) tIt.remove();
        }
    }

    private static void spawnFake(ClientLevel level, LocalPlayer p, RandomSource r) {
        EntityType<?> type = FAKE_TYPES[r.nextInt(FAKE_TYPES.length)];
        Entity e = type.create(level);
        if (e == null) return;
        double a = r.nextDouble() * Math.PI * 2.0;
        double d = 5 + r.nextDouble() * 5;
        double x = p.getX() + Math.cos(a) * d;
        double z = p.getZ() + Math.sin(a) * d;
        float yaw = (float) (Math.toDegrees(Math.atan2(p.getZ() - z, p.getX() - x)) - 90.0);
        e.moveTo(x, p.getY(), z, yaw, 0.0F);
        int id = nextFakeId--;
        e.setId(id);
        level.addEntity(e);
        FAKES.add(new FakeMob(id, age + 50 + r.nextInt(30)));
    }

    private static void fireworkBurst(ClientLevel level, LocalPlayer p, RandomSource r) {
        double x = p.getX() + (r.nextDouble() - 0.5) * 20;
        double y = p.getY() + 3 + r.nextDouble() * 6;
        double z = p.getZ() + (r.nextDouble() - 0.5) * 20;
        flash = 8;
        sound(level, x, y, z, "entity.firework_rocket.blast", 1.5F, 0.8F + r.nextFloat() * 0.4F);
        sound(level, x, y, z, "entity.generic.explode", 0.6F, 1.3F);
        for (int i = 0; i < 18; i++) {
            level.addParticle(ParticleTypes.FIREWORK, x, y, z,
                    (r.nextDouble() - 0.5) * 0.5, (r.nextDouble() - 0.5) * 0.5, (r.nextDouble() - 0.5) * 0.5);
        }
    }

    private static void addText(Minecraft mc, RandomSource r) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        Floating f = new Floating();
        f.text = PHRASES[r.nextInt(PHRASES.length)];
        f.x = 10 + r.nextInt(Math.max(1, w - 120));
        f.y = 20 + r.nextInt(Math.max(1, h - 60));
        f.ttl = 70;
        f.rgb = PHRASE_COLORS[r.nextInt(PHRASE_COLORS.length)];
        TEXTS.add(f);
    }

    // ------------------------------------------------------------------ рисование (HUD)

    private static int argb(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static float fade() {
        return Math.min(1.0F, Math.min(age / 20.0F, remaining / 40.0F));
    }

    public static void render(GuiGraphics g) {
        if (!active()) return;
        int w = g.guiWidth();
        int h = g.guiHeight();
        float fade = fade();
        float t = age;

        switch (kind) {
            case 0 -> { // радужные переливы
                int rgb = Mth.hsvToRgb((t * 0.012F) % 1.0F, 0.75F, 1.0F);
                g.fill(0, 0, w, h, argb((int) (60 * fade), rgb));
            }
            case 1 -> { // красная пульсация сердца
                float pulse = (float) Math.pow(Math.max(0.0, Math.sin(t * Math.PI / 10.0)), 3);
                int a = (int) ((20 + 70 * pulse) * fade);
                g.fill(0, 0, w, h, argb(a / 2, 0x700000));
                g.fillGradient(0, 0, w, h / 3, argb(a, 0x400000), argb(0, 0x400000));
                g.fillGradient(0, h - h / 3, w, h, argb(0, 0x400000), argb(a, 0x400000));
            }
            case 4 -> { // зелёный оттенок тошноты
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 0.08);
                g.fill(0, 0, w, h, argb((int) ((35 + 35 * pulse) * fade), 0x30B030));
            }
            case 5 -> { // белые вспышки
                if (flash > 0) g.fill(0, 0, w, h, argb((int) (flash * 28 * fade), 0xFFFFFF));
            }
            case 6 -> { // голоса: всплывающие надписи
                Minecraft mc = Minecraft.getInstance();
                for (Floating f : TEXTS) {
                    int a = Math.min(255, f.ttl * 8);
                    if (a > 8) g.drawString(mc.font, f.text, f.x, f.y, argb(a, f.rgb), false);
                }
            }
            case 7 -> { // розовая сахарная лихорадка
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 0.25);
                g.fill(0, 0, w, h, argb((int) ((25 + 35 * pulse) * fade), 0xFF60B0));
            }
            case 8 -> { // бездна: тьма по краям
                float pulse = 0.5F + 0.5F * (float) Math.sin(t * 0.05);
                int a = (int) ((70 + 60 * pulse) * fade);
                g.fill(0, 0, w, h, argb(a / 2, 0x000000));
                g.fillGradient(0, 0, w, h / 2, argb(a, 0x000000), argb(0, 0x000000));
                g.fillGradient(0, h / 2, w, h, argb(0, 0x000000), argb(a, 0x000000));
            }
            case 9 -> { // звёздное небо
                g.fill(0, 0, w, h, argb((int) (45 * fade), 0x202878));
            }
            default -> { }
        }
    }
}
