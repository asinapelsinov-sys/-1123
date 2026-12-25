package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Ближний бой: заморозка, безрассудство (мало брони) и алчность (тратит золото). */
public class WeaponRuneHandler {

    private static final float BONUS_PER_EMPTY_SLOT = 1.5F;
    private static final float GOLD_BONUS = 4.0F;
    private static boolean reentry = false;

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (reentry || !(source.getEntity() instanceof ServerPlayer player)
                    || source.getDirectEntity() != player || victim == player) return true;
            ItemStack weapon = player.getMainHandItem();
            // пока цель неуязвима после прошлого удара, ничего не тратим
            if (!SimpleRuneItem.isMeleeWeapon(weapon) || victim.invulnerableTime > 10
                    || victim.isInvulnerableTo(source)) return true;

            if (weapon.has(ModComponents.FREEZE_RUNE)) {
                victim.setTicksFrozen(Math.min(victim.getTicksFrozen() + 80, 300));
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                ((ServerLevel) victim.level()).sendParticles(ParticleTypes.SNOWFLAKE, victim.getX(),
                        victim.getY() + 1.0, victim.getZ(), 15, 0.3, 0.5, 0.3, 0.02);
            }

            float bonus = 0.0F;
            if (weapon.has(ModComponents.RECKLESS_RUNE)) {
                for (ItemStack piece : player.getArmorSlots()) {
                    if (piece.isEmpty()) bonus += BONUS_PER_EMPTY_SLOT;
                }
            }
            if (weapon.has(ModComponents.GREED_RUNE)) {
                if (player.getAbilities().instabuild) {
                    bonus += GOLD_BONUS;
                } else {
                    int slot = player.getInventory().findSlotMatchingItem(new ItemStack(Items.GOLD_INGOT));
                    if (slot >= 0) {
                        player.getInventory().removeItem(slot, 1);
                        bonus += GOLD_BONUS;
                    }
                }
            }
            if (bonus <= 0.0F) return true;

            reentry = true;
            try {
                victim.hurt(source, amount + bonus);
            } finally {
                reentry = false;
            }
            return false;
        });
    }
}
