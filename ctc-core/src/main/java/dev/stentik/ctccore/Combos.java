package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 2.7 chip combinations. Two chips in the same weapon or the same tool work together; in armor the two chips can sit in
 * any worn pieces (Terra in the chestplate and Kinetic in the boots count). The Codex in the Chip panel lists them all
 * ({@link #ALL}); the effects hook into the chip code (ChipEvents, Chips22, ArmorChips, ToolChips, DashPayload).
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Combos {
    private Combos() {
    }

    /** One combination for the Codex: what it does in a weapon, a tool and armor (false = nothing there). */
    public record Combo(ChipType a, ChipType b, boolean weapon, boolean tool, boolean armor) {
        public String key() {
            return a.id + "_" + b.id;
        }

        public boolean is(ChipType x, ChipType y) {
            return a == x && b == y || a == y && b == x;
        }
    }

    public static final List<Combo> ALL = List.of(
            new Combo(ChipType.COPPER, ChipType.KINETIC, true, true, true),
            new Combo(ChipType.COPPER, ChipType.GRAVITY, true, false, true),
            new Combo(ChipType.IRON, ChipType.KINETIC, false, true, false),
            new Combo(ChipType.IRON, ChipType.GRAVITY, true, false, false),
            new Combo(ChipType.EMBER, ChipType.TERRA, true, true, true),
            new Combo(ChipType.EMBER, ChipType.KINETIC, true, true, true),
            new Combo(ChipType.EMBER, ChipType.MARTIAN, true, true, true),
            new Combo(ChipType.EMBER, ChipType.ACID, true, false, false),
            new Combo(ChipType.EMBER, ChipType.VOID, true, true, true),
            new Combo(ChipType.TERRA, ChipType.KINETIC, true, true, true),
            new Combo(ChipType.TERRA, ChipType.GRAVITY, true, false, true),
            new Combo(ChipType.TERRA, ChipType.ACID, false, false, true),
            new Combo(ChipType.KINETIC, ChipType.LUNAR, true, false, true),
            new Combo(ChipType.KINETIC, ChipType.GRAVITY, true, false, true),
            new Combo(ChipType.KINETIC, ChipType.MARTIAN, false, false, true),
            new Combo(ChipType.KINETIC, ChipType.ACID, false, false, true),
            new Combo(ChipType.KINETIC, ChipType.MERCURY, true, false, true),
            new Combo(ChipType.KINETIC, ChipType.VOID, false, false, true),
            new Combo(ChipType.LUNAR, ChipType.GRAVITY, true, false, true),
            new Combo(ChipType.GRAVITY, ChipType.MARTIAN, true, false, true),
            new Combo(ChipType.GRAVITY, ChipType.FLARE, true, false, true),
            new Combo(ChipType.DUST, ChipType.FLARE, true, false, false),
            new Combo(ChipType.ACID, ChipType.MERCURY, false, false, true),
            new Combo(ChipType.FLARE, ChipType.VOID, true, false, false));

    public static Combo find(ChipType x, ChipType y) {
        for (Combo c : ALL) if (c.is(x, y)) return c;
        return null;
    }

    // ================================================================== which combos are on

    static boolean weapon(ItemStack w, ChipType a, ChipType b) {
        return Gear.of(w) == Gear.WEAPON && Chips.level(w, a) > 0 && Chips.level(w, b) > 0;
    }

    static boolean tool(ItemStack t, ChipType a, ChipType b) {
        return Gear.of(t) == Gear.TOOL && Chips.level(t, a) > 0 && Chips.level(t, b) > 0;
    }

    /** Armor: both chips anywhere in the worn set. */
    static boolean armor(LivingEntity e, ChipType a, ChipType b) {
        Set<ChipType> worn = ChipEvents.armorChips(e);
        return worn.contains(a) && worn.contains(b);
    }

    static boolean enemy(LivingEntity e, LivingEntity self) {
        return e != self && e.isAlive() && e instanceof Enemy;
    }

    static List<LivingEntity> enemies(LivingEntity around, double r, LivingEntity self) {
        return around.level().getEntitiesOfClass(LivingEntity.class, around.getBoundingBox().inflate(r), e -> enemy(e, self) && e != around);
    }

    static boolean berserk(Player p) {
        return Chips.worn(p, net.minecraft.world.entity.EquipmentSlot.LEGS, ChipType.MARTIAN) > 0 && p.getHealth() <= p.getMaxHealth() * 0.5f
                && p.level().getGameTime() >= p.getPersistentData().getLong("ctcBerserkOff");
    }

    // ================================================================== timed attribute debuffs (Corrosion, armor shred)

    private record Debuff(LivingEntity e, Holder<Attribute> attr, ResourceLocation id, long until) {
    }

    private static final List<Debuff> DEBUFFS = new ArrayList<>();

    static void debuff(LivingEntity e, Holder<Attribute> attr, ResourceLocation id, double v, AttributeModifier.Operation op, int ticks) {
        var inst = e.getAttribute(attr);
        if (inst == null) return;
        inst.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
        DEBUFFS.removeIf(d -> d.e == e && d.id.equals(id));
        DEBUFFS.add(new Debuff(e, attr, id, e.level().getGameTime() + ticks));
    }

    private record Later(int at, Runnable run) {
    }

    private static final List<Later> LATER = new ArrayList<>();

    static void later(int serverTick, Runnable r) {
        LATER.add(new Later(serverTick, r));
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        if (!LATER.isEmpty()) {
            int now = event.getServer().getTickCount();
            List<Later> due = new ArrayList<>();
            LATER.removeIf(l -> l.at <= now && due.add(l));
            for (Later l : due) l.run.run();
        }
        if (DEBUFFS.isEmpty()) return;
        for (Iterator<Debuff> it = DEBUFFS.iterator(); it.hasNext();) {
            Debuff d = it.next();
            if (d.e.isRemoved() || d.e.level().getGameTime() >= d.until) {
                var inst = d.e.getAttribute(d.attr);
                if (inst != null) inst.removeModifier(d.id);
                it.remove();
            }
        }
    }

    // ================================================================== weapons (hooks from ChipEvents and Chips22)

    /** Copper shock (every 5th hit) just happened. */
    static void shock(LivingEntity attacker, LivingEntity target) {
        if (!(attacker instanceof Player p)) return;
        ItemStack w = p.getMainHandItem();
        p.getPersistentData().putLong("ctcShockAt", p.level().getGameTime());
        if (weapon(w, ChipType.COPPER, ChipType.GRAVITY)) {   // chain lightning into everything Gravity pulls
            for (LivingEntity m : enemies(target, 5, p)) {
                m.invulnerableTime = 0;
                m.hurt(p.damageSources().indirectMagic(p, p), 3f);
                ChipEvents.effect(m, MobEffects.MOVEMENT_SLOWDOWN, 20, 6);
                line(p.level(), target, m);
            }
        }
    }

    /** Gravity pulled these enemies toward the target. */
    static void pulled(LivingEntity attacker, LivingEntity target, List<LivingEntity> pulled) {
        if (!(attacker instanceof Player p) || pulled.isEmpty()) return;
        ItemStack w = p.getMainHandItem();
        for (LivingEntity m : pulled) {
            if (weapon(w, ChipType.IRON, ChipType.GRAVITY))
                debuff(m, Attributes.ARMOR, CtcCore.id("combo_shred"), -0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 60);
            if (weapon(w, ChipType.GRAVITY, ChipType.MARTIAN)) m.igniteForSeconds(4);
            if (weapon(w, ChipType.GRAVITY, ChipType.FLARE)) BossChips.mark(m);
            if (weapon(w, ChipType.TERRA, ChipType.GRAVITY)) ChipEvents.effect(m, MobEffects.MOVEMENT_SLOWDOWN, 40, 6);   // the root trap holds them
        }
    }

    /** Terra + Gravity weapon: the pull reaches further. */
    static double pullRange(LivingEntity attacker) {
        return attacker instanceof Player p && weapon(p.getMainHandItem(), ChipType.TERRA, ChipType.GRAVITY) ? 8 : 5;
    }

    /** Terra weapon root time, longer with the Kinetic combo. */
    static int rootTicks(LivingEntity attacker, int base) {
        if (attacker instanceof Player p && weapon(p.getMainHandItem(), ChipType.TERRA, ChipType.KINETIC))
            return base + 4 * p.getPersistentData().getInt("ctcCombo");
        return base;
    }

    /** Lunar launch: with Kinetic the target only hangs in the air (keep the combo going); with Gravity it is slammed down. */
    static void lunar(LivingEntity attacker, LivingEntity target, int n) {
        if (!(attacker instanceof Player p)) return;
        ItemStack w = p.getMainHandItem();
        if (weapon(w, ChipType.KINETIC, ChipType.LUNAR)) {
            target.removeEffect(MobEffects.LEVITATION);
            ChipEvents.effect(target, MobEffects.LEVITATION, 6, 0);
            ChipEvents.effect(target, MobEffects.SLOW_FALLING, 40, 0);
        } else if (weapon(w, ChipType.LUNAR, ChipType.GRAVITY) && p.level() instanceof ServerLevel s) {
            later(s.getServer().getTickCount() + 20 + 10 * n, () -> slam(p, target));
        }
    }

    private static void slam(Player p, LivingEntity t) {
        if (!t.isAlive() || t.onGround()) return;
        t.removeEffect(MobEffects.LEVITATION);
        double h = 0;
        BlockPos at = t.blockPosition();
        while (h < 24 && t.level().getBlockState(at.below((int) h + 1)).isAir()) h++;
        t.setDeltaMovement(0, -3, 0);
        t.hurtMarked = true;
        t.invulnerableTime = 0;
        t.hurt(p.damageSources().playerAttack(p), (float) (2 + h));
        t.level().playSound(null, t.blockPosition(), SoundEvents.MACE_SMASH_AIR, SoundSource.PLAYERS, 0.8f, 0.8f);
    }

    /**
     * After the weapon chips of a player hit (Chips22, LOW priority). combo = Kinetic combo now, backlash = the Ember
     * counter just reached 8. Returns the new damage.
     */
    static float weaponHit(Player p, ItemStack w, LivingEntity target, float amount, int combo, boolean backlash) {
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        int n;
        if (backlash) {
            if (weapon(w, ChipType.EMBER, ChipType.TERRA)) ChipEvents.effect(target, MobEffects.MOVEMENT_SLOWDOWN, 80, 6);
            if (weapon(w, ChipType.EMBER, ChipType.VOID)) blackHole(p, target);
        }
        if (weapon(w, ChipType.EMBER, ChipType.KINETIC) && combo > 0 && p.getRandom().nextFloat() < 0.05f * combo) {
            int burn = Math.min(12 * 20, target.getRemainingFireTicks() + 40);   // the burning stacks up
            target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), burn));
        }
        if (weapon(w, ChipType.EMBER, ChipType.ACID) && target.isOnFire() && target.hasEffect(MobEffects.POISON)) {
            debuff(target, Attributes.ARMOR, CtcCore.id("combo_corrosion"), -3, AttributeModifier.Operation.ADD_VALUE, 100);
            if (p.level() instanceof ServerLevel s)
                s.sendParticles(ParticleTypes.ITEM_SLIME, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 8, 0.3, 0.4, 0.3, 0.05);
        }
        if (weapon(w, ChipType.KINETIC, ChipType.GRAVITY) && combo >= 5) {   // the combo hits everything the pull gathered
            final float part = amount * 0.4f;
            for (LivingEntity m : enemies(target, 3, p))
                p.level().getServer().execute(() -> { m.invulnerableTime = 0; m.hurt(p.damageSources().playerAttack(p), part); });
        }
        if (weapon(w, ChipType.KINETIC, ChipType.MERCURY) && (n = Chips.level(w, ChipType.KINETIC)) > 0 && combo >= 10 * n) {
            int c = data.getInt("ctcDouble") + 1;
            if (c >= 4) {
                c = 0;
                final float again = amount;
                p.level().getServer().execute(() -> { if (target.isAlive()) { target.invulnerableTime = 0; target.hurt(p.damageSources().playerAttack(p), again); } });
            }
            data.putInt("ctcDouble", c);
        }
        if (weapon(w, ChipType.DUST, ChipType.FLARE)) target.getPersistentData().putLong("ctcMarkBoost", now + BossChips.MARK_TICKS);
        if (weapon(w, ChipType.FLARE, ChipType.VOID)) target.getPersistentData().putBoolean("ctcMarkVoid", true);
        // armor: Ember + Kinetic charges the ember dash with melee hits
        if (armor(p, ChipType.EMBER, ChipType.KINETIC)) {
            int c = Math.min(5, data.getInt("ctcEmberCharge") + 1);
            data.putInt("ctcEmberCharge", c);
            if (c == 5) Momentum.badge(p, "Ember dash", 0xFF6A2B);
        }
        return amount;
    }

    /** Kinetic combo gain: +3 right after a Copper shock with Copper + Kinetic. */
    static int comboGain(Player p, ItemStack w) {
        return weapon(w, ChipType.COPPER, ChipType.KINETIC) && p.getPersistentData().getLong("ctcShockAt") == p.level().getGameTime() ? 4 : 1;
    }

    /** Ember + Martian weapon: the 8th hit explodes around you instead of blinding you; returns true when it took over. */
    static boolean emberBlast(Player p, ItemStack w) {
        if (!weapon(w, ChipType.EMBER, ChipType.MARTIAN)) return false;
        for (LivingEntity m : enemies(p, 3, p)) {
            m.invulnerableTime = 0;
            m.hurt(p.damageSources().playerAttack(p), 4f);
            m.igniteForSeconds(4);
        }
        p.hurt(p.damageSources().onFire(), 2f);   // a little of it hits you too
        if (p.level() instanceof ServerLevel s) {
            s.sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY() + 1, p.getZ(), 1, 0, 0, 0, 0);
            s.sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 40, 1.5, 0.3, 1.5, 0.05);
        }
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6f, 1.3f);
        Momentum.text(p, "Ember blast!", 0xFF6A2A);
        return true;
    }

    private static void blackHole(Player p, LivingEntity target) {
        for (LivingEntity m : enemies(target, 6, p)) {
            Vec3 pull = target.position().subtract(m.position());
            if (pull.lengthSqr() < 1) continue;
            m.setDeltaMovement(m.getDeltaMovement().add(pull.normalize().scale(0.6).add(0, 0.1, 0)));
            m.hurtMarked = true;
        }
        if (p.level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 40, 0.6, 0.6, 0.6, 0.3);
        p.level().playSound(null, target.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.3f, 2f);
    }

    /** Dust + Flare: a blinded and marked target takes +30 % instead of +15 %. */
    static float markBonus(LivingEntity target) {
        return target.getPersistentData().getLong("ctcMarkBoost") > target.level().getGameTime() && target.hasEffect(MobEffects.BLINDNESS) ? 1.30f : 1.15f;
    }

    /** Flare + Void: when a marked target dies, the enemies around it are thrown a few blocks apart. */
    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide || !dead.getPersistentData().getBoolean("ctcMarkVoid")
                || dead.level().getGameTime() >= dead.getPersistentData().getLong("ctcMarked")) return;
        for (LivingEntity m : dead.level().getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(6), x -> x != dead && x.isAlive() && x instanceof Enemy)) {
            for (int i = 0; i < 8; i++) {
                double a = m.getRandom().nextDouble() * Math.PI * 2, d = 3 + m.getRandom().nextDouble() * 2;
                if (m.randomTeleport(m.getX() + Math.cos(a) * d, m.getY(), m.getZ() + Math.sin(a) * d, true)) break;
            }
        }
        if (dead.level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.PORTAL, dead.getX(), dead.getY() + 1, dead.getZ(), 60, 1.5, 1, 1.5, 0.5);
    }

    private static void line(net.minecraft.world.level.Level level, LivingEntity a, LivingEntity b) {
        if (!(level instanceof ServerLevel s)) return;
        Vec3 from = a.position().add(0, a.getBbHeight() / 2, 0), to = b.position().add(0, b.getBbHeight() / 2, 0);
        for (int i = 0; i <= 8; i++) {
            Vec3 q = from.lerp(to, i / 8.0);
            s.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0.01);
        }
    }

    // ================================================================== tools

    /** Momentum gain per block: Copper + Kinetic builds it twice as fast. */
    static int momentumGain(ItemStack tool) {
        return tool(tool, ChipType.COPPER, ChipType.KINETIC) ? 2 : 1;
    }

    static boolean fullMomentum(Player p, ItemStack tool) {
        int k = Chips.level(tool, ChipType.KINETIC);
        var d = p.getPersistentData();
        return k > 0 && d.getInt("ctcMomentum") >= Kinetic.RIP_1 && p.level().getGameTime() - d.getLong("ctcMined") < 40;   // 2.9.1: from Ore Rip I
    }

    /** Terra + Kinetic: a vein (or tree) on full momentum takes no durability. */
    static boolean freeVein(Player p, ItemStack tool) {
        return tool(tool, ChipType.TERRA, ChipType.KINETIC) && fullMomentum(p, tool);
    }

    static void afterFreeVein(Player p) {
        var d = p.getPersistentData();
        d.putInt("ctcMomentum", d.getInt("ctcMomentum") / 2);   // build it up again
    }

    /** Iron + Kinetic: the ore scan reaches further with momentum, up to 16 blocks. */
    static int scanRadius(Player p, ItemStack tool, int base) {
        int k = Chips.level(tool, ChipType.KINETIC);
        if (k <= 0 || !tool(tool, ChipType.IRON, ChipType.KINETIC)) return base;
        var d = p.getPersistentData();
        if (p.level().getGameTime() - d.getLong("ctcMined") > 100) return base;
        float part = Math.min(1f, d.getInt("ctcMomentum") / (float) Kinetic.RIP_2);
        return base + Math.round(part * (16 - base));
    }

    /** A block broken with a chipped tool (ToolChips). */
    static void toolBroken(Player p, ItemStack tool, java.util.Map<ChipType, Integer> c, ServerLevel level, BlockPos pos, BlockState state) {
        // Ember + Kinetic: on full momentum every 8th block pulls 1 to 3 natural ores within 5 blocks out of the rock, smelted
        if (!(p instanceof ServerPlayer sp) || GatherEvents.busy() || !tool(tool, ChipType.EMBER, ChipType.KINETIC) || !fullMomentum(p, tool)) return;
        var d = p.getPersistentData();
        int cnt = d.getInt("ctcEmberPull") + 1;
        if (cnt < 8) {
            d.putInt("ctcEmberPull", cnt);
            return;
        }
        d.putInt("ctcEmberPull", 0);
        List<BlockPos> ores = new ArrayList<>();
        int want = 1 + p.getRandom().nextInt(3);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-5, -5, -5), pos.offset(5, 5, 5))) {
            if (q.equals(pos) || q.distSqr(pos) > 25.5) continue;
            BlockState s = level.getBlockState(q);
            if (s.is(Tags.Blocks.ORES) && level.getBlockEntity(q) == null && tool.isCorrectToolForDrops(s)) ores.add(q.immutable());
            if (ores.size() >= want) break;
        }
        if (ores.isEmpty()) return;
        GatherEvents.breakAs(sp, tool, ores);
        // the drops come to you, not behind the wall
        for (BlockPos q : ores) {
            for (ItemEntity it : level.getEntitiesOfClass(ItemEntity.class, new AABB(q).inflate(1)))
                it.teleportTo(p.getX(), p.getY() + 0.5, p.getZ());
            level.sendParticles(ParticleTypes.FLAME, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
        }
        level.playSound(null, p.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.4f, 1.4f);
    }

    /** Drop changes of tool combos (ToolChips.drops, after Martian and Ember). martianBonus = Martian added extra ore. */
    static void toolDrops(BlockDropsEvent event, ItemStack tool, boolean martianBonus, boolean smelted) {
        ServerLevel level = event.getLevel();
        BlockState state = event.getState();
        BlockPos pos = event.getPos();
        var random = level.getRandom();
        // Crit Martian: 10 % to double the extra dose once Ember smelted it
        if (martianBonus && smelted && tool(tool, ChipType.EMBER, ChipType.MARTIAN) && random.nextFloat() < 0.10f) {
            for (ItemEntity d : event.getDrops()) {
                if (d.getItem().is(Tags.Items.INGOTS) || d.getItem().is(Tags.Items.GEMS)) {
                    d.getItem().grow(1);
                    level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.2);
                    break;
                }
            }
        }
        // Ember + Terra: a bonus on top of the stripped logs / smelted ores, farming stays as it is
        if (smelted && tool(tool, ChipType.EMBER, ChipType.TERRA) && !GatherEvents.off(tool)) {
            ItemStack bonus = ItemStack.EMPTY;
            if (state.is(BlockTags.LOGS) && random.nextFloat() < 0.25f) bonus = new ItemStack(Items.CHARCOAL);
            else if (state.is(Tags.Blocks.ORES) && random.nextFloat() < 0.20f) {
                for (ItemEntity d : event.getDrops())
                    if (d.getItem().is(Tags.Items.INGOTS) || d.getItem().is(Tags.Items.GEMS)) { bonus = d.getItem().copyWithCount(1); break; }
            }
            if (!bonus.isEmpty()) event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, bonus));
        }
    }

    /** Ember + Void: what the Void filter deletes burns to XP instead, 1 point for every 16 items. */
    static void burned(Player p, ItemStack tool, int count) {
        if (!tool(tool, ChipType.EMBER, ChipType.VOID) || !(p.level() instanceof ServerLevel s)) return;
        var d = p.getPersistentData();
        int c = d.getInt("ctcBurned") + count;
        if (c >= 16) {
            ExperienceOrb.award(s, p.position(), c / 16);
            c %= 16;
        }
        d.putInt("ctcBurned", c);
    }

    // ================================================================== armor

    /** Getting hit (ArmorChips.hurt, before the paybacks). Returns false when the hit is cancelled (Kinetic + Void phase). */
    static boolean armorHurt(LivingIncomingDamageEvent event, LivingEntity target, LivingEntity attacker) {
        if (!(target instanceof Player p)) return true;
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        // Kinetic + Void: 0.5 s after a dash mobs and projectiles go through you
        if (now - d.getLong("ctcDash") <= 10 && armor(p, ChipType.KINETIC, ChipType.VOID)
                && (attacker != null || event.getSource().getDirectEntity() instanceof Projectile)) {
            event.setCanceled(true);
            return false;
        }
        if (attacker != null && attacker != p && d.getInt("ctcRoot") >= 20) {
            if (armor(p, ChipType.EMBER, ChipType.TERRA)) attacker.igniteForSeconds(4);   // burning roots
            if (armor(p, ChipType.TERRA, ChipType.ACID)) ChipEvents.effect(attacker, MobEffects.POISON, 60, 0);   // thorns
        }
        return true;
    }

    /** Void chestplate dodged an attack. */
    static void dodged(LivingEntity target, LivingEntity attacker) {
        if (attacker != null && armor(target, ChipType.EMBER, ChipType.VOID)) attacker.igniteForSeconds(4);
    }

    /** A Kinetic dash: returns the speed (Ember charge and Void make it longer). */
    static double dash(ServerPlayer p) {
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        double scale = 1.25;
        if (armor(p, ChipType.KINETIC, ChipType.VOID)) {
            scale = 1.6;
        }
        if (armor(p, ChipType.EMBER, ChipType.KINETIC) && d.getInt("ctcEmberCharge") >= 5) {
            d.putInt("ctcEmberCharge", 0);
            d.putLong("ctcEmberDash", now);
            scale = Math.max(scale, 1.8);
            p.serverLevel().sendParticles(ParticleTypes.FLAME, p.getX(), p.getY() + 0.5, p.getZ(), 30, 0.4, 0.4, 0.4, 0.05);
        }
        if (armor(p, ChipType.COPPER, ChipType.KINETIC)) d.putLong("ctcDashShock", now);
        if (armor(p, ChipType.TERRA, ChipType.KINETIC) && now - d.getLong("ctcRootedAt") <= 20) {   // dash straight out of the roots
            for (LivingEntity m : enemies(p, 4, p)) ChipEvents.effect(m, MobEffects.MOVEMENT_SLOWDOWN, 60, 6);
            p.serverLevel().sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK,
                    net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()), p.getX(), p.getY(), p.getZ(), 30, 2, 0.1, 2, 0.1);
        }
        if (armor(p, ChipType.KINETIC, ChipType.ACID)) cloud(p, 2.0f, 60);
        return scale;
    }

    /** Kinetic + Void: +1 s dash cooldown. */
    static int dashCooldown(ServerPlayer p, int base) {
        return armor(p, ChipType.KINETIC, ChipType.VOID) ? base + 20 : base;
    }

    private static void cloud(Player p, float r, int ticks) {
        AreaEffectCloud c = new AreaEffectCloud(p.level(), p.getX(), p.getY(), p.getZ());
        c.setOwner(p);
        c.setRadius(r);
        c.setRadiusPerTick(-r / ticks);
        c.setDuration(ticks);
        c.setWaitTime(0);
        c.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
        p.level().addFreshEntity(c);
    }

    /** A moon jump: Kinetic + Lunar refills the dashes, Lunar + Gravity lets you pound right away. */
    static void moonJump(Player p) {
        var d = p.getPersistentData();
        if (armor(p, ChipType.KINETIC, ChipType.LUNAR)) {
            d.putLong("ctcDash", 0);
            d.putInt("ctcDashN", 0);
        }
        if (armor(p, ChipType.LUNAR, ChipType.GRAVITY)) d.putLong("ctcPoundAny", p.level().getGameTime());
    }

    /** Lunar + Gravity: after a moon jump the ground pound can start at any height. */
    static boolean poundAnytime(Player p) {
        return p.level().getGameTime() - p.getPersistentData().getLong("ctcPoundAny") < 100;
    }

    /** Terra + Gravity: jumping out of the roots throws you high (then pound). */
    static boolean rootJump(Player p) {
        if (p.getPersistentData().getInt("ctcRoot") < 20 || !armor(p, ChipType.TERRA, ChipType.GRAVITY)) return false;
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(v.x, 1.1, v.z);
        p.hurtMarked = true;
        p.getPersistentData().putLong("ctcPoundAny", p.level().getGameTime());
        p.level().playSound(null, p.blockPosition(), SoundEvents.GOAT_LONG_JUMP, SoundSource.PLAYERS, 0.8f, 0.9f);
        return true;
    }

    /** A ground pound starts: Kinetic + Gravity charges it when you come out of a sprint or a dash. */
    static void poundStart(Player p) {
        var d = p.getPersistentData();
        d.remove("ctcPoundAny");
        boolean charged = armor(p, ChipType.KINETIC, ChipType.GRAVITY)
                && (p.isSprinting() || d.getInt("ctcSprint") > 20 || p.level().getGameTime() - d.getLong("ctcDash") < 30);
        d.putBoolean("ctcPoundBoost", charged);
    }

    /** The pound lands: returns the damage after the combos. */
    static float smash(Player p, double r, float dmg) {
        var d = p.getPersistentData();
        if (d.getBoolean("ctcPoundBoost")) dmg *= 1.5f;
        d.remove("ctcPoundBoost");
        if (armor(p, ChipType.GRAVITY, ChipType.FLARE) && p.level().isDay() && p.level().canSeeSky(p.blockPosition())) dmg *= 1.3f;
        boolean berserkPound = armor(p, ChipType.GRAVITY, ChipType.MARTIAN) && berserk(p);
        if (berserkPound) {
            dmg *= 1.4f;
            p.resetFallDistance();
        }
        boolean shock = armor(p, ChipType.COPPER, ChipType.GRAVITY);
        if (shock) dmg += 3;   // the landing shocks everything around
        float total = 0;
        for (LivingEntity m : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 1.5, r),
                x -> x != p && x.isAlive() && !(x instanceof Player))) {
            if (shock) {
                ChipEvents.effect(m, MobEffects.MOVEMENT_SLOWDOWN, 40, 6);
                line(p.level(), p, m);
            }
            total += dmg;
        }
        if (shock) p.level().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.4f, 1.6f);
        if (berserkPound) {   // a finisher: heals, then the berserk is over for 10 s
            p.heal(Math.min(8f, total * 0.15f));
            d.putLong("ctcBerserkOff", p.level().getGameTime() + 200);
            Momentum.text(p, "Berserk finisher!", 0xE8683C);
        }
        return dmg;
    }

    /** Gravity + Martian berserk pound takes no fall damage at all. */
    static boolean noPoundFall(Player p) {
        return armor(p, ChipType.GRAVITY, ChipType.MARTIAN) && berserk(p);
    }

    /** Sprint stacks of Kinetic legs: Kinetic + Martian fills them twice as fast in berserk. */
    static int sprintGain(Player p) {
        return armor(p, ChipType.KINETIC, ChipType.MARTIAN) && berserk(p) ? 2 : 1;
    }

    /** Kinetic + Mercury: running on water keeps the sprint stacks. */
    static boolean keepSprint(Player p) {
        return armor(p, ChipType.KINETIC, ChipType.MERCURY) && (p.isInWater() || p.level().getFluidState(p.blockPosition().below()).is(net.minecraft.tags.FluidTags.WATER));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide || !(p.level() instanceof ServerLevel s)) return;
        var d = p.getPersistentData();
        long now = s.getGameTime();
        if (d.getInt("ctcRoot") >= 20) d.putLong("ctcRootedAt", now);
        // Copper + Kinetic: the dash shocks what you fly through; the ember dash sets it on fire
        boolean shock = now - d.getLong("ctcDashShock") <= 10, ember = now - d.getLong("ctcEmberDash") <= 12;
        if (shock || ember) {
            for (LivingEntity m : enemies(p, 1.5, p)) {
                if (m.getPersistentData().getLong("ctcDashHit") >= now - 12) continue;
                m.getPersistentData().putLong("ctcDashHit", now);
                if (shock) {
                    m.hurt(p.damageSources().indirectMagic(p, p), 3f);
                    s.sendParticles(ParticleTypes.ELECTRIC_SPARK, m.getX(), m.getY() + 1, m.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
                }
                if (ember) m.igniteForSeconds(5);
            }
        }
        if (p.tickCount % 10 == 0) {
            // Kinetic + Acid: sprinting leaves poison; Acid + Mercury: running on water does
            boolean onWater = s.getFluidState(p.blockPosition().below()).is(net.minecraft.tags.FluidTags.WATER) || s.getFluidState(p.blockPosition()).is(net.minecraft.tags.FluidTags.WATER);
            if (p.isSprinting() && (armor(p, ChipType.KINETIC, ChipType.ACID) && p.onGround() || onWater && armor(p, ChipType.ACID, ChipType.MERCURY))) cloud(p, 1.0f, 40);
        }
        // Ember + Martian: fire waves while in berserk
        if (p.tickCount % 40 == 0 && berserk(p) && armor(p, ChipType.EMBER, ChipType.MARTIAN)) {
            for (LivingEntity m : enemies(p, 3.5, p)) m.igniteForSeconds(3);
            for (int i = 0; i < 24; i++) {
                double a = i * Math.PI / 12;
                s.sendParticles(ParticleTypes.FLAME, p.getX() + Math.cos(a) * 3, p.getY() + 0.2, p.getZ() + Math.sin(a) * 3, 1, 0, 0.05, 0, 0.01);
            }
        }
    }
}
