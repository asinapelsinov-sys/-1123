package com.example.simine.client;

import com.example.simine.HellCasino;
import com.example.simine.HellTravel;
import com.example.simine.ModItems;
import com.example.simine.RadioBlock;
import com.example.simine.SiMine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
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
    private static int lastMode = -1;
    /** Азартный плейлист (основной). */
    private static final String[] GAMBLE = {"radio.jackpot_swing", "radio.red_or_black", "radio.all_in"};
    /** Ночной плейлист радио (играет по порядку). */
    private static final String[] NIGHT = {"radio.velvet_dice", "radio.last_tango", "radio.ash_rain"};
    private static int nightTrack = -1;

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
        BlockState radio = mc.level.getBlockState(HellCasino.RADIO_POS);
        int mode = radio.is(ModItems.RADIO) ? radio.getValue(RadioBlock.MODE) : RadioBlock.BAR;
        if (mode != lastMode) {   // переключили радио: старый трек обрывается сразу
            lastMode = mode;
            if (current != null) mc.getSoundManager().stop(current);
            current = null;
            delay = 10;
        }
        if (mode == RadioBlock.OFF) return;
        if (delay > 0) {
            delay--;
            return;
        }
        if (current != null && mc.getSoundManager().isActive(current)) return;
        ResourceLocation id;
        if (mode == RadioBlock.NIGHT) {
            nightTrack = (nightTrack + 1) % NIGHT.length;
            id = ResourceLocation.fromNamespaceAndPath(SiMine.MODID, NIGHT[nightTrack]);
        } else {
            int track;
            do {
                track = RANDOM.nextInt(GAMBLE.length);
            } while (track == lastTrack);
            lastTrack = track;
            id = ResourceLocation.fromNamespaceAndPath(SiMine.MODID, GAMBLE[track]);
        }
        current = new SimpleSoundInstance(id, SoundSource.RECORDS, 1.0F, 1.0F,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE,
                0.0, 0.0, 0.0, true);
        mc.getSoundManager().play(current);
        delay = 40;   // защита от запуска каждый тик, если звук не стартовал (например, выключена громкость)
    }
}
