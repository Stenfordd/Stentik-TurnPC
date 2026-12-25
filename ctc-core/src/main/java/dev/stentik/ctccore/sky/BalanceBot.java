package dev.stentik.ctccore.sky;

import com.mojang.authlib.GameProfile;
import dev.stentik.ctccore.*;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** CI only (branch ctc-bot): players that fight the bosses like a person would, with a reaction time and mistakes. */
public final class BalanceBot {
    static final Logger LOG = LoggerFactory.getLogger("balancebot");
    static final int LIMIT = 20 * 60 * 9;

    enum Skill {
        AVERAGE(11, 0.18, 0.75), GOOD(7, 0.05, 0.92);
        final int react;
        final double miss, uptime;
        Skill(int react, double miss, double uptime) { this.react = react; this.miss = miss; this.uptime = uptime; }
    }

    /** What somebody wears who comes here at the right time (1 = titanium, 2 = tungsten, 3 = voidsteel). */
    record Kit(String set, double damage, double speed, int sharp, int prot, int mastery, String[] weaponChips, String[] armorChips) {}

    static final Kit[] KITS = {
            new Kit("titanium", 11, 1.7, 3, 2, 2, new String[] { "ember" }, new String[] { "iron" }),
            new Kit("tungsten", 13, 1.6, 4, 3, 5, new String[] { "ember", "kinetic" }, new String[] { "iron", "terra" }),
            new Kit("voidsteel", 13, 1.6, 5, 4, 7, new String[] { "void", "kinetic" }, new String[] { "iron", "terra" }) };

    /** One fight a bot has to win. */
    interface Job {
        String name();
        int kit();
        ServerLevel level();
        Vec3 mid();
        double radius();
        void begin(ServerPlayer p);
        LivingEntity boss();
        List<BlockPos> seals();   // to be broken now
        boolean over();
        default void extra(Bot b) {}
        default boolean hole(Vec3 q) { return false; }
        default String step() { return "?"; }
        default boolean safeRing() { return false; }
        default Double side() { return null; }  // -1 / 1: the half (z) to stand on
        void clean();
    }

    static final class Bot {
        final ServerPlayer p;
        final Random rnd;
        Skill skill;
        Job job;
        int t, eat, apples, bossAt = -1, wait;
        boolean dead;
        float low, dealt, taken;
        final Map<String, float[]> by = new TreeMap<>();
        final Map<Object, Boolean> seen = new IdentityHashMap<>();
        int swing, wall;
        boolean idle;

        Bot(ServerPlayer p, long seed) { this.p = p; this.rnd = new Random(seed); }
    }

    static final List<Bot> BOTS = new ArrayList<>();
    static final Deque<Object[]> QUEUE = new ArrayDeque<>();   // {Supplier<Job>, Skill}
    static final Map<String, List<String>> RESULTS = new TreeMap<>();
    static final Set<String> BUSY = new HashSet<>();
    static int tick, total, done;

