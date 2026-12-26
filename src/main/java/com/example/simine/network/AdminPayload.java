package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: открыть панель, итог проверки пароля, состояние чёрно-белого зрения. */
public record AdminPayload(int kind, int value, String text) implements CustomPacketPayload {

    public static final Type<AdminPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "admin"));

    public static final StreamCodec<FriendlyByteBuf, AdminPayload> CODEC =
            StreamCodec.ofMember(AdminPayload::write, AdminPayload::new);

    public AdminPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt(), buf.readUtf(64));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeVarInt(value);
        buf.writeUtf(text, 64);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
