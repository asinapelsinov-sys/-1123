package com.example.simine.client;

import com.example.simine.HellTravel;
import com.example.simine.SiMine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * Музыка адского бара. Её ведёт клиент: пока игрок в измерении казино, играет один трек за другим,
 * при выходе музыка останавливается. Громкость - ползунок «Музыкальные блоки и проигрыватели».
 */
public final class BarMusic {

    private static final RandomSource RANDOM = RandomSource.create();
    private static SoundInstance current;
    private static int lastTrack = -1;
    private static int delay = 20;

    private BarMusic() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(BarMusic::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.level.dimension() != HellTravel.DIM) {
            if (current != null) mc.getSoundManager().stop(current);
            current = null;
            delay = 20;
            return;
        }
        mc.getMusicManager().stopPlaying();   // обычная фоновая музыка игры не должна накладываться
        if (mc.isPaused()) return;
        if (delay > 0) {
            delay--;
            return;
        }
        if (current != null && mc.getSoundManager().isActive(current)) return;
        int track;
        do {
            track = RANDOM.nextInt(SiMine.BAR_MUSIC.length);
        } while (track == lastTrack && SiMine.BAR_MUSIC.length > 1);
        lastTrack = track;
        SoundEvent sound = SiMine.BAR_MUSIC[track];
        current = new SimpleSoundInstance(sound.getLocation(), SoundSource.RECORDS, 1.0F, 1.0F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0, true);
        mc.getSoundManager().play(current);
        delay = 40;   // защита от запуска каждый тик, если звук не стартовал (например, выключена громкость)
    }
}
