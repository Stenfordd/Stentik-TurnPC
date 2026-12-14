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
    private static final String[] TABS = { "gear", "mastery", "armory", "codex" };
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
            case 1 -> mastery(g);
            case 2 -> armory(g);
            case 3 -> codex(g);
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
        int top = frame(g, h), left = (width - W) / 2;
        g.drawCenteredString(font, Component.translatable("ctccore.panel.hint"), width / 2, top + h - 11, 0xFF707080);
        if (rows.isEmpty()) g.drawCenteredString(font, Component.translatable("ctccore.panel.empty"), width / 2, top + 30, 0xFFA0A0A0);
        int y = top + 24;
        for (int i : rows) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            CtcUi.row(g, left + 2, y - 1, W - 4, ROW - 1);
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

    /** One line of small buttons under a tool. */
    private int settings(GuiGraphics g, ItemStack s, int slot, int x, int y) {
        if (ChipPanel.gatherSwitch(s)) {
            boolean off = GatherEvents.off(s);
            Component label = VoidsteelGear.hasBuiltins(s) ? Component.translatable("ctccore.panel.mode")
                    : Component.translatable(off ? "ctccore.panel.gather_btn_off" : "ctccore.panel.gather_btn_on");
            x = button(g, x, y, label, off ? 0xFFD0402F : 0xFF3FB950, () -> send(slot, ChipPanel.GATHERING, 0),
                    Component.translatable("ctccore.panel.gather_tip"));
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

    private int button(GuiGraphics g, int x, int y, Component label, int col, Runnable click, Component... tip) {
        int w = font.width(label) + 10;
        boolean hover = click != null && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 14;
        CtcUi.button(g, x, y, w, 14, click == null && (col & 0xFFFFFF) == 0x404048 ? 0 : col, hover);
        g.drawString(font, label, x + 5, y + 3, click == null && (col & 0xFFFFFF) != 0x3FB950 ? 0xFF8A8C98 : 0xFFF2F0E6, true);
        hits.add(new Hit(x, y, w, 14, click == null ? () -> {} : click, List.of(tip)));
        return x + w + 3;
    }

    // ================================================================== Mastery tab

    private void mastery(GuiGraphics g) {
        ItemStack s = minecraft.player.getMainHandItem();
        int top = frame(g, 236), left = (width - W) / 2;
        if (!Mastery.tool(s)) {
            g.drawCenteredString(font, Component.translatable("ctccore.mastery.hold"), width / 2, top + 40, 0xFFA0A0A0);
            return;
        }
        int lvl = Mastery.level(s), xp = Mastery.xp(s), pts = Mastery.points(s);
        int y = top + 24;
        CtcUi.row(g, left + 2, y - 4, W - 4, 26);
        g.renderItem(s, left + 6, y);
        g.drawString(font, s.getHoverName(), left + 26, y, 0xFF000000 | Mastery.COLORS[Math.max(1, lvl)], false);
        int stars = Mastery.stars(s);
        g.drawString(font, Component.translatable("ctccore.mastery.level", lvl).append(stars > 0 ? " \u2605" + stars : ""), left + 26, y + 10, 0xFFE8C860, false);
        Component pc = Component.translatable("ctccore.mastery.points", pts);
        g.drawString(font, pc, left + W - 8 - font.width(pc), y, pts > 0 ? 0xFF7FE07F : 0xFF808090, false);
        // XP bar
        int bx = left + 90, bw = W - 100, by = y + 11;
        int from = lvl == 0 ? 0 : Mastery.XP[lvl - 1], to = lvl >= Mastery.MAX ? from : Mastery.XP[lvl];
        float part = lvl >= Mastery.MAX ? 1f : (xp - from) / (float) Math.max(1, to - from);
        CtcUi.bar(g, bx, by, bw, 8, part, lvl >= 5 ? 0xFFB07CFF : 0xFF7FE07F);
        hits.add(new Hit(bx, by, bw, 7, () -> {}, List.of(
                Component.translatable("ctccore.mastery.tip_xp", xp, lvl >= Mastery.MAX ? xp : to),
                Component.translatable("ctccore.mastery.xp_rule").withStyle(ChatFormatting.GRAY))));
        y += 26;
        // fixed unlocks: Fail-Safe and Chip Focus
        boolean fs = lvl >= Mastery.FAIL_SAFE;
        int x = button(g, left + 6, y, Component.translatable("ctccore.mastery.fail_safe").append(fs ? " ✔" : ""), fs ? 0xFF3FB950 : 0xFF404048, null,
                Component.translatable("ctccore.mastery.fail_safe_tip"));
        boolean fo = lvl >= Mastery.FOCUS;
        g.drawString(font, Component.translatable("ctccore.mastery.focus"), x + 2, y + 3, fo ? 0xFFC0C0D0 : 0xFF606068, false);
        x += font.width(Component.translatable("ctccore.mastery.focus")) + 6;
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
        if (!any) g.drawString(font, Component.translatable("ctccore.mastery.focus_empty"), x, y + 3, 0xFF606068, false);
        y += 22;
        // the tree, one row per unlock level
        int[] rows = { 1, 3, 5, 7, 8, 10 };
        for (int need : rows) {
            boolean open = lvl >= need;
            CtcUi.row(g, left + 2, y - 2, W - 4, 18);
            CtcUi.header(g, left + 4, y, 28, 12);
            g.drawString(font, Component.translatable("ctccore.mastery.row", need), left + 9, y + 2, open ? 0xFFFFE6A0 : 0xFF707078, open);
            x = left + 34;
            for (Mastery.Perk perk : Mastery.Perk.values()) {
                if (perk.unlock != need) continue;
                int r = Mastery.rank(s, perk);
                boolean taken = false;
                if (perk.group != null) for (Mastery.Perk o : Mastery.Perk.values())
                    if (o != perk && perk.group.equals(o.group) && Mastery.rank(s, o) > 0) taken = true;
                boolean can = open && r < perk.max && pts > 0 && !taken;
                int col = r >= perk.max ? 0xFF3FB950 : can ? 0xFFE0A030 : r > 0 ? 0xFF4F9F60 : 0xFF505058;
                MutableComponent label = Component.translatable("ctccore.perk." + perk.id).append(" " + r + "/" + perk.max);
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable("ctccore.perk." + perk.id).withStyle(ChatFormatting.GOLD));
                tip.add(Component.translatable("ctccore.perk." + perk.id + ".desc").withStyle(ChatFormatting.GRAY));
                tip.add(Component.translatable("ctccore.mastery.rank", r, perk.max).withStyle(ChatFormatting.DARK_GRAY));
                if (perk.group != null) tip.add(Component.translatable("ctccore.mastery.choice").withStyle(ChatFormatting.DARK_AQUA));
                if (perk == Mastery.Perk.PICKOBULUS || perk == Mastery.Perk.EXCAVATOR)
                    tip.add(Component.translatable("ctccore.mastery.ability_key", MasteryClient.KEY.getTranslatedKeyMessage()).withStyle(ChatFormatting.DARK_AQUA));
                tip.add(Component.translatable(!open ? "ctccore.mastery.needs" : "ctccore.mastery.buy", need).withStyle(can ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
                final int ord = perk.ordinal();
                x = button(g, x, y, label, col, can ? () -> send(MAIN, ChipPanel.PERK, ord) : null, tip.toArray(Component[]::new));
            }
            y += 18;
        }
        // 2.7.2 Overflow: endless small upgrades from Mastery Shards (after level 5)
        boolean ov = lvl >= Mastery.FOCUS;
        int sh = Mastery.shards(s);
        g.drawString(font, Component.literal("\u2605"), left + 8, y + 3, ov ? 0xFFC77DFF : 0xFF606068, false);
        x = left + 20;
        for (Mastery.Overflow o : Mastery.Overflow.values()) {
            int r = Mastery.overRank(s, o), cost = Mastery.overCost(r);
            boolean maxed = o == Mastery.Overflow.DURABILITY && r >= 50;
            boolean can = ov && !maxed && sh >= cost;
            final int ord = o.ordinal();
            x = button(g, x, y, Component.translatable("ctccore.overflow." + o.id).append(" " + r), maxed ? 0xFF3FB950 : can ? 0xFFC77DFF : 0xFF505058,
                    can ? () -> send(MAIN, ChipPanel.OVERFLOW, ord) : null,
                    Component.translatable("ctccore.overflow." + o.id).withStyle(ChatFormatting.LIGHT_PURPLE),
                    Component.translatable("ctccore.overflow." + o.id + ".desc").withStyle(ChatFormatting.GRAY),
                    Component.translatable("ctccore.mastery.rank_inf", r).withStyle(ChatFormatting.DARK_GRAY),
                    Component.translatable(!ov ? "ctccore.mastery.needs" : maxed ? "ctccore.overflow.max" : "ctccore.overflow.cost", !ov ? Mastery.FOCUS : cost)
                            .withStyle(can ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY));
        }
        Component shc = Component.translatable("ctccore.overflow.shards", sh);
        g.drawString(font, shc, left + W - 8 - font.width(shc), y - 15, ov ? 0xFFC77DFF : 0xFF606068, false);   // on the right of the Lv10 row
        hits.add(new Hit(left + W - 8 - font.width(shc), y - 18, font.width(shc), 12, () -> {}, List.of(
                Component.translatable("ctccore.overflow.title").withStyle(ChatFormatting.LIGHT_PURPLE),
                Component.translatable("ctccore.overflow.how").withStyle(ChatFormatting.GRAY))));
        y += 22;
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
            CtcUi.row(g, left + 2, y, W - 4, rowH - 2);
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
                    ? Component.translatable("ctccore.armory.coming_soon").withStyle(ChatFormatting.LIGHT_PURPLE)
                    : Component.translatable("ctccore.mastery.tip_xp", xp, next),
                    Component.translatable("ctccore.armory.xp_rule").withStyle(ChatFormatting.GRAY))));
            String pre = CombatMastery.weapon(s) ? "ctccore.wperk." : "ctccore.aperk.";
            int x = left + 150;
            for (int l = 1; l <= CombatMastery.MAX; l++) {
                boolean have = lvl >= l, soon = l > CombatMastery.CAP_NOW;
                int col = have ? 0xFF3FB950 : soon ? 0xFF3A3248 : 0xFF505058;
                CtcUi.socket(g, x, y + 15, 16, have ? 0xFF3FB950 : soon ? 0xFF5A4A78 : 0);
                if (have) g.fill(x + 3, y + 18, x + 13, y + 28, 0x603FB950);
                String n = String.valueOf(l);
                g.drawString(font, n, x + 8 - font.width(n) / 2, y + 20, have ? 0xFFFFFFFF : soon ? 0xFF6A5A80 : 0xFF808090, false);
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable("ctccore.mastery.row", l).withStyle(ChatFormatting.GOLD));
                tip.add(Component.translatable(pre + l).withStyle(ChatFormatting.GRAY));
                if (soon) tip.add(Component.translatable("ctccore.armory.coming_soon").withStyle(ChatFormatting.LIGHT_PURPLE));
                hits.add(new Hit(x, y + 16, 15, 15, () -> {}, tip));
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
