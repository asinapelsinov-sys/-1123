package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Логика руны музыки: после убийства оружием с руной играет одна из 10 мелодий (3-4 секунды).
 * Мелодии собраны из ноток блока нот; "semitone" - нота как у блока нот (0..24, 12 = средняя).
 */
public class MusicRuneHandler {

    /** Мелодия: инструмент и пары (тик, нота). */
    private record Melody(String name, String instrument, int[] ticksAndNotes) {}

    private static Melody m(String name, String instrument, int... ticksAndNotes) {
        return new Melody(name, instrument, ticksAndNotes);
    }

    /** 10 вариантов мелодии. Последняя нота каждой звучит на 40-60 тике (2-3 с) + затухание = 3-4 секунды. */
    public static final Melody[] MELODIES = {
            // 1. Фанфара - арфа, победный подъём
            m("Фанфара", "harp",
                    0, 6, 4, 10, 8, 13, 12, 18, 24, 13, 28, 18, 40, 22, 44, 18, 56, 22),
            // 2. Звон колокольчиков - колокол, нисходящая россыпь
            m("Звон колокольчиков", "bell",
                    0, 22, 6, 19, 12, 15, 18, 12, 24, 15, 36, 10, 48, 5),
            // 3. Колыбельная - флейта, плавная и тихая
            m("Колыбельная", "flute",
                    0, 10, 10, 12, 20, 15, 30, 12, 40, 10, 50, 7, 60, 10),
            // 4. Весёлая пробежка - ксилофон, быстрая гамма вверх
            m("Весёлая пробежка", "xylophone",
                    0, 8, 3, 10, 6, 12, 9, 15, 12, 17, 15, 15, 18, 12, 24, 17, 30, 20, 36, 17, 42, 22),
            // 5. Арпеджио - пилинь, вверх и вниз
            m("Арпеджио", "pling",
                    0, 5, 4, 9, 8, 12, 12, 17, 16, 12, 20, 9, 24, 5, 28, 9, 32, 12, 40, 17, 48, 12),
            // 6. Походная - гитара, народный наигрыш
            m("Походная", "guitar",
                    0, 7, 8, 11, 12, 12, 20, 9, 28, 7, 32, 9, 40, 12, 48, 11, 56, 7),
            // 7. Хрустальный звон - перезвон, высокие искры
            m("Хрустальный звон", "chime",
                    0, 24, 5, 21, 10, 17, 20, 24, 25, 21, 30, 17, 45, 22, 50, 24),
            // 8. Восьмибитная - 8-бит, игровой джингл
            m("Восьмибитная", "bit",
                    0, 12, 2, 12, 4, 16, 6, 19, 10, 16, 14, 19, 18, 24, 26, 19, 30, 16, 34, 12, 42, 16, 48, 12),
            // 9. Джига - банджо, плясовая
            m("Джига", "banjo",
                    0, 9, 4, 13, 8, 16, 12, 13, 16, 9, 24, 16, 28, 20, 32, 16, 36, 13, 48, 9, 56, 13),
            // 10. Таинственная - железный ксилофон, минорная
            m("Таинственная", "iron_xylophone",
                    0, 8, 8, 11, 16, 15, 24, 18, 32, 15, 40, 11, 50, 8, 60, 3),
    };

    private record Pending(ServerLevel level, double x, double y, double z,
                           SoundEvent sound, float pitch, long playAt) {}

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<String, SoundEvent> SOUNDS = new HashMap<>();

    public static void init() {
        // убийство ближним оружием с руной -> мелодия
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            Entity direct = source.getDirectEntity();
            if (source.getEntity() instanceof ServerPlayer killer && direct == killer) {
                ItemStack weapon = killer.getMainHandItem();
                if (weapon.has(ModComponents.MUSIC_RUNE) && MusicRuneItem.isMeleeWeapon(weapon)
                        && victim.level() instanceof ServerLevel level) {
                    playRandomMelody(level, victim);
                }
            }
        });

        // проигрываем отложенные ноты
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (PENDING.isEmpty()) return;
            PENDING.removeIf(p -> {
                if (p.level().getGameTime() < p.playAt()) return false;
                p.level().playSound(null, p.x(), p.y(), p.z(), p.sound(), SoundSource.PLAYERS, 1.0F, p.pitch());
                return true;
            });
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING.clear());
    }

    private static SoundEvent soundFor(String instrument) {
        return SOUNDS.computeIfAbsent(instrument, name -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.withDefaultNamespace("block.note_block." + name)));
    }

    public static void playRandomMelody(ServerLevel level, LivingEntity at) {
        playMelody(level, at, level.random.nextInt(MELODIES.length));
    }

    public static void playMelody(ServerLevel level, LivingEntity at, int index) {
        Melody melody = MELODIES[index];
        SoundEvent sound = soundFor(melody.instrument());
        long now = level.getGameTime();
        int[] data = melody.ticksAndNotes();
        for (int i = 0; i + 1 < data.length; i += 2) {
            int tick = data[i];
            int semitone = Math.max(0, Math.min(24, data[i + 1]));
            float pitch = (float) Math.pow(2.0, (semitone - 12) / 12.0); // как у блока нот
            PENDING.add(new Pending(level, at.getX(), at.getY() + 1.0, at.getZ(), sound, pitch, now + tick));
        }
    }
}
