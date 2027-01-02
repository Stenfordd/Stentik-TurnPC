package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.stentik.ctccore.CogBE;
import dev.stentik.ctccore.CogConfig;
import dev.stentik.ctccore.CogGoods;
import dev.stentik.ctccore.CogGoods.Good;
import dev.stentik.ctccore.CogMenu;
import dev.stentik.ctccore.CogZone.Bonus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** 3.8 the Grand Cog's screen: Power, Bonuses, Orders and the Service Platform. */
public class CogScreen extends AbstractContainerScreen<CogMenu> {
    private static final int TEXT = 0xE8C860, DIM = 0xC9A860, WHITE = 0xFFF4DC, GOOD = 0x6FE39B, BAD = 0xFF8A80, OFF = 0x8A7A5A, CYAN = 0xFF4FD8E8, VIOLET = 0xFF9A5CF0;
    private static final String[] PAGES = { "power", "bonuses", "orders", "platform" };
    private static final Item[] ICONS = { Items.LANTERN, Items.SHIELD, Items.SUNFLOWER, Items.FEATHER, Items.WHEAT, Items.SPYGLASS, Items.SUGAR, Items.GOLDEN_PICKAXE, Items.IRON_CHESTPLATE, Items.RABBIT_FOOT, Items.IRON_SWORD, Items.GHAST_TEAR };
    /** The page that was open last. */
    static int page;
    /** Pictures: open with the skins. */
    static boolean nextSkins;
    private SkinPanel skins;

    /** A place that can be clicked and says something. */
    private record Hot(int x, int y, int w, int h, java.util.function.IntConsumer act, List<Component> tip) {
        boolean has(double mx, double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    private final List<Hot> hots = new ArrayList<>();

    public CogScreen(CogMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = CogMenu.W;
        imageHeight = CogMenu.H;
        titleLabelX = 9;
    }

    private CogBE be() {
        return menu.be;
    }

    @Override
    protected void init() {
        super.init();
        menu.open = page == 2;
        if (skins != null) return;
        skins = new SkinPanel(menu.containerId, menu.skins, () -> be().skin(), 13, 15, (skin, t) -> {
            CogModel m = new CogModel(skin);
            m.camera(t, 0, 0, 60);
            m.free = true;
            m.moving(1, t * 1.4, .6, .4, .5, false);
            return List.of(CogRenderer.still(skin), m);
        }).cog();
        if (nextSkins) skins.open = true;
        nextSkins = false;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void send(int op, int a, int b) {
        PacketDistributor.sendToServer(new CogMenu.Act(op, Math.max(0, a), Math.max(0, b)));
        sound();
    }

    private void sound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static Component tr(String key, Object... with) {
        return Component.translatable("ctccore.cog." + key, with);
    }

    static String n(double v) {
        return String.format(Locale.US, "%,d", Math.round(v));
    }

    /** 32,768 as "32.8k" */
    static String k(double v) {
        return v < 10_000 ? n(v) : v < 999_950 ? String.format(Locale.US, v < 99_950 ? "%.1fk" : "%.0fk", v / 1000) : String.format(Locale.US, "%.2fM", v / 1_000_000);
    }

    private static Item item(Object id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse((String) id));
    }

    private void text(GuiGraphics g, Component c, int x, int y, float size, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size, size, 1);
        g.drawString(font, c, 0, 0, color, false);
        g.pose().popPose();
    }

    private void right(GuiGraphics g, Component c, int x, int y, float size, int color) {
        text(g, c, x - Math.round(font.width(c) * size), y, size, color);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, Component c, int lit, boolean can, int mx, int my, java.util.function.IntConsumer act, Component... tip) {
        CtcUi.button(g, x, y, w, h, lit, can && !skins.open && in(mx, my, x, y, w, h));
        float s = Math.min(1, (w - 8f) / Math.max(1, font.width(c)));
        text(g, c, Math.round(x + w / 2f - font.width(c) * s / 2), Math.round(y + h / 2f - 4 * s), s, can ? WHITE : OFF);
        hots.add(new Hot(x, y, w, h, can ? act : null, List.of(tip)));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        hots.clear();
        menu.open = page == 2;
        CtcUi.panel(g, x, y, imageWidth, imageHeight);
        CtcUi.inset(g, x + 5, y + 3, imageWidth - 10, 13);
        skins.tab(g, font, x + imageWidth - 45, y + 3, mx, my);
        for (int i = 0; i < 4; i++) {
            int p = i;
            CtcUi.tab(g, x + 8 + i * 65, y + 19, 64, 15, page == i);
            Component c = tr(PAGES[i]);
            g.drawString(font, c, x + 40 + i * 65 - font.width(c) / 2, y + 23, page == i ? WHITE : DIM, false);
            hots.add(new Hot(x + 8 + i * 65, y + 19, 64, 15, b -> { page = p; menu.open = p == 2; sound(); }, List.of()));
        }
        switch (page) {
            case 0 -> power(g, x, y, mx, my);
            case 1 -> bonuses(g, x, y, mx, my);
            case 2 -> orders(g, x, y, mx, my);
            default -> platform(g, x, y, mx, my);
        }
    }

