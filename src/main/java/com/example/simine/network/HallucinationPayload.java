package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: запустить галлюцинацию номер kind на duration тиков. */
public record HallucinationPayload(int kind, int duration) implements CustomPacketPayload {

    public static final Type<HallucinationPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "hallucination"));

    public static final StreamCodec<ByteBuf, HallucinationPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, HallucinationPayload::kind,
            ByteBufCodecs.VAR_INT, HallucinationPayload::duration,
            HallucinationPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
