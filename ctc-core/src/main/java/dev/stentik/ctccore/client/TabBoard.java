package dev.stentik.ctccore.client;

import java.util.List;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.StatBoard;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

/** 3.8: {@link StatBoard} under the player list while TAB is held. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TabBoard {
    private static final int ROW = 12, NUM = 42, NAME = 96, TIME = 44, FAR = 48, GOLD = 0xFFFFD45E, WHITE = 0xFFF2F0E6, GREY = 0xFF8A8C98;
    private static final ItemStack[] ICONS = { new ItemStack(Items.STONE), new ItemStack(Items.DEEPSLATE), new ItemStack(Items.NETHERRACK), new ItemStack(Items.GRASS_BLOCK) };
    private static final ItemStack CLOCK = new ItemStack(Items.CLOCK), COMPASS = new ItemStack(Items.COMPASS);
    private static StatBoard.Board board = new StatBoard.Board(List.of());
    static long asked;
    /** Pictures: shown without the key. */
    static boolean always;

    private TabBoard() {
    }

    public static void show(StatBoard.Board b) {
        board = b;
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.TAB_LIST, CtcCore.id("stat_board"), TabBoard::draw);
    }

    private static String number(int n) {
        return n < 10_000 ? String.format(java.util.Locale.US, "%,d", n) : n < 1_000_000 ? String.format(java.util.Locale.US, "%.1fk", n / 1000.0) : String.format(java.util.Locale.US, "%.2fM", n / 1_000_000.0);
    }

    /** Time played: "45 min", "132 h". */
    private static String time(int min) {
        return min < 60 ? min + " min" : String.format(java.util.Locale.US, "%,d h", min / 60);
    }

    /** Distance: "850 m", "7.4 km", "1,204 km". */
    private static String far(int m) {
        return m < 1000 ? m + " m" : String.format(java.util.Locale.US, m < 100_000 ? "%,.1f km" : "%,.0f km", m / 1000.0);
    }

    private static void draw(GuiGraphics g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null || !always && !mc.options.keyPlayerList.isDown()) return;
        long now = System.currentTimeMillis();
        if (now - asked > 3000 && mc.getConnection().hasChannel(StatBoard.Ask.TYPE)) {
            asked = now;
            PacketDistributor.sendToServer(new StatBoard.Ask());
        }
        List<StatBoard.Row> rows = board.rows();
        if (rows.isEmpty()) return;
        // under the list of the game: ten pixels from the top, nine for each of its rows
        int n = mc.getConnection().getListedOnlinePlayers().size(), cols = 1, high = n;
        while (high > 20) high = (n + ++cols - 1) / cols;
        int y = mc.isLocalServer() && n <= 1 ? 10 : 10 + high * 9 + 8;
        int best = 60;
        for (var r : rows) best = Math.max(best, mc.font.width(text(r)) + 10);
        int w = NAME + 4 * NUM + TIME + FAR + 12 + best, h = 26 + rows.size() * ROW + 6;
        int x = (g.guiWidth() - w) / 2;
        float k = Math.min(1, Math.min((g.guiWidth() - 8f) / w, (g.guiHeight() - y - 30f) / h));   // small windows
        g.pose().pushPose();
        if (k < 1) {
            g.pose().translate(g.guiWidth() / 2f, y, 0);
            g.pose().scale(k, k, 1);
            g.pose().translate(-g.guiWidth() / 2f, -y, 0);
        }
        CtcUi.panel(g, x, y, w, h);
        g.drawString(mc.font, "Who dug the most", x + 9, y + 10, 0xFFE8C860, false);
        for (int i = 0; i < 4; i++) g.renderItem(ICONS[i], x + NAME + (i + 1) * NUM - 16, y + 5);
        g.renderItem(CLOCK, x + NAME + 4 * NUM + TIME - 16, y + 5);
        g.renderItem(COMPASS, x + NAME + 4 * NUM + TIME + FAR - 16, y + 5);
        g.drawString(mc.font, "Best at", x + NAME + 4 * NUM + TIME + FAR + 12, y + 10, 0xFFE8C860, false);
        int[] top = new int[4];
        int longest = 0, furthest = 0;
        for (var r : rows) { longest = Math.max(longest, r.played()); furthest = Math.max(furthest, r.dug()[4]); }
        for (var r : rows) for (int i = 0; i < 4; i++) top[i] = Math.max(top[i], r.dug()[i]);
        int ry = y + 25;
        for (var r : rows) {
            if (r.id().equals(mc.player.getUUID())) g.fill(x + 6, ry - 2, x + w - 6, ry + ROW - 2, 0x28E8C860);
            var info = mc.getConnection().getPlayerInfo(r.id());
            PlayerFaceRenderer.draw(g, info != null ? info.getSkin() : DefaultPlayerSkin.get(r.id()), x + 9, ry, 8);
            if (!r.online()) g.fill(x + 9, ry, x + 17, ry + 8, 0x90101014);
            g.drawString(mc.font, mc.font.plainSubstrByWidth(r.name(), NAME - 24), x + 21, ry, r.online() ? WHITE : GREY, false);
            for (int i = 0; i < 4; i++) {
                int v = r.dug()[i];
                String s = number(v);
                g.drawString(mc.font, s, x + NAME + (i + 1) * NUM - mc.font.width(s), ry, v == 0 ? 0xFF565863 : v == top[i] ? GOLD : r.online() ? WHITE : GREY, false);
            }
            String t = time(r.played());
            g.drawString(mc.font, t, x + NAME + 4 * NUM + TIME - mc.font.width(t), ry, r.played() == longest ? GOLD : r.online() ? WHITE : GREY, false);
            t = far(r.dug()[4]);
            g.drawString(mc.font, t, x + NAME + 4 * NUM + TIME + FAR - mc.font.width(t), ry, r.dug()[4] == furthest ? GOLD : r.online() ? WHITE : GREY, false);
            if (r.best() >= 0 && r.best() < StatBoard.Best.values().length) {
                var b = StatBoard.Best.values()[r.best()];
                int bx = x + NAME + 4 * NUM + TIME + FAR + 12;
                g.drawString(mc.font, b.title, bx, ry, r.place() == 1 ? GOLD : 0xFFC9CBD6, false);
                g.drawString(mc.font, " " + b.write(r.value()), bx + mc.font.width(b.title), ry, GREY, false);
            }
            ry += ROW;
        }
        g.pose().popPose();
    }

    private static String text(StatBoard.Row r) {
        if (r.best() < 0 || r.best() >= StatBoard.Best.values().length) return "";
        var b = StatBoard.Best.values()[r.best()];
        return b.title + " " + b.write(r.value());
    }
}