    private void power(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        // the gauge: what the base uses, what the Cog takes, what is left, and what stays in reserve
        CtcUi.inset(g, x + 9, y + 38, 258, 62);
        int bx = x + 15, by = y + 45, bw = 246;
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 13, 0xFF120E0A);
        double made = Math.max(1, be.made);
        int a = (int) (bw * Math.min(1, be.others / made)), b = (int) (bw * Math.min(1, (be.others + be.takes - be.fromFe) / made)), r = (int) (bw * be.reserve / 100.0);
        g.fill(bx, by, bx + bw, by + 12, 0xFF2A2620);
        if (be.made > 0) {
            g.fill(bx, by, bx + a, by + 12, 0xFFB98A3C);
            g.fill(bx, by, bx + a, by + 3, 0xFFE2B45C);
            g.fill(bx + a, by, bx + Math.max(a, b), by + 12, VIOLET);
            g.fill(bx + a, by, bx + Math.max(a, b), by + 3, 0xFFC9A0FF);
            for (int i = 0; i < r; i += 3) g.fill(bx + bw - r + i, by, bx + bw - r + i + 1, by + 12, 0x60FF8A80);
        }
        hots.add(new Hot(bx, by, bw, 12, null, List.of(tr("gauge.tip"))));
        row(g, bx, y + 62, tr("made"), be.made, 0xFFF4DC);
        row(g, bx, y + 72, tr("base"), be.others, 0xE2B45C);
        row(g, bx, y + 82, tr("takes"), be.takes, 0xC9A0FF);
        row(g, bx + 128, y + 62, tr("for_goods"), be.making, 0xC9A0FF);
        row(g, bx + 128, y + 72, tr("from_fe"), be.fromFe, 0x7FC8FF);
        text(g, tr("battery", k(be.energy.getEnergyStored()), k(CogConfig.BATTERY.get())), bx + 128, y + 82, .75f, 0x7FC8FF);
        Component s = state();
        text(g, s, bx, y + 91, .75f, be.second || be.takes < 1 && be.made < 1 ? BAD : waiting() ? 0xFFB060 : GOOD);
        // what it may take
        boolean auto = be.limit == 0;
        button(g, x + 9, y + 104, 84, 16, tr(auto ? "auto" : "manual"), 0xFF6FE39B, true, mx, my, q -> send(CogMenu.LIMIT, auto ? 10_000 : 0, 0), tr("auto.tip"), tr("manual.tip"));
        if (!auto) {
            int step = hasShiftDown() ? 50_000 : hasControlDown() ? 1000 : 5000;
            button(g, x + 96, y + 104, 16, 16, Component.literal("-"), 0, true, mx, my, q -> send(CogMenu.LIMIT, Math.max(1000, be.limit - step), 0), tr("step.tip"));
            g.drawCenteredString(font, n(be.limit), x + 140, y + 108, WHITE);
            button(g, x + 168, y + 104, 16, 16, Component.literal("+"), 0, true, mx, my, q -> send(CogMenu.LIMIT, be.limit + step, 0), tr("step.tip"));
        } else text(g, tr("auto.short"), x + 98, y + 109, .7f, DIM);
        right(g, tr("reserve", be.reserve), x + 231, y + 109, .7f, DIM);
        button(g, x + 234, y + 104, 16, 16, Component.literal("-"), 0, true, mx, my, q -> send(CogMenu.RESERVE, be.reserve - 5, 0), tr("reserve.tip"));
        button(g, x + 251, y + 104, 16, 16, Component.literal("+"), 0, true, mx, my, q -> send(CogMenu.RESERVE, be.reserve + 5, 0), tr("reserve.tip"));
        // Matter
        CtcUi.inset(g, x + 9, y + 124, 258, 42);
        text(g, tr("matter"), x + 15, y + 130, 1, TEXT);
        right(g, Component.literal(n(be.matter) + " / " + n(CogConfig.MATTER_CAP.get())), x + 261, y + 130, 1, WHITE);
        CtcUi.bar(g, x + 15, y + 141, 246, 8, (float) (be.matter / (double) CogConfig.MATTER_CAP.get()), VIOLET);
        Component st = Component.literal("");
        for (int i = 0; i < 4; i++) st = st.copy().append(tr(CogGoods.PLANETS[i])).append(" " + be.stones[i] + (i < 3 ? "   " : ""));
        text(g, st, x + 15, y + 154, .75f, DIM);
        hots.add(new Hot(x + 9, y + 124, 258, 42, null, List.of(tr("matter.tip"), tr("matter.tip2"), tr("stones.tip"))));
        // Overdrive
        CtcUi.inset(g, x + 9, y + 170, 258, 32);
        text(g, tr("overdrive"), x + 15, y + 176, 1, TEXT);
        CtcUi.bar(g, x + 84, y + 176, 106, 8, be.charged(), CYAN);
        text(g, be.share == 0 ? tr("overdrive.off") : tr("overdrive.has", k(be.charge), k(be.chargeMax)), x + 15, y + 190, .75f, be.share == 0 ? OFF : 0x7FE8F0);
        text(g, tr("share", be.share), x + 196, y + 178, .75f, WHITE);
        button(g, x + 231, y + 178, 15, 16, Component.literal("-"), 0, be.share > 0, mx, my, q -> send(CogMenu.SHARE, be.share - 5, 0), tr("overdrive.tip"));
        button(g, x + 247, y + 178, 15, 16, Component.literal("+"), 0, be.share < 50, mx, my, q -> send(CogMenu.SHARE, be.share + 5, 0), tr("overdrive.tip"));
        hots.add(new Hot(x + 9, y + 170, 220, 32, null, List.of(tr("overdrive.tip"), tr("overdrive.tip2"))));
        // the tier
        text(g, tr("tier", "I".repeat(be.tier)), x + 15, y + 214, 1, TEXT);
        if (be.tier < 3) cost(g, x + 60, y + 208, CogBE.price(be.tier + 1));
        button(g, x + 187, y + 207, 80, 20, tr(be.tier < 3 ? "upgrade" : "highest"), be.tier < 3 && pays(CogBE.price(be.tier + 1)) ? 0xFF6FE39B : 0, be.tier < 3, mx, my, q -> send(CogMenu.TIER, 0, 0), tr("tier.tip"), tr("tier.tip2"));
    }

