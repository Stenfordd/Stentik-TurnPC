package dev.stentik.ctccore;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The stack counters (Momentum, Combo, Static...): 2.6 small badges next to the hotbar instead of the action bar. */
public final class Momentum {
    private Momentum() {
    }

    /** 2.8: the counters go to the chip HUD as charge rings; the known ones know their size and their chip. */
    private static final java.util.Map<String, Object[]> KNOWN = java.util.Map.of(
            "Nova", new Object[] { ChipType.EMBER, 6 }, "Beam", new Object[] { ChipType.GUARDIAN, 6 }, "Shock", new Object[] { ChipType.COPPER, 4 },
            "Combo", new Object[] { ChipType.KINETIC, 0 }, "Static", new Object[] { ChipType.COPPER, 0 }, "Momentum", new Object[] { ChipType.KINETIC, 0 });

    public static void show(Player p, String what, int stacks, int color) {
        Object[] k = KNOWN.get(what);
        Fx.charge(p, k == null ? null : (ChipType) k[0], what, stacks, k == null ? 0 : (int) k[1], color);
    }

    /** A badge without a number (Moon jump ready); it fades unless sent again. */
    public static void badge(Player p, String what, int color) {
        Fx.charge(p, what.startsWith("Moon") ? ChipType.LUNAR : what.startsWith("Ember") ? ChipType.EMBER : null, what, -2, 0, color);
    }

    /** 2.8: a burst on the chip HUD with the chip's icon (and a camera shake in tenths of a degree). */
    public static void burst(Player p, ChipType chip, String text, int color, int shake) {
        Fx.burst(p, chip, text, color, shake);
    }

    public static void text(Player p, String text, int color) {
        Fx.burst(p, null, text, color, 0);
    }
}
