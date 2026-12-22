package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * 3.1: the ore under a Seismic anomaly. It colours the beam and the drill, and it is what the Deep Drill brings up for good
 * after the third won run. Every place has its own ores; the planets give half as much again as the Wilds.
 */
public enum Deposit {
    IRON("minecraft:raw_iron", "Iron", 0xF2F2F2, 1, "wilds", "mercury"),
    COPPER("minecraft:raw_copper", "Copper", 0xFF8A3C, 1, "wilds", "mercury"),
    ZINC("create:raw_zinc", "Zinc", 0x63E08A, 1, "wilds"),
    GOLD("minecraft:raw_gold", "Gold", 0xFFD93C, 1, "wilds", "mars", "end"),
    REDSTONE("minecraft:redstone", "Redstone", 0xFF3030, 1, "wilds", "mars"),
    LAPIS("minecraft:lapis_lazuli", "Lapis", 0x3C6CFF, 1, "wilds", "moon"),
    COAL("minecraft:coal", "Coal", 0x3A3A44, 1, "wilds"),
    DIAMOND("minecraft:diamond", "Diamond", 0x4CF0E0, 0.25f, "wilds", "moon", "end"),
    QUARTZ("minecraft:quartz", "Quartz", 0xFFE4DC, 1, "venus"),
    GLOWSTONE("minecraft:glowstone_dust", "Glowstone", 0xFFB84A, 1, "venus");

    public final String item, label;
    public final int color;
    private final float rate;
    private final List<String> places;

    Deposit(String item, String label, int color, float rate, String... places) {
        this.item = item;
        this.label = label;
        this.color = color;
        this.rate = rate;
        this.places = List.of(places);
    }

    public Item item() {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        return i == Items.AIR ? Items.RAW_IRON : i;
    }

    /** Pieces a minute of a Deep Drill: 16 on diesel, 24 on gasoline, x1.5 off the Overworld, a quarter for diamonds. */
    public float perMinute(String place, boolean gasoline) {
        return (gasoline ? 24 : 16) * rate * ("wilds".equals(place) ? 1 : 1.5f);
    }

    public static List<Deposit> of(String place) {
        List<Deposit> out = new ArrayList<>();
        for (Deposit d : values()) if (d.places.contains(place)) out.add(d);
        return out;
    }

    public static Deposit random(String place, RandomSource r) {
        List<Deposit> l = of(place);
        Deposit d = l.isEmpty() ? IRON : l.get(r.nextInt(l.size()));
        return d == DIAMOND && l.size() > 2 && r.nextBoolean() ? l.get(r.nextInt(l.size())) : d;   // diamonds are rarer in the Wilds
    }

    public static Deposit byName(String name) {
        for (Deposit d : values()) if (d.name().equalsIgnoreCase(name)) return d;
        return null;
    }
}
