package com.example.simine.network;

import com.example.simine.SiMine;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Сервер -> клиент: сообщения казино (вопрос демона, ставка, реплики, начало и конец сцен). */
public record CasinoMsgPayload(int kind, String text, int a, int b) implements CustomPacketPayload {

    public static final int PROMPT = 1;        // открыть вопрос "Так ты решил играть по крупному?"
    public static final int OPEN_BET = 2;      // открыть выбор ставки
    public static final int SPEECH = 3;        // реплика демона на экране: text - ключ перевода, a - тиков
    public static final int SCENE = 4;         // начало сцены: a - тип камеры, b - вид сцены
    public static final int SCENE_END = 5;
    public static final int CLOSE = 6;         // закрыть все экраны казино

    public static final int CAM_NONE = 0;
    public static final int CAM_INTRO = 1;
    public static final int CAM_ORBIT = 2;
    public static final int CAM_FALL = 3;
    public static final int CAM_TABLE = 4;   // камера над столом демона на время партии в дурака

    public static final Type<CasinoMsgPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SiMine.MODID, "casino_msg"));

    public static final StreamCodec<FriendlyByteBuf, CasinoMsgPayload> CODEC =
            StreamCodec.ofMember(CasinoMsgPayload::write, CasinoMsgPayload::new);

    public CasinoMsgPayload(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readUtf(256), buf.readVarInt(), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(kind);
        buf.writeUtf(text, 256);
        buf.writeVarInt(a);
        buf.writeVarInt(b);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
