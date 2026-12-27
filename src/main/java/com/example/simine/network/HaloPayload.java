package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/** Сервер -> все клиенты: стадия нимба игрока и идёт ли сейчас пожирание головы. */
public record HaloPayload(UUID player, int stage, boolean eating) implements CustomPacketPayload {

    public static final Type<HaloPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "halo"));

    public static final StreamCodec<FriendlyByteBuf, HaloPayload> CODEC =
            StreamCodec.ofMember(HaloPayload::write, HaloPayload::new);

    public HaloPayload(FriendlyByteBuf buf) {
        this(buf.readUUID(), buf.readVarInt(), buf.readBoolean());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(player);
        buf.writeVarInt(stage);
        buf.writeBoolean(eating);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
