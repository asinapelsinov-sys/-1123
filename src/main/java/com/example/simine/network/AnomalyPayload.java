package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Сервер -> клиент: все временные аномалии мира. */
public record AnomalyPayload(List<Spot> spots) implements CustomPacketPayload {

    public record Spot(ResourceLocation dimension, double x, double y, double z) { }

    public static final Type<AnomalyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "anomaly"));

    public static final StreamCodec<FriendlyByteBuf, AnomalyPayload> CODEC =
            StreamCodec.ofMember(AnomalyPayload::write, AnomalyPayload::read);

    private static AnomalyPayload read(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            spots.add(new Spot(buf.readResourceLocation(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }
        return new AnomalyPayload(spots);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(spots.size());
        for (Spot s : spots) {
            buf.writeResourceLocation(s.dimension());
            buf.writeDouble(s.x());
            buf.writeDouble(s.y());
            buf.writeDouble(s.z());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
