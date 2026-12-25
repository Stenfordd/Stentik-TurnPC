package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.ChipPanel;
import dev.stentik.ctccore.ChipToolMenu;
import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.Chips;
import dev.stentik.ctccore.Combos;
import dev.stentik.ctccore.CombatMastery;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.GatherEvents;
import dev.stentik.ctccore.Gear;
import dev.stentik.ctccore.Mastery;
import dev.stentik.ctccore.PlanetRelics;
import dev.stentik.ctccore.VoidsteelGear;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 2.6 Chip panel (key H), 2.7 with three tabs. Gear: one row per worn armor piece and per hand, every chip a small square
 * (green = on, red = off, click to switch) and a settings line under tools. Mastery: the Tool Mastery tree of the tool in
 * the main hand. Codex: every chip, where it comes from, what it does in each kind of gear, and what two chips do together.
 * It only draws; the server does every change (ChipPanel.Action).
 */
public class ChipPanelScreen extends Screen {
    private static final int W = 320, ROW = 24, SET = 16, MAIN = 4;
    private static final String[] SLOT_NAMES = { "Head", "Chest", "Legs", "Feet", "Main hand", "Off hand" };
    private static final String[] TABS = { "gear", "worn", "mastery", "armory", "codex" };
    private static int tab;
    private static ChipType pickA, pickB;
    private static int codexLvl = 1;
    private int scroll;

    private record Hit(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean in(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();

    private final Screen parent;

    public ChipPanelScreen() {
        this(null);
    }

    /** 2.7: opened from the inventory, closing it goes back there. */
    public ChipPanelScreen(Screen parent) {
        super(Component.translatable("ctccore.panel.title"));
        this.parent = parent;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void send(int slot, int action, int arg) {
        PacketDistributor.sendToServer(new ChipPanel.Action(slot, action, arg));
    }

    private boolean hasSettings(ItemStack s) {
        if (ChipPanel.wideDig(s)) return true;   // 2.9.1: also the Steel axe (a weapon) gets its 1x2 switch
        return Gear.of(s) == Gear.TOOL && (ChipPanel.gatherSwitch(s) || ChipType.implanted(s, ChipType.QUARRY)
                || ChipType.implanted(s, ChipType.MALEDICTUS) || ChipType.implanted(s, ChipType.VOID) || VoidsteelGear.builtin(s, ChipType.QUARRY));
    }

    // ================================================================== frame and tabs

    private int mouseX, mouseY;

    private int frame(GuiGraphics g, int h) {
        h = Math.min(h, height - 8);
        int left = (width - W) / 2, top = Math.max(4, (height - h) / 2);
        CtcUi.panel(g, left - 6, top - 6, W + 12, h + 12);   // 2.8 steampunk frame
        CtcUi.inset(g, left, top + 1, W, 18);
        int x = left + 4;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            Component label = Component.translatable("ctccore.panel.tab." + TABS[i]);
            int w = font.width(label) + 12;
            boolean on = tab == i;
            CtcUi.tab(g, x, top + 3, w, 15, on);
            g.drawString(font, label, x + 6, top + 7, on ? 0xFF3A2408 : 0xFFD0D4E0, !on);
            hits.add(new Hit(x, top + 4, w, 13, () -> { tab = t; scroll = 0; }, List.of(label)));
            x += w + 3;
        }
        g.drawString(font, title, left + W - 6 - font.width(title), top + 7, 0xFFC9A860, false);
        return top;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        mouseX = mx;
        mouseY = my;
        hits.clear();
        if (minecraft.player == null) return;
        switch (tab) {
            case 1 -> worn(g);
            case 2 -> mastery(g);
            case 3 -> armory(g);
            case 4 -> codex(g);
            default -> gear(g);
        }
        for (Hit hit : hits) {
            if (hit.in(mx, my) && !hit.tip().isEmpty()) {
                g.renderComponentTooltip(font, hit.tip(), mx, my);
                break;
            }
        }
    }

    // ================================================================== Gear tab (2.6 panel)

    private void gear(GuiGraphics g) {
        var p = minecraft.player;
        List<Integer> rows = new ArrayList<>();
        int h = 36;
        for (int i = 0; i < ChipPanel.SLOTS.length; i++) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            if (s.isEmpty() || ChipType.of(s).isEmpty() && !hasSettings(s)) continue;
            rows.add(i);
            h += ROW + (hasSettings(s) ? SET : 0);
        }
        if (rows.isEmpty()) h += 20;
        h += 18;   // 2.9: the brass screens switch
        int top = frame(g, h), left = (width - W) / 2;
        boolean steam = ClientPrefs.steamUi();
        button(g, left + 4, top + h - 30, Component.translatable(steam ? "ctccore.panel.steam_on" : "ctccore.panel.steam_off"),
                steam ? 0xFF3FB950 : 0xFFD0402F, () -> ClientPrefs.set("steam_ui", !ClientPrefs.steamUi()),
                Component.translatable("ctccore.panel.steam_tip"),
                Component.translatable(SteamScreens.wearing() ? "ctccore.panel.steam_ok" : "ctccore.panel.steam_need").withStyle(ChatFormatting.GRAY));
        boolean moves = PlayerPoses.on();   // 3.3
        Component label = Component.translatable(moves ? "ctccore.panel.anims_on" : "ctccore.panel.anims_off");
        button(g, left + W - 12 - font.width(label), top + h - 30, label, moves ? 0xFF3FB950 : 0xFFD0402F, () -> ClientPrefs.set("combat_anims", !PlayerPoses.on()),
                Component.translatable("ctccore.panel.anims_tip"));
        g.drawCenteredString(font, Component.translatable("ctccore.panel.hint"), width / 2, top + h - 11, 0xFF707080);
        if (rows.isEmpty()) g.drawCenteredString(font, Component.translatable("ctccore.panel.empty"), width / 2, top + 30, 0xFFA0A0A0);
        int y = top + 24;
        for (int i : rows) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            card(g, left + 2, y - 1, W - 4, ROW - 1);
            CtcUi.socket(g, left + 4, y + 1, 20, 0);
            g.renderItem(s, left + 6, y + 3);
            g.drawString(font, SLOT_NAMES[i], left + 26, y + 2, 0xFF9090A0, false);
            String name = s.getHoverName().getString();
            if (font.width(name) > 70) name = font.plainSubstrByWidth(name, 66) + "..";
            int lvl0 = Mastery.level(s);
            g.drawString(font, name, left + 26, y + 12, lvl0 > 0 ? 0xFF000000 | Mastery.COLORS[lvl0] : 0xFFFFFFFF, false);
            int x = left + 100;
            for (ChipType t : ChipType.of(s)) {
                boolean on = !ChipType.disabled(s, t);
                final int slot = i, ord = t.ordinal();
                CtcUi.socket(g, x, y + 1, 20, on ? 0xFF3FB950 : 0xFFD0402F);
                g.renderItem(new ItemStack(CtcCore.CHIP_ITEMS.get(t).get()), x + 2, y + 3);
                int lvl = Chips.rawLevel(s, t) + Mastery.focusBonus(s, t);
                if (t == ChipType.QUARRY) lvl = Math.min(lvl, t.maxLevel());
                if (t.leveled() && lvl > 0) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    g.drawString(font, Chips.ROMAN[lvl], x + 20 - font.width(Chips.ROMAN[lvl]), y + 13,
                            Mastery.focusBonus(s, t) > 0 ? 0xFF6FE3FF : 0xFFFFFFFF, true);
                    g.pose().popPose();
                }
                if (!on) g.fill(x + 3, y + 4, x + 17, y + 18, 0x70000000);
                hits.add(new Hit(x, y + 1, 20, 20, () -> send(slot, ChipPanel.TOGGLE_CHIP, ord), List.of(
                        Component.translatable("item.ctccore." + t.id + "_chip").withStyle(s2 -> s2.withColor(t.color)),
                        Component.translatable(on ? "ctccore.panel.on" : "ctccore.panel.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED),
                        Component.translatable("ctccore.panel.click").withStyle(ChatFormatting.DARK_GRAY))));
                x += 22;
            }
            y += ROW;
            if (hasSettings(s)) y = settings(g, s, i, left + 26, y);
        }
    }

