package com.example.simine;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Демон азарта. Сама сущность стоит на месте, "шаги" к игроку считаются по возрасту
 * (distanceAt), поэтому движение на клиенте идеально плавное.
 */
public class GamblerDemon extends Entity {

    // расписание сцены в тиках
    public static final int APPEAR_END = 40;
    public static final int WALK_START = 160;
    public static final int WALK_END = 220;
    public static final int GRAB_END = 250;
    public static final int TEAR = 285;
    public static final int KILL = 325;
    public static final int END = 370;
    public static final int STEP = 15;

    public static final float FAR = 4.5F;
    public static final float NEAR = 1.1F;
    public static final int PHRASES = 6;

    private static final EntityDataAccessor<Integer> TARGET =
            SynchedEntityData.defineId(GamblerDemon.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHRASE =
            SynchedEntityData.defineId(GamblerDemon.class, EntityDataSerializers.INT);

    /** Клиентский тик (частицы и регистрация сцены), назначается в клиентской части. */
    public static java.util.function.Consumer<GamblerDemon> clientTicker = demon -> { };

    private UUID victim;
    private Vec3 anchor;
    private float anchorYaw;
    private float anchorPitch;

    public GamblerDemon(EntityType<? extends GamblerDemon> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /** Ставит демона перед игроком и запоминает, где игрок должен стоять. */
    public void begin(ServerPlayer player) {
        this.victim = player.getUUID();
        this.anchor = player.position();
        this.anchorYaw = player.getYRot();
        this.anchorPitch = player.getXRot();
        Vec3 forward = Vec3.directionFromRotation(0.0F, anchorYaw);
        this.moveTo(anchor.x + forward.x * FAR, anchor.y, anchor.z + forward.z * FAR, anchorYaw + 180.0F, 0.0F);
        this.entityData.set(TARGET, player.getId());
        this.entityData.set(PHRASE, this.random.nextInt(PHRASES));
    }

    public int targetId() { return this.entityData.get(TARGET); }
    public int phrase() { return this.entityData.get(PHRASE); }

    /** Расстояние от демона до жертвы. */
    public static float distanceAt(float age) {
        float u = Mth.clamp((age - WALK_START) / (WALK_END - WALK_START), 0.0F, 1.0F);
        // четыре тяжёлых шага: рывок - пауза
        float steps = u * 4.0F;
        float whole = Mth.floor(steps);
        float part = steps - whole;
        float eased = (whole + part * part * (3.0F - 2.0F * part)) / 4.0F;
        return Mth.lerp(eased, FAR, NEAR);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTicker.accept(this);
            return;
        }
        ServerPlayer player = victim == null ? null
                : ((ServerLevel) level()).getServer().getPlayerList().getPlayer(victim);
        if (tickCount > END || player == null || (tickCount < KILL && (player.level() != level() || !player.isAlive()))) {
            discard();
            return;
        }

        if (tickCount < KILL) { // игрок не может двигаться
            if (player.position().distanceToSqr(anchor) > 0.01) {
                player.connection.teleport(anchor.x, anchor.y, anchor.z, anchorYaw, anchorPitch);
            }
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
        }

        if (tickCount == 2) {
            sound("block.portal.trigger", 0.5F, 0.6F);
            sound("entity.warden.emerge", 0.9F, 1.3F);
        }
        if (tickCount == APPEAR_END + 5) sound("entity.wither.ambient", 0.6F, 0.5F);
        if (tickCount > WALK_START && tickCount <= WALK_END && (tickCount - WALK_START) % STEP == 0) {
            sound("entity.warden.step", 1.4F, 0.7F);
        }
        if (tickCount >= WALK_END && tickCount < TEAR && tickCount % 16 == 0) sound("entity.warden.heartbeat", 2.0F, 1.0F);
        if (tickCount == GRAB_END) sound("entity.ravager.roar", 0.8F, 0.6F);
        if (tickCount == TEAR) {
            sound("block.bone_block.break", 1.5F, 0.6F);
            sound("entity.slime.squish", 1.5F, 0.5F);
            sound("entity.player.attack.crit", 1.5F, 0.6F);
            sound("entity.lightning_bolt.thunder", 0.5F, 1.4F);
        }
        if (tickCount == KILL) {
            DemonScene.kill(player);
        }
    }

    private void sound(String id, float volume, float pitch) {
        level().playSound(null, blockPosition(), Sfx.of(id), SoundSource.HOSTILE, volume, pitch);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(TARGET, -1);
        builder.define(PHRASE, 0);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
