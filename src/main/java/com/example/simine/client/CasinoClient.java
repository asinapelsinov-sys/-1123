package com.example.simine.client;

import com.example.simine.AdminPanel;
import com.example.simine.HellCasino;
import com.example.simine.network.AdminActionPayload;
import com.example.simine.HellTravel;
import com.example.simine.network.CasinoActionPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.example.simine.network.CasinoMsgPayload;
import com.example.simine.network.GameViewPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Клиентская часть казино: сообщения от сервера, реплики демона на экране, кинокамера и блокировка управления. */
public final class CasinoClient {

    private static int ticks;
    private static String speechKey = "";
    private static int speechStart = -1000;
    private static int speechDur;
    /** Реплики, ждущие своей очереди. */
    private static final Deque<Line> QUEUE = new ArrayDeque<>();
    private static final int QUEUE_LIMIT = 4;

    private record Line(String key, int minTicks) { }

    private static int sceneCam;
    private static int sceneKind;
    private static int sceneStart;
    private static float sceneYaw;
    private static Vec3 sceneAnchor = Vec3.ZERO;
    private static GameViewPayload view;

    /** Центр стола демона: сюда смотрит камера, и в эту точку экрана «летят» карты. */
    private static final Vec3 TABLE_CENTER = new Vec3(0.5, 65.6, 0.0);
    /** Доля высоты экрана, где на экране виден центр стола (камера смотрит чуть выше, чтобы в кадре был демон). */
    public static final float TABLE_SCREEN_Y = 0.58F;

    private CasinoClient() {}

    private static float tableBlend(float t) {
        float k = Mth.clamp(t / 30.0F, 0.0F, 1.0F);
        return k * k * (3 - 2 * k);
    }

    /** Идёт партия: камера над столом. */
    public static boolean tableCam() {
        return sceneCam == CasinoMsgPayload.CAM_TABLE;
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(CasinoMsgPayload.TYPE, (payload, context) -> handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(GameViewPayload.TYPE, (payload, context) -> {
            view = payload;
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof DurakScreen screen) screen.refresh();
            else if (sceneCam == 0 || sceneCam == CasinoMsgPayload.CAM_TABLE) mc.setScreen(new DurakScreen());
        });
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            ticks++;
            skipTick(mc);
            BarEntry.tick(mc);
            nextLine();
            if (!locked()) return;
            KeyMapping.releaseAll();
            if (mc.screen instanceof AbstractContainerScreen<?>) mc.player.closeContainer();
            if (mc.player != null) mc.player.setDeltaMovement(mc.player.getDeltaMovement().multiply(0.0, 1.0, 0.0));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        HudRenderCallback.EVENT.register((graphics, delta) -> hud(graphics, delta.getGameTimeDeltaPartialTick(false)));
    }

    private static boolean spaceWasDown;
    private static int lastSpace = -100;

    /** Идёт катсцена, которую можно пропустить. */
    private static boolean skippable(Minecraft mc) {
        if (mc.level == null || mc.screen != null) return false;
        return HaloClient.sceneActive() || BarEntry.active() || sceneCam != 0 && sceneCam != CasinoMsgPayload.CAM_TABLE
                || DemonClient.active() && mc.level.dimension() == HellTravel.DIM;
    }

    /** Два нажатия пробела в течение полусекунды. Клавиши в катсцене «отпущены», поэтому читаем клавиатуру напрямую. */
    private static void skipTick(Minecraft mc) {
        boolean down = InputConstants.isKeyDown(mc.getWindow().getWindow(), 32);
        if (down && !spaceWasDown && skippable(mc)) {
            if (ticks - lastSpace <= 10) {
                lastSpace = -100;
                if (HaloClient.sceneActive()) {
                    ClientPlayNetworking.send(new AdminActionPayload(AdminPanel.HALO_SKIP, 0, ""));
                } else if (BarEntry.active()) {
                    BarEntry.skip();
                } else {
                    speechKey = "";
                    QUEUE.clear();
                    ClientPlayNetworking.send(CasinoActionPayload.of(CasinoActionPayload.SKIP));
                }
            } else {
                lastSpace = ticks;
            }
        }
        spaceWasDown = down;
    }

    private static void reset() {
        sceneCam = 0;
        view = null;
        speechStart = -1000;
        speechKey = "";
        QUEUE.clear();
        BarEntry.reset();
    }

    private static boolean speaking() {
        return !speechKey.isEmpty() && ticks - speechStart <= speechDur + 8;
    }

    private static boolean guestKey(String key) {
        return key.startsWith("casino.simine.guest.");
    }

    private static void show(Line line) {
        speechKey = line.key();
        speechStart = ticks;
        int length = Component.translatable(line.key()).getString().length();
        speechDur = Math.max(line.minTicks(), (int) (length / 1.7F) + 45);   // напечатать и дать дочитать
    }

