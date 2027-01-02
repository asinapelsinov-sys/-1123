package com.example.simine.level32;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

/** Сервер -> клиент: что происходит с провалом (ритуал, обрушение, открытая яма, закрытие). */
public record PitPayload(int stage, BlockPos center, boolean ritual, List<Piece> pieces) implements CustomPacketPayload {

    public static final int RITUAL = 0, COLLAPSE = 1, OPEN = 2, CLOSE = 3;

    /** Выпавший блок: где был и каким был. */
    public record Piece(BlockPos pos, int state) { }

    public static final Type<PitPayload> TYPE = new Type<>(Level32.id("pit"));
    public static final StreamCodec<FriendlyByteBuf, PitPayload> CODEC =
            StreamCodec.ofMember(PitPayload::write, PitPayload::read);

    private static PitPayload read(FriendlyByteBuf buf) {
        int stage = buf.readVarInt();
        BlockPos center = buf.readBlockPos();
        boolean ritual = buf.readBoolean();
        int count = buf.readVarInt();
        List<Piece> pieces = new ArrayList<>();
        for (int i = 0; i < count; i++) pieces.add(new Piece(buf.readBlockPos(), buf.readVarInt()));
        return new PitPayload(stage, center, ritual, pieces);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeVarInt(stage);
        buf.writeBlockPos(center);
        buf.writeBoolean(ritual);
        buf.writeVarInt(pieces.size());
        for (Piece piece : pieces) {
            buf.writeBlockPos(piece.pos());
            buf.writeVarInt(piece.state());
        }
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
