package com.example.simine;

import com.example.simine.network.AnomalyPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** Временные аномалии: сервер только хранит их места, всё остальное делает клиент (AnomalyClient). */
public final class AnomalyManager {

    private static final int LIMIT = 32;

    private AnomalyManager() {}

    private static final class Store extends SavedData {
        private final List<AnomalyPayload.Spot> spots = new ArrayList<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (AnomalyPayload.Spot s : spots) {
                CompoundTag one = new CompoundTag();
                one.putString("dimension", s.dimension().toString());
                one.putDouble("x", s.x());
                one.putDouble("y", s.y());
                one.putDouble("z", s.z());
                list.add(one);
            }
            tag.put("spots", list);
            return tag;
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            ListTag list = tag.getList("spots", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag one = list.getCompound(i);
                store.spots.add(new AnomalyPayload.Spot(ResourceLocation.parse(one.getString("dimension")),
                        one.getDouble("x"), one.getDouble("y"), one.getDouble("z")));
            }
            return store;
        }
    }

    public static void init() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                sender.sendPacket(new AnomalyPayload(List.copyOf(store(server).spots))));
    }

    private static Store store(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Store::new, Store::load, null), "simine_anomalies");
    }

    /** Аномалия появляется там, где стоит нажавший кнопку. */
    static void create(ServerPlayer player) {
        Store store = store(player.server);
        if (store.spots.size() >= LIMIT) return;
        store.spots.add(new AnomalyPayload.Spot(player.level().dimension().location(),
                player.getX(), player.getY(), player.getZ()));
        store.setDirty();
        sync(player.server);
    }

    static void clear(MinecraftServer server) {
        Store store = store(server);
        store.spots.clear();
        store.setDirty();
        sync(server);
    }

    private static void sync(MinecraftServer server) {
        AnomalyPayload payload = new AnomalyPayload(List.copyOf(store(server).spots));
        for (ServerPlayer player : server.getPlayerList().getPlayers()) ServerPlayNetworking.send(player, payload);
    }
}
