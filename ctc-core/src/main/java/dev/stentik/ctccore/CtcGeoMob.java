package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 2.8 Phase 2 GeckoLib mobs: the Siege Warden (drill champion / Push Your Luck boss), Drill Breaker and Rift Disruptor
 * (drill waves) and the four planet minibosses. One class, the {@link Kind} says how each one fights.
 * Every kind plays idle / walk / attack_melee / attack_special / death from animations/entity/&lt;id&gt;.animation.json.
 */
public class CtcGeoMob extends Monster implements GeoEntity {
    public enum Kind {
        SIEGE_WARDEN("siege_warden", 260, 14, 0.22, 12, 1.0, 1.6f, 3.2f, true),
        DRILL_BREAKER("drill_breaker", 40, 6, 0.26, 4, 0.4, 0.9f, 2.2f, false),
        RIFT_DISRUPTOR("rift_disruptor", 30, 4, 0.27, 2, 0.0, 0.8f, 2.2f, false),
        LUNAR_SENTINEL("lunar_sentinel", 180, 10, 0.25, 8, 0.8, 1.0f, 2.8f, true),
        MARTIAN_WARDEN("martian_warden", 200, 11, 0.24, 10, 0.8, 1.2f, 2.8f, true),
        VENUSIAN_ORACLE("venusian_oracle", 160, 6, 0.24, 6, 0.6, 1.0f, 2.6f, true),
        SOLAR_HERALD("solar_herald", 170, 10, 0.28, 8, 0.6, 1.0f, 2.6f, true);

        public final String id;
        final double hp, damage, speed, armor, knockback;
        public final float width, height;
        final boolean boss;

        Kind(String id, double hp, double damage, double speed, double armor, double knockback, float width, float height, boolean boss) {
            this.id = id;
            this.hp = hp;
            this.damage = damage;
            this.speed = speed;
            this.armor = armor;
            this.knockback = knockback;
            this.width = width;
            this.height = height;
            this.boss = boss;
        }

