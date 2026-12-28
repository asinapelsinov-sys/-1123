package com.example.simine;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class ModEntities {

    public static EntityType<ThrownAxe> THROWN_AXE;
    public static EntityType<GamblerDemon> GAMBLER_DEMON;
    public static EntityType<HellGate> HELL_GATE;
    public static EntityType<CasinoDemon> CASINO_DEMON;
    public static EntityType<CasinoGuest> CASINO_GUEST;
    public static EntityType<SceneProp> SCENE_PROP;

    public static void register() {
        THROWN_AXE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "thrown_axe"),
                EntityType.Builder.<ThrownAxe>of(ThrownAxe::new, MobCategory.MISC)
                        .sized(0.5F, 0.5F)
                        .clientTrackingRange(4)
                        .updateInterval(20)
                        .build("thrown_axe"));
        GAMBLER_DEMON = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "gambler_demon"),
                EntityType.Builder.<GamblerDemon>of(GamblerDemon::new, MobCategory.MISC)
                        .sized(1.2F, 3.4F)
                        .clientTrackingRange(6)
                        .updateInterval(20)
                        .noSave()
                        .noSummon()
                        .build("gambler_demon"));
        HELL_GATE = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hell_gate"),
                EntityType.Builder.<HellGate>of(HellGate::new, MobCategory.MISC)
                        .sized(4.0F, 5.0F)
                        .clientTrackingRange(10)
                        .updateInterval(20)
                        .noSave()
                        .noSummon()
                        .build("hell_gate"));
        CASINO_DEMON = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "casino_demon"),
                EntityType.Builder.<CasinoDemon>of(CasinoDemon::new, MobCategory.MISC)
                        .sized(1.2F, 3.4F)
                        .clientTrackingRange(10)
                        .updateInterval(1)
                        .noSave()
                        .noSummon()
                        .build("casino_demon"));
        CASINO_GUEST = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "casino_guest"),
                EntityType.Builder.<CasinoGuest>of(CasinoGuest::new, MobCategory.MISC)
                        .sized(0.9F, 2.6F)
                        .clientTrackingRange(10)
                        .updateInterval(1)
                        .noSave()
                        .noSummon()
                        .build("casino_guest"));
        SCENE_PROP = Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "scene_prop"),
                EntityType.Builder.<SceneProp>of(SceneProp::new, MobCategory.MISC)
                        .sized(0.5F, 0.5F)
                        .clientTrackingRange(10)
                        .updateInterval(20)
                        .noSave()
                        .noSummon()
                        .build("scene_prop"));
    }
}
