package dev.stentik.ctccore.client;

import java.util.List;

import dev.stentik.ctccore.Mastery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 2.8: the Weapon / Armor Mastery lines in item tooltips. */
final class ArmoryTips {
    private ArmoryTips() {
    }

    static void add(ItemStack s, List<Component> lines) {
        int at = Math.min(1, lines.size());
        if (dev.stentik.ctccore.CombatMastery.awake(s)) {
            int lvl = dev.stentik.ctccore.CombatMastery.level(s), next = dev.stentik.ctccore.CombatMastery.next(s);
            if (!lines.isEmpty()) lines.set(0, lines.get(0).copy().withStyle(st -> st.withColor(Mastery.COLORS[lvl])));
            if (!CompactTips.detailed()) return;   // 2.8.2: the compact view draws a bar instead
            Component tail = next == 0 ? Component.translatable("ctccore.armory.max").withStyle(ChatFormatting.LIGHT_PURPLE)
                    : Component.translatable("ctccore.mastery.tip_xp", dev.stentik.ctccore.CombatMastery.xp(s), next).withStyle(ChatFormatting.DARK_GRAY);
            lines.add(at, Component.translatable(dev.stentik.ctccore.CombatMastery.weapon(s) ? "ctccore.armory.tip_w" : "ctccore.armory.tip_a", lvl)
                    .withStyle(st -> st.withColor(Mastery.COLORS[lvl])).append("  ").append(tail));
            dev.stentik.ctccore.ChipType f = lvl >= dev.stentik.ctccore.CombatMastery.FOCUS ? dev.stentik.ctccore.CombatMastery.focus(s) : null;
            if (f != null) lines.add(at + 1, Component.translatable("ctccore.armory.tip_focus", Component.translatable("item.ctccore." + f.id + "_chip")).withStyle(ChatFormatting.AQUA));
        } else if (dev.stentik.ctccore.CombatMastery.trial(s) != null) {
            int[] t = dev.stentik.ctccore.CombatMastery.trial(s);
            lines.add(at, Component.translatable("ctccore.armory.tip_trial", t[0], t[1], t[2], dev.stentik.ctccore.CombatMastery.TRIAL).withStyle(ChatFormatting.YELLOW));
        }
    }
}
