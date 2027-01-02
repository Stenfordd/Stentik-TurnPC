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
    private static final int TEXT = 0xFFD27A, LABEL = 0xD9D2C4, WHITE = 0xFFFFFF, GOOD = 0x7CF2A6, WAIT = 0xFFB050, BAD = 0xFF8A80, OFF = 0x8C8692,
            CYAN = 0xFF4FD8E8, VIOLET = 0xFFA266F5, CARD = 0xFF17151B, EDGE = 0xFF4B4335;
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

    /** 65,536 as "66k": on the screen short, the exact number is in the tooltip. */
    private static String s(double v) {
        return v < 1000 ? n(v) : v < 999_500 ? String.format(Locale.US, "%.0fk", v / 1000) : String.format(Locale.US, "%.2fM", v / 1_000_000);
    }

    /** 64,000 as "64k", 1,000,000 as "1M" */
    private static String round(int v) {
        return v % 1_000_000 == 0 ? v / 1_000_000 + "M" : s(v);
    }

    /** All text on this screen is at least full size, with a shadow, on a plain dark card. */
    private void text(GuiGraphics g, Component c, int x, int y, int color) {
        g.drawString(font, c, x, y, color, true);
    }

    private void right(GuiGraphics g, Component c, int x, int y, int color) {
        text(g, c, x - font.width(c), y, color);
    }

    private void middle(GuiGraphics g, Component c, int x, int y, int color) {
        text(g, c, x - font.width(c) / 2, y, color);
    }

    private static Component lit(String s) {
        return Component.literal(s);
    }

    /** A plain dark card with a thin edge. */
    private static void card(GuiGraphics g, int x, int y, int w, int h, int fill, int edge) {
        g.fill(x, y, x + w, y + h, edge);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private static void card(GuiGraphics g, int x, int y, int w, int h) {
        card(g, x, y, w, h, CARD, EDGE);
    }

    /** A full bar without decoration. */
    private static void bar(GuiGraphics g, int x, int y, int w, int h, double part, int color) {
        g.fill(x, y, x + w, y + h, 0xFF050406);
        int f = (int) Math.round((w - 2) * Math.max(0, Math.min(1, part)));
        g.fill(x + 1, y + 1, x + 1 + f, y + h - 1, color);
    }

    private void button(GuiGraphics g, int x, int y, int w, int h, Component c, boolean strong, boolean can, int mx, int my, java.util.function.IntConsumer act, Component... tip) {
        boolean over = can && !skins.open && in(mx, my, x, y, w, h);
        card(g, x, y, w, h, !can ? 0xFF1C1A20 : strong ? over ? 0xFF3FA06A : 0xFF2F8055 : over ? 0xFF5A4E3A : 0xFF3E3629, !can ? 0xFF2E2A30 : strong ? 0xFF6FE39B : 0xFFB98A3C);
        middle(g, c, x + w / 2, y + h / 2 - 4, can ? WHITE : OFF);
        hots.add(new Hot(x, y, w, h, can ? act : null, List.of(tip)));
    }

    /** minus, a value, plus */
    private void steps(GuiGraphics g, int x, int y, int w, String value, int mx, int my, boolean less, boolean more, Runnable minus, Runnable plus, Component... tip) {
        button(g, x, y, 16, 16, lit("-"), false, less, mx, my, q -> minus.run(), tip);
        middle(g, lit(value), x + w / 2, y + 4, WHITE);
        button(g, x + w - 16, y, 16, 16, lit("+"), false, more, mx, my, q -> plus.run(), tip);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth;
        hots.clear();
        menu.open = page == 2;
        CtcUi.panel(g, x, y, w, imageHeight);
        g.fill(x + 3, y + 3, x + w - 3, y + imageHeight - 3, 0xFF26232B);   // plain: nothing behind the text
        skins.tab(g, font, x + w - 45, y + 3, mx, my);
        // one word about how it is, on every page
        Component st = state();
        int col = be().second || be().made < 1 && be().fromFe < 1 ? BAD : waiting() ? WAIT : be().takes < 1 ? LABEL : GOOD, sw = font.width(st);
        g.fill(x + w - 64 - sw, y + 7, x + w - 58 - sw, y + 13, col | 0xFF000000);
        text(g, st, x + w - 54 - sw, y + 6, col);
        int tw = (w - 12) / 4;
        for (int i = 0; i < 4; i++) {
            int p = i, tx = x + 6 + i * tw;
            boolean on = page == i;
            card(g, tx, y + 19, tw - 2, 17, on ? 0xFFC8923A : !skins.open && in(mx, my, tx, y + 19, tw - 2, 17) ? 0xFF3E3629 : CARD, on ? 0xFFF2CC78 : EDGE);
            Component c = tr(PAGES[i]);
            g.drawString(font, c, tx + tw / 2 - 1 - font.width(c) / 2, y + 24, on ? 0x1A1208 : LABEL, !on);
            hots.add(new Hot(tx, y + 19, tw - 2, 17, b -> { page = p; menu.open = p == 2; sound(); }, List.of()));
        }
        switch (page) {
            case 0 -> power(g, x + 6, y + 40, mx, my);
            case 1 -> bonuses(g, x + 6, y + 40, mx, my);
            case 2 -> orders(g, x + 6, y + 40, mx, my);
            default -> platform(g, x + 6, y + 40, mx, my);
        }
    }

    private static final int PW = CogMenu.W - 12;

    private void tile(GuiGraphics g, int x, int y, Component label, double v, int color, Component... tip) {
        card(g, x, y, 100, 36);
        g.fill(x + 1, y + 1, x + 4, y + 35, color | 0xFF000000);
        text(g, label, x + 10, y + 5, LABEL);
        g.pose().pushPose();
        g.pose().translate(x + 10, y + 16, 0);
        g.pose().scale(2, 2, 1);
        g.drawString(font, s(v), 0, 0, color, true);
        g.pose().popPose();
        right(g, lit("SU"), x + 95, y + 23, LABEL);
        hots.add(new Hot(x, y, 100, 36, null, List.of(tip)));
    }

    private void power(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        tile(g, x, y, tr("made"), be.made, 0xFFFFFF, lit(n(be.made) + " SU"), tr("made.tip").copy().withColor(LABEL));
        tile(g, x + 103, y, tr("base"), be.others, 0xFFC04A, lit(n(be.others) + " SU"), tr("base.tip").copy().withColor(LABEL));
        tile(g, x + 206, y, tr("takes"), be.takes, 0xC9A0FF, lit(n(be.takes) + " SU"), tr("takes.goods", n(be.making)).copy().withColor(LABEL), tr("takes.fe", n(be.fromFe)).copy().withColor(LABEL));
        // the same three numbers as a picture
        int by = y + 40, bw = PW - 2;
        double made = Math.max(1, be.made);
        int a = (int) (bw * Math.min(1, be.others / made)), b = (int) (bw * Math.min(1, (be.others + be.takes - be.fromFe) / made)), r = (int) (bw * be.reserve / 100.0);
        g.fill(x, by, x + PW, by + 14, 0xFF050406);
        if (be.made > 0) {
            g.fill(x + 1, by + 1, x + 1 + a, by + 13, 0xFFE0A030);
            g.fill(x + 1 + a, by + 1, x + 1 + Math.max(a, b), by + 13, VIOLET);
            g.fill(x + 1 + bw - r, by + 1, x + 2 + bw - r, by + 13, 0xFFFFFFFF);
        }
        hots.add(new Hot(x, by, PW, 14, null, List.of(tr("gauge.tip"))));
        // what it may take
        int cy = y + 58;
        card(g, x, cy, PW, 26);
        boolean auto = be.limit == 0;
        button(g, x + 5, cy + 5, 62, 16, tr("auto"), auto, true, mx, my, q -> { if (!auto) send(CogMenu.LIMIT, 0, 0); }, tr("auto.tip"));
        button(g, x + 70, cy + 5, 62, 16, tr("manual"), !auto, true, mx, my, q -> { if (auto) send(CogMenu.LIMIT, 50_000, 0); }, tr("manual.tip"));
        if (auto) {
            right(g, tr("reserve"), x + PW - 88, cy + 9, LABEL);
            steps(g, x + PW - 82, cy + 5, 77, be.reserve + "%", mx, my, be.reserve > 0, be.reserve < 90, () -> send(CogMenu.RESERVE, be.reserve - 5, 0), () -> send(CogMenu.RESERVE, be.reserve + 5, 0), tr("reserve.tip"));
        } else {
            int step = hasShiftDown() ? 50_000 : hasControlDown() ? 1000 : 5000;
            steps(g, x + PW - 122, cy + 5, 117, n(be.limit) + " SU", mx, my, be.limit > 1000, true, () -> send(CogMenu.LIMIT, Math.max(1000, be.limit - step), 0), () -> send(CogMenu.LIMIT, be.limit + step, 0), tr("step.tip"));
        }
        // Matter
        cy = y + 88;
        double cap = CogConfig.MATTER_CAP.get();
        card(g, x, cy, PW, 34);
        text(g, tr("matter"), x + 7, cy + 6, TEXT);
        right(g, lit(n(be.matter) + " / " + s(cap)), x + PW - 7, cy + 6, WHITE);
        bar(g, x + 7, cy + 18, PW - 14, 10, be.matter / cap, VIOLET);
        Component stones = Component.empty();
        for (int i = 0; i < 4; i++) stones = stones.copy().append(tr(CogGoods.PLANETS[i])).append(" " + be.stones[i] + (i < 3 ? ", " : ""));
        hots.add(new Hot(x, cy, PW, 34, null, List.of(tr("matter.tip"), tr("matter.tip2").copy().withColor(LABEL), tr("stones.tip").copy().withColor(LABEL), stones)));
        // what more SU would bring
        cy = y + 126;
        card(g, x, cy, PW, 22);
        int next = 0;
        for (int i = 4; i > 0; i--) if (be.could < CogConfig.need(i) * .995) next = i;
        if (next == 0) middle(g, tr("all_open"), x + PW / 2, cy + 7, GOOD);
        else {
            int need = CogConfig.need(next), level = next, ix = x + PW - 20;
            text(g, tr("next", round(need)), x + 7, cy + 7, TEXT);
            bar(g, x + 100, cy + 6, 84, 10, be.could / need, 0xFFFFB050);
            List<Good> l = CogGoods.all().stream().filter(o -> o.level() == level).toList();
            for (int i = Math.min(6, l.size()) - 1; i >= 0; i--, ix -= 18) g.renderFakeItem(new ItemStack(l.get(i).item()), ix, cy + 3);
            Component names = Component.empty();
            for (int i = 0; i < l.size(); i++) names = names.copy().append(i == 0 ? "" : ", ").append(new ItemStack(l.get(i).item()).getHoverName());
            hots.add(new Hot(x, cy, PW, 22, null, List.of(tr("next.tip", n(need), n(be.could)), names.copy().withColor(LABEL), tr("next.tip2").copy().withColor(LABEL))));
        }
        // Overdrive
        cy = y + 152;
        card(g, x, cy, PW, 38);
        text(g, tr("overdrive"), x + 7, cy + 6, TEXT);
        text(g, be.share == 0 ? tr("overdrive.off") : tr("overdrive.has", s(be.charge), s(be.chargeMax)), x + 76, cy + 6, be.share == 0 ? LABEL : 0x7FF0FF);
        bar(g, x + 7, cy + 21, PW - 100, 10, be.charged(), CYAN);
        hots.add(new Hot(x, cy, PW - 88, 38, null, List.of(tr("overdrive.tip"), tr("overdrive.tip2").copy().withColor(LABEL))));
        steps(g, x + PW - 82, cy + 16, 77, be.share == 0 ? tr("off").getString() : be.share + "%", mx, my, be.share > 0, be.share < 50, () -> send(CogMenu.SHARE, be.share - 5, 0), () -> send(CogMenu.SHARE, be.share + 5, 0), tr("overdrive.tip"));
    }

    private boolean waiting() {
        for (Bonus b : Bonus.ALL) if (be().want[b.ordinal()] > 0 && be().live[b.ordinal()] == 0) return true;
        return false;
    }

    private Component state() {
        CogBE be = be();
        return tr(be.second ? "second" : be.made < 1 && be.fromFe < 1 ? "no_power" : waiting() ? "paused" : be.takes < 1 ? "idle" : "runs");
    }

    /** Items with their numbers; green = in the inventory. */
    private void cost(GuiGraphics g, int x, int y, Object[] what) {
        for (int i = 0; i < what.length; i += 2) {
            ItemStack s = new ItemStack(item(what[i]));
            int need = (int) what[i + 1], has = own(s.getItem());
            g.renderFakeItem(s, x + i * 12, y);
            g.renderItemDecorations(font, s, x + i * 12, y, (has >= need ? "\u00a7a" : "\u00a7c") + need);
            hots.add(new Hot(x + i * 12, y, 20, 18, null, List.of(s.getHoverName(), tr("has", Math.min(has, 9999), need).copy().withColor(has >= need ? GOOD : BAD))));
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
        text(g, tr("for_base"), x + 2, y + 1, TEXT);
        right(g, tr("covers", be.covered), x + 149, y + 1, LABEL);
        hots.add(new Hot(x, y - 1, 150, 11, null, List.of(tr("covers.tip"))));
        text(g, tr("effects"), x + 157, y + 1, TEXT);
        right(g, tr("used", on, be.effects()), x + PW - 2, y + 1, on >= be.effects() ? GOOD : LABEL);
        for (Bonus b : Bonus.ALL) {
            int i = b.ordinal(), cx = x + (i < 6 ? 0 : 155), cy = y + 12 + i % 6 * 24, want = be.want[i], live = be.live[i];
            boolean can = b.effect == null || want > 0 || on < be.effects(), over = can && !skins.open && in(mx, my, cx, cy, 151, 22);
            card(g, cx, cy, 151, 22, want == 0 ? over ? 0xFF35303A : CARD : live > 0 ? over ? 0xFF2F7A52 : 0xFF245F40 : over ? 0xFF80521E : 0xFF694318, want == 0 ? EDGE : live > 0 ? 0xFF6FE39B : 0xFFFFB050);
            g.renderFakeItem(new ItemStack(ICONS[i]), cx + 4, cy + 3);
            String name = b.name().toLowerCase(Locale.ROOT), level = b.effect == null || want == 0 ? "" : want == 1 ? " I" : " II";
            text(g, tr("bonus." + name).copy().append(level), cx + 24, cy + 7, want > 0 ? 0xFFFFFF : can ? WHITE : OFF);
            right(g, lit(s(b.cost(Math.max(1, want)))), cx + 146, cy + 7, want > 0 ? 0xFFFFFF : can ? LABEL : OFF);
            List<Component> tip = new ArrayList<>(List.of(tr("bonus." + name), tr("bonus." + name + ".tip").copy().withColor(LABEL)));
            tip.add(want == 0 ? tr("state.off").copy().withColor(LABEL) : live > 0 ? tr("state.on").copy().withColor(GOOD) : tr("state.waits").copy().withColor(WAIT));
            tip.add(tr("costs", n(b.cost(Math.max(1, want)))).copy().withColor(LABEL));
            if (b.effect != null && b.levels() > 1 && be.effectLevel() < 2) tip.add(tr("level_two").copy().withColor(LABEL));
            if (!can) tip.add(tr("too_many", be.effects()).copy().withColor(BAD));
            hots.add(new Hot(cx, cy, 151, 22, can ? q -> send(CogMenu.BONUS, i, 0) : null, tip));
        }
        // the tier, it decides how many effects there are
        int cy = y + 158;
        card(g, x, cy, PW, 30);
        text(g, tr("tier", "I".repeat(be.tier)), x + 8, cy + 11, TEXT);
        hots.add(new Hot(x, cy, 60, 30, null, List.of(tr("tier.tip"), tr("tier.tip2"))));
        if (be.tier < 3) {
            cost(g, x + 76, cy + 7, CogBE.price(be.tier + 1));
            button(g, x + PW - 126, cy + 6, 120, 18, tr("upgrade", "I".repeat(be.tier + 1)), pays(CogBE.price(be.tier + 1)), true, mx, my, q -> send(CogMenu.TIER, 0, 0), tr("tier.tip"), tr("tier.tip2"));
        } else right(g, tr("highest"), x + PW - 8, cy + 11, GOOD);
    }

    private void orders(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        List<Good> all = CogGoods.all();
        text(g, tr("make"), x + 2, y, TEXT);
        right(g, tr("matter.short", n(be.matter)), x + PW - 2, y, 0xC9A0FF);
        for (int i = 0; i < all.size(); i++) {
            Good o = all.get(i);
            int id = i, cx = x + i % 17 * 18, cy = y + 11 + i / 17 * 18;
            boolean knows = be.knows(o), strong = be.strong(o);
            card(g, cx, cy, 18, 18, !skins.open && in(mx, my, cx, cy, 18, 18) ? 0xFF6A5C44 : knows && strong ? 0xFF3A3542 : 0xFF151318, !strong ? 0xFF8A4A1E : knows ? 0xFF6E6045 : 0xFF2E2A30);
            g.renderFakeItem(new ItemStack(o.item()), cx + 1, cy + 1);
            if (!knows) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0xB0151318);
                middle(g, lit("?"), cx + 9, cy + 5, WAIT);
                g.pose().popPose();
            } else if (!strong) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(cx + 1, cy + 1, cx + 17, cy + 17, 0x90151318);
                g.pose().popPose();
            }
            List<Component> tip = new ArrayList<>();
            tip.add(new ItemStack(o.item()).getHoverName());
            tip.add(tr("price", n(o.price())).copy().withColor(be.matter >= o.price() ? GOOD : BAD));
            if (o.planet() >= 0) tip.add(tr("needs_stone", o.stones(), o.planet() > 3 ? tr("any_planet") : tr(CogGoods.PLANETS[o.planet()])).copy().withColor(LABEL));
            if (!strong) tip.add(tr("needs_su", n(o.su()), n(be.could)).copy().withColor(WAIT));
            double hour = be.making > 1 ? be.making / CogConfig.SU_PER_MATTER.get() * 60 / o.price() : 0;
            tip.add((hour > 0 ? tr("per_hour", hour < 10 ? String.format(Locale.US, "%.1f", hour) : n(hour)) : tr("su_minute", k(o.price() * (double) CogConfig.SU_PER_MATTER.get()))).copy().withColor(LABEL));
            if (knows) tip.add(tr("order.tip").copy().withColor(WHITE));
            else {
                int had = be.learned.getOrDefault(o.id(), 0), need = o.learn() - had;
                tip.add(tr("learn", had, o.learn()).copy().withColor(WAIT));
                tip.add(tr("learn.tip", need, own(o.item())).copy().withColor(own(o.item()) > 0 ? GOOD : LABEL));
            }
            hots.add(new Hot(cx, cy, 18, 18, knows ? b -> send(CogMenu.ORDER, id, b == 1 ? 10 : hasShiftDown() ? 64 : 1) : b -> send(CogMenu.LEARN, id, 0), tip));
        }
        // what is ordered: the first one is worked on
        int cy = y + 50;
        card(g, x, cy, PW, 38);
        Component s = be.orders.isEmpty() ? tr("orders.none") : be.status.isEmpty() ? tr("orders.works") : be.status.endsWith("no_su") ? tr("no_su", round(be.orders.get(0).good.su())) : Component.translatable(be.status);
        text(g, s, x + 6, cy + 4, be.orders.isEmpty() ? LABEL : be.status.isEmpty() ? GOOD : BAD);
        if (!be.orders.isEmpty()) {
            bar(g, x + PW - 126, cy + 4, 92, 8, be.done(), be.charge > 0 ? CYAN : 0xFFFFB040);
            right(g, lit(Math.round(be.done() * 100) + "%"), x + PW - 6, cy + 4, WHITE);
        }
        for (int i = 0; i < be.orders.size(); i++) {
            var o = be.orders.get(i);
            ItemStack it = new ItemStack(o.good.item());
            int id = i, cx = x + 6 + i * 25, oy = cy + 16;
            if (i == 0) card(g, cx - 2, oy - 1, 24, 19, 0xFF3A3542, 0xFFFFB040);
            g.renderFakeItem(it, cx + 2, oy);
            g.renderItemDecorations(font, it, cx + 2, oy, o.left < 1000 ? "" + o.left : s(o.left));
            hots.add(new Hot(cx - 2, oy - 1, 24, 19, b -> send(CogMenu.CANCEL, id, 0), List.of(lit(n(o.left) + " x ").copy().append(it.getHoverName()), tr("cancel.tip").copy().withColor(BAD))));
        }
        // what is ready, and the inventory
        for (var slot : menu.slots) card(g, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, 0xFF2E2A34, 0xFF544A38);
        text(g, tr("ready"), x + 4, topPos + CogMenu.OUT_Y + 4, TEXT);
        int ly = topPos + CogMenu.INV_Y + 2;
        for (var line : font.split(tr("shift.tip"), 66)) {
            g.drawString(font, line, x + 4, ly, LABEL, true);
            ly += 10;
        }
    }

    private void platform(GuiGraphics g, int x, int y, int mx, int my) {
        CogBE be = be();
        text(g, tr("platform.about"), x + 2, y + 2, LABEL);
        for (int i = 0; i < 2; i++) {
            int id = i, cy = y + 16 + i * 78;
            boolean works = be.works(i);
            card(g, x, cy, PW, 74, CARD, works ? 0xFF6FE39B : EDGE);
            g.renderFakeItem(new ItemStack(i == 0 ? Items.REDSTONE : Items.ANVIL), x + 7, cy + 6);
            text(g, tr(i == 0 ? "charging" : "repairing"), x + 29, cy + 10, TEXT);
            right(g, be.owned[i] ? tr(works ? "on" : "off") : tr("not_yet"), x + PW - 8, cy + 10, works ? GOOD : be.owned[i] ? LABEL : WAIT);
            text(g, tr(i == 0 ? "charging.about" : "repairing.about"), x + 8, cy + 29, WHITE);
            hots.add(new Hot(x, cy, PW, 44, null, List.of(tr(i == 0 ? "charging.tip" : "repairing.tip"))));
            if (!be.owned[i]) cost(g, x + 8, cy + 49, CogBE.price(i));
            else {
                double has = i == 0 ? be.energy.getEnergyStored() : be.matter, cap = i == 0 ? CogConfig.BATTERY.get() : CogConfig.MATTER_CAP.get();
                bar(g, x + 8, cy + 53, 90, 10, has / cap, i == 0 ? 0xFF3F9DE8 : VIOLET);
                text(g, i == 0 ? lit(s(has) + " of " + s(cap) + " FE") : lit(s(has) + " Matter"), x + 104, cy + 54, WHITE);
            }
            boolean pays = be.owned[i] ? !be.running[i] : pays(CogBE.price(i));
            button(g, x + PW - 98, cy + 48, 90, 18, be.owned[i] ? tr(be.running[i] ? "turn_off" : "turn_on") : tr("unlock"), pays, true, mx, my, q -> send(CogMenu.PLATFORM, id, 0));
        }
        text(g, tr("sky"), x + 2, y + 177, LABEL);
        button(g, x + PW - 98, y + 173, 90, 16, tr(be.sky ? "on" : "off"), be.sky, true, mx, my, q -> send(CogMenu.SKY, 0, 0), tr("sky.tip"));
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
