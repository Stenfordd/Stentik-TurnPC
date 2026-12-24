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

    static boolean wears(LivingEntity e, int planet) {
        return e instanceof ServerPlayer && (WORN.getOrDefault(e.getUUID(), 0) & 1 << planet) != 0;
    }

    private static int look(ServerPlayer p) {
        var all = CreativeWorld.curios(p);
        var h = all == null ? null : all.get("relic/getStacks");
        int out = 0;
        for (int i = 0; h != null && i < h.getSlots(); i++) out |= bits(h.getStackInSlot(i));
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
        boolean moon = (worn & 1) != 0, mars = (worn & 2) != 0;
        attr(p, Attributes.JUMP_STRENGTH, "jump", 0.12, AttributeModifier.Operation.ADD_VALUE, moon);
        attr(p, Attributes.SAFE_FALL_DISTANCE, "fall", 6, AttributeModifier.Operation.ADD_VALUE, moon);
        attr(p, Attributes.MOVEMENT_SPEED, "speed", 0.12, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, mars);
        attr(p, Attributes.STEP_HEIGHT, "step", 0.5, AttributeModifier.Operation.ADD_VALUE, mars);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 10 == 3) {
            int now = look(p);
            WORN.put(p.getUUID(), now);
            apply(p, now);
            if ((now & 8) != 0) sun(p);
        }
        // the anklet: sneak in the air and you float down
        if (wears(p, 0) && p.isShiftKeyDown() && !p.onGround() && !p.isInWater() && !p.getAbilities().flying && p.getDeltaMovement().y < 0 && p.tickCount % 4 == 0)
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
            if (wears(a, 2)) Combos.debuff(target, Attributes.ARMOR, CtcCore.id("relic_acid"), -0.12, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, 80);
            if (wears(target, 2) && !(a instanceof ServerPlayer)) a.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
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
        return null;
    }
}