    static ServerPlayer join(ServerLevel l, String name) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name), false);
        ServerPlayer p = new ServerPlayer(l.getServer(), l, cookie.gameProfile(), cookie.clientInformation());
        Connection c = new Connection(PacketFlow.SERVERBOUND) {
            @Override public void send(Packet<?> packet, PacketSendListener listener, boolean flush) {}
        };
        new EmbeddedChannel(c);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(c);
        l.getServer().getPlayerList().placeNewPlayer(c, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        return p;
    }

    static void kit(ServerPlayer p, Kit k) {
        p.getInventory().clearContent();
        p.removeAllEffects();
        var ench = p.server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemStack w = new ItemStack(Items.NETHERITE_SWORD);
        w.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, k.damage - 1, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, k.speed - 4, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
        w.enchant(ench.getHolderOrThrow(Enchantments.SHARPNESS), k.sharp);
        level(w, k.mastery);
        w.set(CtcCore.CHIPS.get(), List.of(k.weaponChips));
        p.setItemSlot(EquipmentSlot.MAINHAND, w);
        EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
        for (int i = 0; i < 4; i++) {
            ItemStack a = new ItemStack(Armors.SETS.get(k.set)[i].get());
            a.enchant(ench.getHolderOrThrow(Enchantments.PROTECTION), k.prot);
            level(a, k.mastery);
            a.set(CtcCore.CHIPS.get(), List.of(k.armorChips));
            p.setItemSlot(slots[i], a);
        }
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(8);
        for (String key : List.copyOf(p.getPersistentData().getAllKeys())) if (key.startsWith("ctc")) p.getPersistentData().remove(key);
    }

    static void level(ItemStack s, int level) {
        s.set(CtcCore.COMBAT.get(), List.of("#awake"));
        int xp = CombatMastery.XP[Math.max(0, level - 1)];
        s.set(CtcCore.COMBAT_HOME.get(), Math.min(xp, 900));
        s.set(CtcCore.COMBAT_FAR.get(), Math.max(0, Math.min(xp, 3500) - 900));
        if (xp > 3500) s.set(CtcCore.COMBAT_SKY.get(), xp - 3500);
    }

    // ---------------------------------------------------------------- the jobs

    static Job sky(SkyBoss.Trial t, boolean oc, ServerLevel l) {
        return new Job() {
            SkyBoss.Fight f;
            public String name() { return "T" + t.tier + " " + t.boss + (oc ? " OVERCLOCK" : ""); }
            public int kit() { return t.tier - 1; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { BlockPos c = t.centre(); return new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5); }
            public double radius() { return SkyBoss.RADIUS - 2; }
            public void begin(ServerPlayer p) {
                SkySites.ensure(l, t.site);
                f = SkyBoss.start(l, t, oc);
            }
            public LivingEntity boss() { return f.phase == 2 && f.boss != null && l.getEntity(f.boss) instanceof LivingEntity e && e.isAlive() ? e : null; }
            public List<BlockPos> seals() {
                List<BlockPos> out = new ArrayList<>();
                if (f.phase == 1) for (BlockPos s : f.seals) if (SkyBoss.node(s) && !l.getBlockState(s).isAir()) out.add(s);
                return out;
            }
            public boolean over() { return SkyBoss.FIGHTS[t.ordinal()] != f; }
            public String step() { return (f.overdrive ? "od" : "") + (f.busy || true ? "s" + ((f.step + 59) % (t == SkyBoss.Trial.CATHEDRAL ? 6 : t == SkyBoss.Trial.OBSERVATORY ? f.overdrive ? 5 : 4 : 5)) : ""); }
            public boolean safeRing() { return true; }
            public Double side() {
                for (Boolean sun : f.polarity.values()) return sun ? -1.0 : 1.0;
                return null;
            }
            public void extra(Bot b) {   // the lenses, whenever one is close and ready and he is not stunned anyway
                if (f.phase != 2 || f.landing > 0) return;
                long now = l.getGameTime();
                if (now < f.stunned || now < f.shellOff) return;
                for (int i = 0; i < 4; i++) if (now >= f.ready[i] && b.p.distanceToSqr(Vec3.atCenterOf(f.seals.get(i))) < 16 && b.rnd.nextInt(b.skill == Skill.GOOD ? 6 : 14) == 0) {
                    SkyBoss.lens(l, f, i, b.p);
                    return;
                }
            }
            public void clean() { if (!over()) SkyBoss.end(l, f, false); }
        };
    }

    static Job first(int a, ServerLevel l) {
        return new Job() {
            SkyArena.Fight f;
            public String name() { return "T1 " + new String[] { "Steam Foreman", "Gale Captain", "Gear Warden" }[a]; }
            public int kit() { return 0; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { BlockPos c = SkyArena.centre(a); return new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5); }
            public double radius() { return 13; }
            public void begin(ServerPlayer p) {
                SkySites.ensure(l, "t1_" + a);
                SkyArena.start(l, a, false);
                f = SkyArena.active().get(a);
            }
            public LivingEntity boss() { return f.phase == 2 && f.boss != null && l.getEntity(f.boss) instanceof LivingEntity e && e.isAlive() ? e : null; }
            public List<BlockPos> seals() {
                List<BlockPos> out = new ArrayList<>();
                if (f.phase == 1) for (BlockPos s : f.spots) if (l.getBlockState(s).is(net.minecraft.world.level.block.Blocks.COPPER_BULB)) out.add(s);
                return out;
            }
            public boolean over() { return SkyArena.active().get(a) != f; }
            public void clean() { if (!over()) SkyArena.end(l, f, false); }
        };
    }

    static Job mini(CtcGeoMob.Kind k, String place, int tier, int slot, ServerLevel l) {
        return new Job() {
            CtcGeoMob m;
            public String name() { return "MINI " + k.title() + " @ " + place; }
            public int kit() { return tier >= 3 ? 1 : 0; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { return new Vec3(1000.5 + slot * 96, -60, 1000.5); }
            public double radius() { return 34; }
            public void begin(ServerPlayer p) {
                m = BotAccess.spawn(k, l, mid().add(8, 0, 0), tier, p);
            }
            public LivingEntity boss() { return m.isAlive() ? m : null; }
            public List<BlockPos> seals() { return List.of(); }
            public boolean over() { return !m.isAlive(); }
            public String step() { return "s" + BotAccess.step(m); }
            public void extra(Bot b) { BotAccess.place(m, l, b.p, place); }
            public void clean() {
                Omen.cancel(m);
                m.discard();
                for (Mob s : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(mid(), mid()).inflate(40))) s.discard();
            }
        };
    }

    static Job planet(String planet, boolean oc, ServerLevel l) {
        return new Job() {
            Object f;
            public String name() { return "SITE " + planet + (oc ? " OVERCLOCK" : ""); }
            public int kit() { return planet.equals("moon") || planet.equals("mars") ? 0 : 1; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { return BotAccess.siteMid(l, planet); }
            public double radius() { return 16; }
            public void begin(ServerPlayer p) { f = BotAccess.siteStart(l, planet, oc); }
            public LivingEntity boss() { return BotAccess.siteBoss(f); }
            public List<BlockPos> seals() { return List.of(); }
            public boolean over() { return BotAccess.siteOver(f); }
            public String step() { return "s" + (BotAccess.siteStep(f) + (planet.equals("mercury") ? 4 : 3)) % (planet.equals("mercury") ? 5 : 4); }
            public void clean() { if (!over()) BotAccess.siteEnd(f); }
        };
    }

    static Job throne(ServerLevel l) {
        return new Job() {
            Object f;
            long last;
            String stage = "";
            public String name() { return "THRONE"; }
            public int kit() { return 2; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { return BotAccess.throneMid(); }
            public double radius() { return stage.startsWith("GIANT") ? 14.4 : 25; }
            public boolean hole(Vec3 q) { return BotAccess.throneHole(f, q); }
            public void begin(ServerPlayer p) { f = BotAccess.throne(l); last = l.getGameTime(); LOG.info("throne begins {}", f); }
            public LivingEntity boss() { return f == null ? null : BotAccess.throneBoss(f); }
            public List<BlockPos> seals() { return List.of(); }
            public boolean over() { return f == null || BotAccess.throneOver(f); }
            public String step() { return BotAccess.throneStep(f); }
            public void extra(Bot b) {
                String now = BotAccess.throneStage(f);
                if (now.split(" ")[0].equals(stage.split(" ")[0])) { stage = now; return; }
                LOG.info("throne {} {}: {} -> {} after {} s, health {} low {} taken {} apples {}", b.p.getGameProfile().getName(), b.skill, stage, now, (l.getGameTime() - last) / 20, (int) b.p.getHealth(), (int) b.low, (int) b.taken, b.apples);
                stage = now;
                last = l.getGameTime();
                b.low = 99;
                b.taken = 0;
            }
            public void clean() {
                LOG.info("THRONE END {} after {} s", stage, (l.getGameTime() - last) / 20);
                BotAccess.throneEnd(f);
            }
        };
    }

    static Job crown(ServerLevel l) {
        return new Job() {
            Object f;
            long last;
            String wave = "";
            public String name() { return "ENDLESS"; }
            public int kit() { return 2; }
            public ServerLevel level() { return l; }
            public Vec3 mid() { return Vec3.atBottomCenterOf(EndlessArena.CENTRE.above()); }
            public double radius() { return 21; }
            public void begin(ServerPlayer p) { f = BotAccess.crown(l, p); last = l.getGameTime(); }
            public LivingEntity boss() { return f == null ? null : BotAccess.crownBoss(f); }
            public List<BlockPos> seals() { return List.of(); }
            public boolean over() { return BotAccess.crownOver(f); }
            public String step() { return wave; }
            public void extra(Bot b) {
                String now = BotAccess.crownWave(f).split(" ")[0];
                if (!now.equals(wave)) {
                    LOG.info("endless {} {}: {} after {} s, health {} low {} taken {}", b.p.getGameProfile().getName(), b.skill, BotAccess.crownWave(f), (l.getGameTime() - last) / 20, (int) b.p.getHealth(), (int) b.low, (int) b.taken);
                    wave = now;
                    last = l.getGameTime();
                    b.low = 99;
                    b.taken = 0;
                }
                if (BotAccess.crownPick(f, b.p)) b.apples = 0;
            }
            public void clean() {
                LOG.info("ENDLESS END {}", BotAccess.crownWave(f));
                BotAccess.crownEnd(f);
            }
        };
    }

    // ---------------------------------------------------------------- the brain

    static void think(Bot b) {
        ServerPlayer p = b.p;
        Job j = b.job;
        ServerLevel l = j.level();
        LivingEntity boss = j.boss();
        if (boss != null && b.bossAt < 0) b.bossAt = b.t;
        Vec3 at = p.position(), mid = j.mid();
        if (at.y < mid.y - 6 || at.multiply(1, 0, 1).distanceTo(mid.multiply(1, 0, 1)) > j.radius() + 12) {
            note(b, "fell off", 0);
            p.teleportTo(l, mid.x, mid.y, mid.z, 0, 0);
            p.setDeltaMovement(Vec3.ZERO);
            return;
        }
        // what is painted on the floor, as far as he has noticed it
        List<Omen.Seen> danger = new ArrayList<>();
        Omen.Seen safe = null;
        List<Omen.Seen> pools = new ArrayList<>();
        boolean jump = false;
        for (Omen.Seen m : Omen.seen(l)) {
            if (m.mark().color() == Omen.SAFE) {
                if (m.mark().warn() >= 40 && m.age() >= b.skill.react) if (safe == null || Math.hypot(m.x() - at.x, m.z() - at.z) < Math.hypot(safe.x() - at.x, safe.z() - at.z)) safe = m;
                continue;
            }
            if (m.mark().color() == 0xFFC58CFF && m.mark().a() < 1.5) continue;   // the rewind spot
            boolean missed = b.seen.computeIfAbsent(m.key(), k -> b.rnd.nextDouble() < b.skill.miss);
            if (missed || m.age() < b.skill.react) continue;
            if (m.mark().kind() == Omen.Shape.WAVE) {
                double front = m.mark().front(m.age() - m.mark().warn()), d = Math.hypot(at.x - m.x(), at.z - m.z());
                double v = m.mark().a() / m.mark().b();
                if (m.age() >= m.mark().warn() && d - front < v * 4.5 + 0.8 && d - front > -0.5) jump = true;
                continue;
            }
            if (m.mark().color() == 0xFF9CE030) { pools.add(m); continue; }
            danger.add(m);
        }
        // whom
        LivingEntity target = boss;
        double best = boss == null ? 1e9 : Math.max(0, p.distanceTo(boss) - 1.5);
        if (boss != null && (BotAccess.away(boss) || boss.isInvulnerable() || boss.position().y > mid.y + 3)) best = 1e9;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(26), e -> e instanceof Enemy && e.isAlive())) {
            double d = p.distanceTo(e) + (boss != null ? 5 : 0);
            if (e != boss && d < best && Math.abs(e.getY() - mid.y) < 5) {
                best = d;
                target = e;
            }
        }
        List<BlockPos> seals = j.seals();
        BlockPos seal = null;
        for (BlockPos s : seals) if (seal == null || s.distToCenterSqr(at) < seal.distToCenterSqr(at)) seal = s;
        if (seal != null && (target == null || p.distanceTo(target) > 5)) {
            if (seal.distToCenterSqr(at) < 12) {
                if (++b.wait > 16) {
                    b.wait = 0;
                    if (!p.gameMode.destroyBlock(seal)) l.destroyBlock(seal, false);
                }
            }
        } else seal = null;
        // food
        if (b.eat > 0) {
            if (--b.eat == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
                p.getFoodData().eat(4, 1.2f);
                b.apples++;
            }
        } else if (p.getHealth() < p.getMaxHealth() * 0.5f && !p.hasEffect(MobEffects.REGENERATION) && b.apples < 12 && danger.size() < 3) b.eat = 32;
        if (b.t % 300 == 0) p.getFoodData().eat(8, 0.8f);
        // where to
        Vec3 want;
        double keep;
        boolean lensRun = false;
        if (seal != null) { want = Vec3.atBottomCenterOf(seal); keep = 1.8; }
        else if (target != null) { want = target.position(); keep = 1.9 + target.getBbWidth() / 2; }
        else { want = mid; keep = 3; }
        if (b.eat > 0 && target != null) keep = 9;
        if (safe != null && j.safeRing()) { want = new Vec3(safe.x(), at.y, safe.z()); keep = safe.mark().a() * 0.55; }
        CtcGeoMob sun = boss == null ? null : BotAccess.flaring(boss);
        double speed = p.getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.15 * (b.eat > 0 ? 0.35 : 1);
        Vec3 go = null;
        double cost = 1e9;
        for (int r = 0; r <= 14; r = r < 4 ? r + 1 : r + 2) for (int k = 0; k < (r == 0 ? 1 : 20); k++) {
            double a = k * Math.PI / 10;
            Vec3 q = at.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            double c = r * 0.12;
            double out = Math.hypot(q.x - mid.x, q.z - mid.z);
            if (j.hole(q)) c += 55;
            if (out > j.radius()) c += (out - j.radius()) * 20 + 10;
            double dw = Math.hypot(q.x - want.x, q.z - want.z);
            c += Math.abs(dw - keep) * (dw < keep ? 0.15 : 0.5);
            if (sun != null && !PlanetMobs.shade(l, sun, q)) c += 40;
            for (Omen.Seen m : pools) if (Omen.inside(m.mark(), m.x(), m.z(), q.x, q.z, 0)) c += 9;
            if (j.side() != null && b.rnd != null && (q.z - mid.z) * j.side() < 1) c += 40;
            for (Omen.Seen m : danger) {
                double left = m.mark().warn() - m.age(), need = r / Math.max(0.05, speed);
                if (Omen.inside(m.mark(), m.x(), m.z(), q.x, q.z, 0)) c += 60 - left * 0.4;
                else if (r > 0 && need > left + 1 && Omen.inside(m.mark(), m.x(), m.z(), at.x, at.z, 0)) c += 30 + (need - left);   // too late for that
                else if (r > 0) {   // not through something that goes off right now
                    Vec3 h = at.add(q.subtract(at).scale(0.5));
                    if (left < need * 0.6 && Omen.inside(m.mark(), m.x(), m.z(), h.x, h.z, 0)) c += 15;
                }
            }
            if (c < cost) { cost = c; go = q; }
        }
        Vec3 d = go.subtract(at).multiply(1, 0, 1);
        if (p.horizontalCollision) b.wall = 14;
        if (b.wall > 0 && b.wall-- > 0 && danger.isEmpty()) d = new Vec3(-d.z, 0, d.x).scale(b.t / 300 % 2 == 0 ? 1 : -1).add(d.scale(0.3));
        p.zza = 0;
        p.xxa = 0;
        p.setSprinting(false);
        if (d.length() > 0.35) {
            p.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            p.zza = b.eat > 0 ? 0.25f : 1;
            if (b.eat == 0 && d.length() > 1.2) p.setSprinting(true);
        }
        if ((jump || p.horizontalCollision && d.length() > 0.5) && p.onGround()) p.jumpFromGround();
        // hit
        if (target != null && b.eat == 0 && p.getAttackStrengthScale(0.5f) > 0.95f && !target.isInvulnerable()) {
            double reach = target.getBoundingBox().distanceToSqr(p.getEyePosition());
            if (reach < 9 && b.swing-- <= 0) {
                if (b.rnd.nextDouble() > b.skill.uptime) b.swing = 6;   // he hesitates
                else {
                    float yaw = p.getYRot();
                    Vec3 to = target.position().subtract(at);
                    p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
                    boolean sprint = p.isSprinting();
                    p.setSprinting(false);
                    p.attack(target);
                    p.setSprinting(sprint);
                    p.setYRot(yaw);
                }
            }
        }
        if (b.skill == Skill.GOOD && boss != null && p.distanceTo(boss) < 8) {   // the level 7 blade
            Vec3 to = boss.getBoundingBox().getCenter().subtract(p.getEyePosition());
            if (b.t % 20 == 0 && p.getMainHandItem().getItem() instanceof SwordItem && p.level().getGameTime() >= p.getPersistentData().getLong("ctcCleaveReady")) {
                float yaw = p.getYRot(), pitch = p.getXRot();
                p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
                p.setXRot((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
                BotAccess.cleave(p);
                p.setYRot(yaw);
                p.setXRot(pitch);
            }
        }
        j.extra(b);
    }

    static void note(Bot b, String what, float dmg) {
        float[] v = b.by.computeIfAbsent(what, k -> new float[2]);
        v[0]++;
        v[1] += dmg;
    }

    static Bot of(Entity e) {
        for (Bot b : BOTS) if (b.p == e) return b;
        return null;
    }

    static void finish(Bot b, String how) {
        Job j = b.job;
        StringBuilder by = new StringBuilder();
        b.by.entrySet().stream().sorted((x, y) -> Float.compare(y.getValue()[1], x.getValue()[1])).limit(7)
                .forEach(e -> by.append(String.format(Locale.ROOT, " %s x%.0f=%.0f", e.getKey(), e.getValue()[0], e.getValue()[1])));
        LivingEntity boss = how.equals("WIN") ? null : j.boss();
        String line = String.format(Locale.ROOT, "%-7s %4ds (boss %4ds) dealt %5.0f (%4.1f/s) taken %4.0f low %2.0f apples %d%s |%s", how, b.t / 20, b.bossAt < 0 ? 0 : (b.t - b.bossAt) / 20, b.dealt,
                b.bossAt < 0 ? 0 : b.dealt * 20 / Math.max(1, b.t - b.bossAt), b.taken, b.low, b.apples, boss == null ? "" : String.format(Locale.ROOT, " boss left %.0f%%", 100 * boss.getHealth() / boss.getMaxHealth()), by);
        String key = j.name() + " / " + b.skill;
        RESULTS.computeIfAbsent(key, k -> new ArrayList<>()).add(line);
        LOG.info("{}: {}", key, line);
        done++;
        j.clean();
        BUSY.remove(j.name().replace(" OVERCLOCK", ""));
        b.job = null;
        b.idle = true;
        b.p.teleportTo(b.p.server.overworld(), -5000 - 40 * BOTS.indexOf(b), -60, -5000, 0, 0);   // out of the way of the others
        b.p.hasChangedDimension();
    }

    public static void start() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (LivingDeathEvent e) -> {
            Bot b = of(e.getEntity());
            if (b == null) return;
            e.setCanceled(true);
            b.p.setHealth(b.p.getMaxHealth());
            b.dead = true;
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (LivingDamageEvent.Post e) -> {
            Bot b = of(e.getEntity());
            if (b != null && b.job != null && b.t > 0) {
                b.taken += e.getNewDamage();
                b.low = Math.min(b.low, b.p.getHealth());
                boolean omen = StackWalker.getInstance().walk(s -> s.anyMatch(f -> f.getClassName().endsWith(".Omen")));
                String who = e.getSource().getEntity() == null ? e.getSource().getMsgId() : e.getSource().getEntity() == b.job.boss() ? omen ? "omen " + b.job.step() : "melee" : "minion";
                note(b, who, e.getNewDamage());
            }
            Bot a = of(e.getSource().getEntity());
            if (a != null && a.job != null && a.t > 0 && e.getEntity() == a.job.boss()) a.dealt += e.getNewDamage();
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            try {
                run(e.getServer().overworld());
            } catch (Throwable t) {
                LOG.error("CTC BOT FAILED {}", java.util.Arrays.toString(java.util.Arrays.copyOf(t.getStackTrace(), 12)), t);
                e.getServer().halt(false);
            }
        });
    }

    static void add(java.util.function.Supplier<Job> j, int n) {
        for (Skill s : Skill.values()) for (int i = 0; i < n; i++) QUEUE.add(new Object[] { j, s });
    }

    static void run(ServerLevel l) {
        ServerLevel sky = l.getServer().getLevel(SkyWorld.DIM);
        if (++tick == 40) {
            l.getServer().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, l.getServer());
            l.getServer().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY).set(true, l.getServer());
            l.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
            l.setDayTime(18000);
            for (int i = 0; i < 10; i++) BOTS.add(new Bot(join(l, "Bot" + i), 77 + i));
            for (Bot b : BOTS) b.idle = true;
            String only = System.getenv().getOrDefault("CTC_BOT_ONLY", "");
            int n = Integer.parseInt(System.getenv().getOrDefault("CTC_BOT_RUNS", "3"));
            List<Object[]> all = new ArrayList<>();
            for (SkyBoss.Trial t : SkyBoss.Trial.values()) add(() -> sky(t, false, sky), n);
            for (SkyBoss.Trial t : SkyBoss.Trial.values()) add(() -> sky(t, true, sky), Math.max(1, n / 2));
            for (int a = 0; a < 3; a++) {
                int x = a;
                add(() -> first(x, sky), Math.max(1, n / 2));
            }
            for (String pl : new String[] { "moon", "mars", "venus", "mercury" }) {
                add(() -> planet(pl, false, l), n);
                add(() -> planet(pl, true, l), Math.max(1, n / 2));
            }
            add(() -> crown(sky), n);
            add(() -> throne(l.getServer().getLevel(net.minecraft.world.level.Level.END)), n);
            String[] places = { "wilds", "moon", "mars", "venus", "mercury", "end" };
            int slot = 0;
            for (CtcGeoMob.Kind k : CtcGeoMob.Kind.values()) if (k.mini) for (int i = 0; i < places.length; i++) {
                int s = slot++, tier = new int[] { 1, 2, 3, 4, 4, 5 }[i];
                String pl = places[i];
                add(() -> mini(k, pl, tier, s, l), 1);
            }
            if (!only.isEmpty()) QUEUE.removeIf(q -> !((java.util.function.Supplier<Job>) q[0]).get().name().matches(only));
            total = QUEUE.size();
            LOG.info("{} fights", total);
        }
        if (tick == 60) {
            combos(l);
            l.getServer().tickRateManager().requestGameToSprint(20 * 60 * 600);
        }
        if (tick < 60) return;
        if (tick < 60 + 20 * 14 * 10) { }
        for (Bot b : BOTS) {
            b.p.connection.resetPosition();
            b.p.serverLevel().getChunkSource().move(b.p);
            if (b.idle) {
                b.idle = false;
                Object[] pick = null;
                for (Object[] q : QUEUE) {
                    Job j = ((java.util.function.Supplier<Job>) q[0]).get();
                    if (BUSY.contains(j.name().replace(" OVERCLOCK", ""))) continue;
                    pick = q;
                    b.job = j;
                    b.skill = (Skill) q[1];
                    break;
                }
                if (pick == null) { b.idle = true; b.p.doTick(); continue; }
                QUEUE.remove(pick);
                BUSY.add(b.job.name().replace(" OVERCLOCK", ""));
                Vec3 m = b.job.mid();
                b.t = -60;
                b.p.teleportTo(b.job.level(), m.x + 4, m.y, m.z, 0, 0);
                b.p.hasChangedDimension();
            }
            if (b.job == null) continue;
            if (b.t < 0) {
                b.p.setHealth(b.p.getMaxHealth());
                b.p.setDeltaMovement(Vec3.ZERO);
                if (++b.t == 0) {
                    Vec3 m = b.job.mid();
                    kit(b.p, KITS[b.job.kit()]);
                    b.p.teleportTo(b.job.level(), m.x + 4, m.y, m.z, 0, 0);
                    b.p.hasChangedDimension();
                    b.dead = false;
                    b.low = 99;
                    b.dealt = b.taken = 0;
                    b.apples = b.eat = b.wait = b.swing = 0;
                    b.bossAt = -1;
                    b.by.clear();
                    b.seen.clear();
                    b.job.begin(b.p);
                }
                b.p.doTick();
                continue;
            }
            b.t++;
            if (b.dead) finish(b, "DEAD");
            else if (b.job.over()) finish(b, "WIN");
            else if (b.t > LIMIT * (b.job.name().equals("ENDLESS") ? 5 : b.job.name().equals("THRONE") ? 2 : 1)) {
                StringBuilder sb = new StringBuilder("bot at " + b.p.position().subtract(b.job.mid()) + " eat " + b.eat + " apples " + b.apples + " spec " + b.p.isSpectator());
                for (Mob m : b.job.level().getEntitiesOfClass(Mob.class, b.p.getBoundingBox().inflate(60))) sb.append("; ").append(m.getType()).append(m.position().subtract(b.job.mid())).append(" hp ").append(m.getHealth()).append(" noai ").append(m.isNoAi()).append(" target ").append(m.getTarget() != null).append(" sees ").append(m.hasLineOfSight(b.p));
                LOG.info("STUCK {} {} {}", b.job.name(), sb, BotAccess.site(b.job.name()));
                finish(b, "TIMEOUT");
            }
            else {
                think(b);
                b.p.doTick();
            }
        }
        if (tick % 2400 == 0) LOG.info("tick {}, {} of {} fights, {}", tick, done, total, BUSY);
        if (done >= total && COMBO.isEmpty()) {
            LOG.info("================ RESULTS");
            RESULTS.forEach((k, v) -> {
                LOG.info("== {}: {} of {} won", k, v.stream().filter(s -> s.startsWith("WIN")).count(), v.size());
                for (String s : v) LOG.info("     {}", s);
            });
            LOG.info("CTC BOT OK");
            l.getServer().halt(false);
        }
    }

    // ---------------------------------------------------------------- the ten combos, on five husks and one big one

    static final List<Object[]> COMBO = new ArrayList<>();

    static void combos(ServerLevel l) {
        int i = 0;
        for (GadgetDuo d : GadgetDuo.values()) {
            ServerPlayer p = join(l, "Duo" + i);
            Vec3 at = new Vec3(-1000.5 - i * 96, -60, 1000.5);
            p.teleportTo(l, at.x, at.y, at.z, 0, 20);
            COMBO.add(new Object[] { d, p, at, 0, new ArrayList<LivingEntity>(), 0f });
            i++;
        }
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            for (Object[] c : List.copyOf(COMBO)) combo(l, c);
        });
    }

    @SuppressWarnings("unchecked")
    static void combo(ServerLevel l, Object[] c) {
        GadgetDuo d = (GadgetDuo) c[0];
        ServerPlayer p = (ServerPlayer) c[1];
        Vec3 at = (Vec3) c[2];
        int t = (int) c[3];
        c[3] = t + 1;
        List<LivingEntity> foes = (List<LivingEntity>) c[4];
        p.connection.resetPosition();
        p.doTick();
        if (t == 0) {
            var h = CreativeWorld.curios(p).get("gadget/getStacks");
            h.setStackInSlot(0, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(CtcCore.id(d.a))));
            h.setStackInSlot(1, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(CtcCore.id(d.b))));
        }
        if (t == 140) {
            for (int i = 0; i < 6; i++) {
                Mob m = EntityType.HUSK.create(l);
                double a = i * Math.PI / 5 - 0.4;
                m.moveTo(at.x - Math.cos(a) * 5, at.y, at.z + 2 + Math.abs(Math.sin(a)) * 4, 0, 0);
                m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(i == 5 ? 600 : 120);
                m.setHealth(m.getMaxHealth());
                m.setPersistenceRequired();
                foes.add(m);
                l.addFreshEntity(m);
                m.setTarget(p);
            }
            p.setHealth(10);
        }
        if (t == 144) GadgetDuo.use(p);
        if (t == 150) GadgetDuo.use(p);   // locked: nothing may happen
        if (t == 360) {
            float small = 0, big = 0;
            int alive = 0;
            for (int i = 0; i < foes.size(); i++) {
                LivingEntity e = foes.get(i);
                float lost = e.getMaxHealth() - Math.max(0, e.getHealth());
                if (i == 5) big = lost;
                else small += lost;
                if (e.isAlive()) alive++;
                else if (e.getRemovalReason() != null) LOG.info("combo {}: {} {} at {}", d, i, e.getRemovalReason(), e.position());
            }
            LOG.info("combo {}: {} on five mobs, {} on the boss, player 10 -> {} health, moved {}, {} alive", d, (int) small, (int) big, (int) p.getHealth(), String.format(Locale.ROOT, "%.1f", p.position().distanceTo(at)), alive);
            for (LivingEntity e : foes) e.discard();
            p.setHealth(p.getMaxHealth());
            COMBO.remove(c);
        }
    }

    private BalanceBot() {}
}
