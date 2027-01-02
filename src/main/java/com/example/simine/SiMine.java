package com.example.simine;

import com.example.simine.network.BlizzardPayload;
import com.example.simine.network.BlockingPayload;
import com.example.simine.network.PowerCrossbowActionPayload;
import com.example.simine.network.ReloadPayload;
import com.example.simine.network.BlastPayload;
import com.example.simine.network.HallucinationPayload;
import com.example.simine.network.TabUnlockPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public class SiMine implements ModInitializer {
    public static final String MODID = "simine";

    public static final SimpleParticleType BLIZZARD_SNOW = FabricParticleTypes.simple();

    public static final SoundEvent BLIZZARD_WIND = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "blizzard_wind"));

    /** Звук выстрела мощного арбалета (файл awp_shot.ogg). */
    public static final SoundEvent POWER_SHOT_SOUND = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "power_crossbow.shot"));

    public static final SoundEvent MUSIC_DISC_WHALE_DISC = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "music_disc.blue_whales"));

    public static final SoundEvent MUSIC_DISC_DEEP_DISC = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "music_disc.deep_whisper"));

    public static final SoundEvent MUSIC_DISC_FLY_ME = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "music_disc.fly_me"));

    public static final SoundEvent MUSIC_DISC_MARTINE_ROSE = SoundEvent.createVariableRangeEvent(
            ResourceLocation.fromNamespaceAndPath(MODID, "music_disc.martine_rose"));

    @Override
    public void onInitialize() {
        // ВАЖНО: типы пакетов регистрируем первыми - обработчики ниже ссылаются на них
        PayloadTypeRegistry.playS2C().register(BlizzardPayload.TYPE, BlizzardPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.AnomalyPayload.TYPE, com.example.simine.network.AnomalyPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.HaloPayload.TYPE, com.example.simine.network.HaloPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.AdminPayload.TYPE, com.example.simine.network.AdminPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(com.example.simine.network.AdminActionPayload.TYPE, com.example.simine.network.AdminActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(HallucinationPayload.TYPE, HallucinationPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BlockingPayload.TYPE, BlockingPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(PowerCrossbowActionPayload.TYPE, PowerCrossbowActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ReloadPayload.TYPE, ReloadPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BlastPayload.TYPE, BlastPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(TabUnlockPayload.TYPE, TabUnlockPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.CasinoMsgPayload.TYPE, com.example.simine.network.CasinoMsgPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.GameViewPayload.TYPE, com.example.simine.network.GameViewPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(com.example.simine.network.CasinoActionPayload.TYPE, com.example.simine.network.CasinoActionPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(com.example.simine.network.MirrorPayload.TYPE, com.example.simine.network.MirrorPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(com.example.simine.network.EchoHitPayload.TYPE, com.example.simine.network.EchoHitPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BlockingPayload.TYPE,
                (payload, context) -> SwordBlockHandler.setBlocking(context.player(), payload.blocking()));

        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(MODID, "blizzard_snow"), BLIZZARD_SNOW);

        Registry.register(BuiltInRegistries.SOUND_EVENT, BLIZZARD_WIND.getLocation(), BLIZZARD_WIND);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MUSIC_DISC_FLY_ME.getLocation(), MUSIC_DISC_FLY_ME);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MUSIC_DISC_DEEP_DISC.getLocation(), MUSIC_DISC_DEEP_DISC);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MUSIC_DISC_WHALE_DISC.getLocation(), MUSIC_DISC_WHALE_DISC);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MUSIC_DISC_MARTINE_ROSE.getLocation(), MUSIC_DISC_MARTINE_ROSE);
        Registry.register(BuiltInRegistries.SOUND_EVENT, POWER_SHOT_SOUND.getLocation(), POWER_SHOT_SOUND);

        ModComponents.register();
        ModEntities.register();
        com.example.simine.bones.GodBones.register();
        ModMenus.register();
        ModItems.register();
        com.example.simine.mobs.ModMobs.register();
        com.example.simine.boss.ModBoss.register();
        com.example.simine.level32.Level32.register();
        AdminPanel.init();
        SinManager.init();
        HaloManager.init();
        AnomalyManager.init();
        ModBlockEntities.register();

        // ПКМ топором с руной верности = бросок
        UseItemCallback.EVENT.register(AxeThrowHandler::onUse);

        // эффекты руны воспламенения (оружие, броня, лук)
        IgnitionHandler.init();

        // руна музыки: мелодия после убийства
        MusicRuneHandler.init();

        // руна опьянения: внюхивание сахара и одурманенные мобы
        UseItemCallback.EVENT.register(SugarHandler::onUse);
        DrunkManager.init();

        // руна удачи: добыча кирки и топора, способности меча
        LuckRuneHandler.init();

        // руна защиты (блок мечом) и руна мощного выстрела
        Scheduler.init();
        SwordBlockHandler.init();
        WeaponRuneHandler.init();
        PowerShotHandler.init();
        SoulSpeedHandler.init();
        PowerCrossbowHandler.init();

        // руна лудомана: ПКМ инструментом (или Shift+ПКМ по блоку) открывает колесо удачи
        UseItemCallback.EVENT.register(GamblerHandler::onUse);
        UseBlockCallback.EVENT.register(GamblerHandler::onUseBlock);

        // тикаем анимацию улучшения у открытых наковален
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (p.containerMenu instanceof RuneTableMenu menu) {
                    menu.serverTick();
                } else if (p.containerMenu instanceof GamblerMenu gamblerMenu) {
                    gamblerMenu.serverTick();
                }
            }
        });


        BlizzardManager.init();
        Achievements.init();
        DemonScene.init();
        HellCasino.init();
        CasinoRules.init();
        CasinoSessions.init();
        BlastHandler.init();
        WindMiningHandler.init();
        MirrorManager.init();
    }
}
