package com.example.simine.bones;

import com.example.simine.Sfx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Одна кость: ждёт своей очереди, падает из расщелины, а потом лежит и держит коллизию. */
public class GodBoneEntity extends Entity {

    public static final int FALL = 36;

    private static final EntityDataAccessor<Integer> KIND = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DELAY = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> BORN = data(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> YAW = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TILT = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FROM_X = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FROM_Y = data(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FROM_Z = data(EntityDataSerializers.FLOAT);

    private static <T> EntityDataAccessor<T> data(net.minecraft.network.syncher.EntityDataSerializer<T> serializer) {
        return SynchedEntityData.defineId(GodBoneEntity.class, serializer);
    }

    private final List<BlockPos> cells = new ArrayList<>();
    private int epoch;
    private boolean placed;
    private boolean landedOnClient;

    public GodBoneEntity(EntityType<? extends GodBoneEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
    }

    /** from - откуда кость летит, относительно места, где она ляжет. */
    void begin(int kind, int delay, float yaw, float tilt, Vec3 from, int epoch) {
        entityData.set(KIND, kind);
        entityData.set(DELAY, delay);
        entityData.set(BORN, level().getGameTime());
        entityData.set(YAW, yaw);
        entityData.set(TILT, tilt);
        entityData.set(FROM_X, (float) from.x);
        entityData.set(FROM_Y, (float) from.y);
        entityData.set(FROM_Z, (float) from.z);
        this.epoch = epoch;
    }

    public int kind() { return entityData.get(KIND); }
    public float yaw() { return entityData.get(YAW); }
    public float tilt() { return entityData.get(TILT); }

    /** Тики с начала падения; меньше нуля - кость ещё не показалась из расщелины. */
    public float fallAge(float partial) {
        return (float) (level().getGameTime() - entityData.get(BORN)) + partial - entityData.get(DELAY);
    }

    /** Где кость сейчас относительно места приземления. */
    public Vec3 offset(float age) {
        float p = Math.max(0.0F, Math.min(1.0F, age / FALL));
        float side = (1.0F - p) * (1.0F - p);
        double bounce = age > FALL && age < FALL + 8 ? Math.sin(Math.PI * (age - FALL) / 8.0F) * 0.45 : 0;
        return new Vec3(entityData.get(FROM_X) * side, entityData.get(FROM_Y) * (1.0F - p * p) + bounce,
                entityData.get(FROM_Z) * side);
    }

    @Override
    public void tick() {
        super.tick();
        float age = fallAge(0.0F);
        if (level().isClientSide) {
            effects(age);
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (epoch < GodBones.epoch(level)) {   // нажали «Убрать кости»
            discard();
            return;
        }
        if (!placed && age >= FALL) place(level);
    }

    private void effects(float age) {
        if (age < 0) return;
        Vec3 at = position().add(offset(age));
        if (age < FALL) {
            for (int i = 0; i < 6; i++) {
                level().addParticle(i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.DRAGON_BREATH, true,
                        at.x + random.nextGaussian() * 2.0, at.y + random.nextDouble() * 2.0,
                        at.z + random.nextGaussian() * 2.0, 0, 0.05, 0);
            }
        } else if (!landedOnClient) {
            landedOnClient = true;
            if (age > FALL + 6) return;   // кость уже давно лежит
            for (int i = 0; i < 90; i++) {
                double a = random.nextDouble() * Math.PI * 2, speed = 0.08 + random.nextDouble() * 0.25;
                level().addParticle(i % 3 == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE, true,
                        getX() + Math.cos(a) * 3, getY() + 0.3, getZ() + Math.sin(a) * 3,
                        Math.cos(a) * speed, 0.02, Math.sin(a) * speed);
            }
            level().addParticle(ParticleTypes.EXPLOSION_EMITTER, true, getX(), getY() + 1, getZ(), 0, 0, 0);
        }
    }

    /** Заполняет форму лежащей кости невидимыми блоками. Местность не ломается: занимается только пустота. */
    private void place(ServerLevel level) {
        placed = true;
        List<BoneShape.Part> parts = BoneShape.placed(kind(), yaw(), tilt());
        AABB box = new AABB(position(), position());
        for (BoneShape.Part p : parts) {
            box = box.minmax(new AABB(position().add(p.a()), position().add(p.a())).inflate(p.ra()));
            box = box.minmax(new AABB(position().add(p.b()), position().add(p.b())).inflate(p.rb()));
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x <= box.maxX; x++) {
            for (int z = (int) Math.floor(box.minZ); z <= box.maxZ; z++) {
                for (int y = (int) Math.floor(box.minY); y <= box.maxY; y++) {
                    int layers = layers(parts, x, y, z);
                    if (layers == 0 || level.isOutsideBuildHeight(y)) continue;
                    pos.set(x, y, z);
                    BlockState old = level.getBlockState(pos);
                    boolean ours = old.is(GodBones.BLOCK);
                    if (ours && old.getValue(BoneCollisionBlock.LAYERS) >= layers) continue;
                    if (!ours && !(old.canBeReplaced() && old.getFluidState().isEmpty())) continue;
                    level.setBlock(pos, GodBones.BLOCK.defaultBlockState().setValue(BoneCollisionBlock.LAYERS, layers), 3);
                    cells.add(pos.immutable());
                }
            }
        }
        // кто оказался внутри кости - поднимаем на неё
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box)) {
            if (level.noCollision(living)) continue;
            for (double up = 0.5; up <= 14; up += 0.5) {
                if (level.noCollision(living, living.getBoundingBox().move(0, up, 0))) {
                    living.teleportTo(living.getX(), living.getY() + up, living.getZ());
                    break;
                }
            }
        }
        level.playSound(null, getX(), getY(), getZ(), Sfx.of("entity.generic.explode"), SoundSource.AMBIENT, 4.0F, 0.5F);
        level.playSound(null, getX(), getY(), getZ(), Sfx.of("block.bone_block.break"), SoundSource.AMBIENT, 4.0F, 0.5F);
    }

    private static int layers(List<BoneShape.Part> parts, int x, int y, int z, Vec3 origin) {
        for (int layer = 8; layer >= 1; layer--) {
            double py = y + (layer - 0.5) / 8.0 - origin.y;
            for (double sx = 0.25; sx < 1; sx += 0.5) {
                for (double sz = 0.25; sz < 1; sz += 0.5) {
                    if (BoneShape.contains(parts, x + sx - origin.x, py, z + sz - origin.z)) return layer;
                }
            }
        }
        return 0;
    }

    private int layers(List<BoneShape.Part> parts, int x, int y, int z) {
        return layers(parts, x, y, z, position());
    }

    /** Кость уничтожена (кнопкой или /kill) - убираем и её невидимые блоки. */
    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) {
            for (BlockPos pos : cells) {
                if (level().getBlockState(pos).is(GodBones.BLOCK)) level().removeBlock(pos, false);
            }
            cells.clear();
        }
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0 * 256.0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, 0);
        builder.define(DELAY, 0);
        builder.define(BORN, 0L);
        builder.define(YAW, 0.0F);
        builder.define(TILT, 0.0F);
        builder.define(FROM_X, 0.0F);
        builder.define(FROM_Y, 0.0F);
        builder.define(FROM_Z, 0.0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(KIND, tag.getInt("kind"));
        entityData.set(DELAY, tag.getInt("delay"));
        entityData.set(BORN, tag.getLong("born"));
        entityData.set(YAW, tag.getFloat("yaw"));
        entityData.set(TILT, tag.getFloat("tilt"));
        entityData.set(FROM_X, tag.getFloat("fromX"));
        entityData.set(FROM_Y, tag.getFloat("fromY"));
        entityData.set(FROM_Z, tag.getFloat("fromZ"));
        epoch = tag.getInt("epoch");
        placed = tag.getBoolean("placed");
        cells.clear();
        for (long cell : tag.getLongArray("cells")) cells.add(BlockPos.of(cell));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("kind", kind());
        tag.putInt("delay", entityData.get(DELAY));
        tag.putLong("born", entityData.get(BORN));
        tag.putFloat("yaw", yaw());
        tag.putFloat("tilt", tilt());
        tag.putFloat("fromX", entityData.get(FROM_X));
        tag.putFloat("fromY", entityData.get(FROM_Y));
        tag.putFloat("fromZ", entityData.get(FROM_Z));
        tag.putInt("epoch", epoch);
        tag.putBoolean("placed", placed);
        tag.putLongArray("cells", cells.stream().mapToLong(BlockPos::asLong).toArray());
    }
}
