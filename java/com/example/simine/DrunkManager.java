package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Руна опьянения на луке / арбалете: моб, в которого попала такая стрела, 10 секунд
 * бегает в случайные стороны, прыгает, крутит головой и не может нормально атаковать.
 */
public class DrunkManager {

    public static final int DURATION = 200; // 10 секунд
    private static final String ARROW_TAG = "simine_drunk_arrow";

    private record Drunk(ServerLevel level, long until) {}

    private static final Map<UUID, Drunk> DRUNK = new HashMap<>();

    public static void init() {
        // помечаем стрелы, выпущенные из оружия с руной
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if ((entity instanceof Arrow || entity instanceof SpectralArrow) && entity.tickCount == 0) {
                AbstractArrow arrow = (AbstractArrow) entity;
                if (arrow.getOwner() instanceof LivingEntity shooter && holdsDrunkWeapon(shooter)) {
                    arrow.addTag(ARROW_TAG);
                }
            }
        });

        // попадание помеченной стрелы в моба
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            Entity direct = source.getDirectEntity();
            if (direct instanceof AbstractArrow arrow && arrow.getTags().contains(ARROW_TAG)
                    && victim instanceof Mob mob && victim.level() instanceof ServerLevel level) {
                DRUNK.put(mob.getUUID(), new Drunk(level, level.getGameTime() + DURATION));
            }
            return true;
        });

        ServerTickEvents.END_SERVER_TICK.register(DrunkManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DRUNK.clear());
    }

    private static boolean holdsDrunkWeapon(LivingEntity shooter) {
        ItemStack main = shooter.getMainHandItem();
        ItemStack off = shooter.getOffhandItem();
        return (IntoxicationRuneItem.isRanged(main) && main.has(ModComponents.INTOXICATION_RUNE))
                || (IntoxicationRuneItem.isRanged(off) && off.has(ModComponents.INTOXICATION_RUNE));
    }

    private static void tick(MinecraftServer server) {
        if (DRUNK.isEmpty()) return;
        Iterator<Map.Entry<UUID, Drunk>> it = DRUNK.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Drunk> entry = it.next();
            Drunk drunk = entry.getValue();
            ServerLevel level = drunk.level();
            Entity entity = level.getEntity(entry.getKey());
            if (!(entity instanceof Mob mob) || !mob.isAlive() || level.getGameTime() >= drunk.until()) {
                if (entity instanceof Mob m) m.getNavigation().stop();
                it.remove();
                continue;
            }

            long now = level.getGameTime();
            if (now % 4 == 0) {
                mob.setTarget(null);          // забывает цель
                mob.setAggressive(false);
            }
            if (now % 10 == 0) {
                RandomSource r = mob.getRandom();
                double angle = r.nextDouble() * Math.PI * 2.0;
                double dist = 4 + r.nextInt(8);
                mob.getNavigation().moveTo(mob.getX() + Math.cos(angle) * dist, mob.getY(),
                        mob.getZ() + Math.sin(angle) * dist, 1.4);
                if (r.nextInt(3) == 0) {
                    mob.getJumpControl().jump();
                }
                mob.getLookControl().setLookAt(mob.getX() + r.nextInt(9) - 4,
                        mob.getEyeY() + r.nextInt(5) - 2, mob.getZ() + r.nextInt(9) - 4);
                level.sendParticles(ParticleTypes.NOTE, mob.getX(), mob.getY() + mob.getBbHeight() + 0.3,
                        mob.getZ(), 1, 0.2, 0.1, 0.2, 1.0);
            }
        }
    }
}
