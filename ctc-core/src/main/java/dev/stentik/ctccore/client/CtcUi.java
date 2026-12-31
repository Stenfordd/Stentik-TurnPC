package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** 2.8 steampunk UI pieces (3.6.1: thin brass lines on dark iron), nine-sliced GUI sprites from tools/gen_ui_thin.py. */
public final class CtcUi {
    private static final ResourceLocation PANEL = CtcCore.id("ui/panel"), INSET = CtcCore.id("ui/inset"), ROW = CtcCore.id("ui/row"),
            TAB_ON = CtcCore.id("ui/tab_on"), TAB_OFF = CtcCore.id("ui/tab_off"), BUTTON = CtcCore.id("ui/button"),
            SOCKET = CtcCore.id("ui/socket"), BAR = CtcCore.id("ui/bar"), HEADER = CtcCore.id("ui/header"), BG = CtcCore.id("ui/bg");

    private CtcUi() {
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(PANEL, x, y, w, h);
        g.blitSprite(BG, x + 3, y + 3, w - 6, h - 6);   // riveted dark plates, tiled
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(INSET, x, y, w, h);
    }

    public static void row(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(ROW, x, y, w, h);
    }

    public static void header(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(HEADER, x, y, w, h);
    }

    public static void tab(GuiGraphics g, int x, int y, int w, int h, boolean on) {
        g.blitSprite(on ? TAB_ON : TAB_OFF, x, y, w, h);
    }

    /** A brass button; col is its state colour (a lit strip and a soft tint), 0 = plain. */
    public static void button(GuiGraphics g, int x, int y, int w, int h, int col, boolean hover) {
        g.blitSprite(BUTTON, x, y, w, h);
        if (col != 0) {
            g.fill(x + 3, y + 3, x + w - 3, y + h - 3, (col & 0xFFFFFF) | 0x38000000);
            g.fill(x + 3, y + h - 4, x + w - 3, y + h - 3, col | 0xFF000000);
        }
        if (hover) g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0x20FFFFFF);
    }

    /** A chip socket; col lights its inner rim (green on, red off, gold selected). */
    public static void socket(GuiGraphics g, int x, int y, int size, int col) {
        g.blitSprite(SOCKET, x, y, size, size);
        if (col != 0) {
            int c = (col & 0xFFFFFF) | 0xC0000000;
            g.fill(x + 1, y + 1, x + size - 1, y + 2, c);
            g.fill(x + 1, y + size - 2, x + size - 1, y + size - 1, c);
            g.fill(x + 1, y + 2, x + 2, y + size - 2, c);
            g.fill(x + size - 2, y + 2, x + size - 1, y + size - 2, c);
        }
    }

    /** A glass tube with brass caps, filled by part (0..1) in col with a light line on top. */
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float part, int col) {
        g.blitSprite(BAR, x, y, w, h);
        int fx0 = x + 5, fx1 = x + w - 5, fy0 = y + 2, fy1 = y + h - 2;
        int fw = Math.round((fx1 - fx0) * Math.max(0, Math.min(1, part)));
        if (fw <= 0) return;
        g.fill(fx0, fy0, fx0 + fw, fy1, col | 0xFF000000);
        g.fill(fx0, fy0, fx0 + fw, fy0 + 1, 0x60FFFFFF);
        g.fill(fx0, fy1 - 1, fx0 + fw, fy1, 0x40000000);
    }
}
