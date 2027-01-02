package com.example.simine.level32;

import com.example.simine.Sfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Белль не выходит к первому встречному. Сначала четыре испытания: выслушать пятерых висельников,
 * поймать пять огоньков, не спутав их с ложными, повторить перезвон четырёх огней и простоять в круге,
 * глядя на луну и не оборачиваясь.
 */
final class Trials {

    private static final int START = 240;        // после катсцены прибытия
    private static final int GAZE = 60;
    private static final int MOON_TIME = 300;
    private static final int[] ROUNDS = {3, 5, 7};          // длина перезвона в каждом круге
    private static final double APART = 8.0;                // висельники должны быть далеко друг от друга
    private static final float[][] COLORS = {{0.9F, 0.2F, 0.2F}, {0.2F, 0.9F, 0.4F}, {0.3F, 0.5F, 1.0F}, {1.0F, 0.85F, 0.2F}};
    private static final float[] PITCHES = {0.6F, 0.8F, 1.0F, 1.25F};
    private static final String[] NAMES = {"алый", "зелёный", "синий", "золотой"};

    private static final String[] MEMORIES = {
            "«Она носила оранжевое, когда её сердце ещё стучало...»",
            "«Она любила танцевать под перезвон, пока часы не порвались...»",
            "«Королевой она стала не по своей воле. Кто-то должен был хранить полночь...»",
            "«Её имя - Белль. Шумных гостей она не слышит...»",
            "«То, что от неё осталось, бродит синими огоньками. Рыжие - обман. И не беги: они боятся шагов»"};

