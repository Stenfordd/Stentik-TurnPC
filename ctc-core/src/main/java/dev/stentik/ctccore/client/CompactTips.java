package dev.stentik.ctccore.client;

import com.mojang.datafixers.util.Either;
import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.Chips;
import dev.stentik.ctccore.CombatMastery;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Gear;
import dev.stentik.ctccore.Mastery;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 2.8.2 Compact tooltips for CtC gear: a Mastery bar and a row of chip icons instead of a dozen lines of text.
 * Holding Shift shows every detail as before.
 */
public final class CompactTips {
    private CompactTips() {
    }

    /** Shift held: the full text. */
    public static boolean detailed() {
        return Screen.hasShiftDown();
    }

    /** CtC gear that gets the compact view. */
    public static boolean gear(ItemStack s) {
        return !s.isEmpty() && (Gear.of(s) != Gear.NONE || Mastery.tool(s) || CombatMastery.gear(s));
    }

    // ------------------------------------------------------------------ the tooltip pieces

    /** Mastery: "Lv 5 ★1" with a bar and the XP to the next level. */
    public record Bar(String label, float part, String text, int color) implements TooltipComponent {
    }

    /** The chips (with their level) and the amplifiers in the piece, empty sockets as frames. */
    public record ChipRow(List<ItemStack> chips, List<Integer> levels, List<Boolean> off, int freeChips, int amps, int ampSlots) implements TooltipComponent {
    }

    static final class BarClient implements ClientTooltipComponent {
        private final Bar b;

        BarClient(Bar b) {
            this.b = b;
        }

        @Override
        public int getHeight() {
            return 12;
        }

        @Override
        public int getWidth(Font font) {
            return font.width(b.label()) + 4 + 54 + 4 + font.width(b.text());
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            g.drawString(font, b.label(), x, y + 1, 0xFF000000 | b.color(), true);
            int bx = x + font.width(b.label()) + 4, by = y + 2;
            g.fill(bx, by, bx + 54, by + 6, 0xFF101114);
            g.fill(bx + 1, by + 1, bx + 53, by + 5, 0xFF2A2C34);
            int fw = Math.round(52 * Math.max(0, Math.min(1, b.part())));
            if (fw > 0) {
                g.fill(bx + 1, by + 1, bx + 1 + fw, by + 5, 0xFF000000 | b.color());
                g.fill(bx + 1, by + 1, bx + 1 + fw, by + 2, 0x60FFFFFF);
            }
            g.drawString(font, b.text(), bx + 58, y + 1, 0xFF8A8C98, false);
        }
    }

    static final class RowClient implements ClientTooltipComponent {
        private final ChipRow r;

        RowClient(ChipRow r) {
            this.r = r;
        }

        private int slots() {
            return r.chips().size() + r.freeChips();
        }

        /** Written out: "+0/2 amp" next to four chip slots read like a wrong count of the slots. */
        private String amps() {
            return "Amplifiers " + r.amps() + "/" + r.ampSlots();
        }

        @Override
        public int getHeight() {
            return 15;
        }

        @Override
        public int getWidth(Font font) {
            return slots() * 14 + (r.ampSlots() > 0 ? 6 + font.width(amps()) : 0);
        }

