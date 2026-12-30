package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: копия игрока из временной аномалии махнула рукой (где стояла и куда смотрела). */
public record EchoHitPayload(double x, double y, double z, float yaw, float pitch) implements CustomPacketPayload {

    public static final Type<EchoHitPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "echo_hit"));

    public static final StreamCodec<FriendlyByteBuf, EchoHitPayload> CODEC =
            StreamCodec.ofMember(EchoHitPayload::write, EchoHitPayload::read);

    private static EchoHitPayload read(FriendlyByteBuf buf) {
        return new EchoHitPayload(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat());
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
