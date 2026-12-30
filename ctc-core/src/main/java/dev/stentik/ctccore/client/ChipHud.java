package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Fx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 2.8 chip HUD: charge rings right of the crosshair (the chip's icon inside a ring of pips that fill up and pulse when the
 * next hit fires), a burst above the crosshair when something fires (the icon pops, the name flies in, a ring spreads,
 * the screen edges flash in its colour), and a short camera shake for the heavy ones.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ChipHud {
    private static final Map<String, long[]> CHARGES = new LinkedHashMap<>();   // chip|label -> {stacks, max, color, time}
    private static final List<Object[]> BURSTS = new ArrayList<>();               // {chip, label, color, time}
    private static float shake;
    private static long shakeAt;

    private ChipHud() {
    }

    /** 2.9.1: the last value of a charge (chip|label), or null. */
    public static long[] charge(String key) {
        return CHARGES.get(key);
    }

    public static void add(Fx.Hud h) {
        long now = System.currentTimeMillis();
        if (h.stacks() < 0) {
            BURSTS.add(new Object[] { h.chip(), h.label(), h.color(), now });
            if (BURSTS.size() > 3) BURSTS.remove(0);
            CHARGES.remove(h.chip() + "|" + h.label());
            if (h.shake() > 0) {
                shake = Math.max(shake, h.shake() / 10f);
                shakeAt = now;
            }
        } else {
            CHARGES.put(h.chip() + "|" + h.label(), new long[] { h.stacks(), h.max(), h.color(), now });
            var p = Minecraft.getInstance().player;
            if (p != null && h.label().equals("Momentum")) {   // 3.6.1: the client digs with the bonus too, it decides when a block is through
                p.getPersistentData().putInt("ctcMomentum", h.stacks());
                p.getPersistentData().putLong("ctcMined", p.level().getGameTime());
            }
        }
    }

    private static ItemStack icon(String chip) {
        ChipType t = chip.isEmpty() ? null : ChipType.byId(chip);
        var holder = t == null ? null : CtcCore.CHIP_ITEMS.get(t);
        return holder == null ? ItemStack.EMPTY : new ItemStack(holder.get());
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        long age = System.currentTimeMillis() - shakeAt;
        if (shake <= 0 || age > 400) return;
        float k = shake * (1 - age / 400f);
        double t = age * 0.09;
        e.setYaw(e.getYaw() + (float) Math.sin(t * 7.1) * k);
        e.setPitch(e.getPitch() + (float) Math.cos(t * 5.3) * k);
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        long now = System.currentTimeMillis();
        CHARGES.values().removeIf(c -> now - c[3] > 3000);
        BURSTS.removeIf(b -> now - (long) b[3] > 1400);
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;

        // edge flash of the newest burst
        if (!BURSTS.isEmpty()) {
            Object[] b = BURSTS.get(BURSTS.size() - 1);
            float age = (now - (long) b[3]) / 1400f;
            int a = (int) (70 * Math.max(0, 1 - age * 2.5f));
            if (a > 0) {
                int col = ((int) b[2] & 0xFFFFFF) | (a << 24), clear = (int) b[2] & 0xFFFFFF;
                int h = g.guiHeight() / 6;
                g.fillGradient(0, 0, g.guiWidth(), h, col, clear);
                g.fillGradient(0, g.guiHeight() - h, g.guiWidth(), g.guiHeight(), clear, col);
            }
        }

        // charge rings, stacked right of the crosshair
        int y = cy - 14;
        for (var en : CHARGES.entrySet()) {
            long[] c = en.getValue();
            String[] key = en.getKey().split("\\|", 2);
            int x = cx + 34;
            int color = (int) c[2] | 0xFF000000, max = (int) c[1], st = (int) c[0];
            boolean ready = max > 0 && st >= max - 1 || st == -2;
            float pulse = ready ? 0.6f + 0.4f * (float) Math.sin(now / 90.0) : 1f;
            g.fill(x - 11, y - 11, x + 11, y + 11, 0x70101018);
            int n = Math.max(1, max > 0 ? max : 6);
            for (int i = 0; i < n; i++) {
                double ang = -Math.PI / 2 + i * Math.PI * 2 / n;
                int px = x + (int) Math.round(Math.cos(ang) * 13), py = y + (int) Math.round(Math.sin(ang) * 13);
                boolean on = max > 0 ? i < st : true;
                int pc = on ? fade(color, pulse) : 0x60404050;
                g.fill(px - 2, py - 2, px + 2, py + 2, pc);
            }
            ItemStack ic = icon(key[0]);
            if (!ic.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x - 6, y - 6, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.renderItem(ic, 0, 0);
                g.pose().popPose();
            }
            String txt = st == -2 ? key[1] : max > 0 ? key[1] + " " + st + "/" + max : key[1] + " ×" + st;
            g.drawString(mc.font, txt, x + 17, y - 4, ready ? fade(color, pulse) : color, true);
            y += 30;
        }

        // bursts above the crosshair
        int by = cy - 46;
        for (int i = BURSTS.size() - 1; i >= 0; i--) {
            Object[] b = BURSTS.get(i);
            float t = (now - (long) b[3]) / 1400f;
            float in = Math.min(1, t * 8), out = t > 0.7f ? 1 - (t - 0.7f) / 0.3f : 1;
            int color = (int) b[2] | 0xFF000000;
            float pop = 1f + 0.8f * (1 - in);
            ItemStack ic = icon((String) b[0]);
            String label = (String) b[1];
            float ts = 1.25f;
            int tw = (int) (mc.font.width(label) * ts);
            int iconW = ic.isEmpty() ? 0 : 24;
            int x0 = cx - (tw + iconW) / 2;
            // spreading ring of pips around the icon (or the text when there is no icon)
            int rx = ic.isEmpty() ? cx : x0 + 8;
            float rr = 10 + 26 * Math.min(1, t * 2);
            int ra = (int) (200 * Math.max(0, 1 - t * 2));
            if (ra > 0)
                for (int k = 0; k < 16; k++) {
                    double ang = k * Math.PI / 8 + t * 2;
                    int px = rx + (int) (Math.cos(ang) * rr), py = by + (int) (Math.sin(ang) * rr * 0.8);
                    g.fill(px - 1, py - 1, px + 1, py + 1, (color & 0xFFFFFF) | (ra << 24));
                }
            if (!ic.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(x0 + 8, by, 0);
                g.pose().scale(pop * 1.3f, pop * 1.3f, 1);
                g.pose().translate(-8, -8, 0);
                g.renderItem(ic, 0, 0);
                g.pose().popPose();
            }
            g.pose().pushPose();
            g.pose().translate(x0 + iconW + (1 - in) * 30, by - 5, 200);
            g.pose().scale(ts, ts, 1);
            g.drawString(mc.font, label, 0, 0, fade(color, out), true);
            g.pose().popPose();
            by -= 26;
        }
    }

    private static int fade(int argb, float k) {
        int a = (int) (((argb >>> 24) & 0xFF) * Math.max(0.05f, Math.min(1, k)));
        return (argb & 0xFFFFFF) | (a << 24);
    }
}
