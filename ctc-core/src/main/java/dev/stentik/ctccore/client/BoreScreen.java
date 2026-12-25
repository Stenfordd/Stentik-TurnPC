package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.TunnelBore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** 3.3: the Tunnel Bore's screen: start / stop, how long the tunnel gets, what one piece needs, and the list of voided items. */
public class BoreScreen extends Screen {
    private static final int W = 250, H = 222, SIDE = 118;   // SIDE = the panel on the right with the preview
    private TunnelBore.View v;
    private int x, y, age;
    private EditBox number;
    private boolean filling;
    private SteamButton go, shorter, longer, mode, ghost, before, after, clear, flip;
    /** 3.5.2: the bore's own storage or the usual page; null = what fits to the piece. */
    private Boolean tab;
    private int scroll;
    private static final int COLS = 4, LINES = 5, CW = 57, CH = 21;
    /** 3.4: the built-in pieces, id = -1 - index (BoreSchematic.Piece). */
    private static final String[] PIECES = { "Tunnel", "Station", "Crossing", "Exit", "Workshop", "Turn 45\u00b0 left", "Turn 45\u00b0 right", "Turn 90\u00b0 left", "Turn 90\u00b0 right", "Switch left", "Switch right", "Ramp down", "Ramp up",
            "Glass tunnel", "Depot, 2 tracks", "Depot, 3 tracks", "Depot, 4 tracks", "Depot, 5 tracks", "Depot, 6 tracks", "Split", "Double tunnel", "Double glass", "Double turn left", "Double turn right", "Merge", "Mine 5 x 5", "Mine 7 x 7", "Mine 9 x 9", "Mine 15 x 15",
            "Tunnel at 45\u00b0", "Tunnel at 45\u00b0", "Glass at 45\u00b0", "Glass at 45\u00b0", "Turn 45\u00b0 left", "Turn 45\u00b0 right", "Turn 45\u00b0 left", "Turn 45\u00b0 right" };
    private static final String DEPOT = "Straight on in the middle, and tracks to park whole trains on";
    private static final String[] TIPS = { "Plain tunnel, as long as you want", "Two platforms, 35 blocks long", "A round hall, ways out on all four sides", "Stairs to the surface, 27 blocks up on the left",
            "A hall to build trains in: two side tracks, a pit and tools", "The line goes on at an angle; turn again for 90\u00b0", "The line goes on at an angle; turn again for 90\u00b0", "A wide quarter turn to the left", "A wide quarter turn to the right",
            "Straight on, and a second way to the left", "Straight on, and a second way to the right", "10 blocks down over 40 blocks", "10 blocks up over 40 blocks", "For the sea: the water stays outside",
            DEPOT, DEPOT, DEPOT, DEPOT, DEPOT, "One track becomes two", "Two tracks side by side", "Two tracks under glass", "A quarter turn to the left with two tracks", "A quarter turn to the right with two tracks", "Two tracks become one", "Only digs and builds nothing", "Only digs. Needs the Cutter Ring 7 x 7", "Only digs. Needs the Cutter Ring 9 x 9 and four times the power of the 5 x 5", "Only digs. Needs the Cutter Ring 15 x 15 and twelve times the power of the 5 x 5",
            "Plain tunnel, as long as you want", "Plain tunnel, as long as you want", "The water stays outside", "The water stays outside", "And one more half turn", "And one more half turn", "And one more half turn", "And one more half turn" };
    private static final int CHOICE = 29, ROWS = H + 18;   // how many can be chosen; the panel on the right is a little higher
    private EditBox amount;   // how long the piece on the list gets
    private static String many = "64";
    private SteamButton back, on, add, side;
    private static int pick;   // the piece the + adds to the route
    private static final java.util.Set<Integer> ENDLESS = java.util.Set.of(0, 13, 20, 21, 25, 26, 27, 28, 29, 30, 31, 32);
    private final List<SteamButton> move = new ArrayList<>();

    private BoreScreen(TunnelBore.View v) {
        super(Component.literal("Tunnel Bore"));
        this.v = v;
    }

