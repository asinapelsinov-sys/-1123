package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: игрок держит блок мечом с руной защиты (ПКМ зажата). */
public record BlockingPayload(boolean blocking) implements CustomPacketPayload {

    public static final Type<BlockingPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "blocking"));

    public static final StreamCodec<ByteBuf, BlockingPayload> CODEC =
            ByteBufCodecs.BOOL.map(BlockingPayload::new, BlockingPayload::blocking);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
