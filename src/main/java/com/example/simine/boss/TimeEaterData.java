package com.example.simine.boss;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Побеждён ли Пожиратель в этом мире: после победы призвать его снова нельзя. */
public final class TimeEaterData extends SavedData {

    private boolean defeated;

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("defeated", defeated);
        return tag;
    }

    private static TimeEaterData load(CompoundTag tag, HolderLookup.Provider registries) {
        TimeEaterData data = new TimeEaterData();
        data.defeated = tag.getBoolean("defeated");
        return data;
    }

    private static TimeEaterData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TimeEaterData::new, TimeEaterData::load, null), "simine_time_eater");
    }

    public static boolean defeated(MinecraftServer server) {
        return get(server).defeated;
    }

    public static void set(MinecraftServer server, boolean value) {
        TimeEaterData data = get(server);
        data.defeated = value;
        data.setDirty();
    }
}
