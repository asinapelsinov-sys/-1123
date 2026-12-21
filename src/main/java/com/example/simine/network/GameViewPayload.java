package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Сервер -> клиент: что игрок видит за столом. Карты - числа 0..51 (масть = id / 13, ранг = 2 + id % 13).
 * legal - допустимые ходы игрока: тип * 10000 + (карта + 1) * 100 + (номер карты на столе + 1).
 */
public record GameViewPayload(int[] hand, int demonCount, int deckCount, int trumpSuit, int trumpCard,
                              int[] attacks, int[] defenses, int attacker, int phase, int winner,
                              int[] legal) implements CustomPacketPayload {

    public static final Type<GameViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "game_view"));

    public static final StreamCodec<FriendlyByteBuf, GameViewPayload> CODEC =
            StreamCodec.ofMember(GameViewPayload::write, GameViewPayload::new);

    public GameViewPayload(FriendlyByteBuf buf) {
        this(buf.readVarIntArray(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1,
                buf.readVarIntArray(), buf.readVarIntArray(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 2,
                buf.readVarIntArray());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarIntArray(hand);
        buf.writeVarInt(demonCount);
        buf.writeVarInt(deckCount);
        buf.writeVarInt(trumpSuit);
        buf.writeVarInt(trumpCard + 1);
        buf.writeVarIntArray(attacks);
        buf.writeVarIntArray(defenses);
        buf.writeVarInt(attacker);
        buf.writeVarInt(phase);
        buf.writeVarInt(winner + 2);
        buf.writeVarIntArray(legal);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
