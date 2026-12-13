package com.example.simine;

import com.example.simine.network.BlizzardPayload;
import com.example.simine.network.TabUnlockPayload;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LightLayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BlizzardManager {

    /** Текст над инвентарём (над хотбаром) после окончания бури. */
    private static final String END_MESSAGE = "Кажется кончилось";

    /** Сколько тиков нужно прожить в метели в Верхнем мире, чтобы получить достижение (1 минута). */
    private static final int SURVIVE_TICKS_REQUIRED = 1200;
    private static final ResourceLocation ADV_SURVIVED =
            ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "survived_blizzard");

    /** Сколько тиков каждый игрок провёл в метели живым. Смерть обнуляет счётчик. */
    private static final Map<UUID, Integer> ticksInStorm = new HashMap<>();

    /** Метка в данных игрока: вкладка Si-mine открыта (сохраняется между сессиями). */
    private static final String TAB_TAG = "simine_tab_unlocked";

    private static boolean active = false;
    private static int ticksLeft = 0;
    private static int cooldown = 12000; // до следующей метели (тики)

    public static boolean isActive() {
        return active;
    }

    public static void start(MinecraftServer server, int duration) {
        active = true;
        ticksLeft = duration;
        ticksInStorm.clear();

        // Отключаем обычный дождь/грозу на время метели, чтобы они не мешали
        ServerLevel level = server.overworld();
        if (level != null) {
            level.setWeatherParameters(duration + 200, 0, false, false);
        }
        broadcast(server, true);
    }

    public static void stop(MinecraftServer server) {
        boolean wasActive = active;
        active = false;
        ticksLeft = 0;
        broadcast(server, false);

        if (wasActive) {
            AdvancementHolder survived = server.getAdvancements().get(ADV_SURVIVED);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                // достижение «Буря мглою небо кроет»
                if (survived != null && p.isAlive()
                        && ticksInStorm.getOrDefault(p.getUUID(), 0) >= SURVIVE_TICKS_REQUIRED) {
                    p.getAdvancements().award(survived, "survived");
                }
                // true = action bar, то есть надпись над инвентарём
                p.displayClientMessage(Component.literal(END_MESSAGE), true);
            }
        }
        ticksInStorm.clear();
    }

    private static void broadcast(MinecraftServer server, boolean state) {
        BlizzardPayload payload = new BlizzardPayload(state);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(BlizzardManager::onServerTick);

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayNetworking.send(handler.getPlayer(), new BlizzardPayload(active));
            ServerPlayNetworking.send(handler.getPlayer(),
                    new TabUnlockPayload(handler.getPlayer().getTags().contains(TAB_TAG)));
        });

        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            active = false;
            ticksLeft = 0;
            cooldown = 12000;
            ticksInStorm.clear();
        });

        // /simine unlock - открыть вкладку Si-mine, /simine lock - скрыть (доступно всем игрокам)
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(
                        Commands.literal("simine")
                                .then(Commands.literal("unlock").executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    p.addTag(TAB_TAG);
                                    ServerPlayNetworking.send(p, new TabUnlockPayload(true));
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("message.simine.tab_unlocked"), false);
                                    return 1;
                                }))
                                .then(Commands.literal("lock").executes(ctx -> {
                                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                                    p.removeTag(TAB_TAG);
                                    ServerPlayNetworking.send(p, new TabUnlockPayload(false));
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("message.simine.tab_locked"), false);
                                    return 1;
                                }))
                ));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(
                        Commands.literal("blizzard")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("start").executes(ctx -> {
                                    start(ctx.getSource().getServer(), 6000);
                                    ctx.getSource().sendSuccess(() -> Component.literal("Метель началась"), true);
                                    return 1;
                                }))
                                .then(Commands.literal("stop").executes(ctx -> {
                                    stop(ctx.getSource().getServer());
                                    return 1;
                                }))
                ));
    }

    private static void onServerTick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) return;

        // --- Смена погоды ---
        if (active) {
            if (--ticksLeft <= 0) {
                stop(server);
                cooldown = 12000 + level.random.nextInt(24000);
            }
        } else if (--cooldown <= 0) {
            start(server, 6000 + level.random.nextInt(6000)); // 5-10 минут
        }

        if (!active) return;

        for (ServerPlayer player : level.players()) {
            // учёт для достижения: смерть обнуляет прогресс
            if (!player.isAlive()) {
                ticksInStorm.remove(player.getUUID());
                continue;
            }
            if (!player.isSpectator()) {
                ticksInStorm.merge(player.getUUID(), 1, Integer::sum);
            }

            // --- Заморозка игроков ---
            if (player.isSpectator() || player.isCreative()) continue;
            if (!player.canFreeze()) continue; // кожаная броня защищает, как от порошкового снега

            BlockPos eye = BlockPos.containing(player.getEyePosition());
            boolean exposed = Shelter.isExposed(level, eye); // листва/заборы/плиты не защищают
            boolean warm = level.getBrightness(LightLayer.BLOCK, player.blockPosition()) >= 12; // факел/костёр рядом

            boolean runeWarm = false; // руна тепла на любой части брони
            for (net.minecraft.world.item.ItemStack piece : player.getArmorSlots()) {
                runeWarm |= piece.has(ModComponents.WARMTH_RUNE);
            }

            if (exposed && !warm && !runeWarm && !player.isOnFire()) {
                int max = player.getTicksRequiredToFreeze();
                int target = Math.min(max - 1, player.getTicksFrozen() + 3); // лёд на экране
                player.setTicksFrozen(target);

                if (target >= max - 1 && player.tickCount % 40 == 0) {
                    player.hurt(level.damageSources().freeze(), 1.0F);
                }
            }
        }
    }
}
