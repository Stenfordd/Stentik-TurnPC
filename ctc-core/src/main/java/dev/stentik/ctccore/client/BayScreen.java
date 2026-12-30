package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.BayBE;
import dev.stentik.ctccore.BayMenu;
import dev.stentik.ctccore.BayRecipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** 3.7 the Assembly Bay's screen: what to build, the parts it takes (green = there), the button, and the slots. */
public class BayScreen extends AbstractContainerScreen<BayMenu> {
    private static final int TEXT = 0xE8C860, DIM = 0xC9A860, GOOD = 0x6FE39B, BAD = 0xFF8A80, LIST_X = 10, LIST_Y = 21, NEED_X = 10, NEED_Y = 50, NEED_W = 130, BUILD_X = 144, BUILD_Y = 58, BUILD_W = 44;
    /** Pictures: the next screen opens with the Skins tab on this skin. */
    static int nextSkin = -1;
    private SkinPanel skins;

    public BayScreen(BayMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = BayMenu.W;
        imageHeight = BayMenu.H;
        titleLabelX = 9;
        inventoryLabelX = BayMenu.INV_X;
        inventoryLabelY = BayMenu.INV_Y - 10;
    }

    private BayBE be() {
        return menu.be;
    }

    @Override
    protected void init() {
        super.init();
        if (skins != null) return;
        skins = new SkinPanel(menu.containerId, menu.skins, () -> be().skin(), 8.8, 9, (skin, t) -> {
            BayModel m = new BayModel(skin);
            m.camera(t, 0, 0, 60);
            BayRecipe r = be().shown();
            m.moving(r == null ? List.of() : BayRenderer.parts(r.blueprint()), 2, false);
            return List.of(BayRenderer.WALLS.computeIfAbsent(skin, k -> new BayModel(k).walls()), m);
        });
        if (nextSkin >= 0) { skins.open = true; skins.chosen = nextSkin; nextSkin = -1; }
    }