    // ================================================================== 3.5 Worn tab: the relic and the two gadgets in Curios

    private void worn(GuiGraphics g) {
        var p = minecraft.player;
        ItemStack relic = PlanetRelics.worn(p, 0);
        List<Integer> effects = PlanetRelics.effects(relic);
        int lines = effects.isEmpty() ? 1 : (effects.size() + 2) / 3, h = 24 + 44 + lines * 17 + 2 * 46 + 16;
        int top = frame(g, h), left = (width - W) / 2, y = top + 24;
        card(g, left + 2, y - 1, W - 4, 38 + lines * 17);
        g.drawString(font, Component.translatable("ctccore.panel.worn.relic"), left + 8, y + 2, 0xFF9090A0, false);
        CtcUi.socket(g, left + 6, y + 13, 20, relic.isEmpty() ? 0 : 0xFFC77DFF);
        if (relic.isEmpty()) g.drawString(font, Component.translatable("ctccore.panel.worn.no_relic"), left + 32, y + 19, 0xFF707080, false);
        else {
            g.renderItem(relic, left + 8, y + 15);
            itemTip(relic, left + 6, y + 13);
            g.drawString(font, relic.getHoverName(), left + 32, y + 19, 0xFFE0C8FF, false);
        }
        int x = left + 8, yy = y + 36, off = PlanetRelics.off(relic), n = 0;
        for (int e : effects) {
            boolean on = (off & 1 << e) == 0;
            String id = (String) PlanetRelics.EFFECTS[e][1];
            x = button(g, x, yy, Component.translatable("ctccore.relic.effect." + id).append(on ? " ON" : " OFF"), on ? 0xFF3FB950 : 0xFFD0402F, () -> send(0, ChipPanel.WORN, e),
                    Component.translatable("ctccore.relic.effect." + id + ".tip"), Component.translatable("ctccore.panel.click").withStyle(ChatFormatting.DARK_GRAY));
            if (++n % 3 == 0) {
                x = left + 8;
                yy += 17;
            }
        }
        y += 40 + lines * 17;
        for (int i = 1; i <= 2; i++) {
            ItemStack s = PlanetRelics.worn(p, i);
            card(g, left + 2, y - 1, W - 4, 44);
            g.drawString(font, Component.translatable("ctccore.panel.worn.gadget", i), left + 8, y + 2, 0xFF9090A0, false);
            CtcUi.socket(g, left + 6, y + 13, 20, s.isEmpty() ? 0 : 0xFF7FB2FF);
            if (s.isEmpty()) g.drawString(font, Component.translatable("ctccore.panel.worn.no_gadget"), left + 32, y + 19, 0xFF707080, false);
            else {
                g.renderItem(s, left + 8, y + 15);
                g.renderItemDecorations(font, s, left + 8, y + 15);   // also how far it has charged
                itemTip(s, left + 6, y + 13);
                g.drawString(font, s.getHoverName(), left + 32, y + 19, 0xFFD8E8FF, false);
                boolean on = PlanetRelics.off(s) == 0;
                final int slot = i;
                Component label = Component.literal(on ? "ON" : "OFF");
                button(g, left + W - 18 - font.width(label), y + 15, label, on ? 0xFF3FB950 : 0xFFD0402F, () -> send(slot, ChipPanel.WORN, 0),
                        Component.translatable("ctccore.panel.worn.gadget_tip"), Component.translatable("ctccore.panel.click").withStyle(ChatFormatting.DARK_GRAY));
            }
            y += 46;
        }
        g.drawCenteredString(font, Component.translatable("ctccore.panel.worn.hint"), width / 2, y + 2, 0xFF707080);
    }

