package com.example.simine.level32;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Клиент -> сервер: номер выбранного ответа. */
public record QueenChoicePayload(int choice) implements CustomPacketPayload {

    public static final Type<QueenChoicePayload> TYPE = new Type<>(Level32.id("queen_choice"));
    public static final StreamCodec<FriendlyByteBuf, QueenChoicePayload> CODEC =
            StreamCodec.ofMember((payload, buf) -> buf.writeVarInt(payload.choice),
                    buf -> new QueenChoicePayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
