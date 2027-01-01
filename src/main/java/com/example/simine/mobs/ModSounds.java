package com.example.simine.mobs;

import com.example.simine.SiMine;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;

/** Собственные звуки мобов (описаны в sounds.json). */
public final class ModSounds {

    private static final Map<String, SoundEvent> CACHE = new HashMap<>();

    private ModSounds() {}

    public static SoundEvent of(String id) {
        return CACHE.computeIfAbsent(id,
                key -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, key)));
    }
}
