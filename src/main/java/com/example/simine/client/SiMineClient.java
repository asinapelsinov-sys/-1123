package com.example.simine.client;

import com.example.simine.SiMine;
import com.example.simine.ModBlockEntities;
import com.example.simine.ModComponents;
import com.example.simine.ModEntities;
import com.example.simine.ModItems;
import com.example.simine.ModMenus;
import com.example.simine.Shelter;
import com.example.simine.network.BlizzardPayload;
import com.example.simine.network.HallucinationPayload;
import com.example.simine.network.TabUnlockPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.network.chat.Component;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import com.example.simine.PowerCrossbowItem;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

public class SiMineClient implements ClientModInitializer {

    // ===== Настройки метели =====
    private static final int   PARTICLES_PER_TICK = 150;   // основной поток снега
    private static final int   NEAR_PARTICLES     = 30;    // густая завеса вокруг игрока
    private static final float RAMP_UP            = 0.02F; // скорость нарастания метели
    private static final float RAMP_DOWN          = 0.01F; // скорость затухания
    private static final float EXPOSURE_SPEED     = 0.05F; // как быстро эффекты меняются при входе под крышу
    private static final float DARKNESS_RAIN      = 1.0F;  // затемнение неба (0..1)
    private static final float DARKNESS_THUNDER   = 0.8F;  // доп. затемнение (0..1)

    private static boolean darknessApplied = false;
    private static BlizzardWindSound windSound = null;

