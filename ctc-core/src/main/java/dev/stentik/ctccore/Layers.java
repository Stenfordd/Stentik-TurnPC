package dev.stentik.ctccore;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * Where in the world a block belongs, for the board under TAB ({@link StatBoard}). Minecraft remembers which block was dug, not where,
 * so this goes by the kind of block. Things people place themselves (planks, bricks, machines, leaves) belong nowhere.
 */
public final class Layers {
    public static final int SURFACE = 0, STONE = 1, DEEPSLATE = 2, NETHER = 3, BEYOND = 4, COUNT = 5;
    private static final Map<Block, Integer> KNOWN = new IdentityHashMap<>();

    /** Mods that add parts of the world. Ores count from any mod. */
    private static final Set<String> MODS = Set.of("minecraft", "create", "biomeswevegone", "regions_unexplored", "northstar", CtcCore.MODID, "createnuclear", "ae2", "createoreexcavation");
    private static final Set<String> MADE = Set.of("slab", "stairs", "stair", "wall", "brick", "bricks", "polished", "planks", "cut", "pillar", "tile", "tiles", "button", "fence", "gate", "door", "trapdoor", "chiseled",
            "glass", "lamp", "plate", "stripped", "glazed", "carpet", "pane", "sign", "layered", "casing", "chest", "concrete", "wool", "plating", "grate", "sheetmetal", "torch", "lantern");
    private static final Set<String> DECORATION = Set.of("slab", "stairs", "wall", "bricks", "polished", "cut", "pillar", "tiles", "layered", "glass", "pane", "window", "sail", "seat");
    private static final Set<String> NETHER_WOODS = Set.of("crimson", "warped", "brimwood", "cobalt");
    private static final Set<String> PLANET_ORES = Set.of("selenite_ore", "solarite_ore", "sulfurite_ore", "rubrium_ore");

    private Layers() {
    }

    /** One of the numbers above, or -1. */
    public static int of(Block b) {
        return KNOWN.computeIfAbsent(b, Layers::find);
    }

    /** Worked by hand or machine, by the words of its name. */
    static boolean made(String name) {
        for (String w : name.split("_")) if (MADE.contains(w)) return true;
        return false;
    }

    /** Parts of Create that only look nice. */
    static boolean decoration(String name) {
        for (String w : name.split("_")) if (DECORATION.contains(w)) return true;
        return false;
    }

    private static int find(Block b) {
        var id = b.builtInRegistryHolder().key().location();
        String mod = id.getNamespace(), n = id.getPath();
        BlockState s = b.defaultBlockState();
        boolean ore = s.is(Tags.Blocks.ORES) || n.endsWith("_ore");
        if (!ore && !MODS.contains(mod) || made(n)) return -1;
        if (mod.equals("northstar")) {
            return ore || n.endsWith("_stone") || n.endsWith("_sand") || n.endsWith("_soil") || n.endsWith("_gravel") || n.endsWith("_log") || n.endsWith("_ice") || n.equals("martian_grass")
                    || n.equals("volcanic_ash") || n.equals("volcanic_rock") || n.equals("monolithite") || n.equals("frost") ? BEYOND : -1;
        }
        if (mod.equals(CtcCore.MODID)) return !ore ? -1 : PLANET_ORES.contains(n) ? BEYOND : n.contains("deepslate") ? DEEPSLATE : STONE;
        if (n.equals("end_stone") || n.equals("chorus_plant") || n.equals("chorus_flower")) return BEYOND;
        String first = n.contains("_") ? n.substring(0, n.indexOf('_')) : n;
        if (n.equals("smooth_basalt")) return STONE;   // the shell of a geode
        if (ore) return n.contains("nether") || n.equals("ancient_debris") || s.is(Tags.Blocks.ORES_IN_GROUND_NETHERRACK) ? NETHER : n.contains("deepslate") ? DEEPSLATE : STONE;
        if (n.equals("netherrack") || n.equals("ancient_debris") || n.equals("basalt") || n.endsWith("blackstone") || n.equals("soul_sand") || n.equals("soul_soil") || n.equals("glowstone") || n.equals("magma_block")
                || n.equals("shroomlight") || n.equals("nether_wart_block") || n.equals("warped_wart_block") || n.contains("brimstone") || n.endsWith("nylium") && !n.contains("viridescent")
                || NETHER_WOODS.contains(first) && s.is(BlockTags.LOGS)) return NETHER;
        if (n.startsWith("smooth")) return -1;
        if (n.equals("deepslate") || n.equals("cobbled_deepslate") || n.equals("infested_deepslate") || n.equals("tuff") || n.startsWith("sculk") || n.contains("deepslate")) return DEEPSLATE;
        if (s.is(BlockTags.LOGS) || s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Tags.Blocks.GRAVELS) || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || n.equals("clay")
                || n.equals("dirt_path") || n.equals("farmland") || n.endsWith("sandstone") || n.endsWith("_dirt") || n.endsWith("grass_block") || n.endsWith("quicksand") || n.equals("peat") || n.equals("silt")) return SURFACE;
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Tags.Blocks.STONES) || n.equals("cobblestone") || n.equals("infested_stone") || n.equals("dripstone_block") || n.equals("calcite") || n.equals("obsidian")
                || n.equals("amethyst_block") || n.equals("budding_amethyst") || n.equals("amethyst_cluster") || n.equals("limestone") || n.equals("asurine") || n.equals("crimsite") || n.equals("ochrum") || n.equals("veridium")
                || n.equals("scoria") || n.equals("scorchia") || n.equals("autunite") || n.equals("sky_stone_block") || n.endsWith("dacite") || n.equals("rocky_stone") || n.equals("raw_redstone_block") || n.endsWith("viridescent_nylium")) return STONE;
        return -1;
    }
}