    /** priority: 0 - болтовня (если кто-то говорит, пропускается), 1 - ждёт очереди, 2 - ответ на действие игрока. */
    private static void enqueue(Line line, int priority) {
        if (BarEntry.active()) {   // пока идут надписи, реплики ждут
            if (priority > 0 && QUEUE.size() < QUEUE_LIMIT) QUEUE.addLast(line);
            return;
        }
        if (priority == 2 && (!speaking() || !guestKey(speechKey))) {   // демон сам сменяет свою же фразу
            QUEUE.clear();
            show(line);
        } else if (priority == 2) {
            QUEUE.addFirst(line);
        } else if (!speaking() && QUEUE.isEmpty()) {
            show(line);
        } else if (priority == 1 && QUEUE.size() < QUEUE_LIMIT) {
            QUEUE.addLast(line);
        }
    }

    private static void nextLine() {
        if (DemonClient.active()) {   // в сцене с рукой на экране только её реплика
            QUEUE.clear();
            speechKey = "";
        } else if (BarEntry.active()) {
            speechKey = "";
        } else if (!speaking() && !QUEUE.isEmpty()) {
            show(QUEUE.pollFirst());
        }
    }

    private static void handle(CasinoMsgPayload p) {
        Minecraft mc = Minecraft.getInstance();
        switch (p.kind()) {
            case CasinoMsgPayload.PROMPT -> mc.setScreen(new DemonPromptScreen());
            case CasinoMsgPayload.OPEN_BET -> mc.setScreen(new BetScreen());
            case CasinoMsgPayload.SPEECH -> {
                enqueue(new Line(p.text(), p.a()), p.b());
            }
            case CasinoMsgPayload.SCENE -> {
                sceneCam = p.a();
                sceneKind = p.b();
                sceneStart = ticks;
                if (mc.player != null) {
                    sceneAnchor = mc.player.position();
                    sceneYaw = mc.player.getYRot();
                }
            }
            case CasinoMsgPayload.SCENE_END -> sceneCam = 0;
            case CasinoMsgPayload.CLOSE -> {
                if (mc.screen instanceof DemonPromptScreen || mc.screen instanceof BetScreen || mc.screen instanceof DurakScreen) {
                    mc.setScreen(null);
                }
                view = null;
            }
            default -> { }
        }
    }

    public static GameViewPayload view() {
        return view;
    }

    /** Идёт кинематографическая сцена: управление заблокировано. */
    public static boolean locked() {
        return sceneCam != 0 || BarEntry.active() || HaloClient.sceneActive();
    }

    /** Идёт любая катсцена (казино или отрывание головы): прячем руку и интерфейс. */
    public static boolean hudHidden() {
        return locked() || DemonClient.active();
    }

    public static boolean showPlayer() {
        return sceneCam == CasinoMsgPayload.CAM_ORBIT || sceneCam == CasinoMsgPayload.CAM_FALL
                || sceneCam == CasinoMsgPayload.CAM_INTRO || sceneCam == 0 && (BarEntry.active() || HaloClient.sceneActive());
    }

    // ------------------------------------------------------------------ камера
    private static float sceneTime(float partial) {
        return ticks - sceneStart + partial;
    }

    public static Vec3 cameraPos(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        if (HaloClient.sceneActive()) return HaloClient.cameraPos(partial);
        if (sceneCam == 0) return BarEntry.active() ? BarEntry.cameraPos(partial) : null;
        float t = sceneTime(partial);
        Vec3 target = cameraTarget(partial);
        switch (sceneCam) {
            case CasinoMsgPayload.CAM_INTRO -> {
                return introPoint(partial, false);
            }
            case CasinoMsgPayload.CAM_FALL -> {
                return sceneAnchor.add(3.2, 4.2, 3.2);
            }
            case CasinoMsgPayload.CAM_TABLE -> {
                // плавно уходим от вступительного кадра и зависаем над столом демона, глядя вниз и вперёд
                float k = tableBlend(t);
                Vec3 from = new Vec3(0.5, 67.1, 0.8);
                Vec3 to = new Vec3(0.5 + Mth.sin(t * 0.025F) * 0.10, 68.6 + Mth.sin(t * 0.04F) * 0.05, 7.6);
                return from.lerp(to, k);
            }
            default -> {
                float angle = 0.5F + 0.012F * t;
                double dist = Mth.lerp(Mth.clamp(t / 90.0F, 0.0F, 1.0F), 4.6, 3.4);
                Vec3 f = Vec3.directionFromRotation(0.0F, sceneYaw);
                Vec3 side = new Vec3(f.z, 0.0, -f.x);
                Vec3 wanted = target.add(f.scale(Math.cos(angle) * dist)).add(side.scale(Math.sin(angle) * dist)).add(0.0, 0.8, 0.0);
                HitResult hit = mc.level.clip(new ClipContext(target, wanted, ClipContext.Block.VISUAL,
                        ClipContext.Fluid.NONE, mc.player));
                return hit.getType() == HitResult.Type.MISS ? wanted : hit.getLocation().lerp(target, 0.1);
            }
        }
    }

