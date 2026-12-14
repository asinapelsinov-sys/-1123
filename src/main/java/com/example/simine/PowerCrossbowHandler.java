package com.example.simine;

import com.example.simine.network.PowerCrossbowActionPayload;
import com.example.simine.network.ReloadPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Мощный арбалет: ЛКМ - выстрел (кулдаун 1.5 с), R - перезарядка (2.5 с с анимацией и звуками затвора).
 * Все действия приходят от клиента и проверяются здесь.
 */
public class PowerCrossbowHandler {

    public static final int ACTION_SHOOT = 0;
    public static final int ACTION_RELOAD = 1;

    /** Кулдаун между выстрелами (тики): 1.5 секунды. */
    public static final int COOLDOWN_TICKS = 30;
    /** Длительность перезарядки (тики): 2.5 секунды. */
    public static final int RELOAD_TICKS = 50;

    private static final Map<UUID, Long> RELOAD_END = new HashMap<>();

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(PowerCrossbowActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            switch (payload.action()) {
                case ACTION_SHOOT -> shoot(player, payload.aiming());
                case ACTION_RELOAD -> startReload(player);
                default -> { }
            }
        });

        // пока в руке мощный арбалет, ПКМ не открывает сундуки и не торгует (ПКМ - прицел)
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                holds(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                holds(player) ? InteractionResult.FAIL : InteractionResult.PASS);

        ServerTickEvents.END_SERVER_TICK.register(PowerCrossbowHandler::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> RELOAD_END.clear());
    }

    private static boolean holds(Player player) {
        return player.getMainHandItem().getItem() instanceof PowerCrossbowItem;
    }

    public static ItemStack findAmmo(Player player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(ItemTags.ARROWS)) return s;
        }
        return ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ выстрел

    private static void shoot(ServerPlayer player, boolean aiming) {
        if (!holds(player) || player.isSpectator()) return;
        ItemStack crossbow = player.getMainHandItem();
        if (RELOAD_END.containsKey(player.getUUID())) return;                       // идёт перезарядка
        if (player.getCooldowns().isOnCooldown(crossbow.getItem())) return;          // кулдаун

        List<ItemStack> loaded = PowerCrossbowItem.getLoaded(crossbow);
        ServerLevel level = player.serverLevel();
        if (loaded.isEmpty()) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    Sfx.of("block.dispenser.fail"), SoundSource.PLAYERS, 0.7F, 1.6F);
            player.displayClientMessage(Component.translatable("message.simine.power_crossbow.empty"), true);
            player.getCooldowns().addCooldown(crossbow.getItem(), 10);
            return;
        }

        ItemStack ammo = loaded.remove(0);
        crossbow.set(DataComponents.CHARGED_PROJECTILES,
                loaded.isEmpty() ? ChargedProjectiles.EMPTY : ChargedProjectiles.of(loaded));

        AbstractArrow arrow = ammo.is(Items.SPECTRAL_ARROW)
                ? new SpectralArrow(level, player, ammo, crossbow)
                : new Arrow(level, player, ammo, crossbow);
        arrow.setCritArrow(true);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.addTag(PowerCrossbowItem.POWER_TAG);
        // с прицелом - абсолютно точно, от бедра - с разбросом
        arrow.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 7.0F, aiming ? 0.0F : 3.0F);
        level.addFreshEntity(arrow);
        Achievements.grant(player, "awp_shot");

        player.getCooldowns().addCooldown(crossbow.getItem(), COOLDOWN_TICKS);

        // звук выстрела (ваш AWP) и вспышка
        double x = player.getX();
        double y = player.getEyeY();
        double z = player.getZ();
        level.playSound(null, x, y, z, SiMine.POWER_SHOT_SOUND, SoundSource.PLAYERS, 3.0F, 1.0F);
        Vec3 look = player.getLookAngle();
        level.sendParticles(ParticleTypes.CLOUD, x + look.x * 1.2, y - 0.2 + look.y * 1.2, z + look.z * 1.2,
                8, 0.1, 0.1, 0.1, 0.06);
        level.sendParticles(ParticleTypes.FLASH, x + look.x * 1.0, y - 0.2 + look.y * 1.0, z + look.z * 1.0,
                1, 0.0, 0.0, 0.0, 0.0);

        // звуки передёргивания затвора совпадают с кадрами анимации (кулдаун 30 тиков)
        Scheduler.runLater(level, 4, () -> cue(level, x, y, z, "block.iron_trapdoor.open", 0.5F, 1.7F));   // рукоять вверх
        Scheduler.runLater(level, 10, () -> cue(level, x, y, z, "item.crossbow.loading_start", 0.6F, 1.3F)); // затвор назад
        Scheduler.runLater(level, 19, () -> cue(level, x, y, z, "block.iron_trapdoor.close", 0.5F, 1.8F));   // затвор вперёд
        Scheduler.runLater(level, 27, () -> cue(level, x, y, z, "block.iron_trapdoor.close", 0.4F, 2.0F));   // рукоять вниз

        // небольшая отдача
        player.setDeltaMovement(player.getDeltaMovement().add(-look.x * 0.2, 0.02, -look.z * 0.2));
        player.hurtMarked = true;

        crossbow.hurtAndBreak(1, player, LivingEntity.getSlotForHand(net.minecraft.world.InteractionHand.MAIN_HAND));
    }

    private static void cue(ServerLevel level, double x, double y, double z, String id, float vol, float pitch) {
        level.playSound(null, x, y, z, Sfx.of(id), SoundSource.PLAYERS, vol, pitch);
    }

    // ------------------------------------------------------------------ перезарядка

    private static void startReload(ServerPlayer player) {
        if (!holds(player) || player.isSpectator()) return;
        UUID id = player.getUUID();
        if (RELOAD_END.containsKey(id)) return;
        ItemStack crossbow = player.getMainHandItem();
        if (PowerCrossbowItem.loadedCount(crossbow) >= PowerCrossbowItem.MAGAZINE) {
            player.displayClientMessage(Component.translatable("message.simine.power_crossbow.full"), true);
            return;
        }
        if (!player.getAbilities().instabuild && findAmmo(player).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.simine.power_crossbow.no_ammo"), true);
            return;
        }

        ServerLevel level = player.serverLevel();
        long end = level.getGameTime() + RELOAD_TICKS;
        RELOAD_END.put(id, end);
        ServerPlayNetworking.send(player, new ReloadPayload(RELOAD_TICKS));

        // звуки по этапам анимации: рукоять вверх -> затвор назад -> магазин -> затвор вперёд -> рукоять вниз
        double x = player.getX();
        double y = player.getEyeY();
        double z = player.getZ();
        step(level, id, end, 0, x, y, z, "block.iron_trapdoor.open", 0.6F, 1.7F);
        step(level, id, end, 11, x, y, z, "item.crossbow.loading_start", 0.8F, 1.0F);
        step(level, id, end, 23, x, y, z, "item.armor.equip_chain", 0.9F, 0.8F);
        step(level, id, end, 30, x, y, z, "item.crossbow.loading_middle", 0.8F, 0.9F);
        step(level, id, end, 37, x, y, z, "block.iron_trapdoor.close", 0.6F, 1.5F);
        step(level, id, end, 47, x, y, z, "block.iron_trapdoor.close", 0.5F, 2.0F);
    }

    private static void step(ServerLevel level, UUID id, long end, int delay,
                             double x, double y, double z, String sound, float vol, float pitch) {
        Scheduler.runLater(level, delay, () -> {
            Long current = RELOAD_END.get(id);
            if (current != null && current == end) {
                cue(level, x, y, z, sound, vol, pitch);
            }
        });
    }

    private static void tick(MinecraftServer server) {
        if (RELOAD_END.isEmpty()) return;
        Iterator<Map.Entry<UUID, Long>> it = RELOAD_END.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (!holds(player)) { // сменили предмет - перезарядка отменяется
                it.remove();
                ServerPlayNetworking.send(player, new ReloadPayload(0));
                continue;
            }
            if (player.serverLevel().getGameTime() >= entry.getValue()) {
                it.remove();
                finishReload(player);
            }
        }
    }

    private static void finishReload(ServerPlayer player) {
        ItemStack crossbow = player.getMainHandItem();
        List<ItemStack> loaded = PowerCrossbowItem.getLoaded(crossbow);
        boolean creative = player.getAbilities().instabuild;
        while (loaded.size() < PowerCrossbowItem.MAGAZINE) {
            ItemStack ammo = findAmmo(player);
            if (ammo.isEmpty()) {
                if (!creative) break;
                loaded.add(new ItemStack(Items.ARROW));
                continue;
            }
            loaded.add(ammo.copyWithCount(1));
            if (!creative) ammo.shrink(1);
        }
        crossbow.set(DataComponents.CHARGED_PROJECTILES,
                loaded.isEmpty() ? ChargedProjectiles.EMPTY : ChargedProjectiles.of(loaded));
        player.displayClientMessage(Component.translatable("message.simine.power_crossbow.loaded",
                loaded.size(), PowerCrossbowItem.MAGAZINE), true);
    }
}
