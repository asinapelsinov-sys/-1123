package com.example.simine.mobs;

import com.example.simine.network.AdminPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Кто сколько Эйри «носит на себе». Число хранится в мире, а сами духи создаются заново рядом с хозяином,
 * поэтому они переживают смерть, переход в другое измерение и перезаход. Здесь же их 10 проделок.
 */
public final class EyriKeeper {

    public static final int LIMIT = 10;
    public static final int PRANK = 6;   // вид AdminPayload для проделок на клиенте

    private static final Map<UUID, List<EyriEntity>> LIVE = new HashMap<>();

    private EyriKeeper() {}

    private static final class Store extends SavedData {
        private final Map<UUID, Integer> counts = new HashMap<>();

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            counts.forEach((id, n) -> tag.putInt(id.toString(), n));
            return tag;
        }

        private static Store load(CompoundTag tag, HolderLookup.Provider registries) {
            Store store = new Store();
            for (String key : tag.getAllKeys()) store.counts.put(UUID.fromString(key), tag.getInt(key));
            return store;
        }
    }

    private static Store store(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Store::new, Store::load, null), "simine_eyri");
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(EyriKeeper::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LIVE.clear());
    }

    public static int count(ServerPlayer player) {
        return store(player.server).counts.getOrDefault(player.getUUID(), 0);
    }

    private static void set(MinecraftServer server, UUID id, int n) {
        Store store = store(server);
        if (n <= 0) store.counts.remove(id);
        else store.counts.put(id, Math.min(n, LIMIT));
        store.setDirty();
    }

    static void attach(ServerPlayer player, EyriEntity wild) {
        set(player.server, player.getUUID(), count(player) + 1);
        wild.chirp("eyri.latch", 1.0F);
        wild.discard();
        com.example.simine.Advancements.give(player, "how_long");
        player.displayClientMessage(Component.literal("Эйри прицепился к тебе... (" + count(player) + "/" + LIMIT + ")"), true);
    }

    /** Убить одного прицепившегося (это умеет только Тёмный Мотылёк). */
    static void kill(MinecraftServer server, EyriEntity eyri) {
        UUID id = eyri.owner();
        if (id != null) {
            set(server, id, store(server).counts.getOrDefault(id, 0) - 1);
            List<EyriEntity> list = LIVE.get(id);
            if (list != null) list.remove(eyri);
        }
        vanish(eyri);
    }

    /** Кнопка админ-панели. */
    public static void clear(ServerPlayer player) {
        set(player.server, player.getUUID(), 0);
        List<EyriEntity> list = LIVE.remove(player.getUUID());
        if (list != null) list.forEach(EyriKeeper::vanish);
    }

    private static void vanish(EyriEntity eyri) {
        if (eyri.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.GLOW, eyri.getX(), eyri.getY() + 0.2, eyri.getZ(), 30, 0.2, 0.2, 0.2, 0.1);
        }
        eyri.chirp("eyri.hurt", 0.8F);
        eyri.discard();
    }

    private static void tick(MinecraftServer server) {
        // ушедшие с сервера: убираем их духов, число остаётся сохранённым
        LIVE.entrySet().removeIf(entry -> {
            if (server.getPlayerList().getPlayer(entry.getKey()) != null) return false;
            entry.getValue().forEach(EyriEntity::discard);
            return true;
        });
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            int wanted = count(player);
            List<EyriEntity> list = LIVE.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
            ServerLevel level = player.serverLevel();
            list.removeIf(e -> {
                boolean stale = e.isRemoved() || e.level() != level || !player.isAlive() || e.distanceToSqr(player) > 24 * 24;
                if (stale) e.discard();
                return stale;
            });
            if (wanted == 0 || !player.isAlive()) continue;
            while (list.size() < wanted && server.getTickCount() % 10 == 0) {
                EyriEntity eyri = ModMobs.EYRI.create(level);
                if (eyri == null) break;
                eyri.moveTo(player.getX(), player.getY() + 2, player.getZ(), 0, 0);
                eyri.attachTo(player.getUUID(), list.size());
                level.addFreshEntity(eyri);
                list.add(eyri);
            }
            // чем больше духов, тем чаще они пакостят
            int interval = Math.max(40, 140 - list.size() * 10);
            if (!player.isSpectator() && !list.isEmpty() && (server.getTickCount() + player.getId()) % interval == 0) {
                prank(player, list.get(player.getRandom().nextInt(list.size())), player.getRandom().nextInt(10));
            }
        }
    }

    private static void prank(ServerPlayer player, EyriEntity eyri, int trick) {
        switch (trick) {
            case 0 -> {                                   // 1. заслоняет обзор
                eyri.startPeek(50);
                eyri.chirp("eyri.ambient", 1.0F);
            }
            case 1 -> eyri.chirp("eyri.squeak", 1.6F);    // 2. пищит в ухо
            case 2, 3, 4, 5 -> {                          // 3-6. камера, слот, толчок, прыжок
                ServerPlayNetworking.send(player, new AdminPayload(PRANK, trick, ""));
                eyri.chirp("eyri.ambient", 0.8F);
            }
            case 6 -> {                                   // 7. выкидывает предмет из стопки
                ItemStack held = player.getMainHandItem();
                if (held.getCount() > 1) {
                    player.drop(held.split(1), false);
                    eyri.chirp("eyri.ambient", 0.8F);
                }
            }
            case 7 -> {                                   // 8. болтает под руку
                String[] words = {"Эй! Эй! Посмотри на меня!", "А что это ты делаешь?", "Мне скучно!",
                        "Ты идёшь не туда~", "Хи-хи-хи!", "Погладь меня! Ну погладь!"};
                player.displayClientMessage(Component.literal("§bЭйри: §f" + words[player.getRandom().nextInt(words.length)]), true);
                eyri.chirp("eyri.ambient", 1.0F);
            }
            case 8 -> player.playNotifySound(SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 1.0F, 0.6F);   // 9. «крипер!»
            default -> {                                  // 10. прикрывает глаза
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
                eyri.chirp("eyri.squeak", 0.7F);
            }
        }
    }
}
