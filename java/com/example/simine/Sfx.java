package com.example.simine;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Map;

/** Звуки ванили по строковому id (например "entity.warden.heartbeat"). */
public final class Sfx {

    private static final Map<String, SoundEvent> CACHE = new HashMap<>();

    private Sfx() {}

    public static SoundEvent of(String id) {
        return CACHE.computeIfAbsent(id,
                key -> SoundEvent.createVariableRangeEvent(ResourceLocation.withDefaultNamespace(key)));
    }
}
