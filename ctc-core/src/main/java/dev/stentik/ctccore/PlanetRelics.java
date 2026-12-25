package dev.stentik.ctccore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 3.4: one relic for every planet, from the first win at its sealed site, worn in the Relic slot (Curios). They work all the
 * time and need no key. The Orrery of Worlds is made of all four and does what they do.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PlanetRelics {
    public static final String[] PLANETS = { "moon", "mars", "venus", "mercury" };
    public static final DeferredItem<Item> LUNAR_ANKLET = CtcCore.ITEMS.register("lunar_anklet", () -> new Relic("lunar_anklet", Rarity.EPIC));
    public static final DeferredItem<Item> DUNE_CLASP = CtcCore.ITEMS.register("dune_clasp", () -> new Relic("dune_clasp", Rarity.EPIC));
    public static final DeferredItem<Item> CAUSTIC_HEART = CtcCore.ITEMS.register("caustic_heart", () -> new Relic("caustic_heart", Rarity.EPIC));
    public static final DeferredItem<Item> SOLAR_CELL = CtcCore.ITEMS.register("solar_cell", () -> new Relic("solar_cell", Rarity.EPIC));
    public static final DeferredItem<Item> ORRERY = CtcCore.ITEMS.register("orrery_of_worlds", () -> new Relic("orrery_of_worlds", Rarity.EPIC));

    private PlanetRelics() {
    }

    static void init() {
        for (var i : List.of(LUNAR_ANKLET, DUNE_CLASP, CAUSTIC_HEART, SOLAR_CELL, ORRERY)) Materials.ALL.add(i);
    }

    static final class Relic extends Item {
        private final String key;

        Relic(String key, Rarity r) {
            super(new Properties().stacksTo(1).rarity(r).fireResistant());
            this.key = key;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            for (int i = 1; i <= (key.startsWith("orrery") ? 1 : 2); i++) lines.add(Component.translatable("item.ctccore." + key + ".desc" + i).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("ctccore.relic.slot").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    static Item of(String planet) {
        return switch (planet) {
            case "moon" -> LUNAR_ANKLET.get();
            case "mars" -> DUNE_CLASP.get();
            case "venus" -> CAUSTIC_HEART.get();
            default -> SOLAR_CELL.get();
        };
    }

    // ------------------------------------------------------------------ who wears what

    /** Bit 0-3 = the planets of what is worn right now, looked up twice a second. */
    private static final Map<UUID, Integer> WORN = new HashMap<>();

    /** 3.5: what a relic does that can be switched off in the panel (H): {planet, name}. What it only protects from always works. */
    public static final Object[][] EFFECTS = { { 0, "jump" }, { 0, "float" }, { 1, "speed" }, { 1, "step" }, { 2, "acid" }, { 2, "thorns" }, { 3, "charge" } };

    /** Worn, and this effect is not switched off. */
    static boolean does(LivingEntity e, int effect) {
        return e instanceof ServerPlayer && does(WORN.getOrDefault(e.getUUID(), 0), effect);
    }

    private static boolean does(int worn, int effect) {
        return (worn & 1 << (int) EFFECTS[effect][0]) != 0 && (worn >> 8 & 1 << effect) == 0;
    }

    /** The effects this item has at all. */
    public static List<Integer> effects(ItemStack s) {
        List<Integer> out = new java.util.ArrayList<>();
        int b = bits(s);
        for (int i = 0; i < EFFECTS.length; i++) if ((b & 1 << (int) EFFECTS[i][0]) != 0) out.add(i);
        return out;
    }

    public static int off(ItemStack s) {
        return s.getOrDefault(CtcCore.WORN_OFF.get(), 0);
    }

    /** What the panel shows as worn: 0 = the relic, 1 and 2 = the gadgets. */
    public static ItemStack worn(net.minecraft.world.entity.player.Player p, int slot) {
        var all = CreativeWorld.curios(p);
        var h = all == null ? null : all.get(slot == 0 ? "relic/getStacks" : "gadget/getStacks");
        int i = Math.max(0, slot - 1);
        return h == null || i >= h.getSlots() ? ItemStack.EMPTY : h.getStackInSlot(i);
    }

    /** A click in the panel. */
    static Component toggle(ServerPlayer p, int slot, int effect) {
        var all = CreativeWorld.curios(p);
        var h = all == null ? null : all.get(slot == 0 ? "relic/getStacks" : "gadget/getStacks");
        int i = Math.max(0, slot - 1);
        if (h == null || i >= h.getSlots()) return null;
        ItemStack s = h.getStackInSlot(i).copy();   // a new stack, so that Curios sees the change and sends it
        if (s.isEmpty() || (slot == 0 ? !effects(s).contains(effect) : effect != 0)) return null;
        int now = off(s) ^ 1 << effect;
        if (now == 0) s.remove(CtcCore.WORN_OFF.get());
        else s.set(CtcCore.WORN_OFF.get(), now);
        h.setStackInSlot(i, s);
        boolean isOff = (now & 1 << effect) != 0;
        return Component.translatable(isOff ? "ctccore.panel.chip_off" : "ctccore.panel.chip_on", slot == 0 ? Component.translatable("ctccore.relic.effect." + EFFECTS[effect][1]) : s.getHoverName())
                .withStyle(isOff ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    static boolean wears(LivingEntity e, int planet) {
        return e instanceof ServerPlayer && (WORN.getOrDefault(e.getUUID(), 0) & 1 << planet) != 0;
    }

    private static int look(ServerPlayer p) {
        var all = CreativeWorld.curios(p);
        var h = all == null ? null : all.get("relic/getStacks");
        int out = 0;
        for (int i = 0; h != null && i < h.getSlots(); i++) out |= bits(h.getStackInSlot(i)) | off(h.getStackInSlot(i)) << 8;
        return out;
    }

    static int bits(ItemStack s) {
        if (s.is(ORRERY.get())) return 15;
        for (int i = 0; i < 4; i++) if (s.is(of(PLANETS[i]))) return 1 << i;
        return 0;
    }

    private static void attr(ServerPlayer p, Holder<Attribute> a, String id, double v, AttributeModifier.Operation op, boolean on) {
        var i = p.getAttribute(a);
        if (i == null) return;
        var key = CtcCore.id("relic_" + id);
        if (on && !i.hasModifier(key)) i.addTransientModifier(new AttributeModifier(key, v, op));
        else if (!on && i.hasModifier(key)) i.removeModifier(key);
    }

    static void apply(ServerPlayer p, int worn) {
        boolean moon = does(worn, 0);
        attr(p, Attributes.JUMP_STRENGTH, "jump", 0.12, AttributeModifier.Operation.ADD_VALUE, moon);
        attr(p, Attributes.SAFE_FALL_DISTANCE, "fall", 6, AttributeModifier.Operation.ADD_VALUE, moon);
        attr(p, Attributes.MOVEMENT_SPEED, "speed", 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, does(worn, 2));
        attr(p, Attributes.STEP_HEIGHT, "step", 0.5, AttributeModifier.Operation.ADD_VALUE, does(worn, 3));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 == 3) {
            int now = look(p);
            WORN.put(p.getUUID(), now);
            apply(p, now);
            if (does(now, 6)) sun(p);
        }
        // the anklet: sneak in the air and you float down
        if (does(p, 1) && p.isShiftKeyDown() && !p.onGround() && !p.isInWater() && !p.getAbilities().flying && p.getDeltaMovement().y < 0 && p.tickCount % 4 == 0)
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 8, 0, true, false, false));
    }

    /** The Solar Cell: 2 000 FE a second for what you wear and carry while the sun sees you. */
    private static void sun(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        boolean day = l.isDay() || "mercury".equals(Rifts.place(l));
        if (!day || l.isRaining() || !l.canSeeSky(p.blockPosition().above())) return;
        int left = 1000;
        for (int i = 0; i < p.getInventory().getContainerSize() && left > 0; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            var e = s.getCapability(Capabilities.EnergyStorage.ITEM);
            if (e != null && e.canReceive()) left -= e.receiveEnergy(left, false);
        }
    }

    @SubscribeEvent
    public static void effects(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance() == null || !(event.getEntity() instanceof ServerPlayer p)) return;
        var e = event.getEffectInstance().getEffect();
        if (wears(p, 1) && e.is(MobEffects.BLINDNESS) || wears(p, 2) && e.is(MobEffects.POISON)) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (event.getSource().is(DamageTypeTags.IS_FIRE) && wears(target, 3)) event.setAmount(event.getAmount() * 0.5f);
        if (event.getSource().getEntity() instanceof LivingEntity a && a != target && event.getSource().getDirectEntity() == a) {
            if (does(a, 4)) Combos.debuff(target, Attributes.ARMOR, CtcCore.id("relic_acid"), -0.12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 80);
            if (does(target, 5) && !(a instanceof ServerPlayer)) a.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
        }
    }

    @SubscribeEvent
    public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        WORN.remove(event.getEntity().getUUID());
    }

    // ------------------------------------------------------------------ the prize

    private static void give(ServerPlayer p, ItemStack s) {
        if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
    }

    private static ItemStack stack(String id, int n) {
        Item i = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id));
        return i == Items.AIR ? ItemStack.EMPTY : new ItemStack(i, n);
    }

    static void reward(ServerLevel l, ServerPlayer p, String planet, boolean overclock, boolean first, boolean firstOc) {
        boolean far = planet.equals("venus") || planet.equals("mercury");
        String ore = switch (planet) {
            case "moon" -> "ctccore:selenite";
            case "mars" -> "ctccore:raw_rubrium";
            case "venus" -> "ctccore:sulfurite";
            default -> "ctccore:solarite";
        };
        ChipType chip = switch (planet) {
            case "moon" -> ChipType.GRAVITY;
            case "mars" -> ChipType.DUST;
            case "venus" -> ChipType.ACID;
            default -> ChipType.FLARE;
        };
        CombatMastery.drillXp(l, p.blockPosition(), Set.of(p.getUUID()), overclock ? 300 : 200, planet);
        if (first) {
            give(p, new ItemStack(of(planet)));
            give(p, new ItemStack(CtcCore.CHIP_ITEMS.get(chip).get()));
            give(p, stack("ctccore:mastery_shard_cache", far ? 5 : 3));
            give(p, new ItemStack((far ? CtcCore.TITANIUM_AMP : CtcCore.BRASS_AMP).get()));
            give(p, stack(ore, far ? 20 : 16));
            give(p, stack("create:precision_mechanism", far ? 8 : 5));
            p.sendSystemMessage(Component.translatable("ctccore.site.first", new ItemStack(of(planet)).getHoverName()).withStyle(ChatFormatting.GOLD));
        } else {
            give(p, stack("ctccore:mastery_shard_cache", far ? 2 : 1));
            give(p, stack(ore, 6 + p.getRandom().nextInt(5)));
            give(p, stack("create:precision_mechanism", 2));
            if (p.getRandom().nextInt(4) == 0) give(p, new ItemStack(CtcCore.CHIP_ITEMS.get(chip).get()));
        }
        if (overclock) {
            give(p, stack("ctccore:mastery_shard_cache", firstOc ? 3 : 1));
            give(p, stack(ore, 6));
            if (firstOc) give(p, new ItemStack((far ? CtcCore.VOIDSTEEL_AMP : CtcCore.TITANIUM_AMP).get()));
        }
    }

    static String selfTest() {
        Set<Integer> seen = new HashSet<>();
        for (String s : PLANETS) seen.add(bits(new ItemStack(of(s))));
        if (seen.size() != 4 || bits(new ItemStack(ORRERY.get())) != 15 || bits(new ItemStack(Items.STICK)) != 0) return "relics: " + seen;
        ItemStack orrery = new ItemStack(ORRERY.get());
        if (effects(orrery).size() != EFFECTS.length || effects(new ItemStack(DUNE_CLASP.get())).size() != 2) return "relic effects: " + effects(orrery);
        orrery.set(CtcCore.WORN_OFF.get(), 1 << 3);
        int worn = bits(orrery) | off(orrery) << 8;
        if (does(worn, 3) || !does(worn, 2) || !does(worn, 0) || !does(worn, 6)) return "a switched off effect: " + worn;
        return null;
    }
}
