package dev.stentik.ctccore.client;

import java.util.List;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.StatBoard;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
    private static final int LINE = 11, NUM = 50, NAME = 100, TIME = 44, FAR = 52, TOP = 38, DIM = 0xFF9A9CA8, GOLD = 0xFFFFD45E, WHITE = 0xFFF2F0E6, GREY = 0xFF8A8C98;
    private static final ItemStack[] ICONS = { new ItemStack(Items.GRASS_BLOCK), new ItemStack(Items.STONE), new ItemStack(Items.DEEPSLATE), new ItemStack(Items.NETHERRACK), null };
    private static final String[] NAMES = { "Surface", "Stone", "Deepslate", "Nether", "Beyond" };
    private static final ItemStack CLOCK = new ItemStack(Items.CLOCK), COMPASS = new ItemStack(Items.COMPASS);
    private static StatBoard.Board board = new StatBoard.Board(false, List.of());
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
        int layers = board.beyond() ? 5 : 4, lines = rows.size() > 8 ? 1 : StatBoard.TITLES, row = lines * LINE + 4;
        int best = 60;
        for (var r : rows) for (int i = 0; i < Math.min(lines, r.titles().size()); i++) best = Math.max(best, mc.font.width(text(r.titles().get(i))) + 10);
        int right = NAME + layers * NUM + TIME + FAR, w = right + 14 + best, h = TOP + rows.size() * row + 6;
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
        for (int i = 0; i < layers; i++) head(g, mc, i == 4 ? space() : ICONS[i], NAMES[i], x + NAME + (i + 1) * NUM, y);
        head(g, mc, CLOCK, "Time", x + NAME + layers * NUM + TIME, y);
        head(g, mc, COMPASS, "Distance", x + right, y);
        g.drawString(mc.font, "Best at", x + right + 14, y + 24, 0xFFE8C860, false);
        int[] top = new int[5];
        int longest = 0, furthest = 0;
        for (var r : rows) {
            longest = Math.max(longest, r.played());
            furthest = Math.max(furthest, r.far());
            for (int i = 0; i < layers; i++) top[i] = Math.max(top[i], r.dug()[i]);
        }
        int ry = y + TOP;
        for (var r : rows) {
            g.fill(x + 7, ry - 2, x + w - 7, ry - 1, 0x22FFFFFF);
            if (r.id().equals(mc.player.getUUID())) g.fill(x + 6, ry - 1, x + w - 6, ry + row - 2, 0x28E8C860);
            int ty = ry + 1, mid = ry + (row - 11) / 2;   // titles from the top, everything else in the middle
            var info = mc.getConnection().getPlayerInfo(r.id());
            PlayerFaceRenderer.draw(g, info != null ? info.getSkin() : DefaultPlayerSkin.get(r.id()), x + 9, mid, 8);
            if (!r.online()) g.fill(x + 9, mid, x + 17, mid + 8, 0x90101014);
            int plain = r.online() ? WHITE : GREY;
            g.drawString(mc.font, mc.font.plainSubstrByWidth(r.name(), NAME - 24), x + 21, mid, plain, false);
            for (int i = 0; i < layers; i++) {
                int v = r.dug()[i];
                right(g, mc, number(v), x + NAME + (i + 1) * NUM, mid, v == 0 ? 0xFF565863 : v == top[i] ? GOLD : plain);
            }
            right(g, mc, time(r.played()), x + NAME + layers * NUM + TIME, mid, r.played() == longest ? GOLD : plain);
            right(g, mc, far(r.far()), x + right, mid, r.far() == furthest ? GOLD : plain);
            int n2 = Math.min(lines, r.titles().size());
            if (n2 == 1) ty = mid;
            for (int i = 0; i < n2; i++) {
                var t = r.titles().get(i);
                if (t.best() < 0 || t.best() >= StatBoard.Best.values().length) continue;
                var b = StatBoard.Best.values()[t.best()];
                g.drawString(mc.font, b.title, x + right + 14, ty + i * LINE, t.place() == 1 ? GOLD : 0xFFC9CBD6, false);
                g.drawString(mc.font, " " + b.write(t.value()), x + right + 14 + mc.font.width(b.title), ty + i * LINE, DIM, false);
            }
            ry += row;
        }
        g.pose().popPose();
    }

    /** A picture and its name, both ending at x. */
    private static void head(GuiGraphics g, Minecraft mc, ItemStack icon, String name, int x, int y) {
        g.renderItem(icon, x - 16, y + 6);
        right(g, mc, name, x, y + 24, 0xFFC9CBD6);
    }

    private static void right(GuiGraphics g, Minecraft mc, String s, int x, int y, int color) {
        g.drawString(mc.font, s, x - mc.font.width(s), y, color, false);
    }

    private static ItemStack space() {
        if (ICONS[4] == null) {
            var i = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("northstar", "moon_stone"));
            ICONS[4] = new ItemStack(i == Items.AIR ? Items.END_STONE : i);
        }
        return ICONS[4];
    }

    private static String text(StatBoard.Title t) {
        if (t.best() < 0 || t.best() >= StatBoard.Best.values().length) return "";
        var b = StatBoard.Best.values()[t.best()];
        return b.title + " " + b.write(t.value());
    }
}
