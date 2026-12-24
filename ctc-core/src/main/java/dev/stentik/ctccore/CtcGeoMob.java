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
 * 2.8 Phase 2 GeckoLib mobs: the Siege Warden (drill champion), Drill Breaker and Rift Disruptor
 * (drill waves) and the four planet minibosses. One class, the {@link Kind} says how each one fights.
 * Every kind plays idle / walk / attack_melee / attack_special / death from animations/entity/&lt;id&gt;.animation.json.
 */
public class CtcGeoMob extends Monster implements GeoEntity {
    public enum Kind {
        // Phase 3 (Gemini): more HP for 4-10 players, and per extra player nearby (see party())
        SIEGE_WARDEN("siege_warden", 450, 14, 0.22, 12, 1.0, 1.6f, 3.2f, true),
        DRILL_BREAKER("drill_breaker", 40, 6, 0.26, 4, 0.4, 0.9f, 2.2f, false),
        RIFT_DISRUPTOR("rift_disruptor", 30, 4, 0.27, 2, 0.0, 0.8f, 2.2f, false),
        LUNAR_SENTINEL("lunar_sentinel", 380, 12, 0.25, 8, 0.8, 1.0f, 2.8f, true),
        MARTIAN_WARDEN("martian_warden", 420, 13, 0.24, 10, 0.8, 1.2f, 2.8f, true),
        VENUSIAN_ORACLE("venusian_oracle", 360, 10, 0.24, 6, 0.6, 1.0f, 2.6f, true),
        SOLAR_HERALD("solar_herald", 460, 14, 0.28, 8, 0.6, 1.0f, 2.6f, true),
        // 3.3: the drill's defence gets company, see DrillMobs
        RIFT_SKITTER("rift_skitter", 14, 3, 0.36, 0, 0.0, 1.2f, 0.9f, false),
        RIFT_BULWARK("rift_bulwark", 60, 7, 0.21, 8, 0.8, 1.3f, 2.2f, false),
        RIFT_MENDER("rift_mender", 24, 2, 0.28, 2, 0.2, 0.9f, 1.6f, false),
        TWIN_BORER("twin_borer", 480, 12, 0.24, 8, 1.0, 2.0f, 2.7f, false),
        RIFT_CALLER("rift_caller", 420, 9, 0.24, 4, 0.7, 1.2f, 3.0f, false),
        CORE_COLOSSUS("core_colossus", 540, 13, 0.19, 10, 1.0, 2.0f, 3.2f, false),
        // 3.4: the champions of the four sealed sites and what lives around them, see PlanetMobs
        NULL_STRIDER("null_strider", 820, 11, 0.25, 8, 1.0, 1.9f, 3.4f, false),
        DUNE_DEVOURER("dune_devourer", 900, 12, 0.23, 10, 1.0, 1.7f, 3.0f, false),
        CAUSTIC_BREWER("caustic_brewer", 1050, 15, 0.22, 12, 1.0, 1.8f, 3.1f, false),
        HELIOS_ENGINE("helios_engine", 1300, 14, 0.22, 10, 1.0, 2.2f, 3.2f, false),
        MOON_HOPPER("moon_hopper", 26, 6, 0.3, 2, 0.0, 0.9f, 1.0f, false),
        DUST_BURROWER("dust_burrower", 34, 7, 0.27, 8, 0.3, 1.0f, 0.8f, false),
        ACID_SPITTER("acid_spitter", 30, 8, 0.25, 4, 0.2, 0.9f, 1.4f, false),
        GLARE_DRONE("glare_drone", 28, 8, 0.27, 4, 0.0, 0.9f, 1.4f, false);

        public final String id;
        final double hp, damage, speed, armor, knockback;
        public final float width, height;
        final boolean boss;
        /** A miniboss of the drill's third wave. */
        public final boolean mini;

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
            this.mini = id.equals("twin_borer") || id.equals("rift_caller") || id.equals("core_colossus");
        }

