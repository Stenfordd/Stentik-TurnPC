package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import dev.stentik.ctccore.Foundry;
import dev.stentik.ctccore.FoundryBE;
import dev.stentik.ctccore.FoundryMenu;
import dev.stentik.ctccore.FoundryRecipes;
import dev.stentik.ctccore.FoundryRecipes.Casting;
import dev.stentik.ctccore.FoundryRecipes.Metal;
import dev.stentik.ctccore.FoundryRecipes.Mold;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** 3.6 the Foundry's screen: five tanks, what melts, the parts, the mold rack, and for each of the three places what it casts. */
public class FoundryScreen extends AbstractContainerScreen<FoundryMenu> {
    private static final int TEXT = 0xE8C860, DIM = 0xC9A860, GOOD = 0x6FE39B, BAD = 0xFF8A80;
    private static final int TANK_X = 10, TANK_Y = 28, TANK_H = 56, ROW_X = 9, NAME_X = 31, CAST_X = 142, AUTO_X = 171, COLS = 12, CELL = 20;
    /** The place whose list is open, -1 = none. */
    int pick = next;
    /** Pictures: the next screen opens with this list. */
    static int next = -1;

    public FoundryScreen(FoundryMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = FoundryMenu.W;
        imageHeight = FoundryMenu.H;
        titleLabelX = 9;
        inventoryLabelX = FoundryMenu.INV_X;
        inventoryLabelY = FoundryMenu.INV_Y - 10;
    }

    private FoundryBE be() {
        return menu.be;
    }

    /** Pictures: the next screen opens with the Skins tab on this skin. */
    static int nextSkin = -1;
    private SkinPanel skins;

    @Override
    protected void init() {
        super.init();
        if (skins != null) return;
        int n = be().floors;
        double[] age = { 1e6, 1e6, 1e6, 1e6 };
        FoundryModel.Cast none = new FoundryModel.Cast(-1, null, false);
        skins = new SkinPanel(menu.containerId, menu.skins, () -> be().skin(), dev.stentik.ctccore.Foundry.TOP[n] + 1, 6.4, (skin, t) -> {
            int look = be().shown.look;
            return List.of(new FoundryModel(look, true, skin).walls(n, age), new FoundryModel(look, true, skin).moving(n, age, t, .7, true, n > 1, t, new FoundryModel.Cast[] { none, none, none }, false, 0, 0, 60));
        });
        if (nextSkin >= 0) { skins.open = true; skins.chosen = nextSkin; nextSkin = -1; }
    }

    private int tab() {
        return leftPos + titleLabelX + font.width(title) + 6;
    }

    private record Choice(int id, RecipeHolder<Casting> recipe) {}

