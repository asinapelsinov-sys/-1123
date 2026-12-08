package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

/** Логика руны воспламенения. */
public class IgnitionHandler {

    /** Сколько тиков горит поджжённая цель (4 секунды). */
    public static final int FIRE_TICKS = 80;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    public static void init() {
        // удары в ближнем бою: оружие с руной и броня с руной
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            Entity direct = source.getDirectEntity();
            if (source.getEntity() instanceof LivingEntity attacker && direct == attacker) {
                // 1. меч / топор с руной поджигает того, кого ударил
                ItemStack weapon = attacker.getMainHandItem();
                if (weapon.has(ModComponents.IGNITION_RUNE)
                        && (weapon.getItem() instanceof SwordItem || weapon.getItem() instanceof AxeItem)) {
                    ignite(victim);
                }
                // 2. полный сет брони с руной поджигает нападающего
                if (hasFullIgnitionSet(victim)) {
                    ignite(attacker);
                }
            }
            return true;
        });

        // 3. стрелы из лука с руной - огненные
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if ((entity instanceof Arrow || entity instanceof SpectralArrow) && entity.tickCount == 0) {
                AbstractArrow arrow = (AbstractArrow) entity;
                if (arrow.getOwner() instanceof LivingEntity shooter && holdsIgnitionBow(shooter)) {
                    arrow.setRemainingFireTicks(2000); // как у зачарования "Горящая стрела"
                }
            }
        });
    }

    public static void ignite(Entity target) {
        target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), FIRE_TICKS));
    }

    private static boolean hasFullIgnitionSet(LivingEntity entity) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!entity.getItemBySlot(slot).has(ModComponents.IGNITION_RUNE)) {
                return false;
            }
        }
        return true;
    }

    private static boolean holdsIgnitionBow(LivingEntity shooter) {
        ItemStack main = shooter.getMainHandItem();
        ItemStack off = shooter.getOffhandItem();
        return (main.getItem() instanceof BowItem && main.has(ModComponents.IGNITION_RUNE))
                || (off.getItem() instanceof BowItem && off.has(ModComponents.IGNITION_RUNE));
    }
}
