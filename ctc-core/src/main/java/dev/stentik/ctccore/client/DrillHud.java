package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.DrillInfo;
import dev.stentik.ctccore.CreateMachines;
import dev.stentik.ctccore.Seismic;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 3.2: the panel of a drill defence. Six wave lamps (done, now, still to come, the last one is the champion), the drill's
 * health, how many enemies are left and one plain sentence that says what to do. Far from the drill an arrow shows the way.
 * While the fight runs it is drawn in the place of the drill's boss bar (BossBars), so other bars move below it; the result
 * stays on screen for eight seconds after the run.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class DrillHud {
    private static final int W = 208;
    private static final int GREEN = 0xFF7ED957, YELLOW = 0xFFFFC94A, RED = 0xFFFF7B5A, CREAM = 0xFFF6E2C0, SOFT = 0xFFB8AFA6, GOLD = 0xFFFFD27A;
    private static DrillInfo info;
    private static long at;
    private static float shown = 1;
    /** Only for pictures in the client test: the last info never gets old. */
    public static boolean hold;

    private DrillHud() {
    }

    public static void update(DrillInfo i) {
        info = i;
        at = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CtcCore.id("drill_result"), DrillHud::result);
    }

    /** In the place of the boss bar; returns the height it took, 0 = nothing to show yet. */
    static int fight(GuiGraphics g, int cx, int y) {
        Minecraft mc = Minecraft.getInstance();
        DrillInfo i = info;
        if (i == null || i.state() != DrillInfo.FIGHT || mc.player == null || !hold && System.currentTimeMillis() - at > 3000) return 0;
        var font = mc.font;
        boolean champ = i.champion() >= 0;
        int h = champ ? 74 : 62, x = cx - W / 2;
        plate(g, x, y, W, h);

        // the drill, or the way to it when it is far
        double dx = i.drill().getX() + 0.5 - mc.player.getX(), dz = i.drill().getZ() + 0.5 - mc.player.getZ(), far = Math.hypot(dx, dz);
        if (far > 18) {
            ScannerHud.arrow(g, x + 18, y + 16, (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90 - mc.player.getYRot()), GOLD);
            small(g, (int) far + " m", x + 18, y + 29, CREAM);
        } else {
            g.pose().pushPose();
            g.pose().translate(x + 6, y + 6, 0);
            g.pose().scale(1.5f, 1.5f, 1);
            g.renderItem(new ItemStack(CreateMachines.DRILL.get()), 0, 0);
            g.pose().popPose();
        }

        g.drawString(font, "Defend the drill!", x + 38, y + 6, GOLD, true);
        String left = String.valueOf(i.enemies());
        int lx = x + W - 9 - font.width(left);
        g.drawString(font, left, lx, y + 6, i.enemies() > 0 ? CREAM : GREEN, true);
        g.blit(CtcCore.id("textures/gui/boss_banners/banner_drill_breaker.png"), lx - 14, y + 4, 12, 12, 0, 0, 64, 64, 64, 64);

        for (int k = 0; k < i.waves(); k++) lamp(g, x + 38 + k * 26, y + 17, k + 1, i);

        shown += (i.integrity() / 100f - shown) * 0.12f;
        int col = i.integrity() > 60 ? GREEN : i.integrity() > 30 ? YELLOW : RED;
        boolean flash = i.attacked() && System.currentTimeMillis() / 250 % 2 == 0;
        int by = y + 36;
        g.drawString(font, "Drill", x + 8, by, flash ? RED : CREAM, true);
        CtcUi.bar(g, x + 38, by - 1, W - 38 - 36, 10, Math.max(0.01f, shown), flash ? 0xFFFFFFFF : col);
        String pc = Math.max(0, i.integrity()) + "%";
        g.drawString(font, pc, x + W - 8 - font.width(pc), by, col, true);
        if (champ) {
            by += 12;
            small(g, "Champion", x + 21, by + 1, CREAM);
            CtcUi.bar(g, x + 38, by - 1, W - 38 - 36, 10, Math.max(0.01f, i.champion()), 0xFFFFA53C);
            String c = Math.round(i.champion() * 100) + "%";
            g.drawString(font, c, x + W - 8 - font.width(c), by, 0xFFFFB860, true);
        }
        String line = i.line();
        float k = Math.min(1, (W - 14f) / font.width(line));
        g.pose().pushPose();
        g.pose().translate(cx, y + h - 9, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, line, -font.width(line) / 2, -4, i.color() | 0xFF000000, true);
        g.pose().popPose();
        return h;
    }

    /** A wave: a green lamp with a tick, the glowing one that runs now, or a dark one; the champion's face on the last. */
    private static void lamp(GuiGraphics g, int x, int y, int n, DrillInfo i) {
        boolean done = n < i.wave(), now = n == i.wave(), last = n == i.waves();
        if (!last) g.fill(x + 15, y + 6, x + 26, y + 9, done ? 0xFF4E8F3A : 0xFF4A3A28);
        int rim = done ? 0xFF4E8F3A : now ? 0xFFFFD27A : 0xFF5C4630, in = done ? 0xFF2C5A24 : now ? 0xFFB5691C : 0xFF241E1A;
        if (now) {
            int a = (int) (70 + 50 * Math.sin(System.currentTimeMillis() / 220.0));
            round(g, x - 2, y - 2, 19, 0xFFD27A | a << 24);
        }
        round(g, x, y, 15, rim);
        round(g, x + 1, y + 1, 13, in);
        if (done) {
            for (int k = 0; k < 3; k++) g.fill(x + 4 + k, y + 7 + k, x + 5 + k, y + 9 + k, 0xFFD6FFC0);
            for (int k = 0; k < 5; k++) g.fill(x + 6 + k, y + 9 - k, x + 7 + k, y + 11 - k, 0xFFD6FFC0);
        } else if (last) {
            g.blit(CtcCore.id("textures/gui/boss_banners/banner_siege_warden.png"), x + 2, y + 2, 11, 11, 0, 0, 64, 64, 64, 64);
            if (!now) g.fill(x + 2, y + 2, x + 13, y + 13, 0x80100C0A);
        } else {
            var font = Minecraft.getInstance().font;
            String s = String.valueOf(n);
            g.drawString(font, s, x + 8 - font.width(s) / 2, y + 4, now ? 0xFFFFFFFF : 0xFF8C7C68, now);
        }
    }

    private static void result(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        DrillInfo i = info;
        long age = System.currentTimeMillis() - at;
        if (i == null || i.state() == DrillInfo.FIGHT || mc.player == null || mc.options.hideGui || !hold && age > 8000) return;
        boolean won = i.state() == DrillInfo.WON;
        shown = 1;
        String title = won ? "Drill defended!" : "Not this time";
        var lines = mc.font.split(net.minecraft.network.chat.Component.literal(i.line()), W - 48);
        int h = 26 + lines.size() * 10, x = (g.guiWidth() - W) / 2, y = 12 - (hold ? 0 : (int) Math.max(0, (150 - age) / 6));
        plate(g, x, y, W, h);
        g.pose().pushPose();
        g.pose().translate(x + 6, y + h / 2f - 12, 0);
        g.pose().scale(1.5f, 1.5f, 1);
        g.renderItem(new ItemStack(won ? Seismic.CRATE.get() : CreateMachines.DRILL.get()), 0, 0);
        g.pose().popPose();
        g.drawString(mc.font, title, x + 38, y + 7, won ? GREEN : YELLOW, true);
        for (int k = 0; k < lines.size(); k++) g.drawString(mc.font, lines.get(k), x + 38, y + 19 + k * 10, CREAM, true);
    }

    private static void plate(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF70481C);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF70481C);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFDEA454);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xE61C171A);
        for (int[] c : new int[][] { { x + 3, y + 3 }, { x + w - 5, y + 3 }, { x + 3, y + h - 5 }, { x + w - 5, y + h - 5 } }) g.fill(c[0], c[1], c[0] + 2, c[1] + 2, 0xFFB07430);
    }

    private static void round(GuiGraphics g, int x, int y, int s, int c) {
        g.fill(x + 2, y, x + s - 2, y + 1, c);
        g.fill(x + 1, y + 1, x + s - 1, y + 2, c);
        g.fill(x, y + 2, x + s, y + s - 2, c);
        g.fill(x + 1, y + s - 2, x + s - 1, y + s - 1, c);
        g.fill(x + 2, y + s - 1, x + s - 2, y + s, c);
    }

    private static void small(GuiGraphics g, String s, int cx, int y, int c) {
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, s, -font.width(s) / 2, 0, c, true);
        g.pose().popPose();
    }
}
