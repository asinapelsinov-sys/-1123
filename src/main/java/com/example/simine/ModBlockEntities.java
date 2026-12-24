package com.example.simine;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class ModBlockEntities {

    public static BlockEntityType<RuneTableBlockEntity> RUNE_TABLE;
    public static BlockEntityType<MirrorBlockEntity> MIRROR;

    public static void register() {
        RUNE_TABLE = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "rune_table"),
                BlockEntityType.Builder.of(RuneTableBlockEntity::new, ModItems.RUNE_TABLE).build(null));
        MIRROR = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "mirror"),
                BlockEntityType.Builder.of(MirrorBlockEntity::new, ModItems.MIRROR).build(null));
    }
}
