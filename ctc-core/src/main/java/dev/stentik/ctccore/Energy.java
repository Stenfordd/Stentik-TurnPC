package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 2.3 electricity. Gear can hold Forge Energy (FE): titanium gear has a built-in battery, the Energy Chip adds one to
 * any gear (bigger per level). Charge it like any FE item, e.g. on a Depot under a Tesla Coil.
 * Charged weapons deal +2 damage, charged armor with an Energy Chip gives +1 armor.
 * Charged titanium armor is Power Armor (+0.5 armor and toughness per piece, 3.5: always below Tungsten and VoidSteel; full set: no fall damage up to 10 blocks,
 * +20% mining and a 4 HP shield that recharges). 2.8: tungsten armor is Power Armor gen. 2 (250k FE, 6 HP shield). Any charged tool overclocks (+50% mining). A critical hit with a charged
 * Titanium Blade chains lightning to 3 more enemies. The Jetpack Chip (chestplate) flies on the chestplate's charge.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Energy {
    public static final int TITANIUM = 100_000, TUNGSTEN = 250_000, PER_LEVEL = 50_000, RATE = 5_000;
    public static final int ARMOR_HIT = 250, WEAPON_HIT = 100, FALL = 500, TOOL_BLOCK = 40, BLADE = 1_000, SHIELD = 1_500, JET_TICK = 25;

    private Energy() {
    }

    public static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    public static boolean titanium(ItemStack s) {
        String id = id(s);
        return id.startsWith("ctccore:titanium_") || id.equals("ctc:titanium_blade");
    }

    /** 2.8 Phase 3 fix: tungsten tools run on FE too (like titanium), with a bigger battery. */
    public static boolean tungstenTool(ItemStack s) {
        String id = id(s);
        return id.startsWith("ctccore:tungsten_") && !tungstenArmor(s) && Gear.of(s) != Gear.NONE;
    }

    public static int capacity(ItemStack s) {
        if (s.isEmpty()) return 0;
        int c = titanium(s) ? TITANIUM : tungstenArmor(s) ? TUNGSTEN : tungstenTool(s) ? TITANIUM * 2 : id(s).equals("ctc:titanium_blade") ? 100_000 : 0;
        int lvl = ChipType.has(s, ChipType.ENERGY) ? Math.max(1, Chips.level(s, ChipType.ENERGY)) : 0;
        return c + PER_LEVEL * lvl;
    }

    public static int stored(ItemStack s) {
        int cap = capacity(s);
        return cap <= 0 ? 0 : Math.min(cap, s.getOrDefault(CtcCore.ENERGY.get(), 0));
    }

    public static boolean charged(ItemStack s) {
        return stored(s) > 0;
    }

    /** Takes the energy if there is any left (the last bit may go below the cost, so an almost empty battery still works once). */
    public static boolean use(ItemStack s, int amount) {
        int e = stored(s);
        if (e <= 0) return false;
        s.set(CtcCore.ENERGY.get(), Math.max(0, e - amount));
        return true;
    }

    /** All the energy in the armor a player wears (things that cost energy can take it from any piece). */
    public static int pool(Player p) {
        int n = 0;
        for (EquipmentSlot slot : Chips.ARMOR) n += stored(p.getItemBySlot(slot));
        return n;
    }

    /** Takes energy from the preferred piece first, then from the other armor pieces. */
    public static boolean usePool(Player p, EquipmentSlot first, int amount) {
        if (pool(p) <= 0) return false;
        int left = amount;
        java.util.List<EquipmentSlot> order = new java.util.ArrayList<>(java.util.List.of(Chips.ARMOR));
        order.remove(first);
        order.add(0, first);
        for (EquipmentSlot slot : order) {
            ItemStack s = p.getItemBySlot(slot);
            int e = stored(s);
            if (e <= 0) continue;
            int take = Math.min(e, left);
            s.set(CtcCore.ENERGY.get(), e - take);
            left -= take;
            if (left <= 0) break;
        }
        return true;
    }

    public static IEnergyStorage storage(ItemStack s) {
        int cap = capacity(s);
        return cap <= 0 ? null : new ComponentEnergyStorage(s, CtcCore.ENERGY.get(), cap, RATE, RATE);
    }

    static void registerItems(RegisterCapabilitiesEvent event) {
        for (var item : BuiltInRegistries.ITEM) {
            ItemStack probe = new ItemStack(item);
            if (Gear.of(probe) == Gear.NONE && !titanium(probe) && !tungstenArmor(probe) && !id(probe).equals("ctc:titanium_blade")) continue;
            event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> storage(stack), item);
        }
    }

    public static Component line(ItemStack s) {
        int cap = capacity(s);
        int e = stored(s);
        return Component.literal("⚡ " + kfe(e) + " / " + kfe(cap) + " FE")
                .withStyle(e > 0 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY);
    }

    /** 100000 -> "100k", 12500 -> "12.5k", 800 -> "800". */
    public static String kfe(int v) {
        if (v < 1000) return String.valueOf(v);
        double k = v / 1000.0;
        return (k == Math.floor(k) || k >= 100 ? String.valueOf((int) k) : String.format(java.util.Locale.ROOT, "%.1f", k)) + "k";
    }

    private static boolean titaniumArmor(ItemStack s) {
        return s.getItem() instanceof ArmorItem && id(s).startsWith("ctccore:titanium_");
    }

    /** 2.8: tungsten armor is the second generation of Power Armor. */
    public static boolean tungstenArmor(ItemStack s) {
        return s.getItem() instanceof ArmorItem && id(s).startsWith("ctccore:tungsten_");
    }

    /** Titanium or tungsten armor: Power Armor while charged. */
    public static boolean powerArmor(ItemStack s) {
        return titaniumArmor(s) || tungstenArmor(s);
    }

    /** 0 = no Power Armor suit, 1 = full charged titanium, 2 = full charged tungsten. */
    public static int suitTier(Player p) {
        boolean ti = true, tu = true;
        for (EquipmentSlot slot : Chips.ARMOR) {
            ItemStack s = p.getItemBySlot(slot);
            ti &= titaniumArmor(s);
            tu &= tungstenArmor(s);
        }
        if (!ti && !tu) return 0;
        return pool(p) > 0 ? (tu ? 2 : 1) : 0;
    }

    /** Every piece of titanium (or every piece of tungsten) armor worn, and energy left in the armor. */
    public static boolean powerSuit(Player p) {
        return suitTier(p) > 0;
    }

    // ---------- Power Armor ----------

    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        if (!charged(s)) return;
        Gear g = Gear.of(s);
        if (g == Gear.WEAPON) {   // charged weapons shock: +2 damage
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(CtcCore.id("charged_weapon"), 2, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            return;
        }
        if (g == Gear.ARMOR && !powerArmor(s)) {   // Energy Chip in other armor: +1 armor while charged
            ArmorItem a = (ArmorItem) s.getItem();
            event.addModifier(Attributes.ARMOR, new AttributeModifier(CtcCore.id("charged_armor_" + a.getType().getName()), 1, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.bySlot(a.getEquipmentSlot()));
            return;
        }
        if (!powerArmor(s)) return;
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(((ArmorItem) s.getItem()).getEquipmentSlot());
        String piece = ((ArmorItem) s.getItem()).getType().getName();
        event.addModifier(Attributes.ARMOR, new AttributeModifier(CtcCore.id("power_armor_" + piece), 0.5, AttributeModifier.Operation.ADD_VALUE), group);
        event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(CtcCore.id("power_tough_" + piece), 0.5, AttributeModifier.Operation.ADD_VALUE), group);
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && event.getSource().getDirectEntity() == attacker) {
            ItemStack w = attacker.getMainHandItem();
            if (Gear.of(w) == Gear.WEAPON) use(w, WEAPON_HIT);
        }
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        for (EquipmentSlot slot : Chips.ARMOR) {
            ItemStack s = p.getItemBySlot(slot);
            if (Gear.of(s) == Gear.ARMOR && capacity(s) > 0) use(s, ARMOR_HIT);
        }
    }

    /**
     * Phase 3 fix: the shield waits for a real break in the fight. Every incoming hit counts (also one the shield
     * soaks up completely) and so does every hit the player lands.
     */
    @SubscribeEvent
    public static void inFight(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getAmount() > 0) p.getPersistentData().putLong("ctcShieldHit", p.level().getGameTime());
        if (event.getSource().getEntity() instanceof ServerPlayer a && event.getEntity() instanceof Enemy)
            a.getPersistentData().putLong("ctcShieldHit", a.level().getGameTime());
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player v && "voidsteel".equals(Armors.fullSet(v))) {   // full Voidsteel: never any fall damage
            event.setDamageMultiplier(0);
            return;
        }
        if (!(event.getEntity() instanceof Player p) || event.getDistance() > 10 || !powerSuit(p)) return;
        if (event.getDistance() > 3 && !p.level().isClientSide) usePool(p, EquipmentSlot.FEET, FALL);
        event.setDamageMultiplier(0);
    }

    private static final net.minecraft.resources.ResourceLocation SHIELD_ID = CtcCore.id("power_shield");

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        var max = p.getAttribute(Attributes.MAX_ABSORPTION);
        if (max == null) return;
        // titanium suit 4 HP (15 s out of the fight), tungsten suit 6 HP (15 s), full Voidsteel set 8 HP without energy (8 s)
        int tier = suitTier(p);
        boolean voidSet = tier == 0 && "voidsteel".equals(Armors.fullSet(p));
        int hp = tier == 2 ? 6 : tier == 1 ? 4 : voidSet ? 8 : 0;
        if (hp > 0) {
            AttributeModifier old = max.getModifier(SHIELD_ID);
            if (old == null || old.amount() != hp) {
                if (old != null) max.removeModifier(SHIELD_ID);
                max.addTransientModifier(new AttributeModifier(SHIELD_ID, hp, AttributeModifier.Operation.ADD_VALUE));
            }
            long since = p.level().getGameTime() - p.getPersistentData().getLong("ctcShieldHit");
            if (since >= (voidSet ? 160 : 300) && p.getAbsorptionAmount() < hp && (voidSet || usePool(p, EquipmentSlot.CHEST, SHIELD))) {
                p.setAbsorptionAmount(hp);
                if (voidSet) p.level().playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.3f, 0.6f);
                else p.level().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.4f, 1.8f);
            }
        } else if (max.getModifier(SHIELD_ID) != null) {
            max.removeModifier(SHIELD_ID);
            p.setAbsorptionAmount(p.getAbsorptionAmount());   // clamp to the new maximum
        }
    }

    // ---------- tools: Overclock ----------

    @SubscribeEvent
    public static void speed(PlayerEvent.BreakSpeed event) {
        Player p = event.getEntity();
        ItemStack tool = p.getMainHandItem();
        float speed = event.getNewSpeed();
        // 2.7: only titanium tools overclock from their charge; the Energy Chip in a tool is a battery for the abilities now
        if (Gear.of(tool) == Gear.TOOL && titanium(tool) && charged(tool)) speed *= 1.5f;
        if (Gear.of(tool) == Gear.TOOL && tungstenTool(tool) && charged(tool)) speed *= 1.75f;
        if (powerSuit(p)) speed *= 1.2f;
        event.setNewSpeed(speed);
    }

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent event) {
        ItemStack tool = event.getPlayer().getMainHandItem();
        if (Gear.of(tool) == Gear.TOOL && (titanium(tool) || tungstenTool(tool)) && !event.getPlayer().isCreative()) use(tool, TOOL_BLOCK);
    }

    // ---------- Titanium Blade: chain lightning ----------

    @SubscribeEvent
    public static void crit(CriticalHitEvent event) {
        Player p = event.getEntity();
        ItemStack blade = p.getMainHandItem();
        if (!event.isCriticalHit() || p.level().isClientSide || !id(blade).equals("ctc:titanium_blade") || !charged(blade)) return;
        if (!(event.getTarget() instanceof LivingEntity first) || !(p.level() instanceof ServerLevel level)) return;
        if (!use(blade, BLADE)) return;
        LivingEntity from = first;
        java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
        hit.add(first);
        for (int i = 0; i < 3; i++) {
            final LivingEntity src = from;
            LivingEntity next = level.getEntitiesOfClass(LivingEntity.class, src.getBoundingBox().inflate(6),
                    e -> e instanceof Enemy && e.isAlive() && !hit.contains(e) && e != p)
                    .stream().min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(src))).orElse(null);
            if (next == null) break;
            hit.add(next);
            Vec3 a = src.position().add(0, src.getBbHeight() / 2, 0), b = next.position().add(0, next.getBbHeight() / 2, 0);
            for (int k = 0; k <= 10; k++) {
                Vec3 q = a.lerp(b, k / 10.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0.0);
            }
            next.invulnerableTime = 0;
            next.hurt(p.damageSources().indirectMagic(p, p), 6.0f);
            from = next;
        }
        level.playSound(null, first.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35f, 1.8f);
    }
}
