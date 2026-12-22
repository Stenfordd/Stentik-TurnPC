package dev.stentik.ctccore.client;

import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Deposit;
import dev.stentik.ctccore.Scanner;
import dev.stentik.ctccore.Seismic;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** 3.1: while a Seismic Scanner is in the hand: a brass plate at the top with an arrow, distance, ore, runs left and the filter. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ScannerHud {
    private static final int W = 168, H = 38;

    private ScannerHud() {
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CtcCore.id("scanner"), ScannerHud::draw);
    }

    private static void draw(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui || p.isSpectator()) return;
        ItemStack s = p.getMainHandItem().is(Seismic.SCANNER.get()) ? p.getMainHandItem() : p.getOffhandItem();
        if (!s.is(Seismic.SCANNER.get())) return;
        Scanner.Found f = Scanner.Found.of(s);
        int x = (g.guiWidth() - W) / 2, y = 34;   // room for a boss bar above it
        g.fill(x, y, x + W, y + H, 0xFF70481C);
        g.fill(x + 1, y + 1, x + W - 1, y + H - 1, 0xFFDEA454);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xE0161318);
        for (int[] c : new int[][] { { x + 3, y + 3 }, { x + W - 5, y + 3 }, { x + 3, y + H - 5 }, { x + W - 5, y + H - 5 } }) g.fill(c[0], c[1], c[0] + 2, c[1] + 2, 0xFFB07430);
        int cx = x + 20, cy = y + H / 2, tx = x + 40;
        boolean here = !f.dim().isEmpty() && f.dim().equals(mc.level.dimension().location().toString()) && f.ore() != null;
        if (here) {
            Deposit ore = f.ore();
            int color = 0xFF000000 | Scanner.text(ore);
            float partial = delta.getGameTimeDeltaPartialTick(false);
            double px = Mth.lerp(partial, p.xo, p.getX()), pz = Mth.lerp(partial, p.zo, p.getZ()), dx = f.x() + 0.5 - px, dz = f.z() + 0.5 - pz;
            double d = Math.hypot(dx, dz);
            if (d < 12) {
                float k = 3 + 2 * (float) Math.abs(Math.sin(System.currentTimeMillis() / 300.0));
                g.fill((int) (cx - k), (int) (cy - k), (int) (cx + k), (int) (cy + k), color);
            } else arrow(g, cx, cy, (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90 - p.getViewYRot(partial)), color);
            g.drawString(mc.font, ore.label + " deposit", tx, y + 6, color, true);
            String dist = d < 12 ? "You are here" : (int) d + " blocks";
            g.drawString(mc.font, dist, tx, y + 16, 0xFFF6E2C0, true);
            String runs = f.runs() <= 0 ? "open" : f.runs() + (f.runs() == 1 ? " run left" : " runs left");
            g.drawString(mc.font, runs, x + W - 8 - mc.font.width(runs), y + 16, 0xFFB8AFA6, true);
        } else {
            g.drawString(mc.font, "?", cx - 2, cy - 4, 0xFFB07430, true);
            g.drawString(mc.font, "Right-click to scan", tx, y + 10, 0xFFF6E2C0, true);
        }
        Deposit filter = f.filter();
        var pose = g.pose();
        pose.pushPose();
        pose.translate(tx, y + 27, 0);
        pose.scale(0.75f, 0.75f, 1);
        g.drawString(mc.font, "Looking for: ", 0, 0, 0xFF8C837B, false);
        g.drawString(mc.font, filter == null ? "any ore" : filter.label, mc.font.width("Looking for: "), 0, filter == null ? 0xFFB8AFA6 : 0xFF000000 | Scanner.text(filter), false);
        pose.popPose();
    }

    /** An arrow made of rows, pointing up at 0 degrees and turning to the right. */
    private static void arrow(GuiGraphics g, int cx, int cy, float turn, int color) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(turn));
        for (int i = 0; i < 9; i++) g.fill(-i - 1, -11 + i, i + 1, -10 + i, 0xFF000000);
        g.fill(-4, -2, 4, 11, 0xFF000000);
        for (int i = 0; i < 7; i++) g.fill(-i - 1, -9 + i, i + 1, -8 + i, color);
        g.fill(-3, -2, 3, 10, color);
        g.fill(-3, -2, -2, 10, 0x60FFFFFF);
        pose.popPose();
    }
}