    private List<Choice> choices() {
        List<Choice> out = new ArrayList<>();
        var all = FoundryRecipes.castings(minecraft.level);
        for (int i = 0; i < all.size(); i++) if (!be().molds.getStackInSlot(all.get(i).value().mold().ordinal()).isEmpty()) out.add(new Choice(i, all.get(i)));
        return out;
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static int row(int i) {
        return FoundryMenu.PLACE_Y + i * FoundryMenu.STEP;
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    // ------------------------------------------------------------------ background

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        FoundryBE be = be();
        CtcUi.panel(g, x, y, imageWidth, imageHeight);
        CtcUi.inset(g, x + 5, y + 3, imageWidth - 10, 13);
        skins.tab(g, font, tab(), y + 3, mouseX, mouseY);
        for (int i = 0; i < 5; i++) {
            Metal m = Metal.values()[i];
            int tx = x + TANK_X + i * 12, h = (TANK_H - 4) * be.tanks[i] / FoundryBE.TANK;
            CtcUi.inset(g, tx, y + TANK_Y, 11, TANK_H);
            if (m.floor > be.floors) g.fill(tx + 2, y + TANK_Y + 2, tx + 9, y + TANK_Y + TANK_H - 2, 0x90000000);
            if (be.tanks[i] > 0) {
                h = Math.max(1, h);
                int b = y + TANK_Y + TANK_H - 2;
                g.fill(tx + 2, b - h, tx + 9, b, 0xFF000000 | m.color);
                g.fill(tx + 2, b - h, tx + 4, b, 0x50FFFFFF);
                g.fill(tx + 2, b - h, tx + 9, b - h + 1, 0x90FFFFFF);
            }
        }
        // power (from the second floor on), the fire and its slot
        if (be.floors > 1) {
            CtcUi.inset(g, x + 75, y + TANK_Y, 16, 30);
            int h = 26 * be.energy.getEnergyStored() / FoundryBE.POWER;
            g.fill(x + 77, y + TANK_Y + 28 - h, x + 89, y + TANK_Y + 28, 0xFF4FA8E8);
            g.fill(x + 77, y + TANK_Y + 28 - h, x + 79, y + TANK_Y + 28, 0xFFA8DCFF);
        }
        int fire = be.burnTotal <= 0 ? 0 : Math.min(16, 16 * be.burn / be.burnTotal);
        g.fill(x + 93, y + 65, x + 96, y + 83, 0xFF1A1512);
        if (fire > 0) { g.fill(x + 93, y + 82 - fire, x + 96, y + 82, 0xFFFF8A2A); g.fill(x + 93, y + 82 - fire, x + 94, y + 82, 0xFFFFD070); }
        for (int i = 0; i < menu.slots.size(); i++) {
            var s = menu.slots.get(i);
            CtcUi.inset(g, x + s.x - 1, y + s.y - 1, 18, 18);
            if (i >= 22 && i < menu.own() && !s.hasItem()) faded(g, new ItemStack(Foundry.MOLDS.get(i - 22).get()), x + s.x, y + s.y);
        }
        // what melts right now: a line over the grid that fills up
        CtcUi.bar(g, x + FoundryMenu.MELT_X - 1, y + 21, 54, 8, be.status == FoundryBE.WORKING ? be.melt : 0, 0xFFFF9A3A);
        for (int i = 0; i < 3; i++) place(g, x, y + row(i), i, mouseX, mouseY, partial);
    }

    private static void faded(GuiGraphics g, ItemStack s, int x, int y) {
        g.renderFakeItem(s, x, y);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x, y, x + 16, y + 16, 0xC0201C1A);
        g.pose().popPose();
    }

    private void place(GuiGraphics g, int x, int y, int i, int mx, int my, float partial) {
        FoundryBE.Place p = be().places[i];
        Casting c = FoundryRecipes.casting(minecraft.level, p.recipe);
        boolean over = pick < 0;
        CtcUi.button(g, x + ROW_X, y, 19, 19, pick == i ? 0xFFF0C060 : 0, over && in(mx, my, x + ROW_X, y, 19, 19));
        if (c == null) g.drawString(font, "+", x + ROW_X + 7, y + 6, TEXT, false);
        else g.renderFakeItem(c.result(), x + ROW_X + 1, y + 1);
        CtcUi.inset(g, x + NAME_X - 1, y, CAST_X - NAME_X - 1, 19);
        if (c == null) g.drawString(font, Component.translatable("ctccore.foundry.choose"), x + NAME_X + 3, y + 6, DIM, false);
        else {
            // what it takes: metal in ingots, then the parts; green = there, red = not enough
            int px = x + NAME_X + 2;
            boolean metal = be().tanks[c.metal().ordinal()] >= c.amount() || p.progress > 0;
            g.fill(px, y + 3, px + 7, y + 10, 0xFF000000 | c.metal().color);
            g.fill(px, y + 3, px + 7, y + 4, 0x90FFFFFF);
            String t = amount(c.amount());
            g.drawString(font, t, px + 9, y + 3, metal ? GOOD : BAD, false);
            px += 11 + font.width(t);
            for (var part : c.parts()) {
                ItemStack[] s = part.ingredient().getItems();
                if (s.length == 0) continue;
                boolean ok = be().count(part.ingredient()) >= part.count() || p.progress > 0;
                g.pose().pushPose();
                g.pose().translate(px, y + 1, 0);
                g.pose().scale(0.625f, 0.625f, 1);
                g.renderFakeItem(s[0], 0, 0);
                g.pose().popPose();
                String n = String.valueOf(part.count());
                g.drawString(font, n, px + 11, y + 3, ok ? GOOD : BAD, false);
                px += 13 + font.width(n);
            }
            float done = p.progress > 0 ? Math.min(1, (p.progress + partial) / p.time) : 0;
            CtcUi.bar(g, x + NAME_X, y + 11, CAST_X - NAME_X - 3, 8, done, 0xFF000000 | (done < FoundryBE.COOL ? 0xFF9A3A : 0x8FB8D8));
        }
        boolean can = c != null && be().cannot(i) == null;
        CtcUi.button(g, x + CAST_X, y, 28, 19, can ? 0xFF6FE39B : 0, over && in(mx, my, x + CAST_X, y, 28, 19));
        label(g, "Cast", x + CAST_X + 14, y + 6, can ? 0xFFF4DC : 0x8A7A5A);
        CtcUi.button(g, x + AUTO_X, y, 27, 19, p.auto ? 0xFFF0C060 : 0, over && in(mx, my, x + AUTO_X, y, 27, 19));
        label(g, "Auto", x + AUTO_X + 14, y + 6, p.auto ? 0xFFE08A : 0x8A7A5A);
    }

