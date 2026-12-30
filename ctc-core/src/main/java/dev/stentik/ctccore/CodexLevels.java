package dev.stentik.ctccore;

/**
 * 2.7 Codex: what a chip does at a given level (I-IV), with the real numbers from the chip code. null = the effect does
 * not change with the level (the Codex then shows the normal description).
 * part: weapon, tool, helmet, chest, legs, boots.
 */
public final class CodexLevels {
    private CodexLevels() {
    }

    private static String pct(double v) {
        return (v == Math.floor(v) ? String.valueOf((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v)) + "%";
    }

    private static String sec(int ticks) {
        double s = ticks / 20.0;
        return (s == Math.floor(s) ? String.valueOf((int) s) : String.format(java.util.Locale.ROOT, "%.1f", s)) + " s";
    }

    private static final String[] ROMAN = { "", "I", "II", "III", "IV", "V" };

    public static String text(ChipType t, String part, int n) {
        return switch (t) {
            case COPPER -> switch (part) {
                case "weapon" -> null;   // 2.8.2: no level scaling (every 4th hit a chain shock), the lang text says it
                case "tool" -> "+" + pct(15 * n) + " mining speed";
                case "helmet" -> "Hidden monsters after you glow within " + (8 + 4 * n) + " blocks";
                case "chest" -> "Shocks attackers: " + (1 + n) + " damage and Slowness";
                case "legs" -> "Running charges your next hit: up to +" + (2 + 2 * n) + " damage";
                case "boots" -> null;   // lightning immunity + Speed II (lang)
                default -> null;
            };
            case IRON -> switch (part) {
                case "weapon" -> "Ignores " + pct(Math.min(100, 20 * n)) + " of the target's armor";
                case "helmet" -> n >= 2 ? "No Blindness/Darkness; -" + pct(10 * n) + " explosion damage" : "No Blindness/Darkness";
                case "legs" -> null;   // Shoulder Bash (lang)
                case "boots" -> n >= 2 ? "Immune to Slowness" : "Slowness lasts half as long";
                default -> null;
            };
            case KINETIC -> switch (part) {
                case "weapon" -> "Combo: +2% attack speed per hit, up to " + 10 * n + " hits (+" + pct(20 * n) + ")";
                case "tool" -> "Momentum: +" + (1 + n) + "% mining speed per block in a row, no cap; two blocks high from 32; Ore Rip from 32 / 128 / 512 blocks; not with Quarry";
                case "helmet" -> "Every " + Math.max(3, 10 - 2 * n) + " hits a spark jumps to 3 monsters (" + (2 + n) + " damage)";
                case "chest" -> "Knocks attackers back (strength " + String.format(java.util.Locale.ROOT, "%.1f", 0.6 + 0.3 * n) + ")";
                case "legs" -> "Keep sprinting: up to +" + pct(15 + 5 * n) + " speed";
                case "boots" -> "Jump in mid-air to dash, " + sec(DashPayload.cooldown(n)) + " cooldown" + (n >= 3 ? ", 2 dashes in a row" : "");
                default -> null;
            };
            case TERRA -> switch (part) {
                case "weapon" -> "Roots the target for " + sec(20 + 10 * n);
                case "tool" -> n > 1 ? "Axe: tree · Pickaxe: vein · Hoe: crop row; " + pct(25 * (n - 1)) + " less wear on the extra blocks" : null;
                case "legs" -> "Overgrowth: mobs you kill leave a blooming patch that heals " + String.format(java.util.Locale.ROOT, "%.1f", 0.5 + 0.5 * n) + " HP to players on it";
                case "boots" -> "Heals " + String.format(java.util.Locale.ROOT, "%.1f", 0.5 * n) + " HP every 2 s on grass and dirt";
                default -> null;
            };
            case EMBER -> switch (part) {
                case "helmet" -> "In lava: Fire Resistance for " + (2 + n) + " s (30 s cooldown)";
                case "chest" -> "Sets attackers on fire for " + (3 + n) + " s";
                default -> null;
            };
            case MARTIAN -> switch (part) {
                case "weapon" -> "Thermite: sets the target on fire and takes 2 armor for 4 s; fire-immune mobs burn anyway (" + String.format(java.util.Locale.ROOT, "%.1f", 1 + 0.5 * n) + " damage a second for 4 s)";
                case "tool" -> pct(15 * n) + " chance of an extra raw ore or gem";
                case "chest" -> "Attackers get Weakness " + ROMAN[Math.min(5, n)];
                case "boots" -> "Lava within " + (1 + Math.min(n, 3)) + " blocks under you hardens for a few seconds";
                default -> null;
            };
            case MERCURY -> switch (part) {
                case "weapon" -> null;   // Quicksilver: crit + second strike, same at every level (lang)
                case "chest" -> null;    // Quicksilver Mirror (lang)
                default -> null;
            };
            case VOID -> switch (part) {
                case "weapon" -> "+" + 3 * n + " damage that goes through armor";
                case "chest" -> pct(8 * n) + " chance to dodge a hit";
                default -> null;
            };
            case LUNAR -> switch (part) {
                case "weapon" -> "Launches the target into the air for " + sec(30 * n) + "; a target already in the air takes +25%";
                case "legs" -> null;   // Plunge Strike (lang)
                default -> null;
            };
            case GRAVITY -> switch (part) {
                case "weapon" -> "Pulls enemies within 5 blocks to the target (pull " + String.format(java.util.Locale.ROOT, "%.2f", 0.35 + 0.1 * n) + ")";
                case "helmet" -> "Pulls items to you from " + (3 + 2 * n) + " blocks";
                case "legs" -> null;   // Gravity Well (lang)
                case "boots" -> "Ground pound: " + (4 + 2 * n) + " damage + half the fall height, radius " + String.format(java.util.Locale.ROOT, "%.1f", 2.5 + n) + " blocks";
                default -> null;
            };
            case DUST -> switch (part) {
                case "weapon" -> "Sandstorm: the target and enemies within " + (2 + n) + " blocks are blinded, slowed and deal 25% less for 4 s";
                case "legs" -> "+" + pct(20 * n) + " sneaking speed";
                case "boots" -> "Walk on powder snow; Speed " + ROMAN[Math.min(5, n)] + " on sand and regolith";
                default -> null;
            };
            case ACID -> switch (part) {
                case "weapon" -> "Poison " + ROMAN[Math.min(5, n + 1)] + " for 4 s and Corrosion: -15% armor per hit (3 stacks)";
                case "chest" -> "Poisons attackers (Poison " + ROMAN[Math.min(5, n)] + ")";
                case "boots" -> "Poisons monsters you land on (" + (3 + n) + " s)";
                default -> null;
            };
            case FLARE -> switch (part) {
                case "tool" -> "Dark places you walk through stay lit for " + (20 + 20 * n) + " s";
                case "chest" -> "Regeneration " + ROMAN[Math.min(5, n)] + " in sunlight";
                default -> null;
            };
            case QUARRY -> "tool".equals(part) ? "Digs " + (2 * Math.min(3, n) + 1) + "x" + (2 * Math.min(3, n) + 1) + " (pickaxe or shovel)" : null;
            case ENERGY -> "Battery " + 50 * n + " kFE · " + switch (part) {
                case "weapon" -> "charged: +2 damage";
                case "tool" -> "Quarry, veins and abilities use FE instead of durability; charged: 25% shorter cooldowns";
                default -> "charged: +1 armor";
            };
            case JETPACK -> "chest".equals(part) ? "Hold jump in the air to fly (level " + n + ": climbs faster)" : null;
            default -> null;
        };
    }
}
