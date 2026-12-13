package com.example.simine;

import com.example.simine.network.HallucinationPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 10 видов галлюцинаций (визуальную часть рисует клиент, см. HallucinationClient):
 *  0 Радужный мир        - радужные переливы экрана и разноцветные нотки
 *  1 Сердцебиение        - красная пульсация и стук сердца
 *  2 Шёпот во тьме       - жуткие звуки со всех сторон
 *  3 Призраки            - мобы-миражи появляются и исчезают
 *  4 Морская болезнь     - тошнота (качает экран) и зелёный оттенок
 *  5 Фейерверк в голове  - яркие вспышки и взрывы вдалеке
 *  6 Голоса              - всплывающие надписи на экране
 *  7 Сахарная лихорадка  - скорость и прыгучесть, розовый свет
 *  8 Бездна              - тьма, давящая тишина и далёкие шаги
 *  9 Звёздный дождь      - сияющие частицы с неба и перезвон
 * 10 Конфетти            - разноцветный дождь с потолка и звон
 * 11 Шаги за спиной      - кто-то идёт следом и замирает
 * 12 Летучие мыши        - стая мышей кружит вокруг
 * 13 Тревога             - красно-синие вспышки и набат
 * 14 Подводный мир       - синий свет и пузыри
 * 15 Старое кино         - сепия, плёнка, царапины и шум
 * 16 Светлячки           - мерцающие огоньки в воздухе
 * 17 Метель в голове     - снегопад вокруг и свист ветра
 * 18 Землетрясение       - грохот и вылетающая земля
 * 19 Фальшивый чат       - в чате пишет несуществующий игрок
 */
public class HallucinationManager {

    public static final int KINDS = 20;
    /** Длительность галлюцинации: 30 секунд. */
    public static final int DURATION = 600;

    public static void startRandom(ServerPlayer player) {
        start(player, player.getRandom().nextInt(KINDS));
    }

    public static void start(ServerPlayer player, int kind) {
        switch (kind) {
            case 4 -> player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, DURATION, 0, false, false));
            case 7 -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, DURATION, 1, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.JUMP, DURATION, 1, false, false));
            }
            case 8 -> player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DURATION, 0, false, false));
            default -> { }
        }
        ServerPlayNetworking.send(player, new HallucinationPayload(kind, DURATION));
    }
}
