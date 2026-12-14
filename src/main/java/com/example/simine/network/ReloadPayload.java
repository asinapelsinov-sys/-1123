package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: началась перезарядка на ticks тиков (0 - отмена). Клиент проигрывает анимацию. */
public record ReloadPayload(int ticks) implements CustomPacketPayload {

    public static final Type<ReloadPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "reload"));

    public static final StreamCodec<ByteBuf, ReloadPayload> CODEC =
            ByteBufCodecs.VAR_INT.map(ReloadPayload::new, ReloadPayload::ticks);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