    private boolean waiting() {
        for (Bonus b : Bonus.ALL) if (be().want[b.ordinal()] > 0 && be().live[b.ordinal()] == 0) return true;
        return false;
    }

    private Component state() {
        CogBE be = be();
        if (be.second) return tr("second");
        if (be.made < 1 && be.fromFe < 1) return tr("no_power");
        if (waiting()) return tr("paused");
        return tr(be.takes < 1 ? "idle" : "runs", be.covered);
    }

    private void row(GuiGraphics g, int x, int y, Component c, double v, int color) {
        text(g, c, x, y, .75f, DIM);
        right(g, Component.literal(n(v) + " SU"), x + 118, y, .75f, color);
    }

    /** Three items with their numbers; green = in the inventory. */
    private void cost(GuiGraphics g, int x, int y, Object[] what) {
        for (int i = 0; i < what.length; i += 2) {
            ItemStack s = new ItemStack(item(what[i]));
            int need = (int) what[i + 1], has = own(s.getItem());
            g.renderFakeItem(s, x + i * 20, y);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            right(g, Component.literal(Integer.toString(need)), x + i * 20 + 24, y + 11, .75f, has >= need ? GOOD : BAD);
            g.pose().popPose();
            hots.add(new Hot(x + i * 20, y, 24, 18, null, List.of(s.getHoverName(), tr("has", Math.min(has, 9999), need))));
        }
    }

    private int own(Item i) {
        return minecraft.player.getAbilities().instabuild ? 9999 : minecraft.player.getInventory().countItem(i);
    }

    private boolean pays(Object[] what) {
        for (int i = 0; i < what.length; i += 2) if (own(item(what[i])) < (int) what[i + 1]) return false;
        return true;
    }

