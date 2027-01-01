package com.example.simine.client;

import com.example.simine.mobs.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** Музыка боя: зациклена, плавно нарастает и затихает. Громкость - ползунком «Окружение». */
final class BossMusic extends AbstractTickableSoundInstance {

    private static final float VOLUME = 0.6F;

    boolean wanted = true;

    BossMusic() {
        super(ModSounds.of("eater.music"), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01F;
        this.relative = true;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    @Override
    public void tick() {
        volume = wanted ? Math.min(VOLUME, volume + 0.012F) : volume - 0.008F;
        if (volume <= 0.0F) stop();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
