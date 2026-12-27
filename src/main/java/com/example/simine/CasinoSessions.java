package com.example.simine;

import com.example.simine.durak.DurakAI;
import com.example.simine.durak.DurakGame;
import com.example.simine.durak.DurakGame.Move;
import com.example.simine.network.CasinoActionPayload;
import com.example.simine.network.CasinoMsgPayload;
import com.example.simine.network.GameViewPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Всё, что происходит между игроком и демоном: вопрос, ставка, вступительная сцена,
 * партия в дурака, выигрыш (x2), проигрыш (одна из пяти казней) и пинок, если игрок струсил.
 * Логика игры считается только здесь; клиенту отправляется то, что игрок видит за столом.
 */
public final class CasinoSessions {

    private static final int PROMPT = 1, BET = 2, INTRO = 3, PLAYING = 4, SCENE = 5;
    private static final int K_KICK = 1, K_WIN = 2, K_DRAW = 3, K_DEATH = 4;
    /** Место игрока за столом демона (лицом на север, к трону) и полёт пинка до врат. */
    private static final Vec3 SEAT_POS = new Vec3(0.5, 64.1, HellCasino.PLAYER_Z);
    private static final Vec3 GATE_POINT = new Vec3(HellCasino.ARRIVE_X, 64.4, HellCasino.GATE_Z);
    /** Ставка дороже этого порога (по количеству или ценности предметов) зовёт за стол двух гостей. */
    private static final int EXPENSIVE_STAKE = 64;
    private static final int KICK_HIT = 36;
    private static final int KICK_FLIGHT = 16;

    private static final Map<String, Integer> SAY = Map.ofEntries(
            Map.entry("greet", 10),
            Map.entry("idle", 12),
            Map.entry("busy", 5),
            Map.entry("kick", 9),
            Map.entry("chicken", 8),
            Map.entry("betok", 7),
            Map.entry("intro1", 10),
            Map.entry("intro2", 10),
            Map.entry("bigstake", 6),
            Map.entry("gjoin", 2),
            Map.entry("attack", 12),
            Map.entry("defend", 12),
            Map.entry("take", 11),
            Map.entry("ptake", 12),
            Map.entry("transfer", 10),
            Map.entry("beaten", 10),
            Map.entry("trump", 10),
            Map.entry("winning", 10),
            Map.entry("losing", 10),
            Map.entry("dwin", 12),
            Map.entry("dlose", 11),
            Map.entry("draw", 8),
            Map.entry("pfirst", 3),
            Map.entry("psecond", 3),
            Map.entry("pthird", 3),
            Map.entry("dout", 3));

    /** Сколько реплик у каждого гостя на каждую ситуацию: ключ - "номер.ситуация". */
    private static final Map<String, Integer> GUEST_SAY = Map.ofEntries(
            Map.entry("0.idle", 4),
            Map.entry("0.attack", 4),
            Map.entry("0.defend", 4),
            Map.entry("0.take", 4),
            Map.entry("0.ptake", 4),
            Map.entry("0.transfer", 4),
            Map.entry("0.beaten", 4),
            Map.entry("0.trump", 4),
            Map.entry("0.winning", 4),
            Map.entry("0.losing", 4),
            Map.entry("0.dlose", 3),
            Map.entry("0.dwin", 3),
            Map.entry("0.draw", 3),
            Map.entry("0.pfirst", 1),
            Map.entry("0.psecond", 1),
            Map.entry("0.pthird", 1),
            Map.entry("0.dout", 2),
            Map.entry("1.idle", 4),
            Map.entry("1.attack", 4),
            Map.entry("1.defend", 4),
            Map.entry("1.take", 4),
            Map.entry("1.ptake", 4),
            Map.entry("1.transfer", 4),
            Map.entry("1.beaten", 4),
            Map.entry("1.trump", 4),
            Map.entry("1.winning", 4),
            Map.entry("1.losing", 4),
            Map.entry("1.dlose", 3),
            Map.entry("1.dwin", 3),
            Map.entry("1.draw", 3),
            Map.entry("1.pfirst", 1),
            Map.entry("1.psecond", 1),
            Map.entry("1.pthird", 1),
            Map.entry("1.dout", 2),
            Map.entry("2.idle", 4),
            Map.entry("2.attack", 4),
            Map.entry("2.defend", 4),
            Map.entry("2.take", 4),
            Map.entry("2.ptake", 4),
            Map.entry("2.transfer", 4),
            Map.entry("2.beaten", 4),
            Map.entry("2.trump", 4),
            Map.entry("2.winning", 4),
            Map.entry("2.losing", 4),
            Map.entry("2.dlose", 3),
            Map.entry("2.dwin", 3),
            Map.entry("2.draw", 3),
            Map.entry("2.pfirst", 1),
            Map.entry("2.psecond", 1),
            Map.entry("2.pthird", 1),
            Map.entry("2.dout", 2),
            Map.entry("3.idle", 4),
            Map.entry("3.attack", 4),
            Map.entry("3.defend", 4),
            Map.entry("3.take", 4),
            Map.entry("3.ptake", 4),
            Map.entry("3.transfer", 4),
            Map.entry("3.beaten", 4),
            Map.entry("3.trump", 4),
            Map.entry("3.winning", 4),
            Map.entry("3.losing", 4),
            Map.entry("3.dlose", 3),
            Map.entry("3.dwin", 3),
            Map.entry("3.draw", 3),
            Map.entry("3.pfirst", 1),
            Map.entry("3.psecond", 1),
            Map.entry("3.pthird", 1),
            Map.entry("3.dout", 2));

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private static final class Session {
        final ServerPlayer player;
        final CasinoDemon demon;
        int state;
        int timer;
        int introLength;
        int[] introAt = new int[0];
        String[] introKeys = new String[0];
        int kind;
        int death;
        DurakGame game;
        /** 2 - обычная партия с демоном, 4 - крупная ставка: за стол садятся ещё двое гостей. */
        int players = 2;
        final CasinoGuest[] guestEnt = new CasinoGuest[2];
        final int[] guestVar = {-1, -1};
        final Random random = new Random();
        final List<ItemStack> stake = new ArrayList<>();
        int aiDelay = -1;
        int idle;
        long lastSpeech = -1000;
        Vec3 hold;
        float holdYaw;
        Vec3 seat;
        Vec3 kickDir;
        Vec3 flyFrom;
        float lift;
        final List<BlockPos> openedPos = new ArrayList<>();
        final List<BlockState> openedState = new ArrayList<>();

        Session(ServerPlayer player, CasinoDemon demon) {
            this.player = player;
            this.demon = demon;
        }
    }

