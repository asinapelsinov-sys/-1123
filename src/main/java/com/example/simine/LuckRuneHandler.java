package com.example.simine;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Логика руны удачи (см. LuckRuneItem). */
public class LuckRuneHandler {

    /** Шанс получить ещё одну порцию добычи (кирка - руда, топор - брёвна). */
    private static final float BONUS_CHANCE = 0.35F;
    private static final int MAX_CATS_NEARBY = 8;

    private static final TagKey<Block> C_ORES =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));

    public static void init() {
        // кирка и топор: дополнительная добыча
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (!(world instanceof ServerLevel level) || player.isCreative() || player.isSpectator()) return;
            ItemStack tool = player.getMainHandItem();
            Integer luck = tool.get(ModComponents.LUCK_RUNE);
            if (luck == null || luck != 0) return;

            boolean suitable = (tool.getItem() instanceof PickaxeItem && isOre(state))
                    || (tool.getItem() instanceof AxeItem && state.is(BlockTags.LOGS));
            if (!suitable || level.random.nextFloat() >= BONUS_CHANCE) return;

            for (ItemStack drop : Block.getDrops(state, level, pos, blockEntity, player, tool)) {
                Block.popResource(level, pos, drop);
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    6, 0.3, 0.3, 0.3, 0.0);
        });

        // меч, способность 2: молния при ударе
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (source.getEntity() instanceof ServerPlayer player && source.getDirectEntity() == player
                    && !(victim instanceof Player) && victim.level() instanceof ServerLevel level) {
                ItemStack weapon = player.getMainHandItem();
                if (weapon.getItem() instanceof SwordItem && Integer.valueOf(2).equals(weapon.get(ModComponents.LUCK_RUNE))) {
                    strike(level, victim, player);
                }
            }
            return true;
        });

        // меч, способности 1 и 3: после убийства
        ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
            if (!(source.getEntity() instanceof ServerPlayer killer) || source.getDirectEntity() != killer) return;
            if (!(victim.level() instanceof ServerLevel level)) return;
            ItemStack weapon = killer.getMainHandItem();
            Integer ability = weapon.get(ModComponents.LUCK_RUNE);
            if (!(weapon.getItem() instanceof SwordItem) || ability == null) return;

            if (ability == 1 && !(victim instanceof Player) && !(victim instanceof Cat)) {
                spawnCat(level, victim, killer);
            } else if (ability == 3) {
                killer.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                killer.addEffect(new MobEffectInstance(MobEffects.JUMP, 200, 1));
            }
        });
    }

    private static boolean isOre(BlockState state) {
        return state.is(C_ORES)
                || state.is(BlockTags.COAL_ORES) || state.is(BlockTags.IRON_ORES) || state.is(BlockTags.COPPER_ORES)
                || state.is(BlockTags.GOLD_ORES) || state.is(BlockTags.REDSTONE_ORES) || state.is(BlockTags.LAPIS_ORES)
                || state.is(BlockTags.DIAMOND_ORES) || state.is(BlockTags.EMERALD_ORES)
                || state.is(Blocks.NETHER_QUARTZ_ORE) || state.is(Blocks.NETHER_GOLD_ORE) || state.is(Blocks.ANCIENT_DEBRIS);
    }

    /** Молния только для вида (чтобы не ударило самого игрока), урон и поджог - по цели. */
    private static void strike(ServerLevel level, LivingEntity victim, ServerPlayer player) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(victim.getX(), victim.getY(), victim.getZ());
        bolt.setVisualOnly(true);
        bolt.setCause(player);
        level.addFreshEntity(bolt);
        victim.thunderHit(level, bolt);
    }

    private static void spawnCat(ServerLevel level, LivingEntity victim, ServerPlayer killer) {
        // защита от лавины котов, если рядом уже много
        if (level.getEntitiesOfClass(Cat.class, victim.getBoundingBox().inflate(16.0)).size() >= MAX_CATS_NEARBY) return;
        Cat cat = EntityType.CAT.create(level);
        if (cat == null) return;
        cat.moveTo(victim.getX(), victim.getY(), victim.getZ(), victim.getYRot(), 0.0F);
        cat.finalizeSpawn(level, level.getCurrentDifficultyAt(cat.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        cat.tame(killer);
        level.addFreshEntity(cat);
        level.sendParticles(ParticleTypes.HEART, cat.getX(), cat.getY() + 0.6, cat.getZ(), 5, 0.3, 0.3, 0.3, 0.0);
    }
}