    private final ServerBossEvent bar = new ServerBossEvent(Component.empty(),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private final Set<BlockPos> heard = new HashSet<>();
    private BlockPos gazing;
    private int gaze;
    private Vec3 wisp;
    private int caught;
    private Vec3 circle;
    private int moon;
    private final Vec3[] fakes = new Vec3[2];
    private Vec3 bells;                 // середина перезвона
    private int[] melody;
    private int round;
    private int playing;                // тик показа мелодии; -1 - очередь игрока
    private int next;                   // какую ноту ждём
    private int standing = -1;          // в каком огне игрок стоит сейчас
    private int stage;      // 0 - память, 1 - тишина, 2 - перезвон, 3 - полночь, 4 - пройдено

    boolean done() { return stage >= 4; }

    void skip() {
        stage = 4;
        close();
    }

    void close() {
        bar.removeAllPlayers();
    }

    void tick(ServerLevel level, ServerPlayer player, int ticks) {
        if (done() || ticks < START) return;
        if (ticks == START) {
            say(player, "§5Та, что ведёт к Королеве, зовётся Белль. Она не выйдет к незнакомцу.");
            say(player, "§7I. Выслушай пятерых висельников. Не отводи взгляд, пока они говорят.");
        }
        if (!bar.getPlayers().contains(player)) bar.addPlayer(player);
        switch (stage) {
            case 0 -> memory(level, player);
            case 1 -> silence(level, player);
            case 2 -> chime(level, player);
            case 3 -> midnight(level, player);
            default -> { }
        }
    }

    private static void say(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), false);
    }

    private static void hint(ServerPlayer player, String text) {
        player.displayClientMessage(Component.literal(text), true);
    }

    private void show(String name, float progress) {
        bar.setName(Component.literal(name));
        bar.setProgress(Math.max(0, Math.min(1, progress)));
    }

    private static void ding(ServerPlayer player, String id, float pitch) {
        player.playNotifySound(Sfx.of(id), SoundSource.AMBIENT, 1.0F, pitch);
    }

    private void memory(ServerLevel level, ServerPlayer player) {
        int all = MEMORIES.length;
        show("I. Память мёртвых: " + heard.size() + "/" + all, (heard.size() + gaze / (float) GAZE) / all);
        HitResult hit = player.pick(20.0, 1.0F, false);
        BlockPos at = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                && level.getBlockState(block.getBlockPos()).is(Level32.SKELETON) ? block.getBlockPos() : null;
        if (at == null || heard.contains(at)) {
            gaze = 0;      // отвёл взгляд - рассказ начинается заново
            return;
        }
        for (BlockPos other : heard) {
            if (other.distSqr(at) < APART * APART) {
                if (player.tickCount % 20 == 0) hint(player, "§7Этот помнит то же, что и сосед. Ищи дальше.");
                gaze = 0;
                return;
            }
        }
        if (!at.equals(gazing)) {
            gazing = at.immutable();
            gaze = 0;
        }
        if (++gaze % 4 == 0) {
            level.sendParticles(player, ParticleTypes.SOUL, true, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5,
                    3, 0.3, 0.4, 0.3, 0.02);
        }
        if (gaze < GAZE) return;
        gaze = 0;
        heard.add(at.immutable());
        say(player, "§7" + MEMORIES[heard.size() - 1]);
        ding(player, "entity.skeleton.ambient", 0.6F);
        if (heard.size() >= all) {
            stage = 1;
            say(player, "§7II. Поймай пять синих огоньков, подкрадываясь. Рыжих не касайся.");
        }
    }

    private void silence(ServerLevel level, ServerPlayer player) {
        if (wisp == null) {
            wisp = around(player, 16);
            for (int i = 0; i < fakes.length; i++) fakes[i] = around(player, 10);
        }
        show("II. Тишина: " + caught + "/5", caught / 5.0F);
        double distance = flat(wisp, player.position());
        if (distance > 40) {
            wisp = null;
            return;
        }
        if (distance < 9 && !player.isShiftKeyDown()) {
            wisp = around(player, 16);
            caught = Math.max(0, caught - 1);
            hint(player, "§bОгонёк испугался шагов. Один из пойманных улетел вместе с ним.");
            ding(player, "entity.allay.hurt", 0.6F);
            return;
        }
        double a = player.tickCount * 0.04;
        wisp = wisp.add(Math.cos(a) * 0.07, 0, Math.sin(a) * 0.07);
        if (player.tickCount % 2 == 0) {
            glimmer(level, player, wisp, ParticleTypes.SOUL_FIRE_FLAME);
            for (Vec3 fake : fakes) glimmer(level, player, fake, ParticleTypes.FLAME);
        }
        if (player.tickCount % 50 == 0) {
            level.playSound(null, BlockPos.containing(wisp), Sfx.of("block.amethyst_block.chime"), SoundSource.AMBIENT, 2.0F, 0.6F);
        }
        for (int i = 0; i < fakes.length; i++) {
            fakes[i] = fakes[i].add(Math.cos(a + i * 3) * 0.06, 0, Math.sin(a + i * 3) * 0.06);
            if (flat(fakes[i], player.position()) > 1.6) continue;
            caught = Math.max(0, caught - 2);
            hint(player, "§cОбман! Двое пойманных разлетелись.");
            ding(player, "entity.witch.celebrate", 0.7F);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            wisp = null;
            return;
        }
        if (distance < 1.5) {
            caught++;
            ding(player, "entity.allay.item_taken", 0.7F);
            level.sendParticles(ParticleTypes.SOUL, wisp.x, wisp.y, wisp.z, 40, 0.3, 0.3, 0.3, 0.06);
            wisp = null;
            if (caught >= 5) {
                stage = 2;
                say(player, "§7III. Запомни перезвон и обойди огни в том же порядке.");
            }
        }
    }

    private static void glimmer(ServerLevel level, ServerPlayer player, Vec3 at, SimpleParticleType flame) {
        double bob = Math.sin(player.tickCount * 0.15) * 0.25;
        level.sendParticles(player, flame, true, at.x, at.y + bob, at.z, 4, 0.12, 0.12, 0.12, 0.005);
    }

    private static double flat(Vec3 a, Vec3 b) {
        return a.subtract(b).multiply(1, 0, 1).length();
    }

    private Vec3 light(int i) {
        return bells.add(i == 1 ? 6 : i == 3 ? -6 : 0, 0, i == 0 ? -6 : i == 2 ? 6 : 0);
    }

    private void chime(ServerLevel level, ServerPlayer player) {
        if (bells == null || flat(bells, player.position()) > 24) {
            bells = new Vec3(player.getX(), Level32.GROUND, player.getZ());
            clearGround(level, BlockPos.containing(bells));
            round = 0;
            compose(player);
        }
        show("III. Перезвон: круг " + (round + 1) + "/" + ROUNDS.length,
                (round + next / (float) melody.length) / ROUNDS.length);
        int lit = -1;
        if (playing >= 0) {      // огни вспыхивают по очереди
            int step = (playing - 40) / 16;
            if (playing >= 40 && step < melody.length && (playing - 40) % 16 < 11) {
                lit = melody[step];
                if ((playing - 40) % 16 == 0) ring(level, player, lit);
            }
            if (step >= melody.length) {
                playing = -1;
                standing = -1;
                hint(player, "§6Твоя очередь.");
            } else {
                playing++;
            }
        }
        if (player.tickCount % 3 == 0) {
            for (int i = 0; i < 4; i++) {
                Vec3 at = light(i);
                float[] c = COLORS[i];
                DustParticleOptions dust = new DustParticleOptions(new Vector3f(c[0], c[1], c[2]), i == lit ? 2.5F : 1.0F);
                level.sendParticles(player, dust, true, at.x, at.y + (i == lit ? 1.5 : 0.4), at.z,
                        i == lit ? 40 : 5, 0.35, i == lit ? 1.4 : 0.3, 0.35, 0);
            }
        }
        if (playing >= 0) return;
        int in = -1;
        for (int i = 0; i < 4; i++) if (flat(light(i), player.position()) < 1.5) in = i;
        if (in == standing) return;
        standing = in;
        if (in < 0) return;
        ring(level, player, in);
        if (in != melody[next]) {
            hint(player, "§4Фальшь. Всё сначала.");
            ding(player, "entity.wither.hurt", 0.6F);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            round = 0;
            compose(player);
        } else if (++next >= melody.length) {
            ding(player, "block.bell.resonate", 1.2F);
            if (++round >= ROUNDS.length) {
                stage = 3;
                say(player, "§7IV. Встань в круг, смотри на луну и не оборачивайся, что бы ты ни услышал.");
            } else {
                compose(player);
            }
        }
    }

    /** Новая мелодия: один и тот же огонь дважды подряд не звучит. */
    private void compose(ServerPlayer player) {
        melody = new int[ROUNDS[round]];
        for (int i = 0; i < melody.length; i++) {
            melody[i] = i == 0 ? player.getRandom().nextInt(4) : (melody[i - 1] + 1 + player.getRandom().nextInt(3)) % 4;
        }
        next = 0;
        playing = 0;
    }

    private void ring(ServerLevel level, ServerPlayer player, int i) {
        ding(player, "block.note_block.bell", PITCHES[i]);
        hint(player, "§f♪ " + NAMES[i]);
    }

    private static void clearGround(ServerLevel level, BlockPos c) {
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-8, 0, -8), c.offset(8, 4, 8))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(BlockTags.PLANKS)
                    || state.is(Blocks.DARK_OAK_WOOD)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    private static Vec3 around(ServerPlayer player, double radius) {
        double a = player.getRandom().nextDouble() * Math.PI * 2;
        return new Vec3(player.getX() + Math.cos(a) * radius, Level32.GROUND + 1.0, player.getZ() + Math.sin(a) * radius);
    }

    private void midnight(ServerLevel level, ServerPlayer player) {
        if (circle == null || circle.distanceTo(player.position()) > 40) {
            circle = around(player, 7).multiply(1, 0, 1).add(0, Level32.GROUND, 0);
            clearSky(level, circle);
        }
        show("IV. Полночь: не оборачивайся", moon / (float) MOON_TIME);
        if (player.tickCount % 3 == 0) {
            for (int i = 0; i < 10; i++) {
                double a = player.tickCount * 0.04 + i * Math.PI / 5;
                level.sendParticles(player, ParticleTypes.SOUL_FIRE_FLAME, true, circle.x + Math.cos(a) * 1.8,
                        circle.y + 0.1, circle.z + Math.sin(a) * 1.8, 1, 0, 0, 0, 0);
            }
        }
        boolean stands = player.position().multiply(1, 0, 1).distanceTo(circle.multiply(1, 0, 1)) < 1.8;
        boolean looks = player.getViewVector(1.0F).dot(Level32.MOON) > 0.96;
        if (!stands || !looks) {
            if (moon > 40 && stands && player.tickCount % 20 == 0) hint(player, "§5Ты отвёл взгляд...");
            moon = 0;      // всё сначала
            return;
        }
        moon++;
        if (moon == 40) scare(level, player, "entity.skeleton.step", 0.5F, "§7«Эй... у тебя за спиной...»");
        if (moon == 100) scare(level, player, "entity.zombie.break_wooden_door", 0.6F, "§7«Оглянись. Быстрее!»");
        if (moon == 160) scare(level, player, "entity.creeper.primed", 0.8F, "§c«Ш-ш-ш...»");
        if (moon == 210) scare(level, player, "entity.warden.roar", 0.6F, "§4«ОНО УЖЕ ЗДЕСЬ»");
        if (moon == 260) scare(level, player, "entity.player.hurt", 0.8F, "§7«Это я, Белль! Помоги мне!»");
        if (moon >= MOON_TIME) {
            stage = 4;
            close();
            say(player, "§6Ты не обернулся. Где-то рядом зашуршало оранжевое платье...");
            ding(player, "block.bell.resonate", 0.8F);
        }
    }

    /** Звук раздаётся за спиной - там, куда нельзя смотреть. */
    private static void scare(ServerLevel level, ServerPlayer player, String id, float pitch, String text) {
        Vec3 behind = player.position().subtract(Level32.MOON.multiply(1, 0, 1).normalize().scale(3));
        level.playSound(null, BlockPos.containing(behind), Sfx.of(id), SoundSource.HOSTILE, 1.5F, pitch);
        level.sendParticles(player, ParticleTypes.LARGE_SMOKE, true, behind.x, behind.y + 1, behind.z, 30, 0.3, 0.8, 0.3, 0.01);
        hint(player, text);
    }

    /** Прорубаем в кронах окно, чтобы из круга было видно луну. */
    private static void clearSky(ServerLevel level, Vec3 from) {
        Vec3 eye = from.add(0, 1.6, 0);
        for (int d = 0; d < 28; d += 1) {
            BlockPos c = BlockPos.containing(eye.add(Level32.MOON.scale(d)));
            for (BlockPos pos : BlockPos.betweenClosed(c.offset(-2, -1, -2), c.offset(2, 2, 2))) {
                BlockState state = level.getBlockState(pos);
                if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Level32.SKELETON)
                        || state.is(Blocks.CHAIN)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