    private CasinoSessions() {}

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(CasinoActionPayload.TYPE,
                (payload, context) -> onAction(context.player(), payload));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Session s : new ArrayList<>(SESSIONS.values())) tick(s);
            if (server.getTickCount() % 20 == 0) ambient(server);
        });
        // пока демон выпинывает игрока (и ещё пару секунд после) - урона нет: игрок не должен погибнуть
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
            if (!(victim instanceof ServerPlayer sp)) return true;
            Session s = SESSIONS.get(sp.getUUID());
            return s == null || s.state != SCENE || s.kind != K_KICK;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            Session s = SESSIONS.get(handler.getPlayer().getUUID());
            if (s != null) end(s);   // ставка, если она уже сделана, остаётся у демона
        });
    }

    // ------------------------------------------------------------------ вход
    public static void onInteract(ServerPlayer player, CasinoDemon demon) {
        if (SESSIONS.containsKey(player.getUUID())) return;
        for (Session other : SESSIONS.values()) {
            if (other.demon == demon) {
                speech(player, pick("busy", new Random()), 80);
                return;
            }
        }
        Session s = new Session(player, demon);
        s.state = PROMPT;
        SESSIONS.put(player.getUUID(), s);
        demon.markReact();
        send(player, CasinoMsgPayload.PROMPT, "", 0, 0);
    }

    private static final Map<java.util.UUID, Long> GREETED = new HashMap<>();
    private static final Map<java.util.UUID, Long> IDLE_AT = new HashMap<>();
    private static final Map<java.util.UUID, Long> GUEST_IDLE = new HashMap<>();
    private static final Map<java.util.UUID, Long> GUEST_TALK = new HashMap<>();

    /** Раз в секунду: демон здоровается с вошедшим и изредка бормочет что-нибудь с пафосом. */
    private static void ambient(net.minecraft.server.MinecraftServer server) {
        ServerLevel level = server.getLevel(HellTravel.DIM);
        if (level == null) return;
        long now = level.getGameTime();
        Random random = new Random();
        for (ServerPlayer p : level.players()) {
            if (SESSIONS.containsKey(p.getUUID())) continue;
            if (now - GUEST_IDLE.getOrDefault(p.getUUID(), -100000L) > 20 * 40 && random.nextInt(5) == 0) {
                for (CasinoGuest g : level.getEntitiesOfClass(CasinoGuest.class, p.getBoundingBox().inflate(6.0))) {
                    GUEST_IDLE.put(p.getUUID(), now);
                    speech(p, guestPick(g.variant(), "idle", random), 110, CHATTER);
                    g.markSpeak();
                    break;
                }
            }
            CasinoDemon demon = null;
            double best = 15.0 * 15.0;
            for (CasinoDemon d : level.getEntitiesOfClass(CasinoDemon.class, p.getBoundingBox().inflate(15.0))) {
                double dist = d.distanceToSqr(p);
                if (dist < best) { best = dist; demon = d; }
            }
            if (demon == null) continue;
            boolean busy = false;
            for (Session other : SESSIONS.values()) if (other.demon == demon) busy = true;
            if (busy) continue;
            if (best < 10.0 * 10.0 && now - GREETED.getOrDefault(p.getUUID(), -100000L) > 20 * 240) {
                GREETED.put(p.getUUID(), now);
                IDLE_AT.put(p.getUUID(), now);
                speech(p, pick("greet", random), 120);
                demon.markReact();
            } else if (now - IDLE_AT.getOrDefault(p.getUUID(), -100000L) > 20 * 70 && random.nextInt(6) == 0) {
                IDLE_AT.put(p.getUUID(), now);
                speech(p, pick("idle", random), 110, CHATTER);
            }
        }
    }

    /** Разговор с гостем: он просто отвечает случайной репликой (у каждого гостя их 20 и свой характер). */
    public static void onGuestInteract(ServerPlayer player, CasinoGuest guest) {
        if (SESSIONS.containsKey(player.getUUID())) return;
        for (Session other : SESSIONS.values()) {
            for (CasinoGuest g : other.guestEnt) if (g == guest) return;
        }
        long now = player.level().getGameTime();
        if (now - GUEST_TALK.getOrDefault(player.getUUID(), -1000L) < 30) return;
        GUEST_TALK.put(player.getUUID(), now);
        int v = guest.variant();
        speech(player, "casino.simine.guest." + v + ".say." + (1 + new Random().nextInt(20)), 120);
        guest.markSpeak();
        String[] voices = {"entity.villager.ambient", "entity.sheep.ambient", "entity.zombie.ambient", "entity.parrot.ambient"};
        float[] pitch = {0.55F, 1.45F, 0.5F, 1.0F};
        net.minecraft.sounds.SoundEvent ev = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.get(
                net.minecraft.resources.ResourceLocation.parse(voices[v]));
        if (ev != null) player.level().playSound(null, guest.blockPosition(), ev, net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, pitch[v]);
    }

    private static void onAction(ServerPlayer player, CasinoActionPayload a) {
        if (a.kind() == CasinoActionPayload.SKIP) {
            Session current = SESSIONS.get(player.getUUID());
            if (current != null) skip(current);
            return;
        }
        Session s = SESSIONS.get(player.getUUID());
        if (s == null) return;
        switch (a.kind()) {
            case CasinoActionPayload.CHOICE -> {
                if (s.state != PROMPT) return;
                if (a.a() == 1) {
                    s.state = BET;
                    send(player, CasinoMsgPayload.OPEN_BET, "", 0, 0);
                } else {
                    Achievements.grant(player, "shamed");   // «Позорник»
                    startKick(s);
                }
            }
            case CasinoActionPayload.CANCEL -> {
                if (s.state != PROMPT && s.state != BET) return;
                send(player, CasinoMsgPayload.CLOSE, "", 0, 0);
                speech(player, pick("chicken", s.random), 90, URGENT);
                end(s);
            }
            case CasinoActionPayload.BET -> {
                if (s.state != BET) return;
                if (takeStake(s, a.list())) startIntro(s);
            }
            case CasinoActionPayload.MOVE -> {
                if (s.state != PLAYING || s.game == null || s.game.winner != -2) return;
                Move m = new Move(a.a(), a.b(), a.c());
                if (!s.game.apply(DurakGame.PLAYER, m)) return;
                s.idle = 0;
                afterMove(s);
            }
            case CasinoActionPayload.SURRENDER -> {
                if (s.state != PLAYING || s.game == null) return;
                s.game.winner = DurakGame.DEMON;
                s.game.phase = DurakGame.PHASE_OVER;
                finishGame(s);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------------ ставка
    private static boolean takeStake(Session s, int[] slots) {
        var inv = s.player.getInventory();
        List<Integer> unique = new ArrayList<>();
        for (int slot : slots) {
            if (slot >= 0 && slot < 36 && !unique.contains(slot) && !inv.getItem(slot).isEmpty()) unique.add(slot);
        }
        if (unique.isEmpty()) return false;
        for (int slot : unique) {
            s.stake.add(inv.getItem(slot).copy());
            inv.setItem(slot, ItemStack.EMPTY);
        }
        s.players = stakeValue(s.stake) >= EXPENSIVE_STAKE ? 4 : 2;
        return true;
    }

    /** Ценность ставки: сколько предметов, умноженное на «цену» предмета (редкие, зачарованные и драгоценные стоят дороже). */
    private static int stakeValue(List<ItemStack> stake) {
        int value = 0;
        for (ItemStack st : stake) {
            int unit = 1;
            switch (st.getRarity()) {
                case UNCOMMON -> unit = 4;
                case RARE -> unit = 16;
                case EPIC -> unit = 32;
                default -> { }
            }
            if (st.isEnchanted()) unit = Math.max(unit, 24);
            unit = Math.max(unit, precious(st));
            value += unit * st.getCount();
        }
        return value;
    }

    private static int precious(ItemStack st) {
        var item = st.getItem();
        if (st.is(net.minecraft.world.item.Items.NETHER_STAR) || st.is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)
                || st.is(net.minecraft.world.item.Items.ELYTRA) || st.is(net.minecraft.world.item.Items.BEACON)) return 200;
        if (st.is(net.minecraft.world.item.Items.DRAGON_EGG)) return 500;
        if (st.is(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE)) return 120;
        if (st.is(net.minecraft.world.item.Items.NETHERITE_INGOT) || st.is(net.minecraft.world.item.Items.NETHERITE_BLOCK)) return 64;
        if (st.is(net.minecraft.world.item.Items.DIAMOND_BLOCK)) return 144;
        if (st.is(net.minecraft.world.item.Items.DIAMOND) || st.is(net.minecraft.world.item.Items.ANCIENT_DEBRIS)) return 16;
        if (st.is(net.minecraft.world.item.Items.EMERALD_BLOCK) || st.is(net.minecraft.world.item.Items.GOLD_BLOCK)) return 36;
        if (st.is(net.minecraft.world.item.Items.EMERALD) || st.is(net.minecraft.world.item.Items.NETHERITE_SCRAP)) return 8;
        if (st.is(net.minecraft.world.item.Items.GOLD_INGOT) || st.is(net.minecraft.world.item.Items.TRIDENT)) return 6;
        return item == null ? 1 : 1;
    }

    private static void giveStake(Session s, int times) {
        for (ItemStack original : s.stake) {
            int total = original.getCount() * times;
            while (total > 0) {
                ItemStack part = original.copy();
                part.setCount(Math.min(total, original.getMaxStackSize()));
                total -= part.getCount();
                if (!s.player.getInventory().add(part)) s.player.drop(part, false);
            }
        }
        s.stake.clear();
    }

    /** Пропуск катсцены: пропадает только зрелище, исход (ставка, смерть, выход из бара) остаётся. */
    private static void skip(Session s) {
        if (s.state == INTRO) {
            if (s.players == 4 && s.introAt.length > 2 && s.timer < s.introAt[2]) seatGuests(s);
            s.timer = Math.max(s.timer, s.introLength - 1);
        } else if (s.state == SCENE && s.timer > 0) {
            if (s.kind == K_KICK) {
                if (s.player.serverLevel().dimension() == HellTravel.DIM) HellTravel.exit(s.player);
                s.player.setDeltaMovement(Vec3.ZERO);
                s.player.hurtMarked = true;
                s.player.fallDistance = 0.0F;
                s.player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
            } else if (s.kind == K_DEATH) {
                for (GamblerDemon scene : s.player.serverLevel().getEntitiesOfClass(GamblerDemon.class, HellCasino.HALL)) {
                    scene.discard();
                }
                if (s.player.isAlive()) DemonScene.kill(s.player);
            }
            end(s);
        }
    }

    static boolean inSession(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    // ------------------------------------------------------------------ вступительная сцена
    private static void startIntro(Session s) {
        s.state = INTRO;
        s.timer = 0;
        // игрок садится за стол напротив демона, дальше камера смотрит на стол сверху
        s.hold = SEAT_POS;
        s.holdYaw = 180.0F;
        s.player.setDeltaMovement(Vec3.ZERO);
        s.player.connection.teleport(SEAT_POS.x, SEAT_POS.y, SEAT_POS.z, 180.0F, 20.0F);
        s.demon.setScene(CasinoDemon.SCENE_SHUFFLE);
        send(s.player, CasinoMsgPayload.CLOSE, "", 0, 0);
        s.introKeys = s.players == 4
                ? new String[]{pick("betok", s.random), pick("intro1", s.random), pick("bigstake", s.random), pick("gjoin", s.random)}
                : new String[]{pick("betok", s.random), pick("intro1", s.random), pick("intro2", s.random)};
        s.introAt = new int[s.introKeys.length];
        int at = 10;
        for (int i = 0; i < s.introKeys.length; i++) {
            s.introAt[i] = at;
            at += LineTimes.ticks(s.introKeys[i]) + 12;
        }
        s.introLength = at + 10;
        send(s.player, CasinoMsgPayload.SCENE, "", CasinoMsgPayload.CAM_INTRO, s.introLength);
        sound(s, "item.book.page_turn", 1.2F, 0.8F);
    }

    private static void tickIntro(Session s) {
        boolean big = s.players == 4;
        int i = 0;
        for (int at : s.introAt) {   // каждая реплика начинается, когда закончилась предыдущая
            if (s.timer == at) {
                speech(s.player, s.introKeys[i], 110, i == 0 ? URGENT : IMPORTANT);
                sound(s, "item.book.page_turn", 1.2F, 1.0F + s.random.nextFloat() * 0.3F);
                if (big && i == 2) seatGuests(s);
            }
            i++;
        }
        if (s.timer >= s.introLength) {
            s.demon.setScene(CasinoDemon.SCENE_NONE);
            send(s.player, CasinoMsgPayload.SCENE, "", CasinoMsgPayload.CAM_TABLE, 0);   // камера над столом
            s.game = new DurakGame(s.random, s.players);
            s.state = PLAYING;
            s.game.events.clear();
            sendView(s);
            scheduleAi(s);
        }
    }

    /** Двое случайных гостей пересаживаются к большому столу: слева и справа от игрока. */
    private static void seatGuests(Session s) {
        ServerLevel level = (ServerLevel) s.demon.level();
        List<Integer> pool = new ArrayList<>(List.of(0, 1, 2, 3));
        java.util.Collections.shuffle(pool, s.random);
        for (int i = 0; i < 2; i++) {
            int variant = pool.get(i);
            s.guestVar[i] = variant;
            CasinoGuest found = null;
            for (CasinoGuest g : level.getEntitiesOfClass(CasinoGuest.class, HellCasino.HALL)) {
                if (g.variant() == variant) found = g;
            }
            s.guestEnt[i] = found;
            if (found == null) continue;
            double[] seat = HellCasino.TABLE_SEATS[i];
            smoke(level, found.position().add(0, 1.2, 0), 25);
            found.moveTo(seat[0], 64.0, seat[1], (float) seat[2], 0.0F);
            smoke(level, found.position().add(0, 1.2, 0), 25);
            found.markSpeak();
        }
        sound(s, "entity.enderman.teleport", 1.0F, 0.8F);
    }

    /** Возвращает гостей за их столики. */
    private static void sendGuestsHome(Session s) {
        for (int i = 0; i < 2; i++) {
            CasinoGuest g = s.guestEnt[i];
            if (g == null || g.isRemoved()) continue;
            double[] home = HellCasino.GUEST_HOME[g.variant()];
            if (g.level() instanceof ServerLevel level) smoke(level, g.position().add(0, 1.2, 0), 20);
            g.moveTo(home[0], 64.0, home[1], (float) home[2], 0.0F);
            s.guestEnt[i] = null;
        }
    }

    // ------------------------------------------------------------------ партия
    private static int active(DurakGame g) {
        return g.actor();
    }

    /** Если ходит компьютерный игрок - назначаем задержку, чтобы он «думал». */
    private static void scheduleAi(Session s) {
        int who = active(s.game);
        if (who != DurakGame.PLAYER && who >= 0) s.aiDelay = 25 + s.random.nextInt(25);
    }

    private static DurakAI.Profile profile(Session s, int seat) {
        if (seat == DurakGame.GUEST_A) return DurakAI.guestProfile(Math.max(0, s.guestVar[0]));
        if (seat == DurakGame.GUEST_B) return DurakAI.guestProfile(Math.max(0, s.guestVar[1]));
        return DurakAI.DEMON_PROFILE;
    }

    private static void markPlay(Session s, int seat) {
        if (seat == DurakGame.DEMON) s.demon.markFlick();
        else if (seat == DurakGame.GUEST_A && s.guestEnt[0] != null) s.guestEnt[0].markFlick();
        else if (seat == DurakGame.GUEST_B && s.guestEnt[1] != null) s.guestEnt[1].markFlick();
    }

    private static void afterMove(Session s) {
        speakEvents(s);
        sendView(s);
        if (s.game.winner != -2) {
            finishGame(s);
        } else {
            scheduleAi(s);
        }
    }

    private static void tickPlaying(Session s) {
        if (s.game.winner != -2) return;
        int who = active(s.game);
        if (s.aiDelay > 0 && --s.aiDelay == 0 && who != DurakGame.PLAYER && who >= 0) {
            Move m = DurakAI.decide(s.game, who, profile(s, who), s.random);
            if (m == null || !s.game.apply(who, m)) {
                s.game.winner = DurakGame.PLAYER;   // страховка: зависшая партия не должна убить игрока
                s.game.phase = DurakGame.PHASE_OVER;
            } else {
                markPlay(s, who);
                sound(s, "item.book.page_turn", 0.9F, 1.2F);
            }
            afterMove(s);
        } else if (who == DurakGame.PLAYER && ++s.idle > 20 * 60 * 5) {
            s.game.winner = DurakGame.DEMON;   // слишком долго думал
            s.game.phase = DurakGame.PHASE_OVER;
            finishGame(s);
        }
    }

    /** Не больше одной реплики на ход; выход из игры озвучивается всегда. */
    private static void speakEvents(Session s) {
        DurakGame g = s.game;
        boolean spoke = false;
        for (int[] e : g.events) {
            int who = e.length > 1 ? e[1] : -1;
            boolean guest = who == DurakGame.GUEST_A || who == DurakGame.GUEST_B;
            if (e[0] == DurakGame.E_EXIT) {
                if (who == DurakGame.PLAYER) {
                    String cat = e[2] == 1 ? "pfirst" : e[2] == 2 ? "psecond" : "pthird";
                    say(s, cat, true);
                    if (s.players == 4) guestLine(s, randomGuestSeat(s), cat, 100, IMPORTANT);
                } else if (who == DurakGame.DEMON) {
                    say(s, "dout", true);
                } else if (guest) {
                    guestLine(s, who, "dout", 100, IMPORTANT);
                }
                spoke = true;
                continue;
            }
            if (spoke) continue;
            switch (e[0]) {
                case DurakGame.E_ATTACK -> {
                    if (who == DurakGame.PLAYER && g.isTrump(e[2])) {
                        spoke = s.players == 4 && s.random.nextBoolean()
                                ? guestLine(s, randomGuestSeat(s), "trump", 50, CHATTER) : chance(s, "trump", 45);
                    } else if (who == DurakGame.DEMON) spoke = chance(s, "attack", 40);
                    else if (guest) spoke = guestLine(s, who, "attack", 25, CHATTER);
                }
                case DurakGame.E_DEFEND -> spoke = who == DurakGame.DEMON ? chance(s, "defend", 35)
                        : guest && guestLine(s, who, "defend", 25, CHATTER);
                case DurakGame.E_TRANSFER -> spoke = guest ? guestLine(s, who, "transfer", 70, CHATTER)
                        : who == DurakGame.DEMON && chance(s, "transfer", 85);
                case DurakGame.E_TAKE -> {
                    if (guest) spoke = guestLine(s, who, "take", 60, CHATTER);
                    else if (who == DurakGame.DEMON) spoke = chance(s, "take", 85);
                    else spoke = s.players == 4 && s.random.nextBoolean()
                                ? guestLine(s, randomGuestSeat(s), "ptake", 85, CHATTER) : chance(s, "ptake", 85);
                }
                case DurakGame.E_BEATEN -> spoke = s.players == 4 && s.random.nextBoolean()
                        ? guestLine(s, randomGuestSeat(s), "beaten", 30, CHATTER) : chance(s, "beaten", 30);
                default -> { }
            }
        }
        if (!spoke && g.winner == -2 && s.random.nextInt(100) < 18) {
            int p = g.hands[DurakGame.PLAYER].size();
            if (s.players == 2) {
                int d = g.hands[DurakGame.DEMON].size();
                if (p >= d + 4) chance(s, "winning", 100);
                else if (d >= p + 4) chance(s, "losing", 100);
            } else {
                int seat = randomGuestSeat(s);
                int own = g.hands[seat].size();
                if (p >= own + 4) guestLine(s, seat, "winning", 100, CHATTER);
                else if (own >= p + 4) guestLine(s, seat, "losing", 100, CHATTER);
            }
        }
        g.events.clear();
    }

    private static int randomGuestSeat(Session s) {
        return s.random.nextBoolean() ? DurakGame.GUEST_A : DurakGame.GUEST_B;
    }

    /** Реплика гостя за столом (по его номеру места), со своим именем на экране. */
    private static boolean guestLine(Session s, int seat, String cat, int percent, int priority) {
        if (s.random.nextInt(100) >= percent) return false;
        int idx = seat == DurakGame.GUEST_A ? 0 : 1;
        int variant = s.guestVar[idx];
        if (variant < 0) return false;
        speech(s.player, guestPick(variant, cat, s.random), 110, priority);
        if (s.guestEnt[idx] != null) s.guestEnt[idx].markSpeak();
        return true;
    }

    /** Итог партии комментирует гость: после демона, своей очередью. */
    private static void guestVerdict(Session s, String cat) {
        if (s.players == 4) {
            guestLine(s, randomGuestSeat(s), cat, 100, IMPORTANT);
            return;
        }
        int variant = s.random.nextInt(4);   // вдвоём гости смотрят из-за своих столиков
        speech(s.player, guestPick(variant, cat, s.random), 110, IMPORTANT);
        for (CasinoGuest g : s.player.serverLevel().getEntitiesOfClass(CasinoGuest.class, HellCasino.HALL)) {
            if (g.variant() == variant) g.markSpeak();
        }
    }

    private static boolean chance(Session s, String cat, int percent) {
        if (s.random.nextInt(100) >= percent) return false;
        return say(s, cat, false);
    }

    private static boolean say(Session s, String cat, boolean force) {
        long now = s.player.level().getGameTime();
        if (!force && now - s.lastSpeech < 70) return false;
        s.lastSpeech = now;
        speech(s.player, pick(cat, s.random), 110, force ? IMPORTANT : CHATTER);
        return true;
    }

    private static void sendView(Session s) {
        DurakGame g = s.game;
        int[] hand = g.hands[DurakGame.PLAYER].stream().mapToInt(Integer::intValue).toArray();
        int[] attacks = new int[g.table.size()], defenses = new int[g.table.size()];
        for (int i = 0; i < g.table.size(); i++) {
            attacks[i] = g.table.get(i)[0];
            defenses[i] = g.table.get(i)[1];
        }
        List<Move> legal = g.legalMoves(DurakGame.PLAYER);
        int[] enc = new int[legal.size()];
        for (int i = 0; i < enc.length; i++) {
            Move m = legal.get(i);
            enc[i] = m.type() * 10000 + (m.card() + 1) * 100 + (m.idx() + 1);
        }
        int[] counts = new int[4];
        for (int i = 0; i < 4; i++) counts[i] = g.hands[i].size();
        ServerPlayNetworking.send(s.player, new GameViewPayload(hand, counts, g.deck.size(),
                g.trumpSuit, g.deck.isEmpty() ? -1 : g.trumpCard, attacks, defenses, g.attacker, g.defender, g.actor(),
                g.phase, g.winner, enc, s.players, s.guestVar[0], s.guestVar[1], g.place[DurakGame.PLAYER]));
    }

    // ------------------------------------------------------------------ итог
    private static void finishGame(Session s) {
        int winner = s.game.winner;
        GoldenDeck.countGame(s.player);
        s.state = SCENE;
        s.timer = 0;
        s.hold = s.player.position();
        s.holdYaw = s.player.getYRot();
        if (winner == DurakGame.PLAYER) {
            s.kind = K_WIN;
            Achievements.grant(s.player, "drunk_beast");   // «Кто тут главная бухающая тварь?»
        } else if (winner == DurakGame.DEMON) {
            s.kind = K_DEATH;
            Achievements.grant(s.player, "fool");          // «Дурак»
            s.death = 1 + s.random.nextInt(5);
        } else {
            s.kind = K_DRAW;
        }
    }

    private static void tickScene(Session s) {
        switch (s.kind) {
            case K_KICK -> tickKick(s);
            case K_WIN -> {
                if (s.timer == 0) {
                    say(s, s.players == 4 ? (s.game.place[DurakGame.PLAYER] == 1 ? "pfirst" : "psecond") : "dlose", true);
                    giveStake(s, 2);
                    s.demon.setScene(CasinoDemon.SCENE_SULK);
                    sound(s, "entity.wither.hurt", 1.0F, 0.6F);
                }
                if (s.timer == 5 && s.players == 2) guestVerdict(s, "dlose");
                if (s.timer >= 130) end(s);
            }
            case K_DRAW -> {
                if (s.timer == 0) {
                    say(s, s.players == 4 ? "pthird" : "draw", true);
                    giveStake(s, 1);
                }
                if (s.timer == 5 && s.players == 2) guestVerdict(s, "draw");
                if (s.timer >= 100) end(s);
            }
            default -> tickDeath(s);
        }
    }

    // ------------------------------------------------------------------ пинок
    private static void startKick(Session s) {
        s.state = SCENE;
        s.kind = K_KICK;
        s.timer = 0;
        s.hold = s.player.position();
        s.holdYaw = s.player.getYRot();
        s.seat = s.demon.position();
        send(s.player, CasinoMsgPayload.CLOSE, "", 0, 0);
        send(s.player, CasinoMsgPayload.SCENE, "", CasinoMsgPayload.CAM_ORBIT, 0);
        speech(s.player, pick("kick", s.random), 110, URGENT);
    }

    private static void tickKick(Session s) {
        ServerPlayer p = s.player;
        ServerLevel casino = (ServerLevel) s.demon.level();
        if (s.timer < KICK_HIT) {
            // направление на врата (по горизонтали); если игрок почти у врат - просто на юг
            Vec3 toGate = new Vec3(GATE_POINT.x - p.getX(), 0, GATE_POINT.z - p.getZ());
            toGate = toGate.lengthSqr() < 0.25 ? new Vec3(0, 0, 1) : toGate.normalize();
            s.kickDir = toGate;
        }
        Vec3 dir = s.kickDir == null ? new Vec3(0, 0, 1) : s.kickDir;
        if (s.timer == 8) {   // демон возникает позади игрока (со стороны, противоположной вратам)
            Vec3 stand = p.position().subtract(dir.scale(1.4));
            smoke(casino, s.seat.add(0, 1.5, 0), 40);
            s.demon.setPos(stand.x, stand.y, stand.z);
            s.demon.setYRot((float) (Mth.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG));   // лицом к вратам
            s.demon.setMode(CasinoDemon.MODE_KICK);
            smoke(casino, stand.add(0, 1.5, 0), 40);
            sound(s, "entity.enderman.teleport", 1.2F, 0.6F);
        }
        if (s.timer == KICK_HIT) {   // удар: игрок отпущен и летит к вратам
            s.hold = null;
            s.flyFrom = p.position();
            sound(s, "entity.generic.explode", 0.9F, 1.4F);
            sound(s, "entity.player.attack.knockback", 1.5F, 0.6F);
            casino.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1.0, p.getZ(), 1, 0, 0, 0, 0);
        }
        if (s.timer > KICK_HIT && s.timer <= KICK_HIT + KICK_FLIGHT && s.flyFrom != null && p.level() == casino) {
            // летим по дуге строго во врата: скорость на каждый тик считается от точки на траектории
            float u = (s.timer - KICK_HIT) / (float) KICK_FLIGHT;
            Vec3 next = flightPoint(s.flyFrom, u);
            p.setDeltaMovement(next.subtract(p.position()));
            p.hurtMarked = true;
            p.fallDistance = 0.0F;
            if (s.timer % 3 == 0) casino.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.8, p.getZ(), 3, 0.2, 0.2, 0.2, 0.02);
        }
        if (s.timer == KICK_HIT + KICK_FLIGHT - 2) sound(s, "block.portal.travel", 0.6F, 1.5F);
        if (s.timer == KICK_HIT + KICK_FLIGHT) {   // влетел во врата: возвращаем в обычный мир целым и невредимым
            HellTravel.exit(p);
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            p.fallDistance = 0.0F;
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 4, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
            s.flyFrom = null;
        }
        if (s.timer == 60) {
            smoke(casino, s.demon.position().add(0, 1.5, 0), 30);
            s.demon.setPos(s.seat.x, s.seat.y, s.seat.z);
            s.demon.setYRot(0.0F);
            s.demon.setMode(CasinoDemon.MODE_SEATED);
        }
        if (s.timer >= 62) end(s);
    }

    /** Точка траектории полёта: прямая к вратам плюс дуга вверх; в конце игрок точно в проёме. */
    private static Vec3 flightPoint(Vec3 from, float u) {
        float e = u * (2.0F - u);   // стартует быстро, у врат замедляется
        double x = Mth.lerp(e, from.x, GATE_POINT.x);
        double z = Mth.lerp(e, from.z, GATE_POINT.z);
        double y = Mth.lerp(e, from.y, GATE_POINT.y) + 1.6 * Math.sin(Math.PI * Math.min(1.0F, u * 1.1F)) * (1.0F - u * 0.4F);
        return new Vec3(x, y, z);
    }

    // ------------------------------------------------------------------ казни
    private static void tickDeath(Session s) {
        ServerPlayer p = s.player;
        ServerLevel level = p.serverLevel();
        int t = s.timer;
        Vec3 base = s.hold;
        if (t == 0) {
            int cam = s.death == 5 ? CasinoMsgPayload.CAM_FALL : s.death == 1 ? CasinoMsgPayload.CAM_NONE : CasinoMsgPayload.CAM_ORBIT;
            send(p, CasinoMsgPayload.CLOSE, "", 0, 0);
            send(p, CasinoMsgPayload.SCENE, "", cam, s.death);
            say(s, "dwin", true);
            sound(s, "entity.wither.spawn", 0.6F, 1.6F);
        }
        if (t == 5 && s.death != 1) guestVerdict(s, "dwin");   // в сцене с рукой говорит только сам демон
        if (s.death == 1 && t < 45 && base != null && p.position().distanceToSqr(base) > 0.0025) {
            p.connection.teleport(base.x, base.y, base.z, s.holdYaw, p.getXRot());
        }
        if (s.death == 1) {   // рука демона: готовая сцена с отрыванием головы
            if (t == 45) {
                s.demon.setMode(CasinoDemon.MODE_HIDDEN);
                s.hold = null;
                p.connection.teleport(base.x, base.y, base.z, 0.0F, 0.0F);   // смотреть на юг, в открытый зал
                GamblerDemon scene = new GamblerDemon(ModEntities.GAMBLER_DEMON, level);
                scene.begin(p);
                level.addFreshEntity(scene);
            }
            if (t > 45 && (!p.isAlive() || t > 45 + DemonTimeline.END + 20)) end(s);
            return;
        }
        if (s.death == 5) {
            if (t < 30) {   // стоит, пока готовится люк
                level.sendParticles(ParticleTypes.SMOKE, base.x, base.y + 0.1, base.z, 6, 1.2, 0.05, 1.2, 0.01);
            }
            if (t == 30) {
                openFloor(s);
                s.hold = null;
                sound(s, "block.piston.extend", 1.5F, 0.5F);
                sound(s, "entity.generic.explode", 1.0F, 0.6F);
            }
            if (t > 30 && (p.getY() < 38 || t > 100)) {
                DemonScene.kill(p);
                end(s);
            }
            return;
        }
        // остальные казни держат игрока на месте
        double y = base.y + (s.death == 3 ? 2.6 * easeSmooth(25, 80, t) : 0.0);
        p.connection.teleport(base.x, y, base.z, s.holdYaw, p.getXRot());
        p.fallDistance = 0.0F;
        switch (s.death) {
            case 2 -> {   // гигантская карта падает сверху
                if (t == 25) {
                    Vec3 dir = cameraDir(s);
                    SceneProp prop = new SceneProp(ModEntities.SCENE_PROP, level);
                    prop.begin(SceneProp.GIANT_CARD, base.x, base.y, base.z, (float) (Mth.atan2(-dir.z, dir.x) * Mth.RAD_TO_DEG));
                    level.addFreshEntity(prop);
                    sound(s, "block.beacon.power_select", 1.5F, 0.5F);
                }
                if (t > 25 && t < 58 && t % 4 == 0) level.sendParticles(dust(1f, .3f, .8f), base.x, base.y + 4.5, base.z, 14, 0.9, 0.3, 0.9, 0.0);
                if (t == 58) {
                    sound(s, "entity.iron_golem.damage", 1.5F, 0.5F);
                    sound(s, "block.anvil.land", 1.5F, 0.6F);
                    blood(level, base);
                    DemonScene.kill(p);
                }
                if (t >= 110) end(s);
            }
            case 3 -> {   // огненный круг и столбы пламени
                if (t == 10) {
                    SceneProp prop = new SceneProp(ModEntities.SCENE_PROP, level);
                    prop.begin(SceneProp.FIRE_RING, base.x, base.y + 0.05, base.z, 0.0F);
                    level.addFreshEntity(prop);
                    sound(s, "block.respawn_anchor.charge", 1.5F, 0.6F);
                }
                if (t >= 15 && t < 84) {
                    for (int k = 0; k < 3; k++) {
                        double a = t * 0.35 + k * Math.PI * 2 / 3;
                        double r = 2.4 * Math.min(1.0, (t - 15) / 20.0);
                        level.sendParticles(ParticleTypes.FLAME, base.x + Math.cos(a) * r, base.y + 0.1, base.z + Math.sin(a) * r, 3, 0.1, 0.6, 0.1, 0.04);
                        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, base.x + Math.cos(a + 1) * r * 0.6, base.y + 0.1, base.z + Math.sin(a + 1) * r * 0.6, 2, 0.1, 0.4, 0.1, 0.03);
                    }
                    if (t % 6 == 0) sound(s, "block.fire.ambient", 1.4F, 0.7F);
                }
                if (t == 85) {
                    level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, base.x, base.y + 3.2, base.z, 1, 0, 0, 0, 0);
                    level.sendParticles(ParticleTypes.LAVA, base.x, base.y + 3.2, base.z, 40, 0.8, 0.8, 0.8, 0.1);
                    sound(s, "entity.generic.explode", 1.6F, 0.6F);
                    DemonScene.kill(p);
                }
                if (t >= 130) end(s);
            }
            case 4 -> {   // три удара молнии
                if (t == 40 || t == 52 || t == 64) {
                    LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                    if (bolt != null) {
                        bolt.moveTo(base.x, base.y, base.z);
                        bolt.setVisualOnly(true);
                        level.addFreshEntity(bolt);
                    }
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, base.x, base.y + 1.0, base.z, 30, 0.4, 0.8, 0.4, 0.3);
                }
                if (t == 66) {
                    level.sendParticles(ParticleTypes.LAVA, base.x, base.y + 1.0, base.z, 24, 0.4, 0.6, 0.4, 0.1);
                    DemonScene.kill(p);
                }
                if (t >= 110) end(s);
            }
            default -> end(s);
        }
    }

    /** Откуда смотрит камера в начале орбиты (должно совпадать с клиентом: 0.5 рад от направления взгляда). */
    private static Vec3 cameraDir(Session s) {
        Vec3 f = Vec3.directionFromRotation(0.0F, s.holdYaw);
        Vec3 side = new Vec3(f.z, 0, -f.x);
        return f.scale(Math.cos(0.5)).add(side.scale(Math.sin(0.5)));
    }

    private static void openFloor(Session s) {
        ServerLevel level = s.player.serverLevel();
        BlockPos c = s.player.blockPosition();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dz * dz > 10) continue;
                for (int y = 60; y <= 64; y++) {   // пол нового зала толщиной в четыре блока
                    BlockPos pos = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    s.openedPos.add(pos);
                    s.openedState.add(state);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, c.getX() + 0.5, 64.2, c.getZ() + 0.5, 40, 2.0, 0.1, 2.0, 0.05);
    }

    private static void restoreFloor(Session s) {
        ServerLevel level = (ServerLevel) s.player.level();
        for (int i = 0; i < s.openedPos.size(); i++) level.setBlock(s.openedPos.get(i), s.openedState.get(i), 2 | 16);
        s.openedPos.clear();
        s.openedState.clear();
    }

    // ------------------------------------------------------------------ служебное
    private static void tick(Session s) {
        ServerPlayer p = s.player;
        boolean gone = p.isRemoved() || p.level().dimension() != HellTravel.DIM || s.demon.isRemoved();
        if (gone && s.state != SCENE) {
            end(s);
            return;
        }
        if (s.state == PROMPT || s.state == BET) {
            if (++s.timer > 20 * 60 || p.distanceToSqr(s.demon) > 14 * 14) {
                send(p, CasinoMsgPayload.CLOSE, "", 0, 0);
                end(s);
            }
            return;
        }
        boolean holding = s.hold != null && (s.state != SCENE || s.kind != K_DEATH);
        if (holding && p.position().distanceToSqr(s.hold) > 0.0025) {
            p.connection.teleport(s.hold.x, s.hold.y, s.hold.z, s.holdYaw, p.getXRot());
        }
        switch (s.state) {
            case INTRO -> { s.timer++; tickIntro(s); }
            case PLAYING -> {
                if (!p.isAlive()) { end(s); return; }
                tickPlaying(s);
            }
            case SCENE -> {
                if (!p.isAlive() && s.kind != K_DEATH) { end(s); return; }
                tickScene(s);
                s.timer++;
            }
            default -> { }
        }
    }

    private static void end(Session s) {
        SESSIONS.remove(s.player.getUUID());
        restoreFloor(s);
        sendGuestsHome(s);
        if (!s.demon.isRemoved()) {
            if (s.seat != null && s.demon.mode() != CasinoDemon.MODE_SEATED) {
                s.demon.setPos(s.seat.x, s.seat.y, s.seat.z);
                s.demon.setYRot(0.0F);
            }
            s.demon.setMode(CasinoDemon.MODE_SEATED);
            s.demon.setScene(CasinoDemon.SCENE_NONE);
        }
        if (!s.player.hasDisconnected()) {
            send(s.player, CasinoMsgPayload.SCENE_END, "", 0, 0);
            send(s.player, CasinoMsgPayload.CLOSE, "", 0, 0);
        }
        // непоставленные вещи уже у игрока; поставленные при отключении остаются у демона
        if (s.state == PROMPT || s.state == BET) giveStake(s, 1);
    }

    private static float easeSmooth(float a, float b, float t) {
        float u = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return u * u * (3 - 2 * u);
    }

    private static String pick(String cat, Random r) {
        return "casino.simine.say." + cat + "." + (1 + r.nextInt(SAY.get(cat)));
    }

    private static final int CHATTER = 0, IMPORTANT = 1, URGENT = 2;

    private static void speech(ServerPlayer p, String key, int ticks) {
        speech(p, key, ticks, IMPORTANT);
    }

    /** Очередь реплик ведёт клиент (CasinoClient): он знает длину текста, поэтому никто никого не перебивает. */
    private static void speech(ServerPlayer p, String key, int ticks, int priority) {
        send(p, CasinoMsgPayload.SPEECH, key, ticks, priority);
    }

    private static String guestPick(int variant, String cat, Random r) {
        return "casino.simine.guest." + variant + "." + cat + "." + (1 + r.nextInt(GUEST_SAY.get(variant + "." + cat)));
    }

    private static void send(ServerPlayer p, int kind, String text, int a, int b) {
        ServerPlayNetworking.send(p, new CasinoMsgPayload(kind, text, a, b));
    }

    private static void sound(Session s, String id, float volume, float pitch) {
        s.player.serverLevel().playSound(null, s.demon.blockPosition(), Sfx.of(id), SoundSource.HOSTILE, volume, pitch);
    }

    private static ParticleOptions dust(float r, float g, float b) {
        return new DustParticleOptions(new Vector3f(r, g, b), 1.4F);
    }

    private static void smoke(ServerLevel level, Vec3 at, int n) {
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, n, 0.4, 0.8, 0.4, 0.05);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, n, 0.4, 0.8, 0.4, 0.05);
    }

    private static void blood(ServerLevel level, Vec3 at) {
        level.sendParticles(dust(0.55f, 0.0f, 0.02f), at.x, at.y + 1.2, at.z, 70, 0.4, 0.6, 0.4, 0.2);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.2, at.z, 30, 0.5, 0.6, 0.5, 0.4);
    }
}