        @Override
        public void renderImage(Font font, int x, int y, GuiGraphics g) {
            int cx = x;
            for (int i = 0; i < slots(); i++) {
                g.fill(cx, y, cx + 13, y + 13, 0xFF3A3C46);
                g.fill(cx + 1, y + 1, cx + 12, y + 12, 0xFF15161B);
                if (i < r.chips().size()) {
                    g.pose().pushPose();
                    g.pose().translate(cx + 0.5f, y + 0.5f, 0);
                    g.pose().scale(0.75f, 0.75f, 1);
                    g.renderItem(r.chips().get(i), 0, 0);
                    g.pose().popPose();
                    if (r.off().get(i)) {   // switched off in the Chip panel: dimmed with a red slash
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 200);
                        g.fill(cx + 1, y + 1, cx + 12, y + 12, 0x90000000);
                        for (int k = 0; k < 9; k++) g.fill(cx + 2 + k, y + 10 - k, cx + 3 + k, y + 11 - k, 0xFFE0443A);
                        g.pose().popPose();
                    }
                    int lv = r.levels().get(i);
                    if (lv > 0) {
                        g.pose().pushPose();
                        g.pose().translate(0, 0, 200);
                        String n = String.valueOf(lv);
                        g.drawString(font, n, cx + 13 - font.width(n), y + 6, 0xFFFFE6A0, true);
                        g.pose().popPose();
                    }
                }
                cx += 14;
            }
            if (r.ampSlots() > 0)
                g.drawString(font, amps(), cx + 6, y + 3, r.amps() > 0 ? 0xFFC77DFF : 0xFF6A6C78, false);
        }
    }

    // ------------------------------------------------------------------ building them

    static Bar bar(ItemStack s) {
        if (Mastery.tool(s)) {
            int lvl = Mastery.level(s);
            if (lvl <= 0 && Mastery.xp(s) <= 0) return null;
            int stars = Mastery.stars(s);
            int[] p = MasteryClient.xpProgress(s);
            String text = lvl >= Mastery.MAX ? "MAX" : p[0] + "/" + p[1] + (MasteryClient.farOnly(s) ? " off-world" : "");
            return new Bar("Lv" + lvl + (stars > 0 ? " ★" + stars : ""), p[1] <= 0 ? 1f : p[0] / (float) p[1], text, Mastery.COLORS[Math.max(1, lvl)]);
        }
        if (CombatMastery.gear(s) && CombatMastery.awake(s)) {
            int lvl = CombatMastery.level(s), next = CombatMastery.next(s), xp = CombatMastery.xp(s);
            int from = CombatMastery.XP[Math.max(0, Math.min(lvl, CombatMastery.XP.length) - 1)];
            if (lvl <= 0) from = 0;
            String text = next == 0 ? "MAX" : (xp - from) + "/" + (next - from);
            return new Bar((CombatMastery.weapon(s) ? "Weapon Lv" : "Armor Lv") + lvl, next == 0 ? 1f : (xp - from) / (float) Math.max(1, next - from),
                    text, Mastery.COLORS[Math.max(1, lvl)]);
        }
        return null;
    }

    static ChipRow row(ItemStack s) {
        if (Gear.of(s) == Gear.NONE) return null;
        List<ItemStack> chips = new ArrayList<>();
        List<Integer> lv = new ArrayList<>();
        List<Boolean> off = new ArrayList<>();
        for (ChipType t : ChipType.of(s)) {   // every implanted chip, the switched-off ones dimmed
            var item = CtcCore.CHIP_ITEMS.get(t);
            if (item == null) continue;
            boolean on = ChipType.has(s, t);
            chips.add(new ItemStack(item.get()));
            lv.add(t.leveled() ? (on ? Chips.level(s, t) : Chips.rawLevel(s, t)) : 0);
            off.add(!on);
        }
        int free = Math.max(0, Gear.slots(s) - chips.size());
        if (chips.isEmpty() && free == 0) return null;
        return new ChipRow(chips, lv, off, free, Chips.amps(s).size(), Gear.upgradeSlots(s));
    }

    // ------------------------------------------------------------------ events

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void factories(RegisterClientTooltipComponentFactoriesEvent event) {
            event.register(Bar.class, BarClient::new);
            event.register(ChipRow.class, RowClient::new);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Game {
        private static final int WIDTH = 230;

        /** 3.6.1: our long descriptions break into short lines instead of running over the whole screen. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void wrap(ItemTooltipEvent event) {
            String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).getNamespace();
            if (!ns.equals("ctccore") && !ns.equals("ctc")) return;
            var font = net.minecraft.client.Minecraft.getInstance().font;
            List<Component> lines = event.getToolTip();
            for (int i = 1; i < lines.size(); i++) {
                if (font.width(lines.get(i)) <= WIDTH) continue;
                List<Component> parts = new java.util.ArrayList<>();
                for (FormattedText t : font.getSplitter().splitLines(lines.get(i), WIDTH, net.minecraft.network.chat.Style.EMPTY)) {
                    var line = Component.empty();
                    t.visit((style, text) -> {
                        line.append(Component.literal(text).withStyle(style));
                        return java.util.Optional.empty();
                    }, net.minecraft.network.chat.Style.EMPTY);
                    parts.add(line);
                }
                lines.remove(i);
                lines.addAll(i, parts);
                i += parts.size() - 1;
            }
        }

        /** Compact: no attribute block (Shift shows it), and a hint at the bottom. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void lines(ItemTooltipEvent event) {
            ItemStack s = event.getItemStack();
            if (!gear(s) || event.getEntity() == null) return;
            List<Component> lines = event.getToolTip();
            if (detailed()) return;
            for (int i = 0; i < lines.size(); i++) {
                if (!(lines.get(i).getContents() instanceof TranslatableContents tc) || !tc.getKey().startsWith("item.modifiers.")) continue;
                int from = i > 0 && lines.get(i - 1).getString().isBlank() ? i - 1 : i, to = i + 1;
                while (to < lines.size() && attributeLine(lines.get(to))) to++;
                lines.subList(from, to).clear();
                i = from - 1;
            }
            lines.add(Component.translatable("ctccore.tip.shift").withStyle(ChatFormatting.DARK_GRAY));
        }

        /** The Mastery bar under the name, the chip row under that. */
        @SubscribeEvent
        public static void components(RenderTooltipEvent.GatherComponents event) {
            ItemStack s = event.getItemStack();
            if (!gear(s) || detailed()) return;
            List<Either<FormattedText, TooltipComponent>> el = event.getTooltipElements();
            int at = Math.min(1, el.size());
            Bar b = bar(s);
            if (b != null) el.add(at++, Either.right(b));
            ChipRow r = row(s);
            if (r != null) el.add(at, Either.right(r));
        }
    }

    private static boolean attributeLine(Component c) {
        if (attrKey(c)) return true;
        for (Component sib : c.getSiblings()) if (attrKey(sib)) return true;
        return false;
    }

    private static boolean attrKey(Component c) {
        return c.getContents() instanceof TranslatableContents tc && (tc.getKey().startsWith("attribute.modifier.") || tc.getKey().startsWith("neoforge.modifier")
                || tc.getKey().startsWith("neoforge.attribute"));
    }
}
