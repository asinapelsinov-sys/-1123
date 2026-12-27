package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: игрок нажал кнопку руны взрыва. */
public record BlastPayload(boolean pressed) implements CustomPacketPayload {

    public static final Type<BlastPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "blast"));

    public static final StreamCodec<ByteBuf, BlastPayload> CODEC =
            ByteBufCodecs.BOOL.map(BlastPayload::new, BlastPayload::pressed);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
