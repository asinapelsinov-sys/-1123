package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Урон стрел мощного арбалета: по мобам всегда 15,
 * по игрокам 20 в голову и 14 в остальные части тела.
 */
public class PowerShotHandler {

    public static final float DAMAGE_MOB = 15.0F;
    public static final float DAMAGE_PLAYER_HEAD = 20.0F;
    public static final float DAMAGE_PLAYER_BODY = 14.0F;

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)
                    || !arrow.getTags().contains(PowerCrossbowItem.POWER_TAG)) {
                return true;
            }
            arrow.removeTag(PowerCrossbowItem.POWER_TAG); // чтобы наш же вызов hurt не зациклился

            float damage = DAMAGE_MOB;
            boolean head = false;
            if (victim instanceof Player) {
                head = isHeadshot(arrow, victim);
                damage = head ? DAMAGE_PLAYER_HEAD : DAMAGE_PLAYER_BODY;
            }
            victim.hurt(source, damage);
            if (head && victim.isDeadOrDying() && source.getEntity() instanceof Player shooter && shooter != victim) {
                Achievements.grant(shooter, "headshot");
            }
            if (head) {
                victim.level().playSound(null, victim.getX(), victim.getEyeY(), victim.getZ(),
                        Sfx.of("entity.player.attack.crit"), SoundSource.PLAYERS, 1.0F, 1.3F);
            }
            arrow.discard();
            return false; // обычный урон стрелы отменяем: вместо него наш
        });
    }

    /** Попадание в верхнюю часть тела на уровне глаз. */
    private static boolean isHeadshot(AbstractArrow arrow, LivingEntity victim) {
        Vec3 from = arrow.position();
        Vec3 to = from.add(arrow.getDeltaMovement());
        Optional<Vec3> hit = victim.getBoundingBox().inflate(0.05).clip(from, to);
        double y = hit.map(v -> v.y).orElse(arrow.getY());
        return y >= victim.getEyeY() - 0.25;
    }
}
