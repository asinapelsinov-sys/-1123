package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Скрытые испытания Si-mine: выдаются из кода (триггер minecraft:impossible). */
public class Achievements {

    public static void grant(Player player, String id) {
        if (!(player instanceof ServerPlayer sp) || sp.getServer() == null) return;
        AdvancementHolder holder = sp.getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, id));
        if (holder != null) {
            // все эти испытания идут по ветке "Альтернатива чарам": открываем её голову заранее
            AdvancementHolder branch = sp.getServer().getAdvancements()
                    .get(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "first_rune"));
            if (branch != null) sp.getAdvancements().award(branch, "applied");
            sp.getAdvancements().award(holder, "done");
        }
    }

    private static boolean hasKey(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(ModItems.HELL_KEY)) return true;
        }
        return false;
    }

    /** «Согревает»: раз в секунду проверяем полный комплект с руной тепла. */
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                GoldenDeck.reward(player);
                if (WarmthRuneItem.hasFullSet(player)) grant(player, "warm_set");
                // «Адский бар»: зашёл за барную стойку в адском казино (северная стена зала)
                if (player.level().dimension() == HellTravel.DIM && player.getX() > -8.5 && player.getX() < 9.5
                        && player.getZ() > -18.0 && player.getZ() < -13.0) {
                    grant(player, "hell_bar");
                }
                // «Ключики»: в инвентаре появился адский ключик
                if (hasKey(player)) grant(player, "hell_keys");
            }
        });
    }
}
