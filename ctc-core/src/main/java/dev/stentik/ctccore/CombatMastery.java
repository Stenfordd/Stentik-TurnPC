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
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * 2.8 Weapon and Armor Mastery. A weapon or an armor piece has to be Awakened first (Chip panel H, Armory tab; after the
 * advancement THE WALL): then kill 6 zombies, 6 skeletons and 6 spiders with it (an elite counts 3) and it is level 1.
 * XP comes only from defending the Seismic Drill: levels 1-3 in the Wilds, level 4 from drills on the Moon and further.
 * The rest of the levels (5-10) open with the Sky arenas in 3.0 (shown as Coming Soon). Every level gives a fixed perk.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CombatMastery {
    /** XP for levels 2..10 (index = level - 1; level 1 = awakened). */
    public static final int[] XP = { 0, 300, 900, 2_000, 4_000, 7_000, 11_000, 16_000, 22_000, 30_000 };
    public static final int MAX = 10, CAP_NOW = 4, HOME_CAP = 900, TRIAL = 6;
    public static final int WAVE_XP = 40, CHAMPION_XP = 150;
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
        return Math.min(home(s), HOME_CAP) + far(s);
    }

    public static int level(ItemStack s) {
        if (!awake(s)) return 0;
        int x = xp(s), l = 1;
        while (l < CAP_NOW && x >= XP[l]) l++;
        return l;
    }

    /** XP for the next level; 0 when the next level is not open yet (Coming Soon). */
    public static int next(ItemStack s) {
        int l = level(s);
        return l <= 0 || l >= CAP_NOW ? 0 : XP[l];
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
        for (ServerPlayer p : ps) {
            give(p, p.getMainHandItem(), amount, home, true);
            for (EquipmentSlot sl : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET })
                give(p, p.getItemBySlot(sl), amount, home, false);
        }
    }

    private static void give(ServerPlayer p, ItemStack s, int amount, boolean home, boolean hand) {
        if (!awake(s) || hand && !weapon(s)) return;
        int before = level(s);
        if (home) {
            int h = home(s);
            if (h >= HOME_CAP) return;
            s.set(CtcCore.COMBAT_HOME.get(), Math.min(HOME_CAP, h + amount));
        } else s.set(CtcCore.COMBAT_FAR.get(), far(s) + amount);
        int after = level(s);
        if (after > before) {
            if (after >= 5) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.1f);
            p.sendSystemMessage(Component.translatable("ctccore.armory.level_up", s.getHoverName(), after,
                    Component.translatable((weapon(s) ? "ctccore.wperk." : "ctccore.aperk.") + after)).withStyle(ChatFormatting.GOLD));
        }
    }

    // ================================================================== perks (levels 1-4 now, the rest with the Sky arenas)

    /** Weapon: L1 +6 % damage, L3 lifesteal 4 % (max 1 HP), L4 every 4th hit +20 %. Armor: nothing on hit. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hit(LivingIncomingDamageEvent event) {
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player p) || src.getDirectEntity() != p || p == event.getEntity()) return;
        ItemStack w = p.getMainHandItem();
        int l = weapon(w) ? level(w) : 0;
        if (l <= 0) return;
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
        if (l >= 3) p.heal(Math.min(1f, amount * 0.04f));
        event.setAmount(amount);
    }

    /** Weapon L2 +5 % attack speed. Armor per piece: L1 +0.5 toughness, L2 +1.5 % speed, L4 +1 armor. */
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
    }

    /** Armor L3 Field Repair: an elite kill mends 5 % of every worn awakened piece. */
    private static void repairOnElite(ServerPlayer p) {
        for (EquipmentSlot sl : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack s = p.getItemBySlot(sl);
            if (level(s) >= 3 && s.isDamaged()) s.setDamageValue(Math.max(0, s.getDamageValue() - Math.max(1, s.getMaxDamage() / 20)));
        }
    }
}