        /** 3.3: one of the kinds DrillMobs runs. */
        public boolean deep() {
            return ordinal() >= RIFT_SKITTER.ordinal() && ordinal() <= CORE_COLOSSUS.ordinal();
        }

        /** 3.4: one of the kinds PlanetMobs runs. */
        public boolean planet() {
            return ordinal() >= NULL_STRIDER.ordinal();
        }

        /** 3.4: the champion of a sealed site. */
        public boolean champion() {
            return planet() && ordinal() <= HELIOS_ENGINE.ordinal();
        }

        /** Floats over the ground. */
        boolean floats() {
            return this == VENUSIAN_ORACLE || this == RIFT_MENDER || this == HELIOS_ENGINE || this == GLARE_DRONE;
        }

        /** Wears the colours of the place (a model for each of the six). */
        public boolean drill() {
            return deep() || this == DRILL_BREAKER || this == RIFT_DISRUPTOR || this == SIEGE_WARDEN;
        }

        public AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.ATTACK_DAMAGE, damage)
                    .add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ARMOR, armor).add(Attributes.KNOCKBACK_RESISTANCE, knockback)
                    .add(Attributes.FOLLOW_RANGE, 40);
        }

        public String title() {
            String[] w = id.split("_");
            return Character.toUpperCase(w[0].charAt(0)) + w[0].substring(1) + " " + Character.toUpperCase(w[1].charAt(0)) + w[1].substring(1);
        }
    }

    public final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar;
    private int special = 100, vent, wellTicks, chargeTicks, beamTicks, bucklerTicks, hitsTaken, markTicks;
    private Vec3[] marks = new Vec3[0];
    // Phase 3: second phase and the two new attacks of every boss
    private boolean phase2, leaping;
    private int step, s2Ticks, s3Ticks, ringTicks;
    private final java.util.Set<java.util.UUID> ringHit = new java.util.HashSet<>();
    private final java.util.List<java.util.UUID> totems = new java.util.ArrayList<>();
    // 3.3, for DrillMobs
    int drillWait = 60, drillStep, drillDash, drillOpen, placeWait = 180;
    Vec3 drillDir = Vec3.ZERO;
    /** 3.4, for PlanetMobs. */
    final PlanetMobs.Mind mind = new PlanetMobs.Mind();
    private final java.util.List<Vec3[]> orbs = new java.util.ArrayList<>();   // position, velocity

    public CtcGeoMob(EntityType<? extends CtcGeoMob> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.xpReward = kind.boss ? 60 : kind.champion() ? 80 : kind.mini ? 40 : kind == Kind.RIFT_SKITTER ? 3 : 8;
        this.bar = kind.boss ? new ServerBossEvent(Component.literal(kind.title()).withStyle(ChatFormatting.GOLD), BossEvent.BossBarColor.YELLOW,
                BossEvent.BossBarOverlay.NOTCHED_10) : null;
        if (kind.floats()) setNoGravity(true);
        if (!level.isClientSide) goals();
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
                .triggerableAnim("special", RawAnimation.begin().thenPlay(anim("attack_special")))
                .triggerableAnim("special2", RawAnimation.begin().thenPlay(anim(kind.boss || kind.champion() ? "attack_special_2" : "attack_special")))
                .triggerableAnim("special3", RawAnimation.begin().thenPlay(anim(kind.boss || kind.champion() ? "attack_special_3" : "attack_special")))
                .triggerableAnim("phase", RawAnimation.begin().thenPlay(anim(kind.boss ? "phase_change" : "attack_special"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** The special animation (the drill calls it when a Drill Breaker bores into the machine). */
    public void playSpecial() {
        triggerAnim("action", "special");
    }

    /** 3.4: a health attribute ends at 1024. What a champion has above {@link #TOP} makes every hit smaller instead. */
    static final double TOP = 1000;

    float soak() {
        return Math.max(1, getPersistentData().getFloat("ctcSoak"));
    }

    /** Sets the real health of a big one (all factors in it) and fills it up. */
    void health(double real) {
        var a = getAttribute(Attributes.MAX_HEALTH);
        if (a == null) return;
        for (var mod : java.util.List.copyOf(a.getModifiers())) a.removeModifier(mod);
        a.setBaseValue(Math.min(TOP, real));
        getPersistentData().putFloat("ctcSoak", (float) Math.max(1, real / TOP));
        setHealth(getMaxHealth());
    }

    void playSpecial(int n) {
        triggerAnim("action", n <= 1 ? "special" : "special" + n);
    }

    // ---------- goals ----------

    /** 3.4: Mob's constructor calls registerGoals() before {@link #kind} is set, so nothing here may ask for it (the ranged kinds never kept away). */
    private void goals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (kind == Kind.RIFT_DISRUPTOR || kind == Kind.VENUSIAN_ORACLE || kind == Kind.RIFT_CALLER || kind == Kind.RIFT_MENDER
                || kind == Kind.ACID_SPITTER || kind == Kind.GLARE_DRONE) goalSelector.addGoal(2, new KeepDistance(this));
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
        private int run, rest;

        KeepDistance(CtcGeoMob mob) {
            this.mob = mob;
            setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void stop() {
            mob.go(null, 0);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity t = mob.getTarget();
            if (t == null) return;
            mob.getLookControl().setLookAt(t, 30, 30);
            double d = mob.distanceTo(t);
            if (rest > 0) rest--;
            if (d < 7 && rest <= 0) {   // 3.4: a few steps back, then it has to stand for a while (nobody wants to run after it for minutes)
                if (run % 10 == 0) mob.go(mob.position().subtract(t.position()).multiply(1, 0, 1).normalize().scale(6).add(mob.position()), 1.1);
                if (++run > 40) {
                    run = 0;
                    rest = 80;
                    mob.go(null, 0);
                }
            } else if (d > 20 || !mob.hasLineOfSight(t)) {
                if (mob.tickCount % 10 == 0) mob.go(t.position(), 1);
            } else if (d >= 10 || rest > 0) mob.go(null, 0);
        }
    }

    /** Where a floating one glides to. Vanilla's paths only work on the ground: until 3.4 these mobs never moved from the spot. */
    private Vec3 glide;
    private double glideSpeed;

    /** Walk or glide there; null = stop. */
    void go(Vec3 to, double speed) {
        if (kind.floats()) {
            glide = to;
            glideSpeed = speed;
        } else if (to == null) getNavigation().stop();
        else getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    // ---------- fighting ----------

    @Override
    public boolean doHurtTarget(Entity target) {
        if (kind.planet() && mind.busy > 0) return false;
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
        if (kind.deep()) amount = DrillMobs.hurt(this, source, amount);
        if (kind.planet()) amount = PlanetMobs.hurt(this, source, amount);
        if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) amount /= soak();
        if (amount <= 0) return false;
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
        int base = baseCooldown();
        return phase2 ? base * 3 / 4 : base;
    }

    private int baseCooldown() {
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
        if (getTags().contains(CLONE)) {
            cloneTick(sl, t);
            return;
        }
        if (kind.deep()) {
            if (kind == Kind.RIFT_MENDER) hover();
            DrillMobs.tick(this, sl, t);
            return;
        }
        if (kind.planet()) {
            if (kind.floats()) hover();
            PlanetMobs.tick(this, sl, t);
            return;
        }
        if (kind.boss) bossTick(sl);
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
            // bosses: the old special and the new one take turns, in the second phase the third joins in
            int pick = !kind.boss ? 1 : 1 + step++ % (phase2 ? 3 : 2);
            if (pick == 1) {
                triggerAnim("action", "special");
                startSpecial(sl, t);
            } else if (pick == 2) {
                triggerAnim("action", "special2");
                special2(sl, t);
            } else {
                triggerAnim("action", "special3");
                special3(sl, t);
            }
        }
    }

    private void startSpecial(ServerLevel sl, LivingEntity t) {
        switch (kind) {
            case SIEGE_WARDEN -> {   // 3.3: painted first, so you can walk out of it
                playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 5, false, false));
                Omen.cast(sl, this, this, Omen.Shape.CIRCLE, position(), 6, 0, 0, Omen.DANGER, 22, this, p -> {
                    p.hurt(damageSources().mobAttack(this), 14);
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                }, () -> seismicSlam(sl));
            }
            case LUNAR_SENTINEL -> {
                wellTicks = 50;
                Omen.cast(sl, this, this, Omen.Shape.CIRCLE, position(), 10, 0, 0, Omen.DANGER, 50, this, p -> { }, null);   // 3.4: painted, the pull itself is in tickSpecials
                playSound(SoundEvents.BEACON_ACTIVATE, 2f, 0.6f);
            }
            case MARTIAN_WARDEN -> {
                chargeTicks = 30;
                Omen.cast(sl, this, this, Omen.Shape.CIRCLE, position(), 5, 0, 0, Omen.DANGER, 30, this, p -> { }, null);
                playSound(SoundEvents.FIRECHARGE_USE, 2f, 0.6f);
            }
            case VENUSIAN_ORACLE -> {
                List<ServerPlayer> ps = sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(16), p -> !p.isSpectator() && !p.isCreative());
                marks = ps.stream().limit(4).map(Entity::position).toArray(Vec3[]::new);
                markTicks = 30;
                for (Vec3 m : marks) Omen.cast(sl, this, this, Omen.Shape.CIRCLE, m, 1.8, 0, 0, Omen.DANGER, 30, null, p -> { }, null);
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
                    Omen.strike(this, p, 9);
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

    /** Siege Warden: three seismic rings (the damage comes with the mark, see startSpecial). */
    private void seismicSlam(ServerLevel sl) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.6f);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3, getZ(), 30, 0.8, 0.5, 0.8, 0.05);
        for (int ring = 2; ring <= 6; ring += 2)
            for (int a = 0; a < 24; a++) {
                double ang = a * Math.PI / 12;
                sl.sendParticles(ParticleTypes.CLOUD, getX() + Math.cos(ang) * ring, getY() + 0.2, getZ() + Math.sin(ang) * ring, 1, 0, 0.05, 0, 0.02);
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
        if (glide != null) {
            Vec3 d = glide.subtract(position()).multiply(1, 0, 1);
            if (d.length() < 0.5) glide = null;
            else {
                double f = Math.min(d.length(), getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.55 * glideSpeed);
                v = d.normalize().scale(f).add(0, v.y, 0);
                if (horizontalCollision) want += 2.5;   // over the wall
            }
        }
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
        if (level() instanceof ServerLevel sl) for (java.util.UUID u : totems) if (sl.getEntity(u) instanceof Entity e) e.discard();
        // Drill Breakers burst when they die (no blocks broken)
        if (kind == Kind.DRILL_BREAKER && level() instanceof ServerLevel sl)
            sl.explode(this, getX(), getY() + 1, getZ(), 1.5f, Level.ExplosionInteraction.NONE);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return kind != Kind.VENUSIAN_ORACLE && !kind.deep() && !kind.planet() && super.causeFallDamage(distance, multiplier, source);
    }

    // ---------- boss bar ----------

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (bar != null && !getTags().contains(CLONE) && !getTags().contains(Seismic.CHAMPION)) bar.addPlayer(p);   // 3.2: the drill's panel shows its champion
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

    // ================= Phase 3 (Gemini): second phase, two more attacks, scaling with the party =================

    static final String CLONE = "ctc_clone", TOTEM = "ctc_totem";

    /** Extra HP per player beyond the first within 40 blocks (Gemini: +40-45 %). */
    private double party() {
        return kind == Kind.SIEGE_WARDEN || kind == Kind.SOLAR_HERALD ? 0.45 : 0.40;
    }

    private float phaseAt() {
        return kind == Kind.SIEGE_WARDEN || kind == Kind.MARTIAN_WARDEN ? 0.45f : 0.5f;
    }

    private void bossTick(ServerLevel sl) {
        if (tickCount % 100 == 1) {
            int n = Math.max(1, players(sl, 40).size());
            var hp = getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                double want = party() * (n - 1);
                var old = hp.getModifier(CtcCore.id("ctc_party"));
                if (old == null || old.amount() < want) {   // only ever grows during a fight
                    float ratio = getHealth() / getMaxHealth();
                    hp.removeModifier(CtcCore.id("ctc_party"));
                    if (want > 0) hp.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(CtcCore.id("ctc_party"), want,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                    setHealth(ratio * getMaxHealth());
                }
            }
        }
        if (!phase2 && getHealth() < getMaxHealth() * phaseAt()) phaseChange(sl);
        tickPhase3(sl);
    }

    private void phaseChange(ServerLevel sl) {
        phase2 = true;
        special = Math.min(special, 40);
        triggerAnim("action", "phase");
        if (bar != null) bar.setColor(BossEvent.BossBarColor.RED);
        double y = getY() + getBbHeight() * 0.7;
        switch (kind) {
            case SIEGE_WARDEN -> {
                playSound(SoundEvents.WARDEN_SONIC_BOOM, 3f, 0.7f);
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 3.2, getZ(), 20, 0.9, 0.3, 0.9, 0.02);
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), y, getZ(), 15, 1, 1, 1, 0);
            }
            case LUNAR_SENTINEL -> {
                playSound(SoundEvents.BEACON_POWER_SELECT, 3f, 0.8f);
                sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.9, getZ(), 20, 0.8, 0.2, 0.8, 0.05);
            }
            case MARTIAN_WARDEN -> {
                playSound(SoundEvents.BLAZE_SHOOT, 3f, 0.6f);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 1f);
                sl.sendParticles(ParticleTypes.FLAME, getX(), y, getZ(), 20, 0.8, 0.6, 0.8, 0.06);
            }
            case VENUSIAN_ORACLE -> {
                playSound(SoundEvents.BREWING_STAND_BREW, 3f, 0.6f);
                sl.sendParticles(ParticleTypes.SNEEZE, getX(), y, getZ(), 20, 1, 1, 1, 0.05);
                sl.sendParticles(ParticleTypes.ITEM_SLIME, getX(), y, getZ(), 12, 1, 1, 1, 0.05);
            }
            case SOLAR_HERALD -> {
                playSound(SoundEvents.WITHER_SPAWN, 2f, 1.4f);
                sl.sendParticles(ParticleTypes.FLAME, getX(), y, getZ(), 25, 1, 1, 1, 0.08);
                sl.sendParticles(ParticleTypes.END_ROD, getX(), y, getZ(), 12, 1, 1, 1, 0.08);
            }
            default -> { }
        }
        Component name = getCustomName() != null ? getCustomName() : Component.literal(kind.title());
        for (ServerPlayer p : players(sl, 48)) p.displayClientMessage(name.copy().append(Component.literal(" is enraged!").withStyle(ChatFormatting.RED)), true);
    }

    private void special2(ServerLevel sl, LivingEntity t) {
        switch (kind) {
            case SIEGE_WARDEN -> {   // Bulwark Charge: shield up, run them over
                s2Ticks = 24;
                playSound(SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
            }
            case LUNAR_SENTINEL -> {   // Orbital Lance Barrage: three lances in a fan
                playSound(SoundEvents.TRIDENT_THROW.value(), 2f, 0.7f);
                Vec3 eye = getEyePosition(), dir = t.getEyePosition().subtract(eye).normalize();
                for (int i = -1; i <= 1; i++) {
                    Vec3 d = dir.yRot((float) Math.toRadians(15 * i));
                    for (int k = 1; k <= 24; k += 2) sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, eye.x + d.x * k, eye.y + d.y * k, eye.z + d.z * k, 1, 0, 0, 0, 0);
                    for (ServerPlayer p : players(sl, 24)) {
                        Vec3 to = p.getEyePosition().subtract(eye);
                        double along = to.dot(d);
                        if (along > 0 && along < 24 && to.subtract(d.scale(along)).length() < 1.3 && hasLineOfSight(p)) {
                            p.hurt(damageSources().mobAttack(this), 10);
                            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                        }
                    }
                }
            }
            case MARTIAN_WARDEN -> {   // Dust Storm Vortex
                s2Ticks = 60;
                playSound(SoundEvents.SAND_BREAK, 2f, 0.5f);
            }
            case VENUSIAN_ORACLE -> {   // Corrosive Orbs: four slow homing orbs
                playSound(SoundEvents.EVOKER_CAST_SPELL, 2f, 0.8f);
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2;
                    orbs.add(new Vec3[] { position().add(Math.cos(a) * 1.5, getBbHeight() * 0.7, Math.sin(a) * 1.5), Vec3.ZERO, new Vec3(120, 0, 0) });
                }
            }
            case SOLAR_HERALD -> {   // Solar Nova Ring: jump over it
                ringTicks = 20;
                ringHit.clear();
                playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 2f, 0.6f);
            }
            default -> startSpecial(sl, t);
        }
    }

    private void special3(ServerLevel sl, LivingEntity t) {
        switch (kind) {
            case SIEGE_WARDEN -> {   // Uranium Overload: 3 s charge, then a poison blast 7 blocks around
                s3Ticks = 60;
                playSound(SoundEvents.BEACON_AMBIENT, 3f, 1.4f);
                Omen.cast(sl, this, this, Omen.Shape.CIRCLE, position(), 7, 0, 0, 0xFF6CF05A, 60, this, p -> { }, null);
            }
            case LUNAR_SENTINEL -> {   // Zero-G Field: everyone near floats up and falls, again and again
                s3Ticks = 120;
                playSound(SoundEvents.SHULKER_BULLET_HIT, 2f, 0.6f);
            }
            case MARTIAN_WARDEN -> {   // Rocket Leap Slam on the farthest player
                ServerPlayer far = null;
                for (ServerPlayer p : players(sl, 24)) if (far == null || p.distanceToSqr(this) > far.distanceToSqr(this)) far = p;
                if (far == null) return;
                Vec3 d = far.position().subtract(position());
                setDeltaMovement(d.x / 16, 1.1, d.z / 16);
                hurtMarked = true;
                leaping = true;
                s3Ticks = 60;
                playSound(SoundEvents.FIRECHARGE_USE, 2f, 0.5f);
                sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 20, 0.4, 0.1, 0.4, 0.05);
            }
            case VENUSIAN_ORACLE -> {   // Temple Ward: two acid totems heal her until they are broken
                playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 2f, 0.7f);
                totems.removeIf(u -> !(sl.getEntity(u) instanceof LivingEntity e) || !e.isAlive());
                for (int i = totems.size(); i < 2; i++) {
                    net.minecraft.world.entity.Mob m = EntityType.BLAZE.create(sl);
                    if (m == null) continue;
                    double a = random.nextDouble() * Math.PI * 2;
                    m.moveTo(getX() + Math.cos(a) * 5, getY(), getZ() + Math.sin(a) * 5, 0, 0);
                    m.setNoAi(true);
                    m.setSilent(true);
                    m.addTag(TOTEM);
                    m.setCustomName(Component.literal("Acid Totem").withStyle(ChatFormatting.GREEN));
                    var hp = m.getAttribute(Attributes.MAX_HEALTH);
                    if (hp != null) hp.setBaseValue(15);
                    m.setHealth(15);
                    m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 120, 0, false, false));
                    sl.addFreshEntity(m);
                    totems.add(m.getUUID());
                }
            }
            case SOLAR_HERALD -> {   // Mercury Clones: two 1-HP illusions for 6 s that shoot light
                playSound(SoundEvents.ENDERMAN_TELEPORT, 2f, 1.4f);
                for (int i = 0; i < 2; i++) {
                    CtcGeoMob c = GeoMobs.create(Kind.SOLAR_HERALD, sl);
                    if (c == null) continue;
                    double a = random.nextDouble() * Math.PI * 2;
                    c.moveTo(getX() + Math.cos(a) * 4, getY(), getZ() + Math.sin(a) * 4, getYRot(), 0);
                    c.addTag(CLONE);
                    var hp = c.getAttribute(Attributes.MAX_HEALTH);
                    if (hp != null) hp.setBaseValue(1);
                    c.setHealth(1);
                    c.setTarget(t);
                    c.setCustomName(getCustomName());
                    sl.addFreshEntity(c);
                    sl.sendParticles(ParticleTypes.FLASH, c.getX(), c.getY() + 1, c.getZ(), 1, 0, 0, 0, 0);
                }
            }
            default -> startSpecial(sl, t);
        }
    }

    private void tickPhase3(ServerLevel sl) {
        // Siege Warden: Bulwark Charge
        if (kind == Kind.SIEGE_WARDEN && s2Ticks > 0) {
            s2Ticks--;
            LivingEntity t = getTarget();
            if (t != null) {
                Vec3 dir = t.position().subtract(position()).normalize();
                setDeltaMovement(dir.x * 0.75, getDeltaMovement().y, dir.z * 0.75);
            }
            sl.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.5, getZ(), 3, 0.6, 0.6, 0.6, 0.1);
            for (ServerPlayer p : players(sl, 2.6)) {
                p.hurt(damageSources().mobAttack(this), 20);
                Vec3 push = p.position().subtract(position()).normalize().scale(2);
                p.push(push.x, 0.6, push.z);
                p.hurtMarked = true;
                s2Ticks = 0;
                playSound(SoundEvents.ANVIL_LAND, 2f, 0.8f);
            }
        }
        // Siege Warden: Uranium Overload
        if (kind == Kind.SIEGE_WARDEN && s3Ticks > 0) {
            s3Ticks--;
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 2.2, getZ(), 3, 0.4, 0.4, 0.4, 0.1);
            if (s3Ticks == 0) {
                for (int a = 0; a < 36; a++) {
                    double ang = a * Math.PI / 18;
                    sl.sendParticles(new DustParticleOptions(new Vector3f(0.3f, 1f, 0.2f), 2f), getX() + Math.cos(ang) * 7, getY() + 0.3, getZ() + Math.sin(ang) * 7, 1, 0, 0, 0, 0);
                }
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 1.3f);
                for (ServerPlayer p : players(sl, 7)) {
                    p.hurt(damageSources().magic(), 16);
                    p.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                }
            }
        }
        // Lunar Sentinel: Zero-G Field
        if (kind == Kind.LUNAR_SENTINEL && s3Ticks > 0) {
            s3Ticks--;
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.3, getZ(), 2, 4.5, 0.1, 4.5, 0.01);
            if (s3Ticks % 40 == 0) for (ServerPlayer p : players(sl, 9)) p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 0));
        }
        // Martian Warden: Dust Storm Vortex
        if (kind == Kind.MARTIAN_WARDEN && s2Ticks > 0) {
            s2Ticks--;
            sl.sendParticles(new DustParticleOptions(new Vector3f(0.8f, 0.4f, 0.2f), 1.6f), getX(), getY() + 1, getZ(), 6, 4, 1.2, 4, 0);
            if (s2Ticks % 10 == 0) for (ServerPlayer p : players(sl, 8)) {
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                Vec3 pull = position().subtract(p.position()).normalize().scale(0.25);
                p.push(pull.x, 0, pull.z);
                p.hurtMarked = true;
                if (s2Ticks % 20 == 0) p.hurt(damageSources().mobAttack(this), 3);
            }
        }
        // Martian Warden: Rocket Leap Slam lands
        if (kind == Kind.MARTIAN_WARDEN && leaping) {
            s3Ticks--;
            sl.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 3, 0.2, 0.1, 0.2, 0.01);
            if ((onGround() && s3Ticks < 50) || s3Ticks <= 0) {
                leaping = false;
                sl.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.2, getZ(), 18, 2, 0.2, 2, 0);
                sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 2, 1, 0.2, 1, 0);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2f, 0.7f);
                for (ServerPlayer p : players(sl, 4)) {
                    p.hurt(damageSources().mobAttack(this), 19);
                    p.igniteForSeconds(4);
                }
            }
        }
        // Venusian Oracle: Corrosive Orbs home in slowly
        if (!orbs.isEmpty()) {
            java.util.Iterator<Vec3[]> it = orbs.iterator();
            while (it.hasNext()) {
                Vec3[] o = it.next();
                int life = (int) o[2].x - 1;
                o[2] = new Vec3(life, 0, 0);
                ServerPlayer near = null;
                for (ServerPlayer p : players(sl, 24)) if (near == null || p.position().distanceToSqr(o[0]) < near.position().distanceToSqr(o[0])) near = p;
                if (near != null) o[1] = o[1].scale(0.85).add(near.getEyePosition().add(0, -0.4, 0).subtract(o[0]).normalize().scale(0.05));
                o[0] = o[0].add(o[1]);
                sl.sendParticles(ParticleTypes.ITEM_SLIME, o[0].x, o[0].y, o[0].z, 2, 0.1, 0.1, 0.1, 0);
                if (near != null && near.getBoundingBox().inflate(0.4).contains(o[0])) {
                    near.hurt(damageSources().magic(), 8);
                    near.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                    sl.sendParticles(ParticleTypes.SNEEZE, o[0].x, o[0].y, o[0].z, 12, 0.3, 0.3, 0.3, 0.05);
                    it.remove();
                } else if (life <= 0) it.remove();
            }
        }
        // Venusian Oracle: the totems heal her (4 HP a second) while they stand
        if (kind == Kind.VENUSIAN_ORACLE && !totems.isEmpty() && tickCount % 20 == 0) {
            totems.removeIf(u -> !(sl.getEntity(u) instanceof LivingEntity e) || !e.isAlive());
            for (java.util.UUID u : totems) if (sl.getEntity(u) instanceof LivingEntity e && e.distanceTo(this) < 24) {
                heal(4);
                Vec3 a = e.position().add(0, 1, 0), b = position().add(0, 1.5, 0), d = b.subtract(a);
                for (int i = 0; i < 8; i++) {
                    Vec3 q = a.add(d.scale(i / 8.0));
                    sl.sendParticles(ParticleTypes.SNEEZE, q.x, q.y, q.z, 1, 0, 0, 0, 0);
                }
            }
        }
        // Solar Herald: Solar Nova Ring grows outwards
        if (ringTicks > 0) {
            ringTicks--;
            double r = (20 - ringTicks) * 0.5;
            for (int a = 0; a < 18; a++) {
                double ang = a * Math.PI / 9 + ringTicks;
                sl.sendParticles(ParticleTypes.FLAME, getX() + Math.cos(ang) * r, getY() + 0.3, getZ() + Math.sin(ang) * r, 1, 0, 0, 0, 0);
            }
            for (ServerPlayer p : players(sl, r + 1))
                if (Math.abs(p.distanceTo(this) - r) < 0.9 && p.onGround() && ringHit.add(p.getUUID())) {
                    p.hurt(damageSources().mobAttack(this), 14);
                    p.igniteForSeconds(3);
                }
        }
    }

    /** A Mercury Clone: shoots light now and then, fades after 6 s. */
    private void cloneTick(ServerLevel sl, LivingEntity t) {
        if (tickCount > 120) {
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.2, getZ(), 12, 0.3, 0.6, 0.3, 0.05);
            discard();
            return;
        }
        if (t != null && t.isAlive() && tickCount % 30 == 15 && hasLineOfSight(t)) {
            Vec3 from = getEyePosition(), d = t.getEyePosition().subtract(from);
            int steps = (int) (d.length() * 2);
            for (int i = 0; i < steps; i++) {
                Vec3 q = from.add(d.scale(i / (double) steps));
                sl.sendParticles(ParticleTypes.END_ROD, q.x, q.y, q.z, 1, 0, 0, 0, 0);
            }
            t.hurt(damageSources().mobAttack(this), 4);
            playSound(SoundEvents.ARROW_SHOOT, 1f, 1.6f);
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        return !getTags().contains(CLONE) && super.shouldDropLoot();
    }
}
