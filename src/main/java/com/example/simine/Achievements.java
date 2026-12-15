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

    /** «Согревает»: раз в секунду проверяем полный комплект с руной тепла. */
    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (WarmthRuneItem.hasFullSet(player)) grant(player, "warm_set");
            }
        });
    }
}