    public static Vec3 cameraTarget(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (HaloClient.sceneActive()) return HaloClient.cameraTarget(partial);
        if (sceneCam == 0 && BarEntry.active()) return BarEntry.cameraTarget(partial);
        if (sceneCam == CasinoMsgPayload.CAM_INTRO) return introPoint(partial, true);
        if (sceneCam == CasinoMsgPayload.CAM_TABLE) {
            return new Vec3(0.5, 65.9, HellCasino.DEMON_Z).lerp(TABLE_CENTER, tableBlend(sceneTime(partial)));
        }
        return mc.player.getPosition(partial).add(0.0, 1.3, 0.0);
    }

    /** Длину вступления присылает сервер: она равна длине всех реплик. */
    private static float introLength() {
        return Math.max(200, sceneKind);
    }

    private static Vec3 introPoint(float partial, boolean look) {
        float[] at = Shots.locate(Shots.GAME, sceneTime(partial) / introLength());
        Shots.Shot s = Shots.GAME[(int) at[0]];
        double[] p = look ? Shots.point(s.lookFrom(), s.lookTo(), at[1]) : Shots.point(s.from(), s.to(), at[1]);
        return new Vec3(p[0], p[1], p[2]);
    }

    // ------------------------------------------------------------------ реплики
    /** Рисует реплику демона с эффектом печати. Возвращает высоту занятого места. */
    public static int renderSpeech(GuiGraphics g, int centerX, int top, int maxWidth) {
        Minecraft mc = Minecraft.getInstance();
        int age = ticks - speechStart;
        if (age < 0 || age > speechDur + 20 || speechKey.isEmpty()) return 0;
        String text = Component.translatable(speechKey).getString();
        int shown = Mth.clamp((int) (age * 1.7F), 0, text.length());
        List<FormattedCharSequence> lines = mc.font.split(Component.literal(text.substring(0, shown)), maxWidth);
        int fade = age > speechDur ? 255 - (age - speechDur) * 9 : 255;
        int alpha = Mth.clamp(fade, 40, 255) << 24;
        String nameKey = "entity.simine.gambler_demon";
        int nameColor = 0xD01828;
        if (speechKey.startsWith("casino.simine.guest.")) {   // реплика гостя: его имя и цвет
            String[] part = speechKey.split("\\.");
            int guest = part.length > 3 ? Math.max(0, Math.min(3, Integer.parseInt(part[3].replaceAll("\\D", "0")))) : 0;
            nameKey = "entity.simine.guest." + guest;
            nameColor = new int[]{0xA070D0, 0xF0A0C0, 0xC8C0B0, 0x80A0E0}[guest];
        }
        int widest = mc.font.width(Component.translatable(nameKey));
        for (FormattedCharSequence line : lines) widest = Math.max(widest, mc.font.width(line));
        int plate = Mth.clamp(fade, 0, 255) * 190 / 255 << 24;   // тёмная плашка под текстом
        g.fill(centerX - widest / 2 - 6, top - 4, centerX + widest / 2 + 6, top + 12 + lines.size() * 11 + 2, plate | 0x100008);
        g.drawCenteredString(mc.font, Component.translatable(nameKey), centerX, top, nameColor | alpha);
        int y = top + 12;
        for (FormattedCharSequence line : lines) {
            g.drawCenteredString(mc.font, line, centerX, y, 0xF5E8E0 | alpha);
            y += 11;
        }
        return y - top;
    }

    private static void skipHint(GuiGraphics g, Minecraft mc, int w, int h) {
        Component hint = Component.translatable("casino.simine.skip");
        g.drawString(mc.font, hint, w - mc.font.width(hint) - 8, h - 14, 0x90FFFFFF);
    }

    private static void hud(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (HaloClient.sceneActive()) {
            HaloClient.sceneHud(g);
            return;
        }
        if (sceneCam == 0 && BarEntry.active()) {
            BarEntry.hud(g, partial);
            skipHint(g, mc, w, h);
            return;
        }
        if (sceneCam == CasinoMsgPayload.CAM_INTRO) {
            float dark = Shots.fade(Shots.GAME, sceneTime(partial) / introLength(), introLength());
            if (dark > 0) g.fill(0, 0, w, h, (int) (Mth.clamp(dark, 0.0F, 1.0F) * 255) << 24);
        }
        if (sceneCam != 0 && sceneCam != CasinoMsgPayload.CAM_TABLE) {
            float in = Mth.clamp(sceneTime(partial) / 15.0F, 0.0F, 1.0F);
            int bar = (int) (h * 0.12F * in);
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
            g.fillGradient(0, 0, w, h / 4, 0x40500018, 0x00500018);
            g.fillGradient(0, h * 3 / 4, w, h, 0x00500018, 0x40500018);
        }
        if (skippable(mc)) skipHint(g, mc, w, h);
        if (mc.screen == null) {
            int bar = sceneCam != 0 && sceneCam != CasinoMsgPayload.CAM_TABLE ? (int) (h * 0.12F) : 0;
            renderSpeech(g, w / 2, h - bar - 62, Math.min(340, w - 40));
        }
    }
}