        public AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ATTACK_DAMAGE, damage)
                    .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor).add(Attributes.KNOCKBACK_RESISTANCE, knockback)
                    .add(Attributes.FOLLOW_RANGE, 40);
        }

        String title() {
            String[] w = id.split("_");
            return Character.toUpperCase(w[0].charAt(0)) + w[0].substring(1) + " " + Character.toUpperCase(w[1].charAt(0)) + w[1].substring(1);
        }
    }

    public final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar;
    private int special = 100, vent, wellTicks, chargeTicks, beamTicks, bucklerTicks, hitsTaken, markTicks;
    private Vec3[] marks = new Vec3[0];

    public CtcGeoMob(EntityType<? extends CtcGeoMob> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.boss ? 60 : 8;
        this.bar = kind.boss ? new ServerBossEvent(Component.literal(kind.title()).withStyle(ChatFormatting.GOLD), BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.NOTCHED_10) : null;
        if (kind == Kind.VENUSIAN_ORACLE) setNoGravity(true);
    }

    // ---------- animation ----------

    private String anim(String name) {
        return "animation." + kind.id + "." + name;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop(anim("idle")), walk = RawAnimation.begin().thenLoop(anim("walk"));
        RawAnimation death = RawAnimation.begin().thenPlayAndHold(anim("death"));
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            if (isDeadOrDying()) return state.setAndContinue(death);
            return state.setAndContinue(state.isMoving() ? walk : idle);
        }));
        controllers.add(new AnimationController<CtcGeoMob>(this, "action", 2, state -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("melee", RawAnimation.begin().thenPlay(anim("attack_melee")))
                .triggerableAnim("special", RawAnimation.begin().thenPlay(anim("attack_special"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** The special animation (the drill calls it when a Drill Breaker bores into the machine). */
    public void playSpecial() {
        triggerAnim("action", "special");
    }

    // ---------- goals ----------

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind == Kind.RIFT_DISRUPTOR || kind == Kind.VENUSIAN_ORACLE) goalSelector.addGoal(2, new KeepDistance(this));
        else goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Ranged kinds keep 10-20 blocks to their target. */
    static class KeepDistance extends Goal {
        final CtcGeoMob mob;

        KeepDistance(CtcGeoMob mob) {
            this.mob = mob;
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void tick() {
            LivingEntity t = mob.getTarget();
            if (t == null) return;
            mob.getLookControl().setLookAt(t, 30, 30);
            double d = mob.distanceTo(t);
            if (d < 10) {
                Vec3 away = mob.position().subtract(t.position()).normalize().scale(6).add(mob.position());
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
            } else if (d > 20 || !mob.hasLineOfSight(t)) mob.getNavigation().moveTo(t, 1.0);
            else mob.getNavigation().stop();
        }
    }

    // ---------- fighting ----------

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        triggerAnim("action", "melee");
        if (hit && target instanceof LivingEntity l) {
            switch (kind) {
                case LUNAR_SENTINEL -> l.push(0, 0.8, 0);   // low-gravity juggle
                case MARTIAN_WARDEN -> {
                    l.igniteForSeconds(4);
                    l.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
                }
                case SOLAR_HERALD -> {
                    l.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
                    l.getPersistentData().putLong("ctcFlareMark", level().getGameTime() + 120);
                }
                case SIEGE_WARDEN -> l.push(getLookAngle().x * 1.4, 0.4, getLookAngle().z * 1.4);
                default -> { }
            }
            target.hurtMarked = true;
        }
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity src = source.getDirectEntity();
        boolean ranged = src != null && src != source.getEntity();
        // Siege Warden: the tower shield stops shots from the front
        if (kind == Kind.SIEGE_WARDEN && ranged && special < specialCooldown() - 40) {
            Vec3 to = src.position().subtract(position()).normalize();
            if (to.dot(getLookAngle()) > 0.7) {
                if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.CRIT, getX() + to.x, getY() + 1.6, getZ() + to.z, 8, 0.3, 0.3, 0.3, 0.2);
                playSound(SoundEvents.SHIELD_BLOCK, 1f, 0.8f);
                return false;
            }
        }
        if (kind == Kind.LUNAR_SENTINEL && ranged && bucklerTicks > 0) amount *= 0.4f;
        boolean r = super.hurt(source, amount);
        if (r && kind == Kind.SOLAR_HERALD && getHealth() < getMaxHealth() * 0.5f && ++hitsTaken >= 4) {
            hitsTaken = 0;
            blink();
        }
        return r;
    }

    private int specialCooldown() {
        return switch (kind) {
            case SIEGE_WARDEN -> getHealth() < getMaxHealth() * 0.4f ? 180 : 280;
            case LUNAR_SENTINEL -> 240;
            case MARTIAN_WARDEN -> 220;
            case VENUSIAN_ORACLE -> 260;
            case SOLAR_HERALD -> 280;
            case RIFT_DISRUPTOR -> 160;
            default -> 200;
        };
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
        LivingEntity t = getTarget();
        if (kind == Kind.VENUSIAN_ORACLE) hover();
        if (bucklerTicks > 0) bucklerTicks--;
        if (kind == Kind.LUNAR_SENTINEL && tickCount % 300 == 0) {
            bucklerTicks = 60;
            sl.sendParticles(ParticleTypes.ENCHANT, getX(), getY() + 1.6, getZ(), 30, 0.6, 0.8, 0.6, 0.5);
        }
        if (kind == Kind.MARTIAN_WARDEN && getHealth() < getMaxHealth() * 0.35f) addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false));
        if (kind == Kind.SIEGE_WARDEN && getHealth() < getMaxHealth() * 0.4f && ++vent % 40 == 0) reactorVent(sl);
        if (kind == Kind.VENUSIAN_ORACLE && t != null && tickCount % 40 == 0 && hasLineOfSight(t)) bolt(sl, t, false);
        if (kind == Kind.VENUSIAN_ORACLE && tickCount % 60 == 0) nova(sl);
        tickSpecials(sl);
        if (special > 0) special--;
        if (special <= 0 && t != null && t.isAlive() && distanceTo(t) < 24) {
            special = specialCooldown();
            triggerAnim("action", "special");
            startSpecial(sl, t);
        }
    }

    private void startSpecial(ServerLevel sl, LivingEntity t) {
        switch (kind) {
            case SIEGE_WARDEN -> seismicSlam(sl);
            case LUNAR_SENTINEL -> {
                wellTicks = 50;
                playSound(SoundEvents.BEACON_ACTIVATE, 2f, 0.6f);
            }
            case MARTIAN_WARDEN -> {
                chargeTicks = 30;
                playSound(SoundEvents.FIRECHARGE_USE, 2f, 0.6f);
            }
            case VENUSIAN_ORACLE -> {
                List<ServerPlayer> ps = sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16), p -> !p.isSpectator() && !p.isCreative());
                marks = ps.stream().limit(4).map(Entity::position).toArray(Vec3[]::new);
                markTicks = 30;
            }
            case SOLAR_HERALD -> {
                beamTicks = 70;   // 30 ticks of warning, then 40 of beam
                playSound(SoundEvents.BEACON_POWER_SELECT, 2f, 1.6f);
            }
            case RIFT_DISRUPTOR -> bolt(sl, t, true);
            default -> { }
        }
    }

    private void tickSpecials(ServerLevel sl) {
        // Lunar Sentinel: Gravity Well pulls everyone in, then throws them up
        if (wellTicks > 0) {
            wellTicks--;
            for (ServerPlayer p : players(sl, 10)) {
                Vec3 pull = position().subtract(p.position()).normalize().scale(wellTicks > 0 ? 0.12 : 0);
                if (wellTicks > 0) p.push(pull.x, 0, pull.z);
                else p.push(0, 1.4, 0);
                p.hurtMarked = true;
            }
            sl.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 1.5, getZ(), 12, 3, 1, 3, 0.4);
        }
        // Martian Warden: Rocket Thruster Charge, then a burst of fire and dust
        if (chargeTicks > 0 && getTarget() != null) {
            chargeTicks--;
            Vec3 dir = getTarget().position().subtract(position()).normalize();
            setDeltaMovement(dir.x * 0.9, getDeltaMovement().y, dir.z * 0.9);
            sl.sendParticles(ParticleTypes.FLAME, getX() - dir.x, getY() + 1.4, getZ() - dir.z, 6, 0.2, 0.2, 0.2, 0.02);
            if (chargeTicks == 0) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 2.5, 1, 2.5, 0.05);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 1.2f);
                for (ServerPlayer p : players(sl, 5)) {
                    p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 1));
                    p.igniteForSeconds(4);
                    p.hurt(damageSources().mobAttack(this), 6);
                }
            }
        }
        // Venusian Oracle: Sulfuric Rain on the marked spots
        if (markTicks > 0) {
            markTicks--;
            for (Vec3 m : marks) sl.sendParticles(new DustParticleOptions(new Vector3f(0.5f, 1f, 0.1f), 1.2f), m.x, m.y + 0.1, m.z, 6, 0.8, 0, 0.8, 0);
            if (markTicks == 0) {
                for (Vec3 m : marks) {
                    sl.sendParticles(ParticleTypes.SNEEZE, m.x, m.y + 0.5, m.z, 40, 0.5, 1.5, 0.5, 0.1);
                    for (ServerPlayer p : players(sl, 20)) if (p.position().distanceTo(m) < 1.8) {
                        p.hurt(damageSources().magic(), 8);
                        p.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1));
                    }
                }
                playSound(SoundEvents.LAVA_EXTINGUISH, 1.5f, 0.8f);
            }
        }
        // Solar Herald: Helios Flare Beam, a warning line first, then the beam sweeps forward
        if (beamTicks > 0) {
            beamTicks--;
            Vec3 eye = getEyePosition(), dir = getLookAngle();
            boolean live = beamTicks < 40;
            for (int i = 1; i < 20; i += live ? 1 : 2)
                sl.sendParticles(live ? ParticleTypes.FLAME : ParticleTypes.END_ROD, eye.x + dir.x * i, eye.y + dir.y * i, eye.z + dir.z * i, 1, 0.05, 0.05, 0.05, 0);
            if (live && beamTicks % 10 == 0)
                for (ServerPlayer p : players(sl, 20)) {
                    Vec3 to = p.getEyePosition().subtract(eye).normalize();
                    if (to.dot(dir) > 0.94 && hasLineOfSight(p)) {
                        p.hurt(damageSources().mobAttack(this), 6);
                        p.igniteForSeconds(3);
                    }
                }
        }
    }

    private List<ServerPlayer> players(ServerLevel sl, double r) {
        return sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r), p -> !p.isSpectator() && !p.isCreative() && p.distanceTo(this) <= r);
    }

    /** Siege Warden: three seismic rings; whoever is on the ground within 6 blocks takes damage and Slowness II. */
    private void seismicSlam(ServerLevel sl) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3, getZ(), 30, 0.8, 0.5, 0.8, 0.05);
        for (int ring = 2; ring <= 6; ring += 2)
            for (int a = 0; a < 24; a++) {
                double ang = a * Math.PI / 12;
                sl.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(ang) * ring, getY() + 0.2, getZ() + Math.sin(ang) * ring, 1, 0, 0.05, 0, 0.02);
            }
        for (ServerPlayer p : players(sl, 6))
            if (p.onGround()) {
                p.hurt(damageSources().mobAttack(this), 10);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
    }

    /** Siege Warden below 40%: toxic steam around it. */
    private void reactorVent(ServerLevel sl) {
        sl.sendParticles(new DustParticleOptions(new Vector3f(0.4f, 1f, 0.2f), 1.5f), getX(), getY() + 2.5, getZ(), 40, 1.8, 1, 1.8, 0);
        for (ServerPlayer p : players(sl, 3.5)) {
            p.hurt(damageSources().magic(), 3);
            p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
        }
    }

    /** A hit-scan shot: the Disruptor's rail (aimed, strong) or the Oracle's acid bolt. */
    private void bolt(ServerLevel sl, LivingEntity t, boolean rail) {
        Vec3 from = getEyePosition(), to = t.getEyePosition();
        if (level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.BLOCK) return;
        Vec3 d = to.subtract(from);
        int steps = (int) (d.length() * 2);
        for (int i = 0; i < steps; i++) {
            Vec3 p = from.add(d.scale(i / (double) steps));
            sl.sendParticles(rail ? ParticleTypes.DRAGON_BREATH : ParticleTypes.SNEEZE, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        if (rail) {
            t.hurt(damageSources().mobAttack(this), 7);
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.6f, 1.8f);
        } else {
            t.hurt(damageSources().mobAttack(this), 4);
            t.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
            playSound(SoundEvents.LLAMA_SPIT, 1f, 0.6f);
        }
    }

    /** Venusian Oracle: pushes away anyone who comes within 3 blocks. */
    private void nova(ServerLevel sl) {
        List<ServerPlayer> close = players(sl, 3);
        if (close.isEmpty()) return;
        sl.sendParticles(ParticleTypes.SNEEZE, getX(), getY() + 1, getZ(), 40, 1.5, 0.5, 1.5, 0.1);
        for (ServerPlayer p : close) {
            Vec3 push = p.position().subtract(position()).normalize().scale(1.4);
            p.push(push.x, 0.4, push.z);
            p.hurtMarked = true;
        }
    }

    /** Venusian Oracle floats about 1.5 blocks above the ground. */
    private void hover() {
        double ground = getY();
        for (int i = 1; i <= 4; i++) if (!level().getBlockState(blockPosition().below(i)).isAir()) {
            ground = blockPosition().below(i).getY() + 1;
            break;
        }
        double want = ground + 1.5;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x, (want - getY()) * 0.1, v.z);
    }

    /** Solar Herald below half health: a quick jump 8 blocks to the side with a blinding flash. */
    private void blink() {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 side = getLookAngle().cross(new Vec3(0, 1, 0)).normalize().scale(random.nextBoolean() ? 8 : -8);
        sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        for (ServerPlayer p : players(sl, 6)) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 25, 0));
        randomTeleport(getX() + side.x, getY(), getZ() + side.z, true);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // Drill Breakers burst when they die (no blocks broken)
        if (kind == Kind.DRILL_BREAKER && level() instanceof ServerLevel sl)
            sl.explode(this, getX(), getY() + 1, getZ(), 1.5f, Level.ExplosionInteraction.NONE);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return kind != Kind.VENUSIAN_ORACLE && super.causeFallDamage(distance, multiplier, source);
    }

    // ---------- boss bar ----------

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (bar != null) bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        if (bar != null) bar.removePlayer(p);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        if (bar != null && name != null) bar.setName(name);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return !kind.boss && super.removeWhenFarAway(distance);
    }
}
