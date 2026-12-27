package com.example.simine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

/** Простейший планировщик: выполнить действие через N тиков. */
public final class Scheduler {

    private record Task(ServerLevel level, long runAt, Runnable action) {}

    private static final List<Task> TASKS = new ArrayList<>();

    private Scheduler() {}

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (TASKS.isEmpty()) return;
            List<Task> due = new ArrayList<>();
            TASKS.removeIf(t -> {
                if (t.level().getGameTime() >= t.runAt()) { due.add(t); return true; }
                return false;
            });
            for (Task t : due) t.action().run();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TASKS.clear());
    }

    public static void runLater(ServerLevel level, int ticks, Runnable action) {
        TASKS.add(new Task(level, level.getGameTime() + ticks, action));
    }
}
