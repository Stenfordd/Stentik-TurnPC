package dev.stentik.ctccore;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 2.2 HUD in the place of the XP bar, 3.6.1 one look for all of it: whatever charges or runs out (Momentum, Overclock, weapon
 * charges, the dash, Berserk) fills a brass bar in its chip's colour, with the chip at the left end. The first one gets the
 * bar, the others stand beside it as small badges. Terra's roots grow over the bar.
 */
public final class ChipHud {
    private static int rootTicks;

    private ChipHud() {
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.EXPERIENCE_LEVEL, CtcCore.id("chip_bars"), (g, delta) -> draw(g));
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Ticks {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Player p = Minecraft.getInstance().player;
            boolean rooted = p != null && Chips.worn(p, EquipmentSlot.CHEST, ChipType.TERRA) > 0 && p.isShiftKeyDown() && p.onGround()
                    && p.getDeltaMovement().horizontalDistanceSqr() < 1e-4;
            rootTicks = rooted ? Math.min(40, rootTicks + 1) : 0;
        }
    }

    /** Something that charges or runs out: text = the short number in the middle, note = the words right of the bar. */
    private record Charge(String chip, String text, String note, String small, float part, int color, int parts, int pattern, boolean ready) {
    }

    private static final int WIND = 1, FIRE = 2, PULSE = 3;
    private static final ResourceLocation FRAME = CtcCore.id("textures/gui/charge/frame.png"), PATTERNS = CtcCore.id("textures/gui/charge/patterns.png");
    private static String last = "";
    private static float shown;
    private static int lastRip;
    private static long flash;

    private static java.util.List<Charge> charges(Player p) {
        java.util.List<Charge> out = new java.util.ArrayList<>();
        // 2.6 Harbinger Overclock: orange while it runs, red while the tool is overheated
        var oc = p.getEffect(CtcCore.OVERCLOCK);
        var oh = oc == null ? p.getEffect(CtcCore.OVERHEATED) : null;
        if (oc != null) out.add(new Charge("harbinger", oc.getDuration() / 20 + 1 + "s", "Overclock", "", oc.getDuration() / (float) BossChips.OVERCLOCK_TICKS, 0xFF8A2A, 0, FIRE, false));
        if (oh != null) out.add(new Charge("harbinger", oh.getDuration() / 20 + 1 + "s", "Overheated", "", oh.getDuration() / (float) BossChips.OVERHEAT_TICKS, 0xC8352A, 0, FIRE, false));
        for (var en : dev.stentik.ctccore.client.ChipHud.charges().entrySet()) {
            String[] key = en.getKey().split("\\|", 2);
            long[] c = en.getValue();
            int st = (int) c[0], max = (int) c[1], color = (int) c[2] & 0xFFFFFF;
            if (key[1].equals("Momentum")) {   // towards the next Ore Rip, full from Ore Rip III
                int[] steps = { 0, Kinetic.RIP_1, Kinetic.RIP_2, Kinetic.RIP_3 };
                int r = Kinetic.rip(st);
                if (r > lastRip) flash = System.currentTimeMillis();
                lastRip = r;
                out.add(new Charge(key[0], "" + st, r == 0 ? "Momentum" : "Ore Rip " + Chips.ROMAN[r], r >= 3 ? "" : "next at " + steps[r + 1],
                        r >= 3 ? 1 : (st - steps[r]) / (float) (steps[r + 1] - steps[r]), r >= 3 ? 0x7FE8FF : 0x4FAEF0, 0, 0, r >= 3));
            } else if (st == -2) out.add(new Charge(key[0], "", key[1], "", 1, color, 0, 0, true));
            else out.add(new Charge(key[0], max > 0 ? st + "/" + max : "" + st, key[1], "", max > 0 ? st / (float) max : Math.min(1, st / 20f), color, max, 0, max > 0 && st >= max - 1));
        }
        if (!dev.stentik.ctccore.client.ChipHud.charges().containsKey("kinetic|Momentum")) lastRip = 0;
        float dash = DashClient.charge();   // 2.9.1 Kinetic boots
        if (dash < 1 && Chips.worn(p, EquipmentSlot.FEET, ChipType.KINETIC) > 0) out.add(new Charge("kinetic", "", "Dash", "", dash, 0x7FC8FF, 0, WIND, false));
        if (Chips.worn(p, EquipmentSlot.LEGS, ChipType.MARTIAN) > 0) {
            float hurt = 1 - p.getHealth() / p.getMaxHealth();
            if (hurt > 0.02f) out.add(new Charge("martian", "+" + Math.round(50 * hurt) + "%", "Berserk", "", hurt, 0xE04A2A, 0, PULSE, hurt > 0.7f));
        }
        return out;
    }

    /** While something charges its bar stands in the place of the XP bar and the level number. */
    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class NoXp {
        @SubscribeEvent
        public static void xp(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) {
            if (!event.getName().equals(VanillaGuiLayers.EXPERIENCE_BAR) && !event.getName().equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) return;
            Player p = Minecraft.getInstance().player;
            if (p != null && !p.isSpectator() && !charges(p).isEmpty()) event.setCanceled(true);
        }
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator()) return;
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 29;
        var all = charges(p);
        if (all.isEmpty()) last = "";
        else {
            bar(g, x, y, all.get(0));
            for (int i = 1; i < all.size() && i < 5; i++) badge(g, x - 22 - 16 * i, y - 7, all.get(i));
        }
        if (rootTicks > 0) roots(g, x, y);
    }

    private static int tint(int rgb, float k) {
        int r = 0;
        for (int sh = 0; sh <= 16; sh += 8) r |= Math.min(255, Math.round((rgb >> sh & 255) * k)) << sh;
        return r;
    }

    private static void bar(GuiGraphics g, int x, int y, Charge c) {
        var font = Minecraft.getInstance().font;
        long now = System.currentTimeMillis();
        if (!last.equals(c.note)) {
            if (!(last.startsWith("Ore Rip") || last.equals("Momentum")) || !c.note.startsWith("Ore Rip")) shown = c.part;
            last = c.note;
        }
        shown += (c.part - shown) * 0.25f;
        if (Math.abs(c.part - shown) < 0.004f) shown = c.part;
        float pulse = c.ready ? 0.85f + 0.25f * (float) Math.sin(now / 110.0) : 1, hot = Math.max(0, 1 - (now - flash) / 600f);
        if (!c.note.startsWith("Ore Rip")) hot = 0;
        int fill = Math.round(182 * Math.max(0, Math.min(1, shown)));
        RenderSystem.enableBlend();
        g.fill(x, y, x + 182, y + 5, 0xFF000000 | tint(c.color, 0.16f));
        if (fill > 0) {
            int t = tint(c.color, pulse), off = c.pattern == FIRE ? (int) (now / 160 % 4) * 16 : 63 - (int) (now / 45 % 64);
            if (c.pattern == PULSE) off = 0;
            g.setColor((t >> 16 & 255) / 255f, (t >> 8 & 255) / 255f, (t & 255) / 255f, 1);
            g.blit(PATTERNS, x, y, off % 64, c.pattern * 8, fill, 5, 256, 32);
            g.setColor(1, 1, 1, 1);
            g.fill(x, y, x + fill, y + 1, 0x70FFFFFF);
            if (fill < 182) g.fill(x + fill - 1, y, x + fill, y + 5, 0xD0FFFFFF);
            int glint = (int) (now / 6 % 420);   // light runs over the filling now and then
            for (int k = 0; k < 5; k++) if (glint - k + 6 < fill && glint - k >= 0) g.fill(x + glint - k, y + k, x + glint - k + 6, y + k + 1, 0x38FFFFFF);
        }
        for (int i = 1; i < c.parts; i++) g.fill(x + 182 * i / c.parts, y, x + 182 * i / c.parts + 1, y + 5, 0xFF0D0D11);
        g.blit(FRAME, x - 24, y - 9, 0, 0, 256, 16, 256, 16);
        if (hot > 0) g.fill(x, y, x + 182, y + 5, (int) (230 * hot) << 24 | 0xFFFFFF);
        chip(g, c, x - 18, y - 7);
        if (!c.text.isEmpty()) plate(g, x + 91, y - 9, c.text, c.color, hot);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + 193, y - (c.small.isEmpty() ? 2 : 6), 0);
        if (hot > 0) pose.scale(1 + 0.3f * hot, 1 + 0.3f * hot, 1);
        g.drawString(font, c.note, 0, 0, 0xFF000000 | mix(c.color, 0xFFFFFF, 0.35f + 0.6f * hot), true);
        pose.popPose();
        if (!c.small.isEmpty()) {
            pose.pushPose();
            pose.translate(x + 193, y + 4, 0);
            pose.scale(0.75f, 0.75f, 1);
            g.drawString(font, c.small, 0, 0, 0xFFB9B2A6, true);
            pose.popPose();
        }
    }

    private static int mix(int a, int b, float t) {
        int r = 0;
        for (int sh = 0; sh <= 16; sh += 8) r |= Math.round((a >> sh & 255) + ((b >> sh & 255) - (a >> sh & 255)) * Math.min(1, t)) << sh;
        return r;
    }

    private static void chip(GuiGraphics g, Charge c, int x, int y) {
        var icon = dev.stentik.ctccore.client.ChipHud.icon(c.chip);
        if (icon.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.625f, 0.625f, 1);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();
    }

    /** The number stands where the level does, on a small brass plate. */
    private static void plate(GuiGraphics g, int mid, int y, String text, int color, float hot) {
        var font = Minecraft.getInstance().font;
        int w = Math.max(16, font.width(text) + 5), x0 = mid - w / 2, x1 = x0 + w;
        g.fill(x0, y, x1, y + 11, 0xFF0D0D11);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 10, 0xFF96662A);
        g.fill(x0 + 1, y + 1, x1 - 1, y + 2, 0xFFDEB050);
        g.fill(x0 + 2, y + 2, x1 - 2, y + 9, 0xFF1A181E);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.drawString(font, text, mid - font.width(text) / 2, y + 2, 0xFF000000 | mix(color, 0xFFFFFF, 0.3f + hot), true);
        g.pose().popPose();
    }

    /** A second thing that charges at the same time: only its chip, its number and a thin line. */
    private static void badge(GuiGraphics g, int x, int y, Charge c) {
        g.fill(x, y, x + 14, y + 14, 0xFF0D0D11);
        g.fill(x + 1, y + 1, x + 13, y + 13, 0xFF6A4822);
        g.fill(x + 2, y + 2, x + 12, y + 12, 0xFF1A181E);
        chip(g, c, x + 2, y + 1);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x + 2, y + 11, x + 12, y + 12, 0xFF000000);
        g.fill(x + 2, y + 11, x + 2 + Math.round(10 * Math.max(0, Math.min(1, c.part))), y + 12, 0xFF000000 | mix(c.color, 0xFFFFFF, c.ready ? 0.5f : 0));
        if (!c.text.isEmpty()) {
            var font = Minecraft.getInstance().font;
            g.pose().translate(x + 14 - font.width(c.text) * 0.625f, y + 5, 0);
            g.pose().scale(0.625f, 0.625f, 1);
            g.drawString(font, c.text, 0, 0, 0xFFFFFFFF, true);
        }
        g.pose().popPose();
    }

    /** Terra in the chestplate: roots grow over the bar from both ends, with leaves once they hold. */
    private static void roots(GuiGraphics g, int x, int y) {
        int grow = Math.min(20, rootTicks), reach = 91 * grow / 20;
        for (int i = 0; i < reach; i++)
            for (int side = 0; side < 2; side++) {
                int px = side == 0 ? x + i : x + 181 - i;
                int a = y + 2 + (int) Math.round(Math.sin(i * 0.23 + side) * 2.6), b = y + 2 + (int) Math.round(Math.sin(i * 0.17 + 2 + side) * 3.4);
                g.fill(px, b, px + 1, b + 2, 0xFF3A2512);
                g.fill(px, a - 1, px + 1, a + 2, 0xFF2A190C);
                g.fill(px, a - 1, px + 1, a + 1, 0xFF7A4E28);
                g.fill(px, a - 1, px + 1, a, 0xFFA87040);
                if (i % 13 == 6 && rootTicks > 8 + i / 6) {
                    int up = i % 2 == 0 ? a - 4 : a + 2;
                    g.fill(px - 1, up, px + 2, up + 2, 0xFF3F7A2A);
                    g.fill(px, up, px + 2, up + 1, 0xFF7FCB4E);
                }
            }
        if (rootTicks >= 20) plate(g, x + 91, y - 9, "Rooted", 0x8FD16A, 0);
    }
}
