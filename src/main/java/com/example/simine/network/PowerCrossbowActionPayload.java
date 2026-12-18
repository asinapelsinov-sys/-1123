package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: действие с мощным арбалетом (0 - выстрел по ЛКМ, 1 - перезарядка по R). */
public record PowerCrossbowActionPayload(int action, boolean aiming) implements CustomPacketPayload {

    public static final Type<PowerCrossbowActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "power_crossbow_action"));

    public static final StreamCodec<ByteBuf, PowerCrossbowActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PowerCrossbowActionPayload::action,
            ByteBufCodecs.BOOL, PowerCrossbowActionPayload::aiming,
            PowerCrossbowActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
