package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * 3.0 chip levels. A piece of gear holds each chip once; Amplifiers (installed in the Research Station) raise one chip's
 * level. Brass takes a chip to level 2, Titanium to 3, Voidsteel to 4. Gear has upgrade slots for them by quality.
 * Stored as the AMPS component: one "chip:tier" entry per Amplifier.
 */
public final class Chips {
    public static final int MAX_LEVEL = 4;
    public static final String[] ROMAN = { "", "I", "II", "III", "IV", "V" };
    public static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    private Chips() {
    }

    public static List<String> amps(ItemStack stack) {
        List<String> a = stack.get(CtcCore.AMPS.get());
        return a == null ? List.of() : a;
    }

    /** Amplifiers assigned to this chip. */
    public static int ampCount(ItemStack stack, ChipType type) {
        int n = 0;
        for (String a : amps(stack)) if (a.startsWith(type.id + ":")) n++;
        return n;
    }

    /** 0 = not in this piece, else 1 + its Amplifiers. */
    public static int level(ItemStack stack, ChipType type) {
        return ChipType.has(stack, type) ? full(stack, type) : 0;
    }

    /** The same for a chip that may be switched off right now: what the Chip panel shows and lets you choose. */
    public static int full(ItemStack stack, ChipType type) {
        if (!ChipType.implanted(stack, type)) return 0;
        int l = rawLevel(stack, type) + Mastery.focusBonus(stack, type)   // 2.7 Chip Focus: one chip of a level 5 tool +1
                + (relic(stack, type) ? 1 : 0);                             // 2.8 Relic chip: +1
        return Math.min(type == ChipType.QUARRY ? type.maxLevel() : Chips.MAX_LEVEL + 1, l);
    }

    /** 2.8: the chip went in as a Relic chip. */
    public static boolean relic(ItemStack stack, ChipType type) {
        List<String> r = stack.get(CtcCore.RELIC_CHIPS.get());
        return r != null && r.contains(type.id);
    }

    /** 2.8: a chip went into gear: remember it when it was a Relic. */
    public static void implanted(ItemStack gear, ItemStack chip, ChipType type) {
        if (!Boolean.TRUE.equals(chip.get(CtcCore.RELIC.get()))) return;
        List<String> r = new java.util.ArrayList<>(gear.getOrDefault(CtcCore.RELIC_CHIPS.get(), List.of()));
        if (!r.contains(type.id)) r.add(type.id);
        gear.set(CtcCore.RELIC_CHIPS.get(), List.copyOf(r));
    }

    /** 2.8: a chip came out of gear: it stops being a Relic there. */
    public static void removed(ItemStack gear, ChipType type) {
        List<String> r = gear.get(CtcCore.RELIC_CHIPS.get());
        if (r == null || !r.contains(type.id)) return;
        List<String> left = new java.util.ArrayList<>(r);
        left.remove(type.id);
        if (left.isEmpty()) gear.remove(CtcCore.RELIC_CHIPS.get());
        else gear.set(CtcCore.RELIC_CHIPS.get(), List.copyOf(left));
    }

    /** The level whether the chip is switched on or off. */
    public static int rawLevel(ItemStack stack, ChipType type) {
        if (!ChipType.implanted(stack, type)) return 0;
        return Math.min(type.maxLevel(), 1 + ampCount(stack, type));
    }

    /** Every chip of the piece with its level, in implant order. */
    public static Map<ChipType, Integer> levels(ItemStack stack) {
        Map<ChipType, Integer> out = new LinkedHashMap<>();
        for (ChipType t : ChipType.active(stack)) out.putIfAbsent(t, level(stack, t));
        return out;
    }

    /** Whether an Amplifier of this tier can go onto that chip: a Brass one lifts level 1 to 2, Titanium up to 3, Voidsteel up to 4. */
    public static boolean canAmplify(ItemStack gear, ChipType type, int tier) {
        if (type == null || !type.leveled() || !ChipType.implanted(gear, type)) return false;
        if (amps(gear).size() >= Gear.upgradeSlots(gear)) return false;
        int lvl = rawLevel(gear, type);
        return lvl < type.maxLevel() && lvl <= tier;
    }