    private void bonuses(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        int on = 0;
        for (Bonus b : Bonus.ALL) if (b.effect != null && be.want[b.ordinal()] > 0) on++;
        text(g, tr("for_base"), x + 12, y + 40, 1, TEXT);
        text(g, tr("effects"), x + 143, y + 40, 1, TEXT);
        right(g, Component.literal(on + " / " + be.effects()), x + 265, y + 40, 1, on >= be.effects() ? GOOD : WHITE);
        for (Bonus b : Bonus.ALL) {
            int i = b.ordinal(), cx = x + (i < 6 ? 9 : 139), cy = y + 52 + i % 6 * 26, want = be.want[i], live = be.live[i];
            boolean can = b.effect == null || want > 0 || on < be.effects();
            CtcUi.button(g, cx, cy, 128, 25, want == 0 ? 0 : live > 0 ? 0xFF6FE39B : 0xFFE08040, can && !skins.open && in(mx, my, cx, cy, 128, 25));
            g.renderFakeItem(new ItemStack(ICONS[i]), cx + 5, cy + 4);
            String level = b.effect == null || want == 0 ? "" : want == 1 ? " I" : " II";
            text(g, tr("bonus." + b.name().toLowerCase(Locale.ROOT)).copy().append(level), cx + 25, cy + 5, .9f, can ? WHITE : OFF);
            text(g, want == 0 ? tr("off") : live > 0 ? tr("on") : tr("waits"), cx + 25, cy + 15, .7f, want == 0 ? OFF : live > 0 ? GOOD : 0xFFB060);
            right(g, Component.literal(k(b.cost(Math.max(1, want))) + " SU"), cx + 122, cy + 15, .7f, DIM);
            List<Component> tip = new ArrayList<>(List.of(tr("bonus." + b.name().toLowerCase(Locale.ROOT)), tr("bonus." + b.name().toLowerCase(Locale.ROOT) + ".tip").copy().withColor(DIM)));
            if (b.effect != null && b.levels() > 1 && be.effectLevel() < 2) tip.add(tr("level_two").copy().withColor(DIM));
            if (!can) tip.add(tr("too_many", be.effects()).copy().withColor(BAD));
            hots.add(new Hot(cx, cy, 128, 25, can ? q -> send(CogMenu.BONUS, i, 0) : null, tip));
        }
        text(g, be.second ? tr("second") : tr("covers", be.covered), x + 12, y + 213, .75f, be.second ? BAD : DIM);
        text(g, tr("covers.tip"), x + 12, y + 222, .6f, OFF);
    }

