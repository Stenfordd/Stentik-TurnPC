package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

/** 3.8 what the Grand Cog takes and what it makes, counted in Matter: a cobblestone is 1. */
public final class CogGoods {
    /** Stone of which planet: -1 = none, 0..3 = {@link #PLANETS}, 4 = any of them. */
    public record Good(String id, Item item, int normal, boolean raw, int level, int planet, int stones) {
        public long price() {
            return CogConfig.price(id, normal);
        }

        /** The SU the Cog must be able to take for it. */
        public int su() {
            return CogConfig.need(level);
        }

        /** What has to be given before the Cog can make it. */
        public int learn() {
            return raw ? CogConfig.LEARN.get() : 1;
        }
    }

    public static final String[] PLANETS = { "moon", "mars", "venus", "mercury" };
    private static List<Good> all;
    private static final Map<Item, Integer> STONE = new HashMap<>(), PLANET = new HashMap<>();
    private static final Map<Item, Good> RAW = new HashMap<>();
    private static final Map<Item, Long> INGOT = new HashMap<>();

    private CogGoods() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(null);
    }

    private static void add(List<Good> l, boolean raw, int level, int planet, int stones, Object... what) {
        for (int i = 0; i < what.length; i += 2) {
            Item it = item((String) what[i]);
            if (it != null) l.add(new Good((String) what[i], it, (int) what[i + 1], raw, level, planet, stones));
        }
    }

    /** In the order of the screen; what another mod has and is not there is left out. */
    public static synchronized List<Good> all() {
        if (all != null) return all;
        List<Good> l = new ArrayList<>();
        add(l, true, 0, -1, 0, "minecraft:gravel", 8, "minecraft:sand", 8, "minecraft:red_sand", 8, "minecraft:clay", 8, "minecraft:quartz", 64, "minecraft:glowstone_dust", 64, "minecraft:coal", 256);
        add(l, false, 0, -1, 0, "create:shaft", 48, "create:cogwheel", 128, "create:large_cogwheel", 192, "create:andesite_alloy", 192, "create:andesite_casing", 384, "create:belt_connector", 256);
        add(l, true, 1, -1, 0, "minecraft:raw_iron", 512, "minecraft:raw_copper", 512, "create:raw_zinc", 512, "minecraft:raw_gold", 512, "minecraft:redstone", 512, "minecraft:lapis_lazuli", 512, "createnuclear:raw_lead", 768);
        add(l, false, 1, -1, 0, "create:gearbox", 768, "create:iron_sheet", 768, "create:copper_sheet", 768, "create:golden_sheet", 768, "create:brass_ingot", 768, "create:brass_sheet", 1024);
        add(l, false, 2, -1, 0, "create:copper_casing", 1024, "create:brass_casing", 1024, "create:electron_tube", 1024, "ctccore:blank_chip", 5120);
        add(l, true, 3, -1, 0, "minecraft:diamond", 4096, "minecraft:emerald", 4096);
        add(l, true, 3, 4, 8, "northstar:raw_titanium_ore", 8192);
        add(l, true, 4, -1, 0, "minecraft:netherite_scrap", 65_536);
        add(l, true, 4, 3, 8, "northstar:raw_tungsten_ore", 16_384);
        for (Good g : l) if (g.raw) RAW.put(g.item, g);
        for (Item i : List.of(Items.STONE, Items.SMOOTH_STONE, Items.DEEPSLATE, Items.ANDESITE, Items.DIORITE, Items.GRANITE, Items.TUFF, Items.CALCITE, Items.BASALT, Items.SMOOTH_BASALT, Items.BLACKSTONE, Items.NETHERRACK, Items.END_STONE)) STONE.put(i, 1);
        for (String kind : new String[] { "deepslate", "cobblestone" }) {
            int v = 9;
            for (String tier : new String[] { "", "double_", "triple_", "quadruple_", "pentuple_" }) {
                Item i = item("ctccore:" + tier + "compressed_" + kind);
                if (i != null) STONE.put(i, v);
                v *= 9;
            }
        }
        for (int p = 0; p < 4; p++) for (String s : new String[] { "_stone", "_deep_stone" }) {
            Item i = item("northstar:" + PLANETS[p] + s);
            if (i != null) PLANET.put(i, p);
        }
        return all = List.copyOf(l);
    }

    public static Good of(String id) {
        for (Good g : all()) if (g.id.equals(id)) return g;
        return null;
    }

    /** What one piece is worth when it goes in, 0 = it is not taken. Stone counts whole, a raw material a quarter, parts never go back. */
    public static long worth(ItemStack s) {
        all();
        Integer n = STONE.get(s.getItem());
        if (n != null) return n;
        if (s.is(Tags.Items.COBBLESTONES)) return 1;
        Good g = RAW.get(s.getItem());
        return g == null || !s.isComponentsPatchEmpty() ? 0 : Math.max(1, g.price() / 4);
    }

    /** The planet this stone is from, or -1. */
    public static int planet(ItemStack s) {
        all();
        return PLANET.getOrDefault(s.getItem(), -1);
    }

    /** What an ingot for this tool would cost. */
    static long ingot(ItemStack tool) {
        return INGOT.computeIfAbsent(tool.getItem(), k -> {
            Object[] metals = { "minecraft:netherite_ingot", 16_384, "northstar:martian_steel_ingot", 16_384, "northstar:tungsten_ingot", 16_384, "northstar:titanium_ingot", 8192, "minecraft:diamond", 4096,
                    "createnuclear:steel_ingot", 1024, "create:brass_ingot", 768, "minecraft:gold_ingot", 512, "minecraft:iron_ingot", 512, "minecraft:copper_ingot", 512, "minecraft:cobblestone", 8, "minecraft:leather", 64 };
            ItemStack clean = new ItemStack(k);
            for (int i = 0; i < metals.length; i += 2) {
                Item m = item((String) metals[i]);
                if (m != null && (Repairs.fits(clean, new ItemStack(m)) || k.isValidRepairItem(clean, new ItemStack(m)))) return (long) (int) metals[i + 1];
            }
            return 512L;
        });
    }
}
