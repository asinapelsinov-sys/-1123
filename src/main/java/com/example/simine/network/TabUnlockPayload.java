package com.example.simine.network;

import com.example.simine.SiMine;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: открыта ли скрытая творческая вкладка Si-mine. */
public record TabUnlockPayload(boolean unlocked) implements CustomPacketPayload {

    public static final Type<TabUnlockPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "tab_unlock"));

    public static final StreamCodec<ByteBuf, TabUnlockPayload> CODEC =
            ByteBufCodecs.BOOL.map(TabUnlockPayload::new, TabUnlockPayload::unlocked);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