    private void itemTip(ItemStack s, int x, int y) {
        hits.add(new Hit(x, y, 20, 20, () -> {}, getTooltipFromItem(minecraft, s)));
    }

    /** One line of small buttons under a tool. */
    private int settings(GuiGraphics g, ItemStack s, int slot, int x, int y) {
        if (ChipPanel.gatherSwitch(s)) {
            boolean off = GatherEvents.off(s);
            Component label = VoidsteelGear.hasBuiltins(s) ? Component.translatable("ctccore.panel.mode")
                    : Component.translatable(off ? "ctccore.panel.gather_btn_off" : "ctccore.panel.gather_btn_on");
            x = button(g, x, y, label, off ? 0xFFD0402F : 0xFF3FB950, () -> send(slot, ChipPanel.GATHERING, 0),
                    Component.translatable("ctccore.panel.gather_tip"));
        }
        if (ChipPanel.wideDig(s)) {   // 2.9.1: the Steel / Tungsten wide digging on its own
            boolean off = Boolean.TRUE.equals(s.get(CtcCore.WIDE_OFF.get()));
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            String what = id.equals("tungsten_pickaxe") ? "3 deep" : "1x2";
            x = button(g, x, y, Component.literal(what + (off ? " OFF" : " ON")), off ? 0xFFD0402F : 0xFF3FB950, () -> send(slot, ChipPanel.WIDE, 0),
                    Component.translatable("ctccore.panel.wide_tip"));
        }
        int q = Chips.rawLevel(s, ChipType.QUARRY);
        if (q > 0) {
            Integer pick = s.get(CtcCore.QUARRY_SIZE.get());
            int sel = pick == null ? q : Math.min(q, pick);
            for (int r = 1; r <= 3; r++) {
                final int size = r;
                int w = 2 * r + 1;
                boolean can = r <= q;
                int col = !can ? 0xFF404048 : r == sel ? 0xFFE0A030 : 0xFF707080;
                x = button(g, x, y, Component.literal(w + "x" + w), col, can ? () -> send(slot, ChipPanel.QUARRY_SIZE, size) : null,
                        Component.translatable(can ? "ctccore.panel.quarry_tip" : "ctccore.panel.quarry_locked", Chips.ROMAN[r]));
            }
        }
        if (q > 0 || VoidsteelGear.builtin(s, ChipType.QUARRY)) {   // 2.7: natural ground only, or everything
            boolean all = Mastery.flag(s, "quarry_all");
            x = button(g, x, y, Component.translatable(all ? "ctccore.panel.qall_on" : "ctccore.panel.qall_off"), all ? 0xFFE0A030 : 0xFF3FB950,
                    () -> send(slot, ChipPanel.FLAG, 1), Component.translatable("ctccore.panel.qall_tip"));
        }
        if (ChipType.implanted(s, ChipType.MALEDICTUS)) {
            boolean on = Boolean.TRUE.equals(s.get(CtcCore.SILK_MODE.get()));
            x = button(g, x, y, Component.translatable(on ? "ctccore.panel.silk_on" : "ctccore.panel.silk_off"), on ? 0xFF3FB950 : 0xFFD0402F,
                    () -> send(slot, ChipPanel.SILK, 0), Component.translatable("ctccore.panel.silk_tip"));
        }
        if (ChipType.has(s, ChipType.VOID) && slot == MAIN) {
            x = button(g, x, y, Component.translatable("ctccore.panel.void"), 0xFF9A5CFF, () -> {
                onClose();
                PacketDistributor.sendToServer(ChipToolMenu.Open.INSTANCE);
            }, Component.translatable("ctccore.panel.void_tip"));
        }
        return y + SET;
    }

    /** 2.8.2: flat buttons like the Mastery pills; col is the state colour (border and a dark tint of it). */
    private int button(GuiGraphics g, int x, int y, Component label, int col, Runnable click, Component... tip) {
        int w = font.width(label) + 10;
        boolean hover = click != null && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 14;
        boolean dead = click == null && (col & 0xFFFFFF) != 0x3FB950 && (col & 0xFFFFFF) != 0xE8C860;
        int border = dead ? 0xFF33343C : 0xFF000000 | col;
        int r = (col >> 16) & 255, gg = (col >> 8) & 255, b = col & 255;
        int fill = dead ? 0xFF18191E : 0xFF000000 | (r * 30 / 100 + 10) << 16 | (gg * 30 / 100 + 10) << 8 | (b * 30 / 100 + 12);
        g.fill(x, y, x + w, y + 14, border);
        g.fill(x + 1, y + 1, x + w - 1, y + 13, hover ? brighten(fill) : fill);
        g.drawString(font, label, x + 5, y + 3, dead ? 0xFF5C5E68 : 0xFFF2F0E6, false);
        hits.add(new Hit(x, y, w, 14, click == null ? () -> {} : click, List.of(tip)));
        return x + w + 3;
    }