    private void orders(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        List<Good> all = CogGoods.all();
        for (int i = 0; i < all.size(); i++) {
            Good o = all.get(i);
            int id = i, cx = x + 12 + i % 14 * 18, cy = y + 36 + i / 14 * 18;
            boolean knows = be.knows(o);
            CtcUi.inset(g, cx, cy, 18, 18);
            if (!skins.open && in(mx, my, cx, cy, 18, 18)) g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x40FFFFFF);
            g.renderFakeItem(new ItemStack(o.item()), cx + 1, cy + 1);
            if (!knows) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0xA0141014);
                text(g, Component.literal("?"), cx + 7, cy + 5, 1, DIM);
                g.pose().popPose();
            }
            List<Component> tip = new ArrayList<>();
            tip.add(new ItemStack(o.item()).getHoverName());
            tip.add(tr("price", n(o.price())).copy().withColor(be.matter >= o.price() ? GOOD : BAD));
            if (o.planet() >= 0) tip.add(tr("needs_stone", o.stones(), o.planet() > 3 ? tr("any_planet") : tr(CogGoods.PLANETS[o.planet()])).copy().withColor(DIM));
            double hour = be.making > 1 ? be.making / CogConfig.SU_PER_MATTER.get() * 60 / o.price() : 0;
            tip.add((hour > 0 ? tr("per_hour", hour < 10 ? String.format(Locale.US, "%.1f", hour) : n(hour)) : tr("su_minute", k(o.price() * (double) CogConfig.SU_PER_MATTER.get()))).copy().withColor(DIM));
            if (knows) tip.add(tr("order.tip").copy().withColor(DIM));
            else {
                int had = be.learned.getOrDefault(o.id(), 0), need = o.learn() - had;
                tip.add(tr("learn", had, o.learn()).copy().withColor(BAD));
                tip.add(tr("learn.tip", need, own(o.item())).copy().withColor(own(o.item()) > 0 ? GOOD : DIM));
            }
            hots.add(new Hot(cx, cy, 18, 18, knows ? b -> send(CogMenu.ORDER, id, b == 1 ? 10 : hasShiftDown() ? 64 : 1) : b -> send(CogMenu.LEARN, id, 0), tip));
        }
        // what is ordered
        CtcUi.inset(g, x + 9, y + 92, 258, 36);
        Component s = be.orders.isEmpty() ? tr("orders.none") : be.status.isEmpty() ? tr("orders.works") : Component.translatable(be.status);
        text(g, s, x + 14, y + 95, .7f, be.orders.isEmpty() ? OFF : be.status.isEmpty() ? GOOD : BAD);
        right(g, tr("matter.short", k(be.matter)), x + 262, y + 95, .7f, 0xC9A0FF);
        for (int i = 0; i < be.orders.size(); i++) {
            var o = be.orders.get(i);
            int id = i, cx = x + 14 + i * 21, cy = y + 102;
            g.renderFakeItem(new ItemStack(o.good.item()), cx, cy);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            String c = k(o.left);
            right(g, Component.literal(c), cx + 19, cy + 11, .7f, WHITE);
            g.pose().popPose();
            hots.add(new Hot(cx, cy, 20, 18, b -> send(CogMenu.CANCEL, id, 0), List.of(Component.literal(n(o.left) + " x ").append(new ItemStack(o.good.item()).getHoverName()), tr("cancel.tip").copy().withColor(DIM))));
        }
        CtcUi.bar(g, x + 14, y + 120, 248, 6, be.done(), be.charge > 0 ? CYAN : 0xFFFFB040);
        // what is ready
        for (var slot : menu.slots) CtcUi.inset(g, x + slot.x - 1, y + slot.y - 1, 18, 18);
        text(g, tr("ready"), x + 13, y + 151, .7f, DIM);
        g.pose().pushPose();
        g.pose().translate(x + 13, y + 162, 0);
        g.pose().scale(.65f, .65f, 1);
        g.drawWordWrap(font, tr("shift.tip"), 0, 0, 62, OFF);
        g.pose().popPose();
    }

    private void platform(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        text(g, tr("platform.about"), x + 12, y + 41, .7f, DIM);
        for (int i = 0; i < 2; i++) {
            int id = i, cy = y + 52 + i * 78;
            CtcUi.inset(g, x + 9, cy, 258, 74);
            g.renderFakeItem(new ItemStack(i == 0 ? Items.REDSTONE : Items.ANVIL), x + 15, cy + 7);
            text(g, tr(i == 0 ? "charging" : "repairing"), x + 36, cy + 8, 1, TEXT);
            text(g, be.owned[i] ? tr(be.running[i] ? "on" : "off") : tr("not_yet"), x + 36, cy + 19, .75f, be.works(i) ? GOOD : be.owned[i] ? OFF : BAD);
            g.pose().pushPose();
            g.pose().translate(x + 15, cy + 31, 0);
            g.pose().scale(.75f, .75f, 1);
            g.drawWordWrap(font, tr(i == 0 ? "charging.about" : "repairing.about"), 0, 0, 325, DIM);
            g.pose().popPose();
            if (!be.owned[i]) cost(g, x + 15, cy + 51, CogBE.price(i));
            else if (i == 0) {
                CtcUi.bar(g, x + 15, cy + 56, 150, 8, be.energy.getEnergyStored() / (float) CogConfig.BATTERY.get(), 0xFF4FA8E8);
                text(g, Component.literal(k(be.energy.getEnergyStored()) + " / " + k(CogConfig.BATTERY.get()) + " FE"), x + 15, cy + 66, .65f, 0x7FC8FF);
            } else {
                CtcUi.bar(g, x + 15, cy + 56, 150, 8, (float) (be.matter / (double) CogConfig.MATTER_CAP.get()), VIOLET);
                text(g, tr("matter.short", n(be.matter)), x + 15, cy + 66, .65f, 0xC9A0FF);
            }
            boolean pays = be.owned[i] || pays(CogBE.price(i));
            button(g, x + 187, cy + 50, 74, 18, be.owned[i] ? tr(be.running[i] ? "turn_off" : "turn_on") : tr("unlock"), pays ? 0xFF6FE39B : 0, true, mx, my, q -> send(CogMenu.PLATFORM, id, 0));
        }
        text(g, tr("platform.where"), x + 12, y + 213, .65f, OFF);
    }

    // ------------------------------------------------------------------ the rest

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, 6, TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (skins.open) {
            super.render(g, -999, -999, partial);
            skins.render(g, font, width, height, mx, my);
            return;
        }
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
        for (Hot h : hots) if (!h.tip.isEmpty() && h.has(mx, my)) {
            List<net.minecraft.util.FormattedCharSequence> l = new ArrayList<>();
            for (Component c : h.tip) l.addAll(font.split(c, 220));
            g.renderTooltip(font, l, mx, my);
            break;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (skins.click(mx, my, width, height) || skins.clickTab(mx, my, leftPos + imageWidth - 45, topPos + 3)) return true;
        for (Hot h : List.copyOf(hots)) if (h.act != null && h.has(mx, my)) {
            h.act.accept(button);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (skins.open && (key == 256 || minecraft.options.keyInventory.matches(key, scan))) { skins.open = false; return true; }
        return super.keyPressed(key, scan, mods);
    }
}
