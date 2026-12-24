package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * 2.8 Weapon and Armor Mastery. A weapon or an armor piece has to be Awakened first (Chip panel H, Armory tab; after the
 * advancement THE WALL): then kill 6 zombies, 6 skeletons and 6 spiders with it (an elite counts 3) and it is level 1.
 * XP comes only from defending the Seismic Drill: levels 1-3 in the Wilds, level 4 from drills on the Moon and further.
 * 3.3: levels 5-10 come from won Sky arenas: any arena up to level 6, Tier 2 up to level 8, Tier 3 up to level 10.
 * Every level gives a fixed perk; Second Wind (6) and Aegis (7) need all four armor pieces at that level.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CombatMastery {
    /** XP for levels 2..10 (index = level - 1; level 1 = awakened). */
    public static final int[] XP = { 0, 300, 900, 2_000, 4_000, 7_000, 11_000, 16_000, 22_000, 30_000 };
    public static final int MAX = 10, HOME_CAP = 900, TRIAL = 6;
    /** Drills take a piece up to here (level 4), the rest is Sky arenas. */
    public static final int GROUND_CAP = 3_500;
    private static final int[] SKY_XP = { 500, 1_200, 2_000 }, SKY_TOP = { 6, 8, 10 };
    public static final int FOCUS = 5, SUNDER = 6, CLEAVE = 7, OVERDRIVE = 8, RELENTLESS = 9, WARD = 6, AEGIS = 7, POISE = 8, WILL = 9;
    public static final int CLEAVE_CD = 500, WIND_CD = 1_800, AEGIS_CD = 1_200;
    public static final int WAVE_XP = 40, CHAMPION_XP = 150;
    private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
    static final String FOCUS_KEY = "@focus:";
    static final String AWAKE = "#awake", TRIAL_KEY = "#trial:";
    private static final ResourceLocation THE_WALL = CtcCore.id("the_wall");

    private CombatMastery() {
    }

    // ================================================================== reading

    /** Weapons and armor pieces (not tools). */
    public static boolean gear(ItemStack s) {
        if (s.isEmpty()) return false;
        Gear g = Gear.of(s);
        return g == Gear.WEAPON || g == Gear.ARMOR;
    }

    public static boolean weapon(ItemStack s) {
        return !s.isEmpty() && Gear.of(s) == Gear.WEAPON;
    }

    static List<String> data(ItemStack s) {
        return s.getOrDefault(CtcCore.COMBAT.get(), List.of());
    }

    private static void write(ItemStack s, List<String> d) {
        if (d.isEmpty()) s.remove(CtcCore.COMBAT.get());
        else s.set(CtcCore.COMBAT.get(), List.copyOf(d));
    }

    public static boolean awake(ItemStack s) {
        return gear(s) && data(s).contains(AWAKE);
    }

    /** Trial counts [zombies, skeletons, spiders], or null when no trial runs. */
    public static int[] trial(ItemStack s) {
        for (String e : data(s)) {
            if (!e.startsWith(TRIAL_KEY)) continue;
            String[] p = e.substring(TRIAL_KEY.length()).split(":");
            int[] out = new int[3];
            for (int i = 0; i < 3 && i < p.length; i++) {
                try {
                    out[i] = Integer.parseInt(p[i]);
                } catch (NumberFormatException ex) {
                    out[i] = 0;
                }
            }
            return out;
        }
        return null;
    }

    public static int home(ItemStack s) {
        return s.getOrDefault(CtcCore.COMBAT_HOME.get(), 0);
    }

    public static int far(ItemStack s) {
        return s.getOrDefault(CtcCore.COMBAT_FAR.get(), 0);
    }

    public static int xp(ItemStack s) {
        return ground(s) + s.getOrDefault(CtcCore.COMBAT_SKY.get(), 0);
    }

    /** XP from Seismic Drills, as much of it as counts. */
    public static int ground(ItemStack s) {
        return Math.min(GROUND_CAP, Math.min(home(s), HOME_CAP) + far(s));
    }

    /** Where the next XP comes from: 0 drills, 1-3 Sky arenas of at least that tier, -1 = level 10. */
    public static int source(ItemStack s) {
        int l = level(s);
        if (l >= MAX) return -1;
        if (l < 4 || l == 4 && ground(s) < GROUND_CAP) return 0;
        return l < SKY_TOP[0] ? 1 : l < SKY_TOP[1] ? 2 : 3;
    }

    /** The lowest level of the four worn pieces (0 = something is missing). */
    public static int set(LivingEntity e) {
        int l = MAX;
        for (EquipmentSlot sl : ARMOR) l = Math.min(l, worn(e, sl));
        return l;
    }

    private static int worn(LivingEntity e, EquipmentSlot sl) {
        ItemStack s = e.getItemBySlot(sl);
        return Gear.of(s) == Gear.ARMOR ? level(s) : 0;
    }

    private static int pieces(LivingEntity e, int level) {
        int n = 0;
        for (EquipmentSlot sl : ARMOR) if (worn(e, sl) >= level) n++;
        return n;
    }

    public static int level(ItemStack s) {
        if (!awake(s)) return 0;
        int x = xp(s), l = 1;
        while (l < MAX && x >= XP[l]) l++;
        return l;
    }

    /** XP for the next level; 0 at level 10. */
    public static int next(ItemStack s) {
        int l = level(s);
        return l <= 0 || l >= MAX ? 0 : XP[l];
    }

    // ================================================================== Awaken

    static boolean wallDone(ServerPlayer p) {
        var adv = p.server.getAdvancements().get(THE_WALL);
        return adv != null && p.getAdvancements().getOrStartProgress(adv).isDone();
    }

    public static Component awaken(ServerPlayer p, ItemStack s) {
        if (!gear(s)) return null;
        if (awake(s)) return Component.translatable("ctccore.armory.already").withStyle(ChatFormatting.GRAY);
        if (trial(s) != null) return Component.translatable("ctccore.armory.trial_running").withStyle(ChatFormatting.GRAY);
        if (!wallDone(p) && !p.isCreative()) return Component.translatable("ctccore.armory.need_wall").withStyle(ChatFormatting.RED);
        List<String> d = new ArrayList<>(data(s));
        d.add(TRIAL_KEY + "0:0:0");
        write(s, d);
        p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.4f);
        return Component.translatable("ctccore.armory.trial_start", s.getHoverName(), TRIAL).withStyle(ChatFormatting.GOLD);
    }

    /** A kill counts for the weapon in the main hand and every worn armor piece that is in its trial. */
    @SubscribeEvent
    public static void kill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || dead.level().isClientSide) return;
        int kind = dead instanceof Zombie ? 0 : dead instanceof AbstractSkeleton ? 1 : dead instanceof Spider ? 2 : -1;
        boolean elite = Elites.is(dead);
        if (elite) repairOnElite(p);
        relentless(p);
        if (kind < 0) return;
        int add = elite ? 3 : 1;
        List<ItemStack> gear = new ArrayList<>();
        gear.add(p.getMainHandItem());
        for (EquipmentSlot sl : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET })
            gear.add(p.getItemBySlot(sl));
        for (ItemStack s : gear) {
            if (!gear(s) || (s == p.getMainHandItem() && !weapon(s))) continue;
            int[] t = trial(s);
            if (t == null) continue;
            t[kind] = Math.min(TRIAL, t[kind] + add);
            List<String> d = new ArrayList<>(data(s));
            d.removeIf(e -> e.startsWith(TRIAL_KEY));
            if (t[0] >= TRIAL && t[1] >= TRIAL && t[2] >= TRIAL) {
                d.add(AWAKE);
                write(s, d);
                awakened(p, s);
            } else {
                d.add(TRIAL_KEY + t[0] + ":" + t[1] + ":" + t[2]);
                write(s, d);
                p.displayClientMessage(Component.translatable("ctccore.armory.trial_progress", s.getHoverName(), t[0], t[1], t[2], TRIAL)
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }

    private static void awakened(ServerPlayer p, ItemStack s) {
        p.level().playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.3f);
        if (p.level() instanceof ServerLevel l)
            l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX(), p.getY() + 1, p.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
        p.sendSystemMessage(Component.translatable("ctccore.armory.awakened", s.getHoverName()).withStyle(ChatFormatting.GOLD));
    }

    // ================================================================== XP from the Seismic Drill

    /** Gives drill XP to every awakened weapon in hand and armor piece of the players around (a wave held, a champion). */
    public static void drillXp(ServerLevel level, BlockPos pos, Iterable<UUID> fighters, int amount, String place) {
        boolean home = place == null || "wilds".equals(place);
        List<ServerPlayer> ps = new ArrayList<>();
        for (UUID u : fighters) if (level.getPlayerByUUID(u) instanceof ServerPlayer p && p.blockPosition().closerThan(pos, 64)) ps.add(p);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new net.minecraft.world.phys.AABB(pos).inflate(48)))
            if (!ps.contains(p)) ps.add(p);
        for (ServerPlayer p : ps) all(p, s -> {
            if (home) s.set(CtcCore.COMBAT_HOME.get(), Math.min(HOME_CAP, home(s) + amount));
            else s.set(CtcCore.COMBAT_FAR.get(), Math.min(GROUND_CAP, far(s) + amount));
        });
    }

    /** 3.3: a won Sky arena. A tier stops giving XP at its top level (6 / 8 / 10). */
    public static void skyXp(ServerPlayer p, int tier, boolean overclock) {
        int t = Math.max(1, Math.min(3, tier)) - 1, amount = overclock ? SKY_XP[t] * 3 / 2 : SKY_XP[t], top = XP[SKY_TOP[t] - 1];
        all(p, s -> {
            int room = top - xp(s);
            if (room > 0) s.set(CtcCore.COMBAT_SKY.get(), s.getOrDefault(CtcCore.COMBAT_SKY.get(), 0) + Math.min(room, amount));
        });
    }

    /** The weapon in the hand (or the first awakened one in the hotbar) and the worn armor. */
    private static void all(ServerPlayer p, java.util.function.Consumer<ItemStack> xp) {
        ItemStack w = p.getMainHandItem();
        for (int i = 0; i < 9 && !(weapon(w) && awake(w)); i++) w = p.getInventory().getItem(i);
        if (weapon(w)) give(p, w, xp);
        for (EquipmentSlot sl : ARMOR) if (Gear.of(p.getItemBySlot(sl)) == Gear.ARMOR) give(p, p.getItemBySlot(sl), xp);
    }

    private static void give(ServerPlayer p, ItemStack s, java.util.function.Consumer<ItemStack> xp) {
        if (!awake(s)) return;
        int before = level(s);
        xp.accept(s);
        int after = level(s);
        if (after > before) {
            if (after >= 5) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.1f);
            p.sendSystemMessage(Component.translatable("ctccore.armory.level_up", s.getHoverName(), after,
                    Component.translatable((weapon(s) ? "ctccore.wperk." : "ctccore.aperk.") + after)).withStyle(ChatFormatting.GOLD));
        }
    }

    // ================================================================== Chip Focus (level 5)

    /** The chip that is one level stronger in this weapon or armor piece, or null. */
    public static ChipType focus(ItemStack s) {
        for (String e : data(s)) if (e.startsWith(FOCUS_KEY)) return ChipType.byId(e.substring(FOCUS_KEY.length()));
        return null;
    }

    static int focusBonus(ItemStack s, ChipType t) {
        return t.leveled() && gear(s) && focus(s) == t && level(s) >= FOCUS ? 1 : 0;
    }

    /** A click on the badge of level 5: the next chip in the piece, after the last one none. */
    public static Component nextFocus(ItemStack s) {
        if (!gear(s) || level(s) < FOCUS) return null;
        List<ChipType> in = new ArrayList<>();
        for (ChipType t : ChipType.values()) if (t.leveled() && ChipType.implanted(s, t)) in.add(t);
        ChipType now = focus(s), next = null;
        int at = in.indexOf(now) + 1;
        if (at < in.size()) next = in.get(at);
        List<String> d = new ArrayList<>(data(s));
        d.removeIf(e -> e.startsWith(FOCUS_KEY));
        if (next != null) d.add(FOCUS_KEY + next.id);
        write(s, d);
        return next == null ? Component.translatable(in.isEmpty() ? "ctccore.armory.focus_empty" : "ctccore.mastery.focus_none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("ctccore.mastery.focus_set", Component.translatable("item.ctccore." + next.id + "_chip")).withStyle(ChatFormatting.AQUA);
    }

    // ================================================================== weapon perks

    static boolean boss(LivingEntity e) {
        return e.getMaxHealth() >= 150 || e.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    private static boolean combo(ItemStack w) {
        for (Combos.Combo c : Combos.ALL) if (c.weapon() && Combos.weapon(w, c.a(), c.b())) return true;
        return false;
    }

    /**
     * Weapon: L1 +6 % damage, L3 lifesteal 4 % (max 1 HP), L4 every 4th hit +20 %, L6 -15 % armor for 4 s and +12 % against
     * bosses, L8 +8 % with a chip combo in the weapon, L10 +10 %.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hit(LivingIncomingDamageEvent event) {
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player p) || src.getDirectEntity() != p || p == event.getEntity()) return;
        ItemStack w = p.getMainHandItem();
        int l = weapon(w) ? level(w) : 0;
        if (l <= 0) return;
        LivingEntity target = event.getEntity();
        float amount = event.getAmount() * 1.06f;
        if (l >= 4) {
            var d = p.getPersistentData();
            int c = d.getInt("ctcMasteryHits") + 1;
            if (c >= 4) {
                c = 0;
                amount *= 1.2f;
            }
            d.putInt("ctcMasteryHits", c);
        }
        if (l >= SUNDER) {
            if (!target.level().isClientSide)
                Combos.debuff(target, Attributes.ARMOR, CtcCore.id("mastery_sunder"), -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 80);
            if (boss(target)) amount *= 1.12f;
        }
        if (l >= OVERDRIVE && combo(w)) amount *= 1.08f;
        if (l >= MAX) {
            amount *= 1.1f;
            if (p.level() instanceof ServerLevel sl)
                sl.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 5, 0.3, 0.4, 0.3, 0.08);
        }
        if (l >= 3) p.heal(Math.min(1f, amount * 0.04f));
        event.setAmount(amount);
    }

    /** Key G with a level 7 weapon: a blade of light 10 blocks forward, 220 % damage. False = this weapon has no Phantom Cleave. */
    static boolean cleave(ServerPlayer p) {
        ItemStack w = p.getMainHandItem();
        if (!weapon(w) || level(w) < CLEAVE) return false;
        var d = p.getPersistentData();
        long now = p.level().getGameTime(), ready = d.getLong("ctcCleaveReady");
        if (now < ready) {
            Momentum.text(p, Component.translatable("ctccore.mastery.cooldown", (ready - now + 19) / 20).getString(), 0xC0C0C0);
            return true;
        }
        d.putLong("ctcCleaveReady", now + CLEAVE_CD);
        ServerLevel l = p.serverLevel();
        Vec3 look = p.getLookAngle(), from = p.getEyePosition().subtract(0, 0.5, 0);
        float damage = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.2f;
        PlayerMoves.play(p, PlayerMoves.Move.SWEEP);
        l.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_3.value(), SoundSource.PLAYERS, 0.9f, 1.5f);
        for (int i = 1; i <= 5; i++) {   // the blade runs out in front of you
            Vec3 at = from.add(look.scale(i * 2 - 1));
            Combos.later(l.getServer().getTickCount() + i, () -> {
                Fx.shot(l, Fx.Shape.ARC, at, at.add(look), 2.2f, 0xFFFFE9A8, 8);
                l.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 2, 0.6, 0.2, 0.6, 0);
            });
        }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(11), e -> e.isAlive() && e instanceof Enemy)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(from);
            double along = to.dot(look);
            if (along < -0.5 || along > 10 + e.getBbWidth() / 2 || to.subtract(look.scale(along)).length() > 1.8 + e.getBbWidth() / 2) continue;
            if (!p.hasLineOfSight(e)) continue;
            e.invulnerableTime = 0;
            e.hurt(p.damageSources().playerAttack(p), damage);
        }
        return true;
    }

    // ================================================================== attributes (weapon L2; armor L1, L2, L4, L8, L10 per piece)

    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        int l = level(s);
        if (l <= 0) return;
        if (weapon(s)) {
            if (l >= 2) event.addModifier(Attributes.ATTACK_SPEED, new AttributeModifier(CtcCore.id("mastery_wspeed"), 0.05,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE), EquipmentSlotGroup.MAINHAND);
            return;
        }
        if (!(s.getItem() instanceof ArmorItem a)) return;
        EquipmentSlotGroup g = EquipmentSlotGroup.bySlot(a.getEquipmentSlot());
        String k = a.getEquipmentSlot().getName();
        event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(CtcCore.id("mastery_tough_" + k), 0.5, AttributeModifier.Operation.ADD_VALUE), g);
        if (l >= 2) event.addModifier(Attributes.MOVEMENT_SPEED, new AttributeModifier(CtcCore.id("mastery_speed_" + k), 0.015,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE), g);
        if (l >= 4) event.addModifier(Attributes.ARMOR, new AttributeModifier(CtcCore.id("mastery_armor_" + k), 1, AttributeModifier.Operation.ADD_VALUE), g);
        if (l >= POISE) event.addModifier(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(CtcCore.id("mastery_poise_" + k), 0.08, AttributeModifier.Operation.ADD_VALUE), g);
        if (l >= MAX) event.addModifier(Attributes.MAX_HEALTH, new AttributeModifier(CtcCore.id("mastery_health_" + k), 2, AttributeModifier.Operation.ADD_VALUE), g);
    }

    // ================================================================== armor perks on being hit

    private static boolean elemental(net.minecraft.world.damagesource.DamageSource s) {
        return s.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || s.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING)
                || s.is(net.neoforged.neoforge.common.Tags.DamageTypes.IS_MAGIC) || s.is(net.neoforged.neoforge.common.Tags.DamageTypes.IS_POISON)
                || s.is(net.neoforged.neoforge.common.Tags.DamageTypes.IS_WITHER) || s.getMsgId().contains("acid");
    }

    /** L6 Elemental Ward (4 % per piece); the set at L7: Aegis, a big hit raises it by itself. After armor, before absorption. */
    @SubscribeEvent
    public static void ward(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        float amount = event.getNewDamage();
        if (elemental(event.getSource())) amount *= 1 - 0.04f * pieces(p, WARD);
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        if (now >= d.getLong("ctcAegisReady") && amount >= p.getMaxHealth() * 0.25f && set(p) >= AEGIS) {
            d.putLong("ctcAegisReady", now + AEGIS_CD);
            d.putLong("ctcAegisUntil", now + 120);
            Momentum.text(p, "Aegis!", 0xFFD870);
            PlayerMoves.play(p, PlayerMoves.Move.GUARD);
            Fx.at(p.serverLevel(), Fx.Shape.SPHERE, p.position().add(0, 1, 0), 2, 0xFFFFD870, 20);
            p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.7f);
        }
        long until = d.getLong("ctcAegisUntil");
        if (now < until && until - now <= 120) amount *= 0.6f;
        event.setNewDamage(amount);
    }

    /** The set at L6: Second Wind when a hit leaves you under 30 % health. */
    @SubscribeEvent
    public static void wind(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.getHealth() > p.getMaxHealth() * 0.3f) return;
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        if (now < d.getLong("ctcWindReady") || set(p) < WARD) return;
        d.putLong("ctcWindReady", now + WIND_CD);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2));
        Momentum.text(p, "Second Wind!", 0x7FE07F);
        p.serverLevel().sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.4, p.getZ(), 8, 0.5, 0.5, 0.5, 0.1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.4f, 1.6f);
    }

    /** L9 Unbreakable Will: harmful effects are 6 % shorter per piece (LivingEntityMixin). */
    public static MobEffectInstance will(LivingEntity e, MobEffectInstance i) {
        if (!(e instanceof ServerPlayer) || i == null || i.isInfiniteDuration() || i.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) return i;
        int n = pieces(e, WILL);
        return n == 0 ? i : new MobEffectInstance(i.getEffect(), Math.max(1, Math.round(i.getDuration() * (1 - 0.06f * n))), i.getAmplifier(), i.isAmbient(), i.isVisible(), i.showIcon());
    }

    /** The whole set at L10: golden sparks where you run. */
    @SubscribeEvent
    public static void sparks(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % 6 == 0 && p.isSprinting() && !p.isSpectator() && set(p) >= MAX)
            p.serverLevel().sendParticles(ParticleTypes.WAX_ON, p.getX(), p.getY() + 0.15, p.getZ(), 3, 0.25, 0.05, 0.25, 0.4);
    }

    /** L9 Relentless: a kill with the weapon takes 4 s off the Phantom Cleave. */
    private static void relentless(ServerPlayer p) {
        ItemStack w = p.getMainHandItem();
        if (!weapon(w) || level(w) < RELENTLESS) return;
        var d = p.getPersistentData();
        d.putLong("ctcCleaveReady", d.getLong("ctcCleaveReady") - 80);
    }

    /** CI: the numbers of the levels. */
    static String selfTest() {
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD), a = new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE);
        for (ItemStack i : new ItemStack[] { s, a }) {
            write(i, List.of(AWAKE));
            if (level(i) != 1) return "awake is level " + level(i);
            i.set(CtcCore.COMBAT_HOME.get(), 900);
            i.set(CtcCore.COMBAT_FAR.get(), 99_999);
            if (level(i) != 4 || source(i) != 1) return "drills alone give level " + level(i) + " source " + source(i);
            i.set(CtcCore.COMBAT_SKY.get(), 30_000 - GROUND_CAP);
            if (level(i) != 10 || next(i) != 0 || source(i) != -1) return "level 10 is " + level(i);
        }
        var m = new boolean[1];
        a.forEachModifier(EquipmentSlotGroup.CHEST, (attr, mod) -> m[0] |= attr == Attributes.MAX_HEALTH && mod.amount() == 2);
        if (!m[0]) return "no health at armor level 10";
        s.set(CtcCore.CHIPS.get(), List.of(ChipType.EMBER.id));
        int before = Chips.level(s, ChipType.EMBER);
        if (before > 0) {
            nextFocus(s);
            if (Chips.level(s, ChipType.EMBER) != before + 1) return "Chip Focus gives " + Chips.level(s, ChipType.EMBER) + " from " + before;
        }
        return null;
    }

    /** Armor L3 Field Repair: an elite kill mends 5 % of every worn awakened piece. */
    private static void repairOnElite(ServerPlayer p) {
        for (EquipmentSlot sl : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack s = p.getItemBySlot(sl);
            if (level(s) >= 3 && s.isDamaged()) s.setDamageValue(Math.max(0, s.getDamageValue() - Math.max(1, s.getMaxDamage() / 20)));
        }
    }
}
