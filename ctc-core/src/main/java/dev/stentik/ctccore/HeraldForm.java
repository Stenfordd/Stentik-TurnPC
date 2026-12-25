package dev.stentik.ctccore;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 3.5: the bodies of the Void Herald, Awakened: the duellist, the giant in the ring gate and his two hands. They have no mind
 * of their own, {@link LastFight} moves them. What hits a hand hurts the giant. None of them dies by itself: at the end of its
 * health the fight goes on with the next stage.
 */
public class HeraldForm extends Monster implements GeoEntity {
    public enum Form {
        DUEL("awakened_herald", 2.8f, 7.2f, 2f, List.of("slash1", "slash2", "cast", "fall", "spin", "roar", "stagger", "vanish", "appear")),
        TITAN("herald_titan", 11f, 32f, 5.2f, List.of("gaze", "roar", "right", "left", "death")),
        RIGHT("herald_hand_right", 5.4f, 3f, 4.5f, List.of("hurt", "death")),
        LEFT("herald_hand_left", 5.4f, 3f, 4.5f, List.of("hurt", "death"));

        public final String id;
        public final float width, height, scale;
        final List<String> actions;

        Form(String id, float width, float height, float scale, List<String> actions) {
            this.id = id;
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.actions = actions;
        }

        public boolean hand() {
            return this == RIGHT || this == LEFT;
        }
    }

    public static final Map<Form, Supplier<EntityType<HeraldForm>>> TYPES = new EnumMap<>(Form.class);
    /** The animation it holds while nothing else plays: idle, glide, kneel, bow, raise, rest, wall. */
    private static final EntityDataAccessor<String> HOLD = SynchedEntityData.defineId(HeraldForm.class, EntityDataSerializers.STRING);

    public final Form form;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Only what the fight allows gets through. */
    boolean open;
    float factor = 1, soak = 1, least = 1;
    /** Whose health this one stands for (a hand: the giant). */
    HeraldForm body;
    private Vec3 from, to;
    private int t, ticks;
    private boolean falling;

    public HeraldForm(EntityType<? extends HeraldForm> type, Level level, Form form) {
        super(type, level);
        this.form = form;
        this.noPhysics = true;
        this.xpReward = 0;
        setNoGravity(true);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 1000).add(Attributes.ARMOR, 12).add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(HOLD, "idle");
    }

    public String hold() {
        return entityData.get(HOLD);
    }

    void hold(String what) {
        if (!hold().equals(what)) entityData.set(HOLD, what);
    }

    void act(String what) {
        triggerAnim("action", what);
    }

    // ---------- moving ----------

    /** Glides there in so many ticks; falling = slowly first, then fast. */
    void go(Vec3 there, int ticks, boolean falling) {
        from = position();
        to = there;
        t = 0;
        this.ticks = Math.max(1, ticks);
        this.falling = falling;
    }

    boolean moving() {
        return to != null;
    }

    void put(Vec3 at) {
        to = null;
        teleportTo(at.x, at.y, at.z);
    }

    void face(double yaw) {
        setYRot((float) yaw);
        yBodyRot = yHeadRot = (float) yaw;
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) return;
        if (to != null) {
            double k = ++t / (double) ticks;
            k = falling ? k * k : k * k * (3 - 2 * k);
            Vec3 at = from.lerp(to, Math.min(1, k));
            setPos(at.x, at.y, at.z);
            if (t >= ticks) to = null;
        }
        if (!LastFight.owns(this) && tickCount > 5) discard();   // the fight it belonged to is over
    }

    @Override
    protected float tickHeadTurn(float a, float b) {
        yBodyRot = yHeadRot = getYRot();
        return b;
    }

    @Override
    public void travel(Vec3 v) {
    }

    // ---------- being hit ----------

    /** All of its real health. */
    void health(double real) {
        soak = (float) Math.max(0.01, real / 1000);
        least = 1;
        setHealth(1000);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !open || !(source.getEntity() instanceof net.minecraft.world.entity.player.Player)) return false;
        HeraldForm b = body == null ? this : body;
        if (!LastFight.mayHit(source.getEntity())) return false;
        float before = getHealth();
        boolean hit = super.hurt(source, amount * factor / b.soak);
        if (body != null) {   // a hand
            float lost = before - getHealth();
            super.setHealth(1000);
            if (lost > 0) {
                body.setHealth(body.getHealth() - lost);
                if (tickCount % 4 == 0) act("hurt");
            }
        }
        return hit;
    }

    @Override
    public void setHealth(float health) {
        super.setHealth(level() == null || level().isClientSide ? health : Math.max(least <= 0 ? 1 : least, health));
    }

    /** The fight decides when this one is beaten. */
    boolean beaten() {
        return getHealth() <= least + 0.01f;
    }

    @Override
    public void kill() {
        discard();
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public void knockback(double a, double b, double c) {
    }

    @Override
    public boolean canChangeDimensions(Level a, Level b) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean startRiding(Entity e, boolean force) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return form == Form.DUEL ? SoundEvents.WARDEN_HURT : SoundEvents.NETHERITE_BLOCK_HIT;
    }

    @Override
    protected float getSoundVolume() {
        return form == Form.DUEL ? 0.7f : 1.4f;
    }

    // ---------- drawing ----------

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(form == Form.TITAN ? 30 : 8);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double d) {
        return d < 200 * 200;
    }

    private String anim(String name) {
        return "animation." + form.id + "." + name;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 8, state -> state.setAndContinue(RawAnimation.begin().thenLoop(anim(hold())))));
        AnimationController<HeraldForm> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String a : form.actions)
            action.triggerableAnim(a, a.equals("death") || a.equals("vanish") ? RawAnimation.begin().thenPlayAndHold(anim(a)) : RawAnimation.begin().thenPlay(anim(a)));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