    private void label(GuiGraphics g, String s, int cx, int y, int col) {
        g.drawString(font, s, cx - font.width(s) / 2, y, col, false);
    }

    private static String amount(int mb) {
        return mb % 100 == 0 ? String.valueOf(mb / 100) : String.valueOf(mb / 100.0);
    }

    // ------------------------------------------------------------------ labels, the list and the hints

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, 6, TEXT, false);
        g.drawString(font, Component.translatable("ctccore.foundry.metal"), TANK_X + 1, 19, DIM, false);
        g.drawString(font, Component.translatable("ctccore.foundry.parts"), FoundryMenu.PARTS_X, 20, DIM, false);
        g.drawString(font, Component.translatable("ctccore.foundry.molds"), FoundryMenu.MOLD_X, 20, DIM, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DIM, false);
        var s = Component.translatable("ctccore.foundry.status." + be().status);
        g.drawString(font, s, imageWidth - 9 - font.width(s), 6, be().status == FoundryBE.WORKING ? GOOD : be().status == FoundryBE.IDLE ? DIM : BAD, false);
    }

    private int[] list(int n) {
        int lines = Math.max(1, (n + COLS - 1) / COLS), w = COLS * CELL + 14, h = lines * CELL + 26;
        return new int[] { leftPos + (imageWidth - w) / 2, topPos + FoundryMenu.INV_Y - 6 - 0, w, h };
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        if (skins.open) {
            super.render(g, -999, -999, partial);
            skins.render(g, font, width, height, mx, my);
            return;
        }
        if (pick < 0) {
            super.render(g, mx, my, partial);
            renderTooltip(g, mx, my);
            hints(g, mx, my);
            return;
        }
        super.render(g, -999, -999, partial);
        List<Choice> all = choices();
        int[] b = list(all.size());
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        g.fill(leftPos + 4, topPos + FoundryMenu.INV_Y - 12, leftPos + imageWidth - 4, topPos + imageHeight - 4, 0xB0100C0A);
        CtcUi.panel(g, b[0], b[1], b[2], b[3]);
        g.drawString(font, Component.translatable(all.isEmpty() ? "ctccore.foundry.no_molds" : "ctccore.foundry.pick"), b[0] + 9, b[1] + 8, TEXT, false);
        for (int i = 0; i < all.size(); i++) {
            Casting c = all.get(i).recipe.value();
            int cx = b[0] + 7 + i % COLS * CELL, cy = b[1] + 19 + i / COLS * CELL;
            boolean low = c.metal().floor > be().floors, now = all.get(i).recipe.id().equals(be().places[pick].recipe);
            CtcUi.button(g, cx, cy, CELL - 1, CELL - 1, now ? 0xFFF0C060 : 0, in(mx, my, cx, cy, CELL - 1, CELL - 1));
            g.renderFakeItem(c.result(), cx + 1, cy + 1);
            if (low) { g.pose().pushPose(); g.pose().translate(0, 0, 200); g.fill(cx + 1, cy + 1, cx + 18, cy + 18, 0xA0301010); g.pose().popPose(); }
        }
        g.pose().popPose();
        for (int i = 0; i < all.size(); i++) if (in(mx, my, b[0] + 7 + i % COLS * CELL, b[1] + 19 + i / COLS * CELL, CELL - 1, CELL - 1)) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            g.renderComponentTooltip(font, about(all.get(i).recipe.value()), mx, my);
            g.pose().popPose();
        }
    }

    private List<Component> about(Casting c) {
        List<Component> out = new ArrayList<>();
        out.add(c.result().getHoverName());
        out.add(Component.translatable("ctccore.foundry.takes", amount(c.amount()), Component.translatable("ctccore.metal." + c.metal().getSerializedName())).withColor(be().tanks[c.metal().ordinal()] >= c.amount() ? GOOD : BAD));
        for (var p : c.parts()) if (p.ingredient().getItems().length > 0) out.add(Component.literal(p.count() + " x ").append(p.ingredient().getItems()[0].getHoverName()).withColor(be().count(p.ingredient()) >= p.count() ? GOOD : BAD));
        if (c.metal().floor > be().floors) out.add(Component.translatable("ctccore.foundry.no.floor" + c.metal().floor).withColor(BAD));
        return out;
    }

    private void hints(GuiGraphics g, int mx, int my) {
        int x = leftPos, y = topPos;
        List<Component> t = new ArrayList<>();
        for (int i = 0; i < 5; i++) if (in(mx, my, x + TANK_X + i * 12, y + TANK_Y, 11, TANK_H)) {
            Metal m = Metal.values()[i];
            t.add(Component.translatable("ctccore.metal." + m.getSerializedName()));
            t.add(Component.translatable("ctccore.foundry.ingots", amount(be().tanks[i]), FoundryBE.TANK / 100).withColor(DIM));
            if (m.floor > be().floors) t.add(Component.translatable("ctccore.foundry.no.floor" + m.floor).withColor(BAD));
        }
        if (be().floors > 1 && in(mx, my, x + 75, y + TANK_Y, 16, 30)) t.add(Component.literal(String.format("%,d / %,d FE", be().energy.getEnergyStored(), FoundryBE.POWER)));
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()) {
            int i = menu.slots.indexOf(hoveredSlot);
            if (i == 0) t.add(Component.translatable("ctccore.foundry.slot.fuel"));
            else if (i < 10) t.add(Component.translatable("ctccore.foundry.slot.melt"));
            else if (i < 19) t.add(Component.translatable("ctccore.foundry.slot.parts"));
            else if (i >= 22 && i < menu.own()) t.add(Component.translatable("item.ctccore." + Mold.values()[i - 22].getSerializedName() + "_mold"));
        }
        for (int i = 0; i < 3; i++) {
            int ry = y + row(i);
            Casting c = FoundryRecipes.casting(minecraft.level, be().places[i].recipe);
            if (in(mx, my, x + ROW_X, ry, 19, 19)) { if (c != null) t.addAll(about(c)); t.add(Component.translatable("ctccore.foundry.change").withColor(DIM)); }
            else if (c != null && in(mx, my, x + NAME_X, ry, CAST_X - NAME_X - 2, 19)) t.addAll(about(c));
            else if (in(mx, my, x + CAST_X, ry, 28, 19)) { String no = be().cannot(i); t.add(Component.translatable(no == null ? "ctccore.foundry.cast" : no).withColor(no == null ? GOOD : BAD)); }
            else if (in(mx, my, x + AUTO_X, ry, 27, 19)) t.add(Component.translatable(be().places[i].auto ? "ctccore.foundry.auto.on" : "ctccore.foundry.auto.off"));
        }
        if (!t.isEmpty()) g.renderComponentTooltip(font, t, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (skins.click(mx, my, width, height) || pick < 0 && skins.clickTab(mx, my, tab(), topPos + 3)) return true;
        if (pick >= 0) {
            List<Choice> all = choices();
            int[] b = list(all.size());
            for (int i = 0; i < all.size(); i++) if (in(mx, my, b[0] + 7 + i % COLS * CELL, b[1] + 19 + i / COLS * CELL, CELL - 1, CELL - 1)) send(1000 * pick + all.get(i).id);
            pick = -1;
            return true;
        }
        for (int i = 0; i < 3; i++) {
            int y = topPos + row(i);
            if (in(mx, my, leftPos + ROW_X, y, 19, 19)) {
                if (button == 1) send(5020 + i); else { pick = i; minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f)); }
                return true;
            }
            if (in(mx, my, leftPos + CAST_X, y, 28, 19)) { send(5000 + i); return true; }
            if (in(mx, my, leftPos + AUTO_X, y, 27, 19)) { send(5010 + i); return true; }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (skins.open && (key == 256 || minecraft.options.keyInventory.matches(key, scan))) { skins.open = false; return true; }
        if (pick >= 0 && (key == 256 || minecraft.options.keyInventory.matches(key, scan))) { pick = -1; return true; }
        return super.keyPressed(key, scan, mods);
    }
}
