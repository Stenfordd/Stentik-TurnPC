package dev.stentik.ctccore.client;

import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** The zone selector: the list on the left, the chosen zone on the right. Opened from the FTB buttons in the inventory or with /zones. */
public class ZoneScreen extends Screen {
    private static final int W = 356, H = 214, LIST = 168, ROW = 18, ROWS = 8;
    private static int picked, scroll;
    private int x, y, leftOf = -2;
    private EditBox name;
    private final EditBox[] num = new EditBox[6];
    private boolean filling;
    private String msg = "";

    public ZoneScreen() {
        super(Component.literal("Zone Selector"));
    }

    /** Called by the FTB sidebar button. */
    public static void open() {
        Minecraft.getInstance().setScreen(new ZoneScreen());
    }

    private static Component t(String s) {
        return Component.literal(s);
    }

    private Zones.Zone zone() {
        List<Zones.Zone> l = Zones.here();
        return l.isEmpty() ? null : l.get(Math.max(0, Math.min(picked, l.size() - 1)));
    }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        addRenderableWidget(new SteamButton(x + 8, y + 24, 38, 16, t("New"), b -> add()));
        addRenderableWidget(new SteamButton(x + 49, y + 24, 46, 16, t("Import"), b -> paste()));
        addRenderableWidget(new SteamButton(x + 98, y + 24, 46, 16, t("Export"), b -> copy()));
        addRenderableWidget(new SteamButton(x + 147, y + 24, 29, 16, t(Zones.here().stream().anyMatch(z -> z.on) ? "Hide" : "Show"), b -> {
            boolean on = Zones.here().stream().noneMatch(z -> z.on);
            Zones.here().forEach(z -> z.on = on);
            changed();
        }));
        Zones.Zone z = zone();
        if (z == null) return;
        int ex = x + LIST + 18;
        filling = true;
        name = addRenderableWidget(new EditBox(font, ex, y + 40, 158, 14, t("Name")));
        name.setMaxLength(32);
        name.setValue(z.name);
        name.setResponder(s -> {
            if (!filling && !s.isBlank()) {
                zone().name = s.replace('|', ' ').trim();
                Zones.save();
            }
        });
        for (int i = 0; i < 6; i++) {
            int k = i;
            num[i] = addRenderableWidget(new EditBox(font, ex + (i % 3) * 38, y + 86 + (i / 3) * 34, 36, 14, t("xyz".substring(i % 3, i % 3 + 1))));
            num[i].setMaxLength(7);
            num[i].setFilter(s -> s.matches("-?[0-9]*"));
            num[i].setValue(String.valueOf((i < 3 ? z.a : z.b)[i % 3]));
            num[i].setResponder(s -> {
                if (filling || s.isEmpty() || s.equals("-")) return;
                (k < 3 ? zone().a : zone().b)[k % 3] = Integer.parseInt(s);
                leftOf = -2;
                Zones.save();
            });
        }
        filling = false;
        for (int i = 0; i < 2; i++) {
            int k = i;
            addRenderableWidget(new SteamButton(ex + 115, y + 72 + i * 34, 43, 13, t("Look"), b -> corner(k, looked())));
            addRenderableWidget(new SteamButton(ex + 115, y + 87 + i * 34, 43, 13, t("Feet"), b -> corner(k, minecraft.player.blockPosition())));
        }
        addRenderableWidget(new SteamButton(ex, y + 142, 92, 16, t(switch (z.kind) {
            case DIG -> "Dig out";
            case KEEP -> "Do not touch";
            case MARK -> "Marked place";
        }), b -> {
            zone().kind = zone().kind.next();
            changed();
        }));
        addRenderableWidget(new SteamButton(ex + 96, y + 142, 62, 16, t("Delete"), b -> {
            Zones.here().remove(zone());
            picked = Math.max(0, picked - 1);
            changed();
        }));
        leftOf = -2;
    }

    private void changed() {
        Zones.save();
        rebuildWidgets();
    }

    private BlockPos looked() {
        HitResult h = minecraft.player.pick(96, 1, false);
        return h instanceof BlockHitResult b && h.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : minecraft.player.blockPosition();
    }

    private void corner(int k, BlockPos p) {
        int[] c = k == 0 ? zone().a : zone().b;
        c[0] = p.getX();
        c[1] = p.getY();
        c[2] = p.getZ();
        changed();
    }

    private void add() {
        Zones.Zone z = new Zones.Zone();
        List<Zones.Zone> l = Zones.here();
        z.name = "Zone " + (l.size() + 1);
        z.color = Zones.COLORS[l.size() % Zones.COLORS.length];
        z.dim = Zones.dim();
        BlockPos p = looked();
        z.a = new int[] { p.getX(), p.getY(), p.getZ() };
        z.b = z.a.clone();
        l.add(z);
        picked = l.size() - 1;
        scroll = Math.max(0, l.size() - ROWS);
        changed();
    }

    private void paste() {
        int n = Zones.read(minecraft.keyboardHandler.getClipboard());
        msg = n > 0 ? n + " zones added" : "No zones in the clipboard";
        rebuildWidgets();
    }

    private void copy() {
        minecraft.keyboardHandler.setClipboard(Zones.here().stream().map(Zones.Zone::line).collect(Collectors.joining("\n")));
        msg = Zones.here().size() + " zones copied";
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x50000000);   // no blur: the zones stay visible behind it
        CtcUi.panel(g, x, y, W, H);
        CtcUi.header(g, x + 5, y + 5, W - 10, 15);
        CtcUi.inset(g, x + 7, y + 44, LIST + 2, ROWS * ROW + 4);
        g.drawString(font, title, x + 11, y + 9, 0xFFE8C860, false);
        g.drawString(font, msg, x + W - 11 - font.width(msg), y + 9, 0xFF7FE0A0, false);
        List<Zones.Zone> l = Zones.here();
        scroll = Math.max(0, Math.min(scroll, l.size() - ROWS));
        for (int i = 0; i < ROWS && i + scroll < l.size(); i++) {
            Zones.Zone z = l.get(i + scroll);
            int ry = y + 46 + i * ROW;
            boolean sel = z == zone(), hover = mx >= x + 9 && mx < x + LIST + 7 && my >= ry && my < ry + ROW;
            if (sel || hover) g.fill(x + 9, ry, x + LIST + 7, ry + ROW - 1, sel ? 0x50E8C860 : 0x20FFFFFF);
            g.fill(x + 12, ry + 3, x + 23, ry + 14, 0xFF000000);
            g.fill(x + 13, ry + 4, x + 22, ry + 13, (z.on ? 0xFF000000 : 0x40000000) | z.rgb());
            boolean other = !z.dim.equals(Zones.dim());
            g.drawString(font, font.plainSubstrByWidth(z.name, 108), x + 27, ry + 5, z.on && !other ? 0xFFF2F0E6 : 0xFF7A7C88, false);
            String s = z.on ? "on" : "off";
            g.drawString(font, s, x + LIST + 3 - font.width(s), ry + 5, z.on ? 0xFF7ED957 : 0xFF8A8C98, false);
        }
        if (l.isEmpty()) {
            g.drawString(font, "No zones here yet.", x + 14, y + 52, 0xFF9A9CA8, false);
            g.drawWordWrap(font, t("New makes one where you look. Import takes zones you copied as text."), x + 14, y + 66, LIST - 14, 0xFF7A7C88);
        }
        g.drawString(font, l.size() > ROWS ? "Scroll for more. Click on/off to show it" : "Click on/off to show it", x + 10, y + H - 14, 0xFF7A7C88, false);
        Zones.Zone z = zone();
        if (z == null) return;
        int ex = x + LIST + 18;
        for (int i = 0; i < Zones.COLORS.length; i++) {
            int cx = ex + i * 15;
            g.fill(cx, y + 57, cx + 12, y + 69, z.color == Zones.COLORS[i] ? 0xFFF2F0E6 : 0xFF000000);
            g.fill(cx + 1, y + 58, cx + 11, y + 68, 0xFF000000 | Zones.COLORS[i]);
        }
        g.drawString(font, "Name", ex, y + 29, 0xFFC8A860, false);
        g.drawString(font, "Corner 1", ex, y + 75, 0xFFC8A860, false);
        g.drawString(font, "Corner 2", ex, y + 109, 0xFFC8A860, false);
        g.drawString(font, z.size(0) + " x " + z.size(1) + " x " + z.size(2) + " (" + String.format("%,d", z.volume()) + " blocks)", ex, y + 166, 0xFFB8BAC6, false);
        if (z.kind == Zones.Kind.DIG) {
            if (leftOf == -2) leftOf = Zones.left(z);
            g.drawString(font, leftOf < 0 ? "Go closer to count the rest" : leftOf == 0 ? "All dug out!" : String.format("Still to dig: %,d", leftOf), ex, y + 178, leftOf == 0 ? 0xFF7ED957 : 0xFFFFC266, false);
        } else g.drawString(font, z.kind == Zones.Kind.KEEP ? "Red: leave these blocks alone" : "Only shows the place", ex, y + 178, 0xFF8A8C98, false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int i = (int) Math.floor((my - y - 46) / ROW) + scroll;
        if (mx >= x + 9 && mx < x + LIST + 7 && my >= y + 46 && my < y + 46 + ROWS * ROW && i < Zones.here().size()) {
            Zones.Zone z = Zones.here().get(i);
            if (mx > x + LIST - 16) z.on = !z.on;
            picked = i;
            changed();
            return true;
        }
        Zones.Zone z = zone();
        int c = (int) Math.floor((mx - x - LIST - 18) / 15);
        if (z != null && my >= y + 57 && my < y + 69 && c >= 0 && c < Zones.COLORS.length) {
            z.color = Zones.COLORS[c];
            changed();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll -= (int) Math.signum(dy);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
