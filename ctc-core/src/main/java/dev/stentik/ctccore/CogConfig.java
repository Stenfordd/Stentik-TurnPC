package dev.stentik.ctccore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 3.8 every number of the Grand Cog: world/serverconfig/ctccore-grandcog.toml, sent to the players by itself. */
public final class CogConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MATTER_CAP, SU_PER_MATTER, AREA_COST, GROWTH_COST, REACH_COST, EFFECT_ONE, EFFECT_TWO, FE_MOTOR, BATTERY, SERVICE, MOST_CHUNKS, GROWTH, LEARN;
    public static final ModConfigSpec.DoubleValue PRICES, HOURS, REACH;
    /** SU the Cog must be able to take before it makes the goods of level 1..4. */
    private static final ModConfigSpec.IntValue[] NEED = new ModConfigSpec.IntValue[4];
    private static final ModConfigSpec.ConfigValue<List<? extends String>> OWN;
    private static List<? extends String> read;
    private static final Map<String, Integer> PRICE = new HashMap<>();

    static {
        var b = new ModConfigSpec.Builder();
        b.push("matter");
        MATTER_CAP = b.comment("How much Matter the Grand Cog can hold").defineInRange("store", 1_000_000, 1000, 1_000_000_000);
        SU_PER_MATTER = b.comment("So much SU makes goods worth 1 Matter in a minute").defineInRange("su_per_matter", 100, 1, 1_000_000);
        PRICES = b.comment("All prices times this").defineInRange("price_multiplier", 1.0, 0.01, 1000);
        OWN = b.comment("Single prices, for example \"minecraft:diamond=8192\"").defineListAllowEmpty("prices", List.of(), () -> "minecraft:diamond=4096", o -> o instanceof String s && s.matches("[a-z0-9_.:/-]+=\\d+"));
        LEARN = b.comment("So many pieces of a raw material have to be given before it can be made").defineInRange("learn", 64, 1, 6400);
        HOURS = b.comment("Overdrive: hours of work it can put aside").defineInRange("overdrive_hours", 1.0, 0.01, 100);
        String[] what = { "iron, copper, gold, sheets, brass", "casings, Electron Tubes, Blank Chips", "diamonds, emeralds, titanium", "netherite, tungsten" };
        int[] su = { 64_000, 256_000, 512_000, 1_000_000 };
        for (int i = 0; i < 4; i++) NEED[i] = b.comment("SU it needs for " + what[i]).defineInRange("su_level_" + (i + 1), su[i], 0, 1_000_000_000);
        b.pop().push("power");
        FE_MOTOR = b.comment("So many FE a tick count as 16384 SU, like in an Electric Motor").defineInRange("fe_for_16384_su", 480, 1, 1_000_000);
        BATTERY = b.comment("FE it can hold. What is above the half is used as SU").defineInRange("battery", 8_000_000, 10_000, 2_000_000_000);
        SERVICE = b.comment("The Service Platform: ticks somebody has to stand in the middle").defineInRange("service_ticks", 60, 1, 6000);
        b.pop().push("bonuses");
        AREA_COST = b.comment("SU for light, shield, clear sky and light feet, each").defineInRange("area_su", 32_768, 0, 1_000_000_000);
        GROWTH_COST = b.comment("SU for faster growth").defineInRange("growth_su", 131_072, 0, 1_000_000_000);
        REACH_COST = b.comment("SU for the longer reach").defineInRange("reach_su", 131_072, 0, 1_000_000_000);
        EFFECT_ONE = b.comment("SU for a Beacon effect on level I").defineInRange("effect_1_su", 65_536, 0, 1_000_000_000);
        EFFECT_TWO = b.comment("SU for a Beacon effect on level II").defineInRange("effect_2_su", 262_144, 0, 1_000_000_000);
        REACH = b.comment("Blocks added to the reach").defineInRange("reach", 2.0, 0, 32);
        GROWTH = b.comment("Extra random ticks of plants in a chunk section (Minecraft has 3)").defineInRange("growth_ticks", 3, 0, 100);
        MOST_CHUNKS = b.comment("The most claimed chunks it covers").defineInRange("chunks", 600, 1, 5000);
        b.pop();
        SPEC = b.build();
    }

    private CogConfig() {
    }

    public static int need(int level) {
        return level <= 0 ? 0 : NEED[level - 1].get();
    }

    /** The price of its own in the file, or what the catalogue says; both times the multiplier. */
    static long price(String id, int normal) {
        var now = OWN.get();
        if (now != read) synchronized (PRICE) {
            PRICE.clear();
            for (String s : now) PRICE.put(s.substring(0, s.lastIndexOf('=')), Integer.parseInt(s.substring(s.lastIndexOf('=') + 1)));
            read = now;
        }
        return Math.max(1, Math.round(PRICE.getOrDefault(id, normal) * PRICES.get()));
    }
}
