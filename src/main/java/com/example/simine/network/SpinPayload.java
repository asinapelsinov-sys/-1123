package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: игрок крутит меч с руной скорости душ (V зажата). */
public record SpinPayload(boolean spinning) implements CustomPacketPayload {

    public static final Type<SpinPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "spin"));

    public static final StreamCodec<ByteBuf, SpinPayload> CODEC =
            ByteBufCodecs.BOOL.map(SpinPayload::new, SpinPayload::spinning);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