    public static void addAmp(ItemStack gear, ChipType type, int tier) {
        List<String> a = new ArrayList<>(amps(gear));
        a.add(type.id + ":" + tier);
        gear.set(CtcCore.AMPS.get(), List.copyOf(a));
    }

    /** Old (2.x) gear had the same chip several times: those copies become levels (Amplifiers of rising tier). */
    public static boolean migrate(ItemStack stack) {
        List<String> ids = stack.get(CtcCore.CHIPS.get());
        if (ids == null || ids.isEmpty()) return false;
        // 2.2: Lumber, Vein and Harvest became one Terra chip
        if (ids.contains("lumber") || ids.contains("vein") || ids.contains("harvest")) {
            List<String> m = new ArrayList<>();
            for (String id : ids) m.add(id.equals("lumber") || id.equals("vein") || id.equals("harvest") ? "terra" : id);
            ids = m;
            stack.set(CtcCore.CHIPS.get(), List.copyOf(m));
        }
        if (ids.size() < 2) return false;
        List<String> kept = new ArrayList<>();
        List<String> a = new ArrayList<>(amps(stack));
        boolean changed = false;
        for (String id : ids) {
            if (!kept.contains(id)) {
                kept.add(id);
                continue;
            }
            changed = true;
            ChipType t = ChipType.byId(id);
            if (t == null || !t.leveled()) continue;
            int have = 0;
            for (String x : a) if (x.startsWith(id + ":")) have++;
            if (have + 1 < MAX_LEVEL) a.add(id + ":" + Math.min(3, have + 1));
        }
        if (!changed) return false;
        stack.set(CtcCore.CHIPS.get(), List.copyOf(kept));
        if (!a.isEmpty()) stack.set(CtcCore.AMPS.get(), List.copyOf(a));
        return true;
    }

    /** The armor piece in that slot, when it is armor. */
    public static ItemStack piece(LivingEntity e, EquipmentSlot slot) {
        ItemStack s = e.getItemBySlot(slot);
        return Gear.of(s) == Gear.ARMOR ? s : ItemStack.EMPTY;
    }

    /** Level of a chip in the armor piece worn in that slot (0 = none). */
    public static int worn(LivingEntity e, EquipmentSlot slot, ChipType type) {
        ItemStack s = piece(e, slot);
        return s.isEmpty() ? 0 : level(s, type);
    }

    /** Boss chips work from any armor piece. */
    public static boolean anyArmor(LivingEntity e, ChipType type) {
        for (EquipmentSlot slot : ARMOR) if (ChipType.has(piece(e, slot), type)) return true;
        return false;
    }

    /** Which of the four armor pieces a stack is ("helmet", "chest", "legs", "boots"), or null. */
    public static String pieceName(ItemStack stack) {
        if (!(stack.getItem() instanceof ArmorItem armor)) return null;
        return switch (armor.getType()) {
            case HELMET -> "helmet";
            case CHESTPLATE -> "chest";
            case LEGGINGS -> "legs";
            case BOOTS -> "boots";
            default -> null;
        };
    }

    /** Lang key of what a chip does in this piece of gear (armor: per piece for the plain chips). */
    public static String effectKey(ChipType type, ItemStack gear) {
        Gear g = Gear.of(gear);
        if (g == Gear.ARMOR && type.leveled()) {
            String p = pieceName(gear);
            if (p != null) return "ctccore.chip." + type.id + "." + p;
        }
        return "ctccore.chip." + type.id + "." + g.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** 3.0.1: a second line for chips that do two things on this gear (Terra on an axe: roots on hit + fells trees). */
    public static String extraKey(ChipType type, ItemStack gear) {
        if (type == ChipType.TERRA && gear.is(net.minecraft.tags.ItemTags.AXES)) return "ctccore.chip.terra.axe_tool";
        return null;
    }

    /** Levels of the plain chips in one piece. */
    public static EnumMap<ChipType, Integer> leveled(ItemStack stack) {
        EnumMap<ChipType, Integer> out = new EnumMap<>(ChipType.class);
        for (var e : levels(stack).entrySet()) if (e.getKey().leveled()) out.put(e.getKey(), e.getValue());
        return out;
    }
}
