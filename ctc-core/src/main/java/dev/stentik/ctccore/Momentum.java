package dev.stentik.ctccore;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The stack counters (Momentum, Combo, Sprint, Charge...) shown above the hotbar. */
public final class Momentum {
    private Momentum() {
    }

    public static void show(Player p, String what, int stacks, int color) {
        if (p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal(what + " ×" + stacks).withStyle(s -> s.withColor(TextColor.fromRgb(color)).withBold(true)), true);
    }

    public static void text(Player p, String text, int color) {
        if (p instanceof ServerPlayer sp)
            sp.displayClientMessage(Component.literal(text).withStyle(s -> s.withColor(TextColor.fromRgb(color))), true);
    }
}
