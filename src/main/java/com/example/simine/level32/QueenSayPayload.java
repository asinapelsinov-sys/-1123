package com.example.simine.level32;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** Сервер -> клиент: реплика Королевы и варианты ответа (пустой список - разговор окончен). */
public record QueenSayPayload(String text, List<String> options) implements CustomPacketPayload {

    public static final Type<QueenSayPayload> TYPE = new Type<>(Level32.id("queen_say"));
    public static final StreamCodec<FriendlyByteBuf, QueenSayPayload> CODEC =
            StreamCodec.ofMember(QueenSayPayload::write, QueenSayPayload::read);

    private static QueenSayPayload read(FriendlyByteBuf buf) {
        String text = buf.readUtf();
        int count = buf.readVarInt();
        List<String> options = new ArrayList<>();
        for (int i = 0; i < count; i++) options.add(buf.readUtf());
        return new QueenSayPayload(text, options);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(text);
        buf.writeVarInt(options.size());
        options.forEach(buf::writeUtf);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
