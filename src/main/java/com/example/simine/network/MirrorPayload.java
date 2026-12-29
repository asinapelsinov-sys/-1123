package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: зеркала охвачены уроборосом (true) или успокоились (false). */
public record MirrorPayload(boolean active) implements CustomPacketPayload {

    public static final Type<MirrorPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "mirror_state"));

    public static final StreamCodec<ByteBuf, MirrorPayload> CODEC =
            ByteBufCodecs.BOOL.map(MirrorPayload::new, MirrorPayload::active);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