    /** 2.8.2: a quiet card behind a row instead of a brass frame. */
    private static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0x38000000);
        g.fill(x, y + h - 1, x + w, y + h, 0x22FFFFFF);
    }

    // ================================================================== Mastery tab

    // 2.8.2: flat "pills" instead of a brass frame around every perk, coloured by state
    private static final int P_MAX = 0, P_PART = 1, P_BUY = 2, P_OPEN = 3, P_LOCKED = 4;
    private static final int[][] PILL = {   // fill, border, text
            { 0xFF5A4214, 0xFFE8C860, 0xFFFFE6A0 }, { 0xFF3A3018, 0xFFB08A3A, 0xFFE8D8A8 }, { 0xFF1C3A22, 0xFF7FE07F, 0xFFFFFFFF },
            { 0xFF2A2C34, 0xFF5A5E6C, 0xFFC8CAD4 }, { 0xFF18191E, 0xFF33343C, 0xFF5C5E68 } };

    private int pill(GuiGraphics g, int x, int y, String text, int rank, int max, int state, Runnable click, List<Component> tip) {
        int pips = max > 1 ? max * 5 + 2 : max == 1 ? 6 : 0;
        int w = font.width(text) + 10 + pips, h = 14;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int[] c = PILL[state];
        g.fill(x, y, x + w, y + h, c[1]);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, hover && click != null ? brighten(c[0]) : c[0]);
        g.drawString(font, text, x + 5, y + 3, c[2], false);
        int px = x + 6 + font.width(text) + 1;
        for (int i = 0; i < max && max > 0; i++) {   // pips: filled = ranks bought
            int col = i < rank ? 0xFFE8C860 : state == P_LOCKED ? 0xFF33343C : 0xFF55586A;
            g.fill(px + i * 5, y + 5, px + i * 5 + 3, y + 9, col);
        }
        hits.add(new Hit(x, y, w, h, click == null ? () -> {} : click, tip));
        return x + w + 4;
    }

    private static int brighten(int c) {
        int r = Math.min(255, ((c >> 16) & 255) + 28), gg = Math.min(255, ((c >> 8) & 255) + 28), b = Math.min(255, (c & 255) + 28);
        return 0xFF000000 | r << 16 | gg << 8 | b;
    }

    private void divider(GuiGraphics g, int left, int y) {
        g.fill(left + 6, y, left + W - 6, y + 1, 0x30FFFFFF);
    }

    private void mastery(GuiGraphics g) {
        ItemStack s = minecraft.player.getMainHandItem();
        int top = frame(g, 270), left = (width - W) / 2;
        if (!Mastery.tool(s)) {
            g.drawCenteredString(font, Component.translatable("ctccore.mastery.hold"), width / 2, top + 40, 0xFFA0A0A0);
            return;
        }
        int lvl = Mastery.level(s), pts = Mastery.points(s);
        int y = top + 26;
        // --- header: tool, level, points
        g.renderItem(s, left + 8, y);
        g.drawString(font, s.getHoverName(), left + 30, y, 0xFF000000 | Mastery.COLORS[Math.max(1, lvl)], true);
        int stars = Mastery.stars(s);
        g.drawString(font, Component.translatable("ctccore.mastery.level", lvl).append(stars > 0 ? "  ★" + stars : ""), left + 30, y + 10, 0xFFE8C860, false);
        String pt = pts == 1 ? "1 point" : pts + " points";
        int pw = font.width(pt) + 12, ptx = left + W - 8 - pw;
        g.fill(ptx, y, ptx + pw, y + 14, pts > 0 ? 0xFF7FE07F : 0xFF3A3C46);
        g.fill(ptx + 1, y + 1, ptx + pw - 1, y + 13, pts > 0 ? 0xFF1C3A22 : 0xFF22242C);
        g.drawString(font, pt, ptx + 6, y + 3, pts > 0 ? 0xFFB8FFB8 : 0xFF8A8C98, false);
        // --- XP: the same numbers as the tooltip (MasteryClient.xpLine)
        y += 24;
        int[] xpv = MasteryClient.xpProgress(s);
        float part = xpv[1] <= 0 ? 1f : xpv[0] / (float) xpv[1];
        CtcUi.bar(g, left + 8, y, W - 16, 8, part, lvl >= 5 ? 0xFFB07CFF : 0xFF7FE07F);
        Component xl = MasteryClient.xpLine(s);
        g.drawString(font, xl, left + 8, y + 11, 0xFFB8BAC6, false);
        hits.add(new Hit(left + 8, y, W - 16, 20, () -> {}, List.of(xl, Component.translatable("ctccore.mastery.xp_rule").withStyle(ChatFormatting.GRAY))));
        y += 24;
        // --- level 3 / level 5 unlocks
        boolean fs = lvl >= Mastery.FAIL_SAFE, fo = lvl >= Mastery.FOCUS;
        int x = pill(g, left + 8, y, "Fail-Safe", 0, 0, fs ? P_MAX : P_LOCKED, null,
                List.of(Component.translatable("ctccore.mastery.fail_safe").withStyle(ChatFormatting.GOLD), Component.translatable("ctccore.mastery.fail_safe_tip").withStyle(ChatFormatting.GRAY)));
        g.drawString(font, "Chip Focus", x + 4, y + 3, fo ? 0xFFC8CAD4 : 0xFF5C5E68, false);
        x += font.width("Chip Focus") + 10;
        ChipType focus = Mastery.focus(s);
        boolean any = false;
        for (ChipType t : ChipType.of(s)) {
            if (!t.leveled()) continue;
            any = true;
            boolean sel = t == focus;
            final int ord = t.ordinal();
            CtcUi.socket(g, x - 1, y - 3, 20, sel ? 0xFF6FE3FF : 0);
            g.renderItem(new ItemStack(CtcCore.CHIP_ITEMS.get(t).get()), x + 1, y - 1);
            if (!fo) g.fill(x + 2, y, x + 16, y + 14, 0x90000000);
            hits.add(new Hit(x, y - 2, 18, 18, fo ? () -> send(MAIN, ChipPanel.FOCUS, sel ? -1 : ord) : () -> {}, List.of(
                    Component.translatable("item.ctccore." + t.id + "_chip").withStyle(st -> st.withColor(t.color)),
                    Component.translatable(fo ? "ctccore.mastery.focus_tip" : "ctccore.mastery.needs", Mastery.FOCUS).withStyle(ChatFormatting.GRAY))));
            x += 20;
        }
        if (!any) g.drawString(font, Component.translatable("ctccore.mastery.focus_empty"), x, y + 3, 0xFF5C5E68, false);
        y += 22;
        divider(g, left, y - 4);
        // --- the tree: a level label and its perks, no frames
        int[] rows = { 1, 3, 5, 7, 8, 10 };
        for (int need : rows) {
            boolean open = lvl >= need;
            g.drawString(font, "Lv" + need, left + 10, y + 3, open ? 0xFFE8C860 : 0xFF4A4C56, false);
            x = left + 36;
            for (Mastery.Perk perk : Mastery.Perk.values()) {
                if (perk.unlock != need) continue;
                int r = Mastery.rank(s, perk);
                boolean taken = false;
                if (perk.group != null) for (Mastery.Perk o : Mastery.Perk.values())
                    if (o != perk && perk.group.equals(o.group) && Mastery.rank(s, o) > 0) taken = true;
                boolean can = open && r < perk.max && pts > 0 && !taken;
                int state = !open || taken && r == 0 ? P_LOCKED : r >= perk.max ? P_MAX : can ? P_BUY : r > 0 ? P_PART : P_OPEN;
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable("ctccore.perk." + perk.id).withStyle(ChatFormatting.GOLD));
                tip.add(Component.translatable("ctccore.perk." + perk.id + ".desc").withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("ctccore.mastery.rank", r, perk.max).withStyle(ChatFormatting.DARK_GRAY));
                if (perk.group != null) tip.add(Component.translatable("ctccore.mastery.choice").withStyle(ChatFormatting.DARK_AQUA));
                if (perk == Mastery.Perk.PICKOBULUS || perk == Mastery.Perk.EXCAVATOR)
                    tip.add(Component.translatable("ctccore.mastery.ability_key", MasteryClient.KEY.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_AQUA));
                tip.add(Component.translatable(!open ? "ctccore.mastery.needs" : can ? "ctccore.mastery.buy" : "ctccore.mastery.no_points_tip", need)
                        .withStyle(can ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
                final int ord = perk.ordinal();
                x = pill(g, x, y, Component.translatable("ctccore.perk." + perk.id).getString(), r, perk.max, state,
                        can ? () -> send(MAIN, ChipPanel.PERK, ord) : null, tip);
            }
            y += 18;
        }
        divider(g, left, y);
        y += 5;
        // --- Prospector: tier, progress and which nuggets
        if (Mastery.rank(s, Mastery.Perk.PROSPECTOR) > 0) {
            int t = Mastery.prospectorTier(s), n = s.getOrDefault(CtcCore.PROSPECTOR_NUGGETS.get(), 0);
            g.drawString(font, "Prospector " + Mastery.ROMAN[t], left + 10, y + 4, 0xFFFFC94A, false);
            int bx0 = left + 10 + font.width("Prospector IX") + 6;
            float pp = t >= 9 ? 1f : (n - Mastery.PROSPECTOR_TIERS[t]) / (float) (Mastery.PROSPECTOR_TIERS[t + 1] - Mastery.PROSPECTOR_TIERS[t]);
            CtcUi.bar(g, bx0, y + 4, 70, 8, pp, 0xFFFFC94A);
            hits.add(new Hit(bx0, y + 2, 70, 12, () -> {}, List.of(
                    Component.literal("Prospector Tier " + Mastery.ROMAN[t] + ": " + Mastery.prospectorPerk(t)).withStyle(ChatFormatting.GOLD),
                    Component.literal(t >= 9 ? n + " nuggets found" : n + " / " + Mastery.PROSPECTOR_TIERS[t + 1] + " nuggets to Tier " + Mastery.ROMAN[t + 1]
                            + ": " + Mastery.prospectorPerk(t + 1)).withStyle(ChatFormatting.GRAY))));
            x = bx0 + 78;
            Mastery.ProspectOre choice = Mastery.prospectChoice(s);
            var here = java.util.Arrays.asList(Mastery.prospectOres(minecraft.player.level()));
            // Auto, then the five ores
            for (int i = -1; i < Mastery.ProspectOre.values().length; i++) {
                Mastery.ProspectOre o = i < 0 ? null : Mastery.ProspectOre.values()[i];
                boolean sel = o == choice;
                final int arg = i;
                CtcUi.socket(g, x - 1, y - 1, 18, sel ? 0xFFFFC94A : 0);
                if (o == null) g.drawString(font, "A", x + 5, y + 4, sel ? 0xFFFFE6A0 : 0xFFA0A2AE, false);
                else {
                    g.renderItem(new ItemStack(o.nuggetItem()), x, y);
                    if (!here.contains(o)) g.fill(x + 1, y + 1, x + 15, y + 15, 0x90000000);
                }
                hits.add(new Hit(x, y, 16, 16, () -> send(MAIN, ChipPanel.PROSPECT, arg), List.of(
                        o == null ? Component.translatable("ctccore.prospect.auto").withStyle(ChatFormatting.GOLD)
                                : Component.translatable("ctccore.prospect.ore." + o.id).withStyle(st -> st.withColor(o.color)),
                        Component.translatable(o == null ? "ctccore.prospect.auto_tip" : here.contains(o) ? "ctccore.prospect.here" : "ctccore.prospect.not_here")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("ctccore.prospect.where").withStyle(ChatFormatting.DARK_GRAY))));
                x += 19;
            }
            y += 20;
        }
        // --- Overflow (after level 5) and the rest
        boolean ov = lvl >= Mastery.FOCUS;
        int sh = Mastery.shards(s);
        g.drawString(font, "★ " + sh, left + 10, y + 3, ov ? 0xFFC77DFF : 0xFF4A4C56, false);
        hits.add(new Hit(left + 8, y, font.width("★ " + sh) + 4, 14, () -> {}, List.of(
                Component.translatable("ctccore.overflow.title").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("ctccore.overflow.shards", sh).withStyle(ChatFormatting.GRAY),
                Component.translatable("ctccore.overflow.how").withStyle(ChatFormatting.GRAY))));
        x = left + 18 + font.width("★ " + sh) + 6;
        for (Mastery.Overflow o : Mastery.Overflow.values()) {
            int r = Mastery.overRank(s, o), cost = Mastery.overCost(r);
            boolean maxed = o == Mastery.Overflow.DURABILITY && r >= 50 || o == Mastery.Overflow.FORTUNE && r >= Mastery.FORTUNE_MAX;
            boolean can = ov && !maxed && sh >= cost;
            final int ord = o.ordinal();
            x = pill(g, x, y, Component.translatable("ctccore.overflow." + o.id).getString() + " " + r, 0, 0, !ov ? P_LOCKED : maxed ? P_MAX : can ? P_BUY : P_OPEN,
                    can ? () -> send(MAIN, ChipPanel.OVERFLOW, ord) : null, List.of(
                    Component.translatable("ctccore.overflow." + o.id).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("ctccore.overflow." + o.id + ".desc").withStyle(ChatFormatting.GRAY),
                    Component.translatable("ctccore.mastery.rank_inf", r).withStyle(ChatFormatting.DARK_GRAY),
                    Component.translatable(!ov ? "ctccore.mastery.needs" : maxed ? "ctccore.overflow.max" : "ctccore.overflow.cost", !ov ? Mastery.FOCUS : cost)
                            .withStyle(can ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY)));
        }
        y += 20;
        x = left + 8;
        if (Mastery.perk(s, Mastery.Perk.HEAT_SHIELD) > 0) {
            boolean off = Mastery.flag(s, "heat_off");
            x = button(g, x, y, Component.translatable(off ? "ctccore.panel.heat_off" : "ctccore.panel.heat_on"), off ? 0xFFD0402F : 0xFF3FB950,
                    () -> send(MAIN, ChipPanel.FLAG, 0), Component.translatable("ctccore.panel.heat_tip"));
        }
        if (Mastery.spent(s) > 0)
            button(g, x, y, Component.translatable("ctccore.mastery.respec"), 0xFFB05050, () -> send(MAIN, ChipPanel.RESPEC, 0),
                    Component.translatable("ctccore.mastery.respec_tip"));
    }

    // ================================================================== 2.8 Armory tab: Weapon and Armor Mastery

    private static final int[] ARMORY_SLOTS = { MAIN, 0, 1, 2, 3 };

    private void armory(GuiGraphics g) {
        var p = minecraft.player;
        int rowH = 40, h = 30 + ARMORY_SLOTS.length * rowH + 14;
        int top = frame(g, h), left = (width - W) / 2;
        int y = top + 22;
        for (int i : ARMORY_SLOTS) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            boolean weaponRow = i == MAIN;
            card(g, left + 2, y, W - 4, rowH - 2);
            g.drawString(font, SLOT_NAMES[i], left + 8, y + 3, 0xFF707080, false);
            if (s.isEmpty() || !CombatMastery.gear(s) || weaponRow && !CombatMastery.weapon(s)) {
                g.drawString(font, Component.translatable(weaponRow ? "ctccore.armory.no_weapon" : "ctccore.armory.no_armor"), left + 60, y + 14, 0xFF606068, false);
                y += rowH;
                continue;
            }
            int lvl = CombatMastery.level(s);
            CtcUi.socket(g, left + 8, y + 14, 20, 0);
            g.renderItem(s, left + 10, y + 16);
            String name = s.getHoverName().getString();
            if (font.width(name) > 110) name = font.plainSubstrByWidth(name, 106) + "..";
            g.drawString(font, name, left + 30, y + 14, lvl > 0 ? 0xFF000000 | Mastery.COLORS[lvl] : 0xFFFFFFFF, false);
            final int slot = i;
            if (!CombatMastery.awake(s)) {
                int[] t = CombatMastery.trial(s);
                if (t == null) {
                    button(g, left + 30, y + 24, Component.translatable("ctccore.armory.awaken"), 0xFFE8C860, () -> send(slot, ChipPanel.AWAKEN, 0),
                            Component.translatable("ctccore.armory.awaken").withStyle(ChatFormatting.GOLD),
                            Component.translatable("ctccore.armory.awaken_tip", CombatMastery.TRIAL, CombatMastery.TRIAL, CombatMastery.TRIAL).withStyle(ChatFormatting.GRAY));
                } else {
                    String[] kinds = { "Zombies", "Skeletons", "Spiders" };
                    int x = left + 30;
                    for (int k = 0; k < 3; k++) {
                        boolean done = t[k] >= CombatMastery.TRIAL;
                        String txt = kinds[k] + " " + t[k] + "/" + CombatMastery.TRIAL;
                        g.drawString(font, txt, x, y + 27, done ? 0xFF7FE07F : 0xFFC0C0D0, false);
                        x += font.width(txt) + 10;
                    }
                    hits.add(new Hit(left + 30, y + 25, x - left - 30, 10, () -> {}, List.of(
                            Component.translatable("ctccore.armory.trial").withStyle(ChatFormatting.GOLD),
                            Component.translatable("ctccore.armory.trial_tip").withStyle(ChatFormatting.GRAY))));
                }
                y += rowH;
                continue;
            }
            // level, XP bar, and the ten perk badges
            g.drawString(font, Component.translatable("ctccore.mastery.level", lvl), left + 150, y + 3, 0xFFE8C860, false);
            int xp = CombatMastery.xp(s), next = CombatMastery.next(s);
            int from = CombatMastery.XP[lvl - 1];
            int bx = left + 190, bw = W - 200;
            float part = next == 0 ? 1f : (xp - from) / (float) Math.max(1, next - from);
            CtcUi.bar(g, bx, y + 3, bw, 8, part, next == 0 ? 0xFFB07CFF : 0xFF7FE07F);
            hits.add(new Hit(bx, y + 3, bw, 8, () -> {}, List.of(next == 0
                    ? Component.translatable("ctccore.armory.max").withStyle(ChatFormatting.LIGHT_PURPLE)
                    : Component.translatable("ctccore.mastery.tip_xp", xp, next),
                    Component.translatable("ctccore.armory.source." + (CombatMastery.source(s) < 0 ? "max" : CombatMastery.source(s))).withStyle(ChatFormatting.AQUA),
                    Component.translatable("ctccore.armory.xp_rule").withStyle(ChatFormatting.GRAY),
                    Component.translatable("ctccore.armory.xp_rule2").withStyle(ChatFormatting.GRAY))));
            String pre = CombatMastery.weapon(s) ? "ctccore.wperk." : "ctccore.aperk.";
            int x = left + 150;
            for (int l = 1; l <= CombatMastery.MAX; l++) {
                boolean have = lvl >= l, soon = l > 4;   // 5-10: Sky arenas
                int col = have ? 0xFF3FB950 : soon ? 0xFF3A3248 : 0xFF505058;
                CtcUi.socket(g, x, y + 15, 16, have ? 0xFF3FB950 : soon ? 0xFF5A4A78 : 0);
                if (have) g.fill(x + 3, y + 18, x + 13, y + 28, 0x603FB950);
                String n = String.valueOf(l);
                g.drawString(font, n, x + 8 - font.width(n) / 2, y + 20, have ? 0xFFFFFFFF : soon ? 0xFF6A5A80 : 0xFF808090, false);
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable("ctccore.mastery.row", l).withStyle(ChatFormatting.GOLD));
                tip.add(Component.translatable(pre + l).withStyle(ChatFormatting.GRAY));
                boolean pick = have && l == CombatMastery.FOCUS;
                if (pick) {
                    ChipType f = CombatMastery.focus(s);
                    tip.add(f == null ? Component.translatable("ctccore.armory.focus_pick").withStyle(ChatFormatting.AQUA)
                            : Component.translatable("ctccore.armory.focus_now", Component.translatable("item.ctccore." + f.id + "_chip")).withStyle(ChatFormatting.AQUA));
                    if (f == null) g.renderOutline(x + 1, y + 16, 14, 14, 0xFF6FE3FF);
                }
                if (soon && !have) tip.add(Component.translatable("ctccore.armory.source." + (l <= 6 ? 1 : l <= 8 ? 2 : 3)).withStyle(ChatFormatting.LIGHT_PURPLE));
                hits.add(new Hit(x, y + 16, 15, 15, pick ? () -> send(slot, ChipPanel.GEAR_FOCUS, 0) : () -> {}, tip));
                x += 16;
            }
            y += rowH;
        }
        g.drawCenteredString(font, Component.translatable("ctccore.armory.hint"), width / 2, top + h - 11, 0xFF707080);
    }

    // ================================================================== Codex tab

    private static final List<ChipType> CODEX = new ArrayList<>();

    static {
        for (ChipType t : ChipType.values()) if (t != ChipType.LUMBER && t != ChipType.VEIN && t != ChipType.HARVEST) CODEX.add(t);
    }

    private void codex(GuiGraphics g) {
        int h = Math.min(260, height - 8);
        int top = frame(g, h), left = (width - W) / 2;
        int perRow = 13, x0 = left + (W - perRow * 22) / 2 + 2, y0 = top + 22;
        for (int i = 0; i < CODEX.size(); i++) {
            ChipType t = CODEX.get(i);
            int x = x0 + (i % perRow) * 22, y = y0 + (i / perRow) * 22;
            boolean sel = t == pickA || t == pickB;
            // 2.7.1: with one chip picked, the chips it has a combo with light up
            boolean combo = pickA != null && pickB == null && t != pickA && Combos.find(pickA, t) != null;
            CtcUi.socket(g, x, y, 20, sel ? 0xFFE8C860 : combo ? 0xFF3FD6B0 : 0);
            g.renderItem(new ItemStack(CtcCore.CHIP_ITEMS.get(t).get()), x + 2, y + 2);
            if (pickA != null && pickB == null && t != pickA && !combo) g.fill(x + 3, y + 3, x + 17, y + 17, 0x80000000);   // no combo: dimmed
            hits.add(new Hit(x, y, 20, 20, () -> pick(t), combo
                    ? List.of(Component.translatable("item.ctccore." + t.id + "_chip").withStyle(st -> st.withColor(t.color)),
                            Component.literal("Has a combo, click to see it").withStyle(ChatFormatting.AQUA))
                    : List.of(Component.translatable("item.ctccore." + t.id + "_chip").withStyle(st -> st.withColor(t.color)))));
        }
        int ty = y0 + ((CODEX.size() + perRow - 1) / perRow) * 22 + 4;
        if (pickA != null && pickB == null && pickA.leveled()) {   // I-IV: the numbers at that level
            int bx = left + 8;
            g.drawString(font, "Level:", bx, ty + 3, 0xFF909098, false);
            bx += font.width("Level:") + 4;
            for (int l = 1; l <= pickA.maxLevel(); l++) {
                final int lv = l;
                bx = button(g, bx, ty, Component.literal(Chips.ROMAN[l]), l == codexLvl ? 0xFFE8C860 : 0xFF707080, () -> codexLvl = lv,
                        Component.literal(l == 1 ? "The chip alone" : "With " + (l - 1) + " Amplifier" + (l > 2 ? "s" : "")));
            }
            ty += 17;
        }
        int tw = W - 16, bottom = top + h - 6;
        CtcUi.inset(g, left + 4, ty - 2, W - 8, Math.max(10, bottom - ty + 4));   // 2.8: the text sits on a recessed plate
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (pickA == null) {
            add(lines, colors, Component.translatable("ctccore.codex.pick"), 0xFFA0A0B0, tw);
            add(lines, colors, Component.translatable("ctccore.codex.rule"), 0xFF707080, tw);
        } else if (pickB == null) {
            ChipType t = pickA;
            add(lines, colors, Component.translatable("item.ctccore." + t.id + "_chip"), 0xFF000000 | t.color, tw);
            add(lines, colors, Component.translatable("ctccore.codex.source", Component.translatable("ctccore.codex.src." + t.id)), 0xFF909098, tw);
            add(lines, colors, Component.translatable("ctccore.codex.weapon").append(": ").append(effect(t, "weapon")), 0xFFE0E0E0, tw);
            add(lines, colors, Component.translatable("ctccore.codex.tool").append(": ").append(effect(t, "tool")), 0xFFE0E0E0, tw);
            if (t.leveled() && t != ChipType.QUARRY && t != ChipType.ENERGY && t != ChipType.JETPACK) {
                for (String piece : new String[] { "helmet", "chest", "legs", "boots" })
                    add(lines, colors, Component.translatable("ctccore.codex." + piece).append(": ").append(effect(t, piece)), 0xFFE0E0E0, tw);
            } else if (t == ChipType.ENERGY || t == ChipType.JETPACK) {
                add(lines, colors, Component.translatable("ctccore.codex.armor").append(": ").append(effect(t, "chest")), 0xFFE0E0E0, tw);
            } else {
                add(lines, colors, Component.translatable("ctccore.codex.armor").append(": ").append(Component.translatable("ctccore.chip." + t.id + ".armor")), 0xFFE0E0E0, tw);
            }
            List<String> with = new ArrayList<>();
            for (Combos.Combo c : Combos.ALL) if (c.a() == t || c.b() == t) with.add(Component.translatable("ctccore.chipname." + (c.a() == t ? c.b() : c.a()).id).getString());
            if (!with.isEmpty()) add(lines, colors, Component.literal("Combos: " + String.join(", ", with)), 0xFF6FE3C9, tw);
        } else {
            add(lines, colors, Component.translatable("ctccore.codex.combo", Component.translatable("ctccore.chipname." + pickA.id),
                    Component.translatable("ctccore.chipname." + pickB.id)), 0xFFE8C860, tw);
            Combos.Combo c = Combos.find(pickA, pickB);
            if (c == null) add(lines, colors, Component.translatable("ctccore.codex.no_combo"), 0xFF909098, tw);
            else {
                String[] gears = { "weapon", "tool", "armor" };
                boolean[] has = { c.weapon(), c.tool(), c.armor() };
                for (int i = 0; i < 3; i++) {
                    Component text = has[i] ? Component.translatable("ctccore.combo." + c.key() + "." + gears[i]) : Component.translatable("ctccore.codex.none_here");
                    add(lines, colors, Component.translatable("ctccore.codex." + gears[i]).append(": ").append(text), has[i] ? 0xFFE0E0E0 : 0xFF606068, tw);
                }
            }
            add(lines, colors, Component.translatable("ctccore.codex.rule"), 0xFF707080, tw);
        }
        int visible = Math.max(1, (bottom - ty) / 10);
        scroll = Math.max(0, Math.min(scroll, lines.size() - visible));
        for (int i = scroll; i < lines.size() && i - scroll < visible; i++)
            g.drawString(font, lines.get(i), left + 8, ty + (i - scroll) * 10, colors.get(i), false);
    }

    /** The chip's effect in that part, with the numbers of the chosen level when it changes with the level. */
    private static Component effect(ChipType t, String part) {
        if (t.leveled()) {
            String lv = dev.stentik.ctccore.CodexLevels.text(t, part, Math.min(codexLvl, t.maxLevel()));
            if (lv != null) return Component.literal(lv);
        }
        return Component.translatable("ctccore.chip." + t.id + "." + part);
    }

    private void add(List<FormattedCharSequence> lines, List<Integer> colors, Component c, int color, int w) {
        for (FormattedCharSequence l : font.split(c, w)) {
            lines.add(l);
            colors.add(color);
        }
    }

    private void pick(ChipType t) {
        scroll = 0;
        codexLvl = Math.max(1, Math.min(codexLvl, t.maxLevel()));
        if (t == pickA) { pickA = pickB; pickB = null; return; }
        if (t == pickB) { pickB = null; return; }
        if (pickA == null) pickA = t;
        else if (pickB == null) pickB = t;
        else { pickA = t; pickB = null; }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (tab == 3) {
            scroll = Math.max(0, scroll - (int) Math.signum(dy));
            return true;
        }
        return super.mouseScrolled(mx, my, dx, dy);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Hit hit : hits) {
                if (hit.in(mx, my)) {
                    hit.click().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ChipToolScreen.KEY.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
