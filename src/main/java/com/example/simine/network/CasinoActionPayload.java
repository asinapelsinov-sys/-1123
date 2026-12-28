package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Клиент -> сервер: выбор игрока (ответ демону, ставка, ход в игре, сдаться). */
public record CasinoActionPayload(int kind, int a, int b, int c, int[] list) implements CustomPacketPayload {

    public static final int CHOICE = 1;   // a: 1 - да, 0 - нет
    public static final int BET = 2;      // list: номера слотов инвентаря
    public static final int MOVE = 3;     // a: тип хода, b: карта, c: номер атакующей карты
    public static final int SURRENDER = 4;
    public static final int CANCEL = 5;
    public static final int SKIP = 6;     // пропустить катсцену

    public static final Type<CasinoActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "casino_action"));

    public static final StreamCodec<FriendlyByteBuf, CasinoActionPayload> CODEC =
            StreamCodec.ofMember(CasinoActionPayload::write, CasinoActionPayload::new);

    public CasinoActionPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarIntArray());
    }

    public static CasinoActionPayload of(int kind) {
        return new CasinoActionPayload(kind, 0, 0, 0, new int[0]);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeVarInt(a);
        buf.writeVarInt(b);
        buf.writeVarInt(c);
        buf.writeVarIntArray(list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