    private int tab() {
        return leftPos + titleLabelX + font.width(title) + 6;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        int x = leftPos, y = topPos;
        CtcUi.panel(g, x, y, imageWidth, imageHeight);
        CtcUi.inset(g, x + 5, y + 3, imageWidth - 10, 13);
        skins.tab(g, font, tab(), y + 3, mx, my);
        var all = BayRecipe.all(minecraft.level);
        for (int i = 0; i < all.size(); i++) {
            boolean on = all.get(i).id().equals(be().recipe);
            CtcUi.button(g, x + LIST_X + i * 27, y + LIST_Y, 26, 26, on ? 0xFFF0C060 : 0, in(mx, my, x + LIST_X + i * 27, y + LIST_Y, 26, 26));
            g.renderFakeItem(all.get(i).value().result(), x + LIST_X + 5 + i * 27, y + LIST_Y + 5);
        }
        CtcUi.inset(g, x + NEED_X, y + NEED_Y, NEED_W, 50);
        BayRecipe r = BayRecipe.of(minecraft.level, be().recipe);
        if (r == null) g.drawWordWrap(font, Component.translatable("ctccore.bay.choose"), x + NEED_X + 6, y + NEED_Y + 8, NEED_W - 12, DIM);
        else for (int i = 0; i < r.parts().size(); i++) {
            var p = r.parts().get(i);
            int px = x + NEED_X + 4 + i % 3 * 42, py = y + NEED_Y + 4 + i / 3 * 15, have = be().count(p.ingredient());
            ItemStack[] s = p.ingredient().getItems();
            if (s.length == 0) continue;
            g.pose().pushPose();
            g.pose().translate(px, py, 0);
            g.pose().scale(.8f, .8f, 1);
            g.renderFakeItem(s[(int) (net.minecraft.Util.getMillis() / 1200 % s.length)], 0, 0);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(px + 14, py + 4, 0);
            g.pose().scale(.75f, .75f, 1);
            g.drawString(font, Math.min(have, 999) + "/" + p.count(), 0, 0, have >= p.count() ? GOOD : BAD, false);
            g.pose().popPose();
        }
        // the finished machine, the button and how far it is
        CtcUi.socket(g, x + BayMenu.OUT_X - 4, y + BayMenu.OUT_Y - 4, 24, 0);
        boolean can = be().cannot() == null;
        CtcUi.button(g, x + BUILD_X, y + BUILD_Y, BUILD_W, 20, can ? 0xFF6FE39B : 0, in(mx, my, x + BUILD_X, y + BUILD_Y, BUILD_W, 20));
        Component b = Component.translatable("ctccore.bay.build");
        g.drawString(font, b, x + BUILD_X + BUILD_W / 2 - font.width(b) / 2, y + BUILD_Y + 6, can ? 0xFFF4DC : 0x8A7A5A, false);
        BayRecipe now = BayRecipe.of(minecraft.level, be().building);
        CtcUi.bar(g, x + BUILD_X, y + BUILD_Y + 24, BUILD_W, 8, now == null ? 0 : (be().progress + partial) / now.time(), be().hungry ? 0xFFC04030 : 0xFFFFB040);
        // power
        CtcUi.inset(g, x + 191, y + 20, 13, 80);
        int h = (int) (76L * menu.power.get(0) * 100 / BayBE.POWER);
        g.fill(x + 193, y + 98 - h, x + 202, y + 98, 0xFF4FA8E8);
        g.fill(x + 193, y + 98 - h, x + 195, y + 98, 0xFFA8DCFF);
        for (int i = 0; i < menu.slots.size(); i++) if (i != BayBE.OUT) CtcUi.inset(g, x + menu.slots.get(i).x - 1, y + menu.slots.get(i).y - 1, 18, 18);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, 6, TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DIM, false);
        g.drawString(font, Component.translatable("ctccore.bay.slots"), BayMenu.PARTS_X, BayMenu.PARTS_Y - 10, DIM, false);
        String no = be().cannot();
        Component s = Component.translatable(no == null ? "ctccore.bay.ready" : no + ".short");
        g.drawString(font, s, imageWidth - 9 - font.width(s), 6, no == null || no.endsWith("working") || no.endsWith("take") ? GOOD : BAD, false);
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
        int x = leftPos, y = topPos;
        List<Component> t = new ArrayList<>();
        var all = BayRecipe.all(minecraft.level);
        for (int i = 0; i < all.size(); i++) if (in(mx, my, x + LIST_X + i * 27, y + LIST_Y, 26, 26)) {
            BayRecipe r = all.get(i).value();
            t.add(r.result().getHoverName());
            for (var p : r.parts()) if (p.ingredient().getItems().length > 0) t.add(Component.literal(p.count() + " x ").append(p.ingredient().getItems()[0].getHoverName()).withColor(be().count(p.ingredient()) >= p.count() ? GOOD : BAD));
            t.add(Component.literal(String.format(java.util.Locale.ROOT, "%,d FE, %d s", r.energy(), r.time() / 20)).withColor(DIM));
        }
        BayRecipe r = BayRecipe.of(minecraft.level, be().recipe);
        if (r != null) for (int i = 0; i < r.parts().size(); i++) if (in(mx, my, x + NEED_X + 3 + i % 3 * 42, y + NEED_Y + 3 + i / 3 * 15, 40, 14) && r.parts().get(i).ingredient().getItems().length > 0)
            t.add(r.parts().get(i).ingredient().getItems()[0].getHoverName());
        if (in(mx, my, x + BUILD_X, y + BUILD_Y, BUILD_W, 20) && be().cannot() != null) t.add(Component.translatable(be().cannot()));
        if (in(mx, my, x + 191, y + 20, 13, 80)) t.add(Component.literal(String.format(java.util.Locale.ROOT, "%,d / %,d FE", menu.power.get(0) * 100, BayBE.POWER)));
        if (!t.isEmpty()) g.renderComponentTooltip(font, t, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (skins.click(mx, my, width, height) || skins.clickTab(mx, my, tab(), topPos + 3)) return true;
        int n = BayRecipe.all(minecraft.level).size();
        for (int i = 0; i < n; i++) if (in(mx, my, leftPos + LIST_X + i * 27, topPos + LIST_Y, 26, 26)) { send(i); return true; }
        if (in(mx, my, leftPos + BUILD_X, topPos + BUILD_Y, BUILD_W, 20)) { send(100); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (skins.open && (key == 256 || minecraft.options.keyInventory.matches(key, scan))) { skins.open = false; return true; }
        return super.keyPressed(key, scan, mods);
    }
}
