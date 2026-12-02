package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.ChipPanel;
import dev.stentik.ctccore.ChipToolMenu;
import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.Chips;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.GatherEvents;
import dev.stentik.ctccore.Gear;
import dev.stentik.ctccore.VoidsteelGear;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 2.6 Chip panel (key H): one row per worn armor piece and per hand. Every chip is a small square, green = on,
 * red = off; click to switch it. Tools get a settings line under them: gathering, Quarry size, Silk Touch, Void filter.
 * It only draws what the player holds and wears, the server does every change (ChipPanel.Action).
 */
public class ChipPanelScreen extends Screen {
    private static final int W = 300, ROW = 24, SET = 16;
    private static final String[] SLOT_NAMES = { "Head", "Chest", "Legs", "Feet", "Main hand", "Off hand" };

    private record Hit(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean in(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final List<Hit> hits = new ArrayList<>();

    public ChipPanelScreen() {
        super(Component.translatable("ctccore.panel.title"));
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
                || ChipType.implanted(s, ChipType.MALEDICTUS) || ChipType.implanted(s, ChipType.VOID));
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        hits.clear();
        var p = minecraft.player;
        if (p == null) return;
        List<Integer> rows = new ArrayList<>();
        int h = 30;
        for (int i = 0; i < ChipPanel.SLOTS.length; i++) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            if (s.isEmpty() || ChipType.of(s).isEmpty() && !hasSettings(s)) continue;
            rows.add(i);
            h += ROW + (hasSettings(s) ? SET : 0);
        }
        if (rows.isEmpty()) h += 20;
        int left = (width - W) / 2, top = Math.max(4, (height - h) / 2);
        g.fill(left - 1, top - 1, left + W + 1, top + h + 1, 0xFF5A5A6A);
        g.fill(left, top, left + W, top + h, 0xF0181820);
        g.drawCenteredString(font, title, width / 2, top + 7, 0xFFE8C860);
        g.drawCenteredString(font, Component.translatable("ctccore.panel.hint"), width / 2, top + h - 11, 0xFF707080);
        if (rows.isEmpty()) g.drawCenteredString(font, Component.translatable("ctccore.panel.empty"), width / 2, top + 26, 0xFFA0A0A0);
        int y = top + 20;
        for (int i : rows) {
            ItemStack s = p.getItemBySlot(ChipPanel.SLOTS[i]);
            g.renderItem(s, left + 6, y + 3);
            g.drawString(font, SLOT_NAMES[i], left + 26, y + 2, 0xFF9090A0, false);
            String name = s.getHoverName().getString();
            if (font.width(name) > 70) name = font.plainSubstrByWidth(name, 66) + "..";
            g.drawString(font, name, left + 26, y + 12, 0xFFFFFFFF, false);
            int x = left + 100;
            for (ChipType t : ChipType.of(s)) {
                boolean on = !ChipType.disabled(s, t);
                final int slot = i, ord = t.ordinal();
                g.fill(x, y + 1, x + 20, y + 21, on ? 0xFF3FB950 : 0xFFD0402F);
                g.fill(x + 1, y + 2, x + 19, y + 20, 0xFF262630);
                g.renderItem(new ItemStack(CtcCore.CHIP_ITEMS.get(t).get()), x + 2, y + 3);
                int lvl = Chips.rawLevel(s, t);
                if (t.leveled() && lvl > 0) {
                    g.pose().pushPose();
                    g.pose().translate(0, 0, 200);
                    g.drawString(font, Chips.ROMAN[lvl], x + 20 - font.width(Chips.ROMAN[lvl]), y + 13, 0xFFFFFFFF, true);
                    g.pose().popPose();
                }
                if (!on) g.fill(x + 1, y + 2, x + 19, y + 20, 0x70000000);
                hits.add(new Hit(x, y + 1, 20, 20, () -> send(slot, ChipPanel.TOGGLE_CHIP, ord), List.of(
                        Component.translatable("item.ctccore." + t.id + "_chip").withStyle(s2 -> s2.withColor(t.color)),
                        Component.translatable(on ? "ctccore.panel.on" : "ctccore.panel.off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED),
                        Component.translatable("ctccore.panel.click").withStyle(ChatFormatting.DARK_GRAY))));
                x += 22;
            }
            y += ROW;
            if (hasSettings(s)) {
                y = settings(g, s, i, left + 26, y);
            }
        }
        for (Hit hit : hits) {
            if (hit.in(mx, my)) {
                g.renderComponentTooltip(font, hit.tip(), mx, my);
                break;
            }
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
        if (ChipType.implanted(s, ChipType.MALEDICTUS)) {
            boolean on = Boolean.TRUE.equals(s.get(CtcCore.SILK_MODE.get()));
            x = button(g, x, y, Component.translatable(on ? "ctccore.panel.silk_on" : "ctccore.panel.silk_off"), on ? 0xFF3FB950 : 0xFFD0402F,
                    () -> send(slot, ChipPanel.SILK, 0), Component.translatable("ctccore.panel.silk_tip"));
        }
        if (ChipType.has(s, ChipType.VOID) && slot == 4) {
            x = button(g, x, y, Component.translatable("ctccore.panel.void"), 0xFF9A5CFF, () -> {
                onClose();
                PacketDistributor.sendToServer(ChipToolMenu.Open.INSTANCE);
            }, Component.translatable("ctccore.panel.void_tip"));
        }
        return y + SET;
    }

    private int button(GuiGraphics g, int x, int y, Component label, int col, Runnable click, Component tip) {
        int w = font.width(label) + 8;
        g.fill(x, y, x + w, y + 13, col);
        g.fill(x + 1, y + 1, x + w - 1, y + 12, 0xFF202028);
        g.drawString(font, label, x + 4, y + 3, click == null ? 0xFF606068 : col | 0xFF000000, false);
        hits.add(new Hit(x, y, w, 13, click == null ? () -> {} : click, List.of(tip)));
        return x + w + 3;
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
