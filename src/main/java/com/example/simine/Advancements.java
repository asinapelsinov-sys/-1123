package com.example.simine;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Выдача достижений, которые нельзя описать условиями в json. */
public final class Advancements {

    private Advancements() {}

    public static void give(ServerPlayer player, String name) {
        AdvancementHolder holder = player.server.getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, name));
        if (holder != null) player.getAdvancements().award(holder, "done");
    }

    /** Всем свидетелям события в радиусе range блоков. */
    public static void giveNearby(ServerLevel level, Vec3 at, double range, String name) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.position().distanceToSqr(at) <= range * range) give(player, name);
        }
    }
}
