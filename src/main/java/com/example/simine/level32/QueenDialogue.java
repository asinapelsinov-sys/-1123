package com.example.simine.level32;

import com.example.simine.boss.TimeEaterData;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Разговор с Королевой. Вежливые ответы ведут дальше и к освобождению, нетерпение прощается один раз,
 * грубость - это деревья, а насмешка или удар - её «игра».
 */
public final class QueenDialogue {

    private enum Tone { POLITE, IMPATIENT, RUDE, CRUEL, STAY }

    private record Reply(String text, Tone tone) { }

    private record Step(String line, Reply[] replies) { }

    private static final Step[] STEPS = {
            new Step("Подойди, странник. Мои деревья давно не видели того, в ком ещё стучит сердце.", new Reply[]{
                    new Reply("Доброй ночи, Ваше Величество. Простите, что потревожил ваш лес.", Tone.POLITE),
                    new Reply("Где я? Как отсюда выбраться?", Tone.IMPATIENT),
                    new Reply("Отпусти меня, костлявая.", Tone.RUDE)}),
            new Step("Учтивый гость - редкость. Знаешь, почему здесь всегда ночь? Однажды время порвалось, и все часы "
                    + "мира могли сгореть разом. Тогда пришёл Спаситель и проглотил их. Один час он уронил - этот час и есть "
                    + "мой лес. Спаситель оставил нам полночь, чтобы мои подданные не рассыпались на рассвете.", new Reply[]{
                    new Reply("Значит, Спаситель был добр к вам. Спасибо, что рассказали.", Tone.POLITE),
                    new Reply("Занятно, но мне бы домой.", Tone.IMPATIENT),
                    new Reply("Сказки для пустых черепов.", Tone.CRUEL)}),
            new Step("Скажи мне честно: что ты думаешь о тех, кто висит на моих ветвях?", new Reply[]{
                    new Reply("Они красиво поют на ветру. Кажется, им есть что рассказать.", Tone.POLITE),
                    new Reply("Признаться, мне жутко. Но обидеть их я не хочу.", Tone.POLITE),
                    new Reply("Груда старых костей.", Tone.RUDE)}),
            new Step("Спаситель говорил: всякому часу положен конец. Чего же ты просишь у меня?", new Reply[]{
                    new Reply("Позвольте мне вернуться домой, если это вас не оскорбит.", Tone.POLITE),
                    new Reply("Я бы остался ещё немного.", Tone.STAY),
                    new Reply("Открывай выход. Сейчас же.", Tone.CRUEL)})
    };

    private static final class Talk {
        int step;
        int warnings;
        List<Reply> shown = new ArrayList<>();
    }

    private static final Map<UUID, Talk> TALKS = new HashMap<>();

    private QueenDialogue() {}

    static void forget(UUID player) {
        TALKS.remove(player);
    }

    static void open(ServerPlayer player) {
        if (Level32Manager.punished(player)) return;
        Talk talk = TALKS.computeIfAbsent(player.getUUID(), id -> new Talk());
        String line = STEPS[talk.step].line();
        if (talk.step == 0 && TimeEaterData.defeated(player.server)) {
            line = "Я чую на тебе след Спасителя... Ты проводил его на покой. Он ждал этого долго. " + line;
        }
        Level32Manager.gesture(player, talk.step == 0 ? QueenEntity.Emote.GREET : QueenEntity.Emote.TALK);
        say(player, talk, line);
    }

    private static void say(ServerPlayer player, Talk talk, String line) {
        talk.shown = new ArrayList<>(List.of(STEPS[talk.step].replies()));
        Collections.shuffle(talk.shown);
        ServerPlayNetworking.send(player, new QueenSayPayload(line, talk.shown.stream().map(Reply::text).toList()));
    }

    private static void last(ServerPlayer player, String line) {
        ServerPlayNetworking.send(player, new QueenSayPayload(line, List.of()));
    }

    static void choose(ServerPlayer player, int choice) {
        Talk talk = TALKS.get(player.getUUID());
        if (talk == null || choice < 0 || choice >= talk.shown.size() || !Level32Manager.nearQueen(player)) return;
        Tone tone = talk.shown.get(choice).tone();
        talk.shown = new ArrayList<>();   // один вопрос - один ответ
        switch (tone) {
            case POLITE -> {
                if (++talk.step < STEPS.length) {
                    Level32Manager.gesture(player, QueenEntity.Emote.NOD);
                    say(player, talk, STEPS[talk.step].line());
                } else {
                    last(player, "Что ж. Ты был вежлив с мёртвыми, а это умеют немногие. Ступай. Когда увидишь луну - "
                            + "вспомни о нас и о Спасителе.");
                    forget(player.getUUID());
                    Level32Manager.release(player);
                }
            }
            case STAY -> {
                Level32Manager.gesture(player, QueenEntity.Emote.LAUGH);
                say(player, talk, "Милое дитя... Живым нельзя гостить здесь долго: кости начинают им завидовать. "
                        + "Подумай ещё. Чего ты просишь?");
            }
            case IMPATIENT -> {
                if (++talk.warnings == 1) {
                    Level32Manager.gesture(player, QueenEntity.Emote.DISPLEASED);
                    say(player, talk, "Терпение, странник. Здесь торопятся только те, кто уже висит. " + STEPS[talk.step].line());
                } else {
                    last(player, "Дважды ты поторопил ту, у которой впереди вечность. Деревья!");
                    forget(player.getUUID());
                    Level32Manager.tear(player);
                }
            }
            case RUDE -> {
                last(player, "Грубое слово в моём лесу. Деревья, научите гостя молчать!");
                forget(player.getUUID());
                Level32Manager.tear(player);
            }
            case CRUEL -> {
                last(player, "Как пожелаешь. Беги. Выход где-то там... я даже досчитаю до ста.");
                forget(player.getUUID());
                Level32Manager.hunt(player);
            }
        }
    }
}
