package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: пароль и нажатия кнопок админ-панели. */
public record AdminActionPayload(int kind, int value, String text) implements CustomPacketPayload {

    public static final Type<AdminActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "admin_action"));

    public static final StreamCodec<FriendlyByteBuf, AdminActionPayload> CODEC =
            StreamCodec.ofMember(AdminActionPayload::write, AdminActionPayload::new);

    public AdminActionPayload(FriendlyByteBuf buf) {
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
