package com.example.simine;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Сколько тиков реплика занимает на экране. Формула та же, что у клиента (CasinoClient.show). */
final class LineTimes {

    private static JsonObject lang;

    private LineTimes() {}

    static int ticks(String key) {
        if (lang == null) {
            try (var in = LineTimes.class.getResourceAsStream("/assets/simine/lang/ru_ru.json")) {
                lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                lang = new JsonObject();
            }
        }
        int length = lang.has(key) ? lang.get(key).getAsString().length() : 80;
        return Math.max(110, (int) (length / 1.7F) + 45);
    }
}
