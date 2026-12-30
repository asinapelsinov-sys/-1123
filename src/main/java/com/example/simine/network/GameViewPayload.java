package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Сервер -> клиент: что видит игрок за столом "Дурака". На двоих ходят игрок и демон,
 * при крупной ставке (players = 4) за стол садятся ещё два гостя.
 * Места: 0 - игрок, 1 - демон, 2 и 3 - гости (guestA, guestB - их номера 0..3, -1 если нет).
 * winner: -2 идёт, -1 ничья или «ничего не происходит», 0 выиграл игрок, 1 игрок остался дураком.
 */
public record GameViewPayload(int[] hand, int[] counts, int deckCount, int trumpSuit, int trumpCard,
                              int[] attacks, int[] defenses, int attacker, int defender, int actor,
                              int phase, int winner, int[] legal,
                              int players, int guestA, int guestB, int place) implements CustomPacketPayload {

    public static final Type<GameViewPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "game_view"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GameViewPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                writeInts(buf, p.hand);
                writeInts(buf, p.counts);
                buf.writeVarInt(p.deckCount);
                buf.writeVarInt(p.trumpSuit);
                buf.writeVarInt(p.trumpCard + 1);
                writeInts(buf, p.attacks);
                writeInts(buf, p.defenses);
                buf.writeVarInt(p.attacker);
                buf.writeVarInt(p.defender);
                buf.writeVarInt(p.actor + 1);
                buf.writeVarInt(p.phase);
                buf.writeVarInt(p.winner + 2);
                writeInts(buf, p.legal);
                buf.writeVarInt(p.players);
                buf.writeVarInt(p.guestA + 1);
                buf.writeVarInt(p.guestB + 1);
                buf.writeVarInt(p.place);
            },
            buf -> new GameViewPayload(readInts(buf), readInts(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1,
                    readInts(buf), readInts(buf), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1,
                    buf.readVarInt(), buf.readVarInt() - 2, readInts(buf),
                    buf.readVarInt(), buf.readVarInt() - 1, buf.readVarInt() - 1, buf.readVarInt()));

    /** Сколько карт у демона (для удобства интерфейса). */
    public int demonCount() {
        return counts.length > 1 ? counts[1] : 0;
    }

    private static void writeInts(RegistryFriendlyByteBuf buf, int[] a) {
        buf.writeVarInt(a.length);
        for (int v : a) buf.writeVarInt(v + 1);
    }

    private static int[] readInts(RegistryFriendlyByteBuf buf) {
        int[] a = new int[buf.readVarInt()];
        for (int i = 0; i < a.length; i++) a[i] = buf.readVarInt() - 1;
        return a;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