    @Override
    public void onInitializeClient() {
        ParticleFactoryRegistry.getInstance()
                .register(SiMine.BLIZZARD_SNOW, BlizzardSnowParticle.Provider::new);

        ClientPlayNetworking.registerGlobalReceiver(BlizzardPayload.TYPE,
                (payload, context) -> ClientBlizzardState.active = payload.active());

        // интерфейс ледяной наковальни и рендер брошенного топора
        MenuScreens.register(ModMenus.RUNE_TABLE, RuneTableScreen::new);
        MenuScreens.register(ModMenus.GAMBLER, GamblerScreen::new);

        // Мощный арбалет: управление, прицел и анимации (предикаты моделей)
        PowerCrossbowClient.init();
        SoulSpeedClient.init();
        DemonClient.init();
        GateClient.init();
        CasinoClient.init();
        BarMusic.init();
        VisionEffect.init();
        RedMask.init();
        SinEvents.init();
        HaloClient.init();
        AnomalyClient.init();
        MoonEyeClient.init();
        Level32Client.init();
        EntityRendererRegistry.register(com.example.simine.level32.Level32.BELLE, BelleRenderer::new);
        EntityRendererRegistry.register(com.example.simine.level32.Level32.QUEEN, QueenRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(
                com.example.simine.level32.Level32.SKELETON_ENTITY, HangingSkeletonRenderer::new);
        TimeBossClient.init();
        EntityRendererRegistry.register(com.example.simine.boss.ModBoss.EATER, TimeEaterRenderer::new);
        EntityRendererRegistry.register(com.example.simine.boss.ModBoss.CLONE, EvilCloneRenderer::new);
        EntityRendererRegistry.register(com.example.simine.mobs.ModMobs.SCREAMER, ScreamerRenderer::new);
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(SpiritModel.LAYER, SpiritModel::create);
        EntityRendererRegistry.register(com.example.simine.mobs.ModMobs.SPIRIT, SpiritRenderer::new);
        EntityRendererRegistry.register(com.example.simine.mobs.ModMobs.EYRI, EyriRenderer::new);
        EntityRendererRegistry.register(com.example.simine.mobs.ModMobs.MOTH, MothRenderer::new);
        EntityRendererRegistry.register(com.example.simine.bones.GodBones.BONE, GodBoneRenderer::new);
        EntityRendererRegistry.register(com.example.simine.bones.GodBones.RIFT, SkyRiftRenderer::new);
        EntityRendererRegistry.register(ModEntities.SCENE_PROP, ScenePropRenderer::new);
        EntityRendererRegistry.register(ModEntities.HELL_GATE, GateRenderer::new);
        EntityRendererRegistry.register(ModEntities.CASINO_DEMON, CasinoDemonRenderer::new);
        EntityRendererRegistry.register(ModEntities.CASINO_GUEST, CasinoGuestRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(ModBlockEntities.RUNE_TABLE, RuneTableRenderer::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(ModBlockEntities.MIRROR, MirrorRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(com.example.simine.network.MirrorPayload.TYPE,
                (payload, context) -> {
                    MirrorClient.setActive(payload.active());
                    if (net.minecraft.client.Minecraft.getInstance().screen instanceof AdminScreen screen) screen.refresh();
                });
        EntityRendererRegistry.register(ModEntities.GAMBLER_DEMON, DemonRenderer::new);
        ItemProperties.register(ModItems.POWER_CROSSBOW, ResourceLocation.fromNamespaceAndPath("simine", "reload"),
                (stack, level, entity, seed) -> entity == null ? 0.0F : PowerCrossbowClient.reloadProgress(entity));
        ItemProperties.register(ModItems.POWER_CROSSBOW, ResourceLocation.fromNamespaceAndPath("simine", "cycle"),
                (stack, level, entity, seed) -> entity == null ? 0.0F : PowerCrossbowClient.cycleProgress(entity));

        EntityRendererRegistry.register(ModEntities.THROWN_AXE, ThrownAxeRenderer::new);

        // молот: 2D-спрайт в инвентаре, 3D-модель в руке
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.HAMMER, new HammerItemRenderer());

        // зелёное переливание предметов с руной (топоры и трезубец)
        ItemColor shimmer = (stack, tintIndex) -> {
            if (!ModComponents.hasAnyRune(stack)) return 0xFFFFFFFF;
            double t = (System.currentTimeMillis() % 100000L) / 1000.0;
            // Лёгкий зелёный оттенок: предмет сохраняет свои цвета, оттенок пульсирует от 15% до 40%
            double f = 0.15 + 0.25 * (0.5 + 0.5 * Math.sin(t * 3.0));
            double drift = 0.5 + 0.5 * Math.sin(t * 1.3 + 1.0);   // оттенок слегка плавает: изумрудный <-> мятный
            int r = (int) (255 - (255 - (110 + 60 * drift)) * f);
            int g = 255;
            int b = (int) (255 - (255 - (150 + 60 * (1.0 - drift))) * f);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        };
        // переливаются: все топоры и все ванильные предметы с прочностью
        // (кроме кожаной брони и волчьей брони - у них свои цвета красителя)
        for (Item item : BuiltInRegistries.ITEM) {
            boolean vanilla = "minecraft".equals(BuiltInRegistries.ITEM.getKey(item).getNamespace());
            boolean ownColors = item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE
                    || item == Items.LEATHER_LEGGINGS || item == Items.LEATHER_BOOTS
                    || item == Items.WOLF_ARMOR;
            boolean damageable = vanilla && item.getDefaultInstance().getMaxDamage() > 0;
            if ((item instanceof AxeItem || damageable || item == Items.SUGAR) && !ownColors) {
                ColorProviderRegistry.ITEM.register(shimmer, item);
            }
        }

        // строка в подсказке предметов, улучшенных руной верности
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (stack.has(ModComponents.PROTECTION_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.protection").withStyle(ChatFormatting.AQUA));
                lines.add(Component.translatable("tooltip.simine.rune_applied.protection."
                        + (stack.getItem() instanceof ArmorItem ? "armor" : "sword")).withStyle(ChatFormatting.GRAY));
            }
            if (stack.getItem() instanceof PowerCrossbowItem) {
                lines.add(Component.translatable("tooltip.simine.power_crossbow").withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("tooltip.simine.power_crossbow.magazine",
                        PowerCrossbowItem.loadedCount(stack), PowerCrossbowItem.MAGAZINE).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("tooltip.simine.power_crossbow.damage").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("tooltip.simine.power_crossbow.damage2").withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.GAMBLER_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.gambler").withStyle(ChatFormatting.AQUA));
                lines.add(Component.translatable("tooltip.simine.rune_applied.gambler.desc").withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.RIPTIDE_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.riptide").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.SOUL_SPEED_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.soul_speed").withStyle(ChatFormatting.AQUA));
                if (stack.getItem() instanceof SwordItem) {
                    lines.add(Component.translatable("tooltip.simine.rune_applied.soul_speed.sword").withStyle(ChatFormatting.GRAY));
                }
            }
            if (stack.has(ModComponents.WARMTH_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.warmth").withStyle(ChatFormatting.GOLD));
            }
            if (stack.has(ModComponents.INFINITY_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.infinity").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            if (stack.has(ModComponents.BLAST_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.blast").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.FREEZE_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.freeze").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.RECKLESS_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.reckless").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.GREED_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.greed").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.WIND_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.wind").withStyle(ChatFormatting.AQUA));
            }
            if (stack.has(ModComponents.SILK_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.silk").withStyle(ChatFormatting.GREEN));
            }
            Integer luck = stack.get(ModComponents.LUCK_RUNE);
            if (luck != null) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.luck").withStyle(ChatFormatting.YELLOW));
                String key = luck == 0
                        ? (stack.getItem() instanceof PickaxeItem ? "pickaxe" : "axe")
                        : "sword." + luck;
                lines.add(Component.translatable("tooltip.simine.rune_applied.luck." + key)
                        .withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.INTOXICATION_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.intoxication")
                        .withStyle(ChatFormatting.DARK_GREEN));
                lines.add(Component.translatable("tooltip.simine.rune_applied.intoxication."
                        + (stack.is(Items.SUGAR) ? "sugar" : "ranged")).withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.MUSIC_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.music")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
                lines.add(Component.translatable("tooltip.simine.rune_applied.music.desc")
                        .withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.IGNITION_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.ignition")
                        .withStyle(ChatFormatting.GOLD));
                String kind = stack.getItem() instanceof ArmorItem ? "armor"
                        : stack.getItem() instanceof BowItem ? "bow" : "weapon";
                lines.add(Component.translatable("tooltip.simine.rune_applied.ignition." + kind)
                        .withStyle(ChatFormatting.GRAY));
            }
            if (stack.has(ModComponents.REPAIR_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.repair")
                        .withStyle(ChatFormatting.GREEN));
            }
            if (stack.has(ModComponents.LOYALTY_RUNE)) {
                lines.add(Component.translatable("tooltip.simine.rune_applied.loyalty")
                        .withStyle(ChatFormatting.GREEN));
            }
        });

        // команда /simine unlock|lock: открыть или скрыть творческую вкладку Si-mine
        ClientPlayNetworking.registerGlobalReceiver(TabUnlockPayload.TYPE,
                (payload, context) -> {
                    ModItems.siTabUnlocked = payload.unlocked();
                    rebuildSiTab(context.client());
                });

        // галлюцинации от дурманящего сахара
        ClientPlayNetworking.registerGlobalReceiver(HallucinationPayload.TYPE,
                (payload, context) -> HallucinationClient.start(payload.kind(), payload.duration()));
        HudRenderCallback.EVENT.register((graphics, delta) -> {
            HallucinationClient.render(graphics);
            SwordBlockClient.render(graphics);
            PowerCrossbowClient.render(graphics);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientBlizzardState.active = false;
            ClientBlizzardState.intensity = 0.0F;
            ClientBlizzardState.exposure = 0.0F;
            darknessApplied = false;
            windSound = null;
            HallucinationClient.reset();
            SwordBlockClient.reset();
            SoulSpeedClient.reset();
            PowerCrossbowClient.reset();
            MirrorClient.reset();
        });

        ClientTickEvents.END_CLIENT_TICK.register(SiMineClient::onClientTick);
    }

    /** Пересобираем содержимое вкладки: пустая вкладка не отображается, непустая - появляется. */
    private static void rebuildSiTab(Minecraft mc) {
        if (mc.level == null || mc.player == null || ModItems.SI_TAB == null) return;
        ModItems.SI_TAB.buildContents(new CreativeModeTab.ItemDisplayParameters(
                mc.level.enabledFeatures(),
                mc.player.canUseGameMasterBlocks(),
                mc.level.registryAccess()));
    }

    private static void onClientTick(Minecraft mc) {
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        if (level == null || player == null || mc.isPaused()) return;
        HallucinationClient.tick(mc);
        SwordBlockClient.tick(mc);
        SoulSpeedClient.tick(mc);
        BlastClient.tick(mc);

        // --- плавная сила метели ---
        if (ClientBlizzardState.active && level.dimension() == Level.OVERWORLD) {
            ClientBlizzardState.intensity = Math.min(1.0F, ClientBlizzardState.intensity + RAMP_UP);
        } else {
            ClientBlizzardState.intensity = Math.max(0.0F, ClientBlizzardState.intensity - RAMP_DOWN);
        }
        float k = ClientBlizzardState.intensity;

        // --- на улице игрок или под крышей ---
        boolean outdoors = Shelter.isExposed(level, BlockPos.containing(player.getEyePosition()));
        float ex = ClientBlizzardState.exposure + (outdoors ? EXPOSURE_SPEED : -EXPOSURE_SPEED);
        ClientBlizzardState.exposure = Math.max(0.0F, Math.min(1.0F, ex));

        // --- звук вьюги ---
        if (k > 0.0F && (windSound == null || windSound.isStopped())) {
            windSound = new BlizzardWindSound();
            mc.getSoundManager().play(windSound);
        }

        // --- затемнение неба: уровень дождя/грозы темнит небо и свет на улице ---
        if (k > 0.0F) {
            level.setRainLevel(k * DARKNESS_RAIN);
            level.setThunderLevel(k * DARKNESS_THUNDER);
            darknessApplied = true;
        } else if (darknessApplied) {
            level.setRainLevel(0.0F);
            level.setThunderLevel(0.0F);
            darknessApplied = false;
        }

        if (k <= 0.0F || level.dimension() != Level.OVERWORLD) return;

        // --- частицы (видимость ограничена туманом до 6-10 блоков, поэтому спавним ближе) ---
        RandomSource r = level.random;
        int main = (int) (PARTICLES_PER_TICK * k);
        for (int i = 0; i < main; i++) {
            // ветер дует в сторону -X, поэтому спавним с запасом с +X
            double x = player.getX() + r.nextDouble() * 26.0 - 8.0;
            double z = player.getZ() + (r.nextDouble() - 0.5) * 28.0;
            double y = player.getY() - 3.0 + r.nextDouble() * 13.0;
            spawn(level, r, x, y, z);
        }

        // плотная завеса прямо вокруг игрока
        int near = (int) (NEAR_PARTICLES * k);
        for (int i = 0; i < near; i++) {
            double x = player.getX() + (r.nextDouble() - 0.5) * 12.0;
            double z = player.getZ() + (r.nextDouble() - 0.5) * 12.0;
            double y = player.getY() + r.nextDouble() * 5.0;
            spawn(level, r, x, y, z);
        }
    }

    private static void spawn(ClientLevel level, RandomSource r, double x, double y, double z) {
        // не спавним под крышами и внутри пещер
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                (int) Math.floor(x), (int) Math.floor(z));
        // под листвой, заборами и т.п. снег падает; пропускаем только под сплошным перекрытием
        if (y < top && !Shelter.isExposed(level, BlockPos.containing(x, y, z))) return;

        level.addParticle(SiMine.BLIZZARD_SNOW, x, y, z,
                -0.55 - r.nextDouble() * 0.35,   // сильный ветер
                -0.10 - r.nextDouble() * 0.10,   // падение
                0.0);
    }
}
