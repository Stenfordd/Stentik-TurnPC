package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** 3.3: the cutting head of a Tunnel Bore, as wide and high as its tunnel. Only something to look at (and to keep away from); never saved. */
public class BoreHead extends Entity {
    private static final EntityDataAccessor<Integer> SIZE = SynchedEntityData.defineId(BoreHead.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(BoreHead.class, EntityDataSerializers.FLOAT);
    /** How many blocks the head has left its machine behind: that long are the two supply lines. */
    private static final EntityDataAccessor<Integer> LINE = SynchedEntityData.defineId(BoreHead.class, EntityDataSerializers.INT);
    private BlockPos bore = BlockPos.ZERO;
    /** Client: how far the wheels have turned. */
    public float angle, lastAngle;
    private double tx, ty, tz;
    private int steps;

    public BoreHead(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
    }

    public void setup(BlockPos bore, int w, int h, Direction dir) {
        this.bore = bore;
        entityData.set(SIZE, w | h << 8);
        setYRot(dir.toYRot());
    }

    /** 3.5: in a curve or a hall every slice has its own width. */
    public void size(int w, int h) {
        if (entityData.get(SIZE) != (w | h << 8)) entityData.set(SIZE, w | h << 8);
    }

    public void turning(float rpm) {
        if (Math.abs(entityData.get(SPEED) - rpm) > 0.5f) entityData.set(SPEED, rpm);
    }

    public void line(int blocks) {
        if (entityData.get(LINE) != blocks) entityData.set(LINE, blocks);
    }

    public int line() {
        return entityData.get(LINE);
    }

    public int wide() {
        return Math.max(1, entityData.get(SIZE) & 255);
    }

    public int high() {
        return Math.max(1, entityData.get(SIZE) >> 8 & 255);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(SIZE, 5 | 5 << 8);
        b.define(SPEED, 0f);
        b.define(LINE, 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            lastAngle = angle;
            angle += Math.min(14, Math.abs(entityData.get(SPEED)) * 0.09f);
            if (steps > 0) {
                setPos(getX() + (tx - getX()) / steps, getY() + (ty - getY()) / steps, getZ() + (tz - getZ()) / steps);
                steps--;
            }
            return;
        }
        if (tickCount % 20 == 0 && !(level().isLoaded(bore) && level().getBlockEntity(bore) instanceof TunnelBore.BE be && be.running)) {
            discard();
            return;
        }
        if (entityData.get(SPEED) == 0 || tickCount % 10 != 0) return;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, blades())) e.hurt(level().damageSources().generic(), 4);
    }

    /** The space right in front of the wheels. */
    private AABB blades() {
        Direction d = Direction.fromYRot(getYRot());
        double w = wide() / 2.0 - 0.6;
        return new AABB(getX() - (d.getStepX() == 0 ? w : 0), getY() + 0.4, getZ() - (d.getStepZ() == 0 ? w : 0), getX() + (d.getStepX() == 0 ? w : 0), getY() + high() - 0.4,
                getZ() + (d.getStepZ() == 0 ? w : 0)).expandTowards(d.getStepX() * 1.2, 0, d.getStepZ() * 1.2);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int n) {
        tx = x;
        ty = y;
        tz = z;
        steps = Math.max(3, n);
        setYRot(yRot);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 160 * 160;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(1, 1);
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
