package dev.stentik.ctccore;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The stack counters (Momentum, Combo, Static...): 2.6 small badges next to the hotbar instead of the action bar. */
public final class Momentum {
    private Momentum() {
    }

    public static void show(Player p, String what, int stacks, int color) {
        if (p instanceof ServerPlayer sp) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new ChipPanel.Counter(what, stacks, color));
    }

    /** A badge without a number (Moon jump ready); it fades unless sent again. */
    public static void badge(Player p, String what, int color) {
        if (p instanceof ServerPlayer sp) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new ChipPanel.Counter(what, -1, color));
    }

    public static void text(Player p, String text, int color) {
        if (p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal(text).withStyle(s -> s.withColor(TextColor.fromRgb(color))), true);
    }
}