    public static void show(TunnelBore.View v) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof BoreScreen s && s.v.pos().equals(v.pos())) s.set(v);
        else if (v.open()) mc.setScreen(new BoreScreen(v));
    }

    private void set(TunnelBore.View v) {
        this.v = v;
        if (BoreGhost.shown(v.pos())) BoreGhost.show(v.pos(), spot());
        label();
    }

    /** The next piece: behind what is built already, in Schematic Mode always the whole thing. */
    private BoreGhost.Spot spot() {
        var dir = net.minecraft.core.Direction.from2DDataValue(v.dir());
        int on = v.once() || v.len() == 0 ? 0 : v.done() / v.len() * v.len(), shear = dev.stentik.ctccore.BoreSchematic.shear(v.id());
        return new BoreGhost.Spot(v.id(), v.at().relative(dir, on).relative(dir.getClockWise(), on * shear), dir);
    }

    private static int step() {
        return hasControlDown() ? 128 : hasShiftDown() ? 16 : 1;
    }

    private void length(int by) {
        send(TunnelBore.Act.LENGTH, ItemStack.EMPTY, Math.max(1, Math.min(TunnelBore.MAX_TUNNEL, v.limit() + by)));
    }

    private void send(int action, ItemStack s) {
        send(action, s, 0);
    }

    private void send(int action, ItemStack s, int value) {
        PacketDistributor.sendToServer(new TunnelBore.Act(v.pos(), action, s, value));
    }

    @Override
    protected void init() {
        x = (width - W - SIDE - 4) / 2;
        y = (height - ROWS) / 2;
        go = addRenderableWidget(new SteamButton(x + W - 70, y + 20, 60, 20, Component.empty(), b -> send(TunnelBore.Act.START, ItemStack.EMPTY)));
        shorter = addRenderableWidget(new SteamButton(x + W - 70, y + 44, 18, 16, Component.literal("-"), b -> length(-step())));
        longer = addRenderableWidget(new SteamButton(x + W - 28, y + 44, 18, 16, Component.literal("+"), b -> length(step())));
        number = addRenderableWidget(new EditBox(font, x + W - 49, y + 48, 22, 10, Component.literal("Length")));
        number.setMaxLength(4);
        number.setBordered(false);
        number.setTextColor(0xFFD27A);
        number.setFilter(t -> t.matches("[0-9]*"));
        number.setResponder(t -> {
            if (!filling && !t.isEmpty()) send(TunnelBore.Act.LENGTH, ItemStack.EMPTY, Integer.parseInt(t));
        });
        int px = x + W + 4;
        before = addRenderableWidget(new SteamButton(px + 6, y + 3, 16, 14, Component.literal("<"), b -> piece(-1)));
        after = addRenderableWidget(new SteamButton(px + SIDE - 22, y + 3, 16, 14, Component.literal(">"), b -> piece(1)));
        back = addRenderableWidget(new SteamButton(px + 6, y + 201, 14, 14, Component.literal("<"), b -> choose(-1)));
        on = addRenderableWidget(new SteamButton(px + SIDE - 20, y + 201, 14, 14, Component.literal(">"), b -> choose(1)));
        add = addRenderableWidget(new SteamButton(px + 46, y + 219, 48, 14, Component.literal("Add"), b -> send(TunnelBore.Act.THEN, ItemStack.EMPTY, pick + 1 | (many.isEmpty() ? 64 : Integer.parseInt(many)) << 8)));
        amount = addRenderableWidget(new EditBox(font, px + 9, y + 222, 32, 10, Component.literal("Blocks")));
        amount.setMaxLength(4);
        amount.setBordered(false);
        amount.setTextColor(0xFFD27A);
        amount.setFilter(t -> t.matches("[0-9]*"));
        amount.setValue(many);
        amount.setResponder(t -> many = t);
        side = addRenderableWidget(new SteamButton(px + 6, y + 164, SIDE - 12, 14, Component.literal("Go on at the other end"), b -> send(TunnelBore.Act.SIDE, ItemStack.EMPTY)));
        clear = addRenderableWidget(new SteamButton(px + SIDE - 20, y + 219, 14, 14, Component.literal("x"), b -> send(TunnelBore.Act.CLEAR, ItemStack.EMPTY)));
        mode = addRenderableWidget(new SteamButton(px + 6, y + 112, SIDE - 12, 18, Component.empty(), b -> send(TunnelBore.Act.MODE, ItemStack.EMPTY)));
        ghost = addRenderableWidget(new SteamButton(px + 6, y + 132, SIDE - 12, 18, Component.empty(), b -> {
            BoreGhost.show(v.pos(), BoreGhost.shown(v.pos()) ? null : spot());
            label();
        }));
        flip = addRenderableWidget(new SteamButton(x + W - 62, y + 88, 54, 13, Component.empty(), b -> {
            tab = !stock();
            label();
        }));
        move.clear();
        String[] names = { "<", ">", "^", "v" };
        int[] acts = { TunnelBore.Act.LEFT, TunnelBore.Act.RIGHT, TunnelBore.Act.UP, TunnelBore.Act.DOWN };
        for (int i = 0; i < 4; i++) {
            int act = acts[i];
            move.add(addRenderableWidget(new SteamButton(px + 6 + i * 27, y + 164, 25, 14, Component.literal(names[i]), b -> send(act, ItemStack.EMPTY))));
        }
        label();
    }

    private void choose(int by) {
        pick = Math.floorMod(pick + by, CHOICE);
        label();
    }

    /** The page with what is in the bore itself. */
    private boolean stock() {
        return (digs() || !v.stock().isEmpty()) && (tab == null ? digs() : tab);
    }

    private int lines() {
        return Math.max(0, (v.stock().size() + COLS - 1) / COLS - LINES);
    }

    /** The slot of the storage under the mouse, or -1. */
    private int cell(double mx, double my) {
        int cx = (int) Math.floor((mx - x - 8) / CW), cy = (int) Math.floor((my - y - 103) / CH), i = (cy + scroll) * COLS + cx;
        return stock() && cx >= 0 && cx < COLS && cy >= 0 && cy < LINES && i < v.stock().size() ? i : -1;
    }

    private boolean box(int i, double mx) {
        return !v.into().get(i).isEmpty() && mx >= x + 8 + i % COLS * CW + 42;
    }

    private static String many(long n) {
        return n < 10000 ? String.valueOf(n) : n < 1000000 ? n / 1000 + (n < 100000 ? "." + n / 100 % 10 : "") + "k" : n / 1000000 + "." + n / 100000 % 10 + "M";
    }

    /** It only digs: there is nothing it needs. */
    private boolean digs() {
        return v.id() <= -26 && v.id() >= -29;
    }

    /** The piece before or after this one. */
    private void piece(int by) {
        if (v.id() < 0) send(TunnelBore.Act.PIECE, ItemStack.EMPTY, by == 1 ? 1 : 0);
    }

    private void label() {
        if (go == null) return;
        boolean ours = v.id() < 0;
        before.visible = after.visible = clear.visible = back.visible = on.visible = add.visible = ours;
        before.active = after.active = !v.running();
        clear.active = !v.route().isEmpty();
        amount.visible = ours && ENDLESS.contains(pick);
        side.visible = ours && v.ends();
        side.active = !v.running();
        scroll = Math.max(0, Math.min(scroll, lines()));
        flip.visible = digs() || !v.stock().isEmpty();
        flip.setMessage(Component.literal(!stock() ? "Storage" : digs() ? "Void list" : "Material"));
        go.setMessage(Component.literal(v.running() ? "Stop" : "Start"));
        mode.setMessage(Component.literal(v.once() ? "Schematic Mode" : "Tunnel Mode"));
        mode.active = !v.running();
        shorter.visible = longer.visible = number.visible = !v.once();   // a schematic is always built whole
        if (!number.isFocused() || number.getValue().isEmpty()) {
            filling = true;
            number.setValue(String.valueOf(v.limit()));
            filling = false;
        }
        ghost.setMessage(Component.literal(BoreGhost.shown(v.pos()) ? "Hide in the world" : "Show in the world"));
        ghost.active = v.id() != 0;
        for (SteamButton b : move) {
            b.active = !v.running() && v.done() == 0 && v.offset() == 0 && v.id() != 0;
            b.visible = !side.visible;
        }
        mode.active = !v.running() && (!ours || !v.once() || ENDLESS.contains(-v.id() - 1));
    }

    @Override
    public void tick() {
        if (++age % 20 == 0) send(TunnelBore.Act.STAY, ItemStack.EMPTY);
        if (minecraft.player == null || minecraft.player.distanceToSqr(v.pos().getCenter()) > 64) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        CtcUi.panel(g, x, y, W, H);
        int px = x + W + 4;
        CtcUi.panel(g, px, y, SIDE, ROWS);
        if (v.id() < 0 && ENDLESS.contains(pick)) CtcUi.inset(g, px + 6, y + 219, 37, 14);
        CtcUi.inset(g, px + 6, y + 19, SIDE - 12, 90);
        CtcUi.inset(g, x + 6, y + 5, W - 12, 12);
        CtcUi.inset(g, x + 8, y + 64, W - 16, 24);
        if (stock()) for (int i = 0; i < COLS * LINES; i++) CtcUi.inset(g, x + 8 + i % COLS * CW, y + 103 + i / COLS * CH, CW - 1, CH - 1);
        else if (!digs()) for (int i = 0; i < 18; i++) CtcUi.inset(g, x + 8 + i % 6 * 19, y + 101 + i / 6 * 19, 18, 18);
        if (!stock()) for (int i = 0; i < TunnelBore.VOIDS; i++) CtcUi.inset(g, x + 130 + i % 6 * 19, y + 101 + i / 6 * 19, 18, 18);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, title, x + W / 2, y + 7, 0xFFE8C860);
        g.drawString(font, v.plan(), x + 10, y + 22, 0xFFF2F0E6, false);
        String speed = v.ticks() == 0 ? "No rotation" : "1 block every " + (v.ticks() >= 100 ? v.ticks() / 20 : Math.round(v.ticks() / 2f) / 10f) + " s";
        g.drawString(font, speed, x + 10, y + 33, v.ticks() == 0 ? 0xFFFF9A6A : 0xFFB8AFA6, false);
        int px = x + W + 4;
        g.drawCenteredString(font, v.id() < 0 ? PIECES[Math.min(PIECES.length, -v.id()) - 1] : v.once() ? "Built once" : "Next piece", px + SIDE / 2, y + 6, 0xFFFFD27A);
        if (v.id() == 0) g.drawCenteredString(font, "No plan", px + SIDE / 2, y + 60, 0xFF8C837B);
        else if (!BoreGhost.draw(g, v.id(), px + 7, y + 20, SIDE - 14, 88, age + partial)) g.drawCenteredString(font, "Loading...", px + SIDE / 2, y + 60, 0xFF8C837B);
        g.drawString(font, v.done() == 0 && v.offset() == 0 ? "Move the start:" : v.offset() > 0 ? "Line so far: " + (v.offset() + v.done()) : "Start is fixed now", px + 7, y + 154, 0xFF8C837B, false);
        if (v.id() < 0) {
            String next = "Then: " + (v.route().isEmpty() ? "nothing yet" : v.route());
            var rows = font.split(Component.literal(next), SIDE - 14);
            for (int i = 0; i < Math.min(2, rows.size()); i++) g.drawString(font, rows.get(i), px + 7, y + 181 + i * 9, v.route().isEmpty() ? 0xFF8C837B : 0xFFF2F0E6, false);
            String name = PIECES[pick];
            float k = Math.min(1, 76f / font.width(name));
            g.pose().pushPose();
            g.pose().translate(px + SIDE / 2f, y + 208 - 4 * k, 0);
            g.pose().scale(k, k, 1);
            g.drawCenteredString(font, name, 0, 0, 0xFFFFD27A);
            g.pose().popPose();
        } else g.drawString(font, v.once() ? "Builds it whole" : "Repeats the piece", px + 7, y + 186, 0xFF8C837B, false);
        g.drawString(font, (v.once() ? "Built: " : "Tunnel: ") + v.done() + " of", x + 10, y + 48, 0xFFF2F0E6, false);
        if (v.once()) g.drawCenteredString(font, v.limit() + " (all)", x + W - 40, y + 48, 0xFFFFD27A);
        CtcUi.bar(g, x + 84, y + 48, 86, 8, Math.min(1, v.done() / (float) Math.max(1, v.limit())), 0xFFE0A040);
        var lines = font.split(Component.literal(v.status()), W - 24);
        for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), x + 12, y + (lines.size() == 1 ? 72 : 67) + i * 10, v.bad() ? 0xFFFF8A6A : 0xFF9BE07A, false);
        List<Component> tip = null;
        boolean stock = stock();
        if (stock) tip = stock(g, mx, my);
        else {
            if (digs()) {
                var text = font.split(Component.literal("What is on this list never gets into the bore, or only one stack of it."), 112);
                for (int i = 0; i < text.size(); i++) g.drawString(font, text.get(i), x + 9, y + 103 + i * 10, 0xFF8C837B, false);
            } else g.drawString(font, "One piece needs", x + 9, y + 91, 0xFFC9A860, false);
            g.drawString(font, "Void these", x + 131, y + 91, 0xFFC9A860, false);
        }
        for (int i = 0; !stock && i < v.need().size() && i < 18; i++) {
            int sx = x + 9 + i % 6 * 19, sy = y + 102 + i / 6 * 19, need = v.have().get(i * 2), have = v.have().get(i * 2 + 1);
            ItemStack s = v.need().get(i);
            g.renderItem(s, sx, sy);
            count(g, need > 999 ? need / 1000 + "k" : String.valueOf(need), sx, sy, have >= need ? 0xFF9BE07A : 0xFFFF8A6A);
            if (in(mx, my, sx, sy)) tip = List.of(s.getHoverName(), Component.literal("Needs " + need + ", in the storage " + have).withStyle(have >= need ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        for (int i = 0; !stock && i < v.voids().size() && i < TunnelBore.VOIDS; i++) {
            int sx = x + 131 + i % 6 * 19, sy = y + 102 + i / 6 * 19;
            boolean keep = v.keep().get(i) == 1;
            ItemStack s = v.voids().get(i);
            g.renderItem(s, sx, sy);
            count(g, keep ? "64" : "0", sx, sy, keep ? 0xFFFFD27A : 0xFFC77DFF);
            if (in(mx, my, sx, sy)) tip = List.of(s.getHoverName(), Component.literal(keep ? "Keeps one stack, the rest is voided" : "All of it is voided").withStyle(ChatFormatting.GRAY),
                    Component.literal("Click to change, right-click to remove").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (!stock) g.drawString(font, "Click one of these to void it:", x + 9, y + 165, 0xFF8C837B, false);
        List<ItemStack> mine = mine();
        for (int i = 0; !stock && i < mine.size(); i++) {
            int sx = x + 9 + i % 12 * 19 + (i % 12 > 5 ? 8 : 0), sy = y + 178 + i / 12 * 19;
            if (in(mx, my, sx, sy)) g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0x60FFFFFF);
            g.renderItem(mine.get(i), sx, sy);
            if (in(mx, my, sx, sy)) tip = List.of(mine.get(i).getHoverName(), Component.literal("Click: put it on the void list").withStyle(ChatFormatting.GRAY));
        }
        if (tip == null && !v.once() && mx >= x + W - 72 && mx < x + W - 8 && my >= y + 44 && my < y + 60)
            tip = List.of(Component.literal("How long the tunnel gets, 1 to 2048 blocks"), Component.literal("Type it, or - and +: 1, with Shift 16, with Ctrl 128").withStyle(ChatFormatting.GRAY),
                    Component.literal("It may end in the middle of a piece").withStyle(ChatFormatting.DARK_GRAY));
        if (v.id() < 0) {
            if (mx >= px + 6 && mx < px + SIDE - 20 && my >= y + 201 && my < y + 235)
                tip = List.of(Component.literal("Then: " + PIECES[pick]), Component.literal(TIPS[pick]).withStyle(ChatFormatting.GRAY), Component.literal(ENDLESS.contains(pick) ? "Type how many blocks, then Add" : "Add puts it behind the rest").withStyle(ChatFormatting.DARK_GRAY));
            if (side.visible && mx >= px + 6 && mx < px + SIDE - 6 && my >= y + 164 && my < y + 178)
                tip = List.of(Component.literal("Behind a switch the line has two ends"), Component.literal("The bore goes on at the other one, click again to come back").withStyle(ChatFormatting.GRAY));
            if (mx >= px + 22 && mx < px + SIDE - 22 && my >= y + 3 && my < y + 17) tip = List.of(Component.literal(PIECES[-v.id() - 1]), Component.literal(TIPS[-v.id() - 1]).withStyle(ChatFormatting.GRAY));
            if (!v.route().isEmpty() && mx >= px + 6 && mx < px + SIDE - 6 && my >= y + 180 && my < y + 200) tip = List.of(Component.literal("After this piece:"), Component.literal(v.route()).withStyle(ChatFormatting.GRAY));
        }
        if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    /** What is in the bore: one slot for every item, and a box to tick where nine of it can be pressed into the next one. */
    private List<Component> stock(GuiGraphics g, int mx, int my) {
        boolean locked = v.ticks() == 0;
        long all = 0;
        for (long n : v.many()) all += n;
        g.drawString(font, locked ? "Locked: it needs rotation" : "In the bore: " + many(all), x + 9, y + 91, locked ? 0xFFFF8A6A : 0xFFC9A860, false);
        List<Component> tip = null;
        int over = cell(mx, my);
        for (int i = scroll * COLS; i < Math.min(v.stock().size(), (scroll + LINES) * COLS); i++) {
            int cx = x + 8 + i % COLS * CW, cy = y + 103 + (i / COLS - scroll) * CH;
            ItemStack s = v.stock().get(i), to = v.into().get(i);
            long n = v.many().get(i);
            boolean on = (v.marks().get(i) & 1) != 0;
            int ring = v.marks().get(i) >> 1;
            if (i == over && !locked && !box(i, mx)) g.fill(cx + 1, cy + 1, cx + CW - 2, cy + CH - 2, 0x30FFFFFF);
            g.renderItem(s, cx + 2, cy + 2);
            String t = many(n);
            float k = Math.min(1, 23f / font.width(t));
            g.pose().pushPose();
            g.pose().translate(cx + 20, cy + 10 - 4 * k, 200);
            g.pose().scale(k, k, 1);
            g.drawString(font, t, 0, 0, 0xFFF2F0E6, true);
            g.pose().popPose();
            if (!to.isEmpty()) {
                int bx = cx + 45, by = cy + 6;
                g.fill(bx, by, bx + 8, by + 8, i == over && box(i, mx) ? 0xFFF2F0E6 : 0xFF8C837B);
                g.fill(bx + 1, by + 1, bx + 7, by + 7, 0xFF1B191F);
                if (on) g.fill(bx + 2, by + 2, bx + 6, by + 6, ring > 0 ? 0xFF7A5A34 : 0xFFE0A040);
            }
            if (locked) g.fill(cx + 1, cy + 1, cx + CW - 2, cy + CH - 2, 0x90141218);
            if (i != over) continue;
            tip = new ArrayList<>();
            if (box(i, mx)) {
                tip.add(Component.literal("Press nine into " + to.getHoverName().getString() + ": " + (on ? "on" : "off")));
                if (ring > 0) tip.add(Component.literal("Needs the Cutter Ring " + new String[] { "7 x 7", "9 x 9", "15 x 15" }[Math.min(3, ring) - 1] + " in the bore").withStyle(ChatFormatting.RED));
                tip.add(Component.literal("Click to turn it " + (on ? "off" : "on")).withStyle(ChatFormatting.GRAY));
            } else {
                tip.add(s.getHoverName());
                tip.add(Component.literal(String.format(java.util.Locale.ROOT, "%,d", n).replace(',', ' ')).withStyle(ChatFormatting.GOLD));
                tip.add(Component.literal(locked ? "Give the bore rotation to open it" : "Click: a stack, right-click: one, Shift: all that fits").withStyle(ChatFormatting.GRAY));
            }
        }
        if (v.stock().isEmpty()) {
            g.drawCenteredString(font, "Nothing here yet. What it digs stays in the bore.", x + W / 2, y + 140, 0xFFB8AFA6);
            g.drawCenteredString(font, "Take it by hand, or with a Funnel or a Chute.", x + W / 2, y + 151, 0xFFB8AFA6);
        }
        if (lines() > 0) {
            int h = LINES * CH - 1, bar = Math.max(10, h * LINES / (LINES + lines()));
            g.fill(x + 238, y + 103, x + 241, y + 103 + h, 0xFF1B191F);
            g.fill(x + 238, y + 103 + (h - bar) * scroll / lines(), x + 241, y + 103 + (h - bar) * scroll / lines() + bar, 0xFFC9A860);
        }
        g.drawString(font, "Break the bore and all of this is gone.", x + 9, y + 210, 0xFF8C837B, false);
        return tip;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (!stock() || lines() == 0 || mx > x + W) return super.mouseScrolled(mx, my, dx, dy);
        scroll = Math.max(0, Math.min(lines(), scroll - (int) Math.signum(dy)));
        return true;
    }

    /** The different blocks in the player's inventory, stackable ones only, the usual digging rubbish first. */
    private List<ItemStack> mine() {
        List<ItemStack> out = new ArrayList<>();
        for (String id : new String[] { "cobblestone", "cobbled_deepslate", "dirt", "gravel", "tuff", "andesite", "diorite", "granite" }) {
            ItemStack s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(id)));
            if (v.voids().stream().noneMatch(q -> q.is(s.getItem()))) out.add(s);
        }
        if (minecraft != null && minecraft.player != null) for (ItemStack s : minecraft.player.getInventory().items)
            if (!s.isEmpty() && s.getMaxStackSize() > 1 && out.stream().noneMatch(o -> o.is(s.getItem())) && v.voids().stream().noneMatch(o -> o.is(s.getItem()))) out.add(s.copyWithCount(1));
        return out.size() > 24 ? out.subList(0, 24) : out;
    }

    private void count(GuiGraphics g, String t, int sx, int sy, int color) {
        g.pose().pushPose();
        g.pose().translate(sx + 17 - font.width(t) * 0.75f, sy + 11, 200);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(font, t, 0, 0, color, true);
        g.pose().popPose();
    }

    private static boolean in(double mx, double my, int sx, int sy) {
        return mx >= sx - 1 && mx < sx + 17 && my >= sy - 1 && my < sy + 17;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((number.isFocused() || amount.isFocused()) && (key == 257 || key == 335)) {
            setFocused(null);
            label();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int c = cell(mx, my);
        if (c >= 0) {
            if (box(c, mx)) send(TunnelBore.Act.PRESS, v.stock().get(c));
            else if (v.ticks() != 0) send(TunnelBore.Act.TAKE, v.stock().get(c), hasShiftDown() ? 2 : button == 1 ? 1 : 0);
            return true;
        }
        if (stock()) return super.mouseClicked(mx, my, button);
        for (int i = 0; i < v.voids().size(); i++) if (in(mx, my, x + 131 + i % 6 * 19, y + 102 + i / 6 * 19)) {
            send(button == 1 ? TunnelBore.Act.UNVOID : TunnelBore.Act.VOID, v.voids().get(i));
            return true;
        }
        List<ItemStack> mine = mine();
        for (int i = 0; i < mine.size(); i++) if (in(mx, my, x + 9 + i % 12 * 19 + (i % 12 > 5 ? 8 : 0), y + 178 + i / 12 * 19)) {
            send(TunnelBore.Act.VOID, mine.get(i));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
}
