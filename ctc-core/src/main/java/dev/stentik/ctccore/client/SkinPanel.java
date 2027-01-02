package dev.stentik.ctccore.client;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.MachineSkins;
import dev.stentik.ctccore.MachineSkins.Skin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** 3.7 the Skins tab of the big machines: ten looks, a turning picture of this machine in the chosen one, and what it costs. */
public final class SkinPanel {
    private static final int W = 252, H = 188, CELL_W = 58, CELL_H = 28, TEXT = 0xE8C860, DIM = 0xC9A860, GOOD = 0x6FE39B, BAD = 0xFF8A80;
    private final int menu;
    private final ContainerData paid;
    private final Supplier<Integer> worn;
    /** The machine in a skin at a time in seconds. */
    private final BiFunction<String, Double, List<Mesh>> picture;
    /** Height and width of the machine in blocks, for the size of the picture. */
    private final double tall, wide;
    public boolean open;
    /** 3.8: the Grand Cog has looks of its own. */
    private List<Skin> skins = java.util.Arrays.stream(Skin.values()).filter(s -> s != Skin.POLISHED).toList();
    private boolean cog;
    int chosen;

    public SkinPanel(int menu, ContainerData paid, Supplier<Integer> worn, double tall, double wide, BiFunction<String, Double, List<Mesh>> picture) {
        this.menu = menu;
        this.paid = paid;
        this.worn = worn;
        this.tall = tall;
        this.wide = wide;
        this.picture = picture;
        this.chosen = worn.get();
    }

    public SkinPanel cog() {
        cog = true;
        skins = List.of(Skin.BRASS, Skin.POLISHED);
        return this;
    }

    private Component title(Skin s) {
        return cog && s == Skin.BRASS ? Component.translatable("ctccore.skin.weathered") : s.title();
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** The small button in the title bar. */
    public void tab(GuiGraphics g, Font font, int x, int y, double mx, double my) {
        CtcUi.button(g, x, y, 36, 13, open ? 0xFFF0C060 : 0, !open && in(mx, my, x, y, 36, 13));
        Component t = Component.translatable("ctccore.skins");
        g.drawString(font, t, x + 18 - font.width(t) / 2, y + 3, 0xFFF4DC, false);
    }

    private static int x(int sw) {
        return (sw - W) / 2;
    }

    private static int y(int sh) {
        return (sh - H) / 2;
    }

    /** Over everything else of the screen. */
    public void render(GuiGraphics g, Font font, int sw, int sh, int mx, int my) {
        if (!open) return;
        int x = x(sw), y = y(sh);
        g.pose().pushPose();
        g.pose().translate(0, 0, 350);
        g.fill(0, 0, sw, sh, 0x90100C0A);
        CtcUi.panel(g, x, y, W, H);
        g.drawString(font, Component.translatable("ctccore.skins.title"), x + 10, y + 9, TEXT, false);
        g.drawString(font, "x", x + W - 15, y + 8, in(mx, my, x + W - 20, y + 5, 14, 14) ? 0xFFFFFF : DIM, false);
        for (int n = 0; n < skins.size(); n++) {
            Skin s = skins.get(n);
            int i = s.ordinal(), cx = x + 9 + n % 2 * (CELL_W + 2), cy = y + 22 + n / 2 * (CELL_H + 1);
            boolean has = MachineSkins.open(paid, s);
            CtcUi.button(g, cx, cy, CELL_W, CELL_H, worn.get() == i ? 0xFF6FE39B : chosen == i ? 0xFFF0C060 : 0, in(mx, my, cx, cy, CELL_W, CELL_H));
            swatch(g, s, cx + 5, cy + 5);
            g.pose().pushPose();
            g.pose().translate(cx + 25, cy + 7, 0);
            g.pose().scale(.55f, .55f, 1);
            g.drawString(font, title(s), 0, 0, has ? 0xFFF4DC : 0xA89878, false);
            g.drawString(font, has ? Component.translatable(worn.get() == i ? "ctccore.skins.worn" : "ctccore.skins.owned") : Component.literal(paid.get(i) + " / " + MachineSkins.NEED), 0, 13, worn.get() == i ? GOOD : has ? DIM : BAD, false);
            g.pose().popPose();
            if (!has) g.fill(cx + 4, cy + 4, cx + 22, cy + 23, 0x70100C0A);
        }
        int px = x + 131, pw = W - 141, ph = 108;
        CtcUi.inset(g, px, y + 22, pw, ph);
        g.fill(px + 2, y + 24, px + pw - 2, y + 20 + ph, 0xFF39414C);
        Skin s = Skin.of(chosen);
        machine(g, s, px + pw / 2, y + 22 + ph / 2, pw - 8, ph - 8);
        g.pose().translate(0, 0, 120);
        boolean has = MachineSkins.open(paid, s);
        g.drawString(font, title(s), px + pw / 2 - font.width(title(s)) / 2, y + 27, 0xFFF4DC, true);
        if (has) {
            Component t = Component.translatable(worn.get() == chosen ? "ctccore.skins.is_worn" : "ctccore.skins.is_open");
            g.drawString(font, t, px + pw / 2 - font.width(t) / 2, y + 139, worn.get() == chosen ? GOOD : DIM, false);
        } else {
            ItemStack p = new ItemStack(s.price.get());
            g.renderFakeItem(p, px + 1, y + 134);
            int mine = own(p);
            g.pose().pushPose();
            g.pose().translate(px + 21, y + 135, 0);
            g.pose().scale(.7f, .7f, 1);
            g.drawString(font, p.getHoverName(), 0, 0, 0xFFF4DC, false);
            g.drawString(font, Component.translatable("ctccore.skins.price", paid.get(chosen), MachineSkins.NEED, mine), 0, 11, mine > 0 ? GOOD : BAD, false);
            g.pose().popPose();
        }
        boolean can = has ? worn.get() != chosen : own(new ItemStack(s.price.get())) > 0;
        CtcUi.button(g, px, y + 154, pw, 20, can ? 0xFF6FE39B : 0, can && in(mx, my, px, y + 154, pw, 20));
        Component b = Component.translatable(has ? "ctccore.skins.wear" : "ctccore.skins.pay");
        g.drawString(font, b, px + pw / 2 - font.width(b) / 2, y + 160, can ? 0xFFF4DC : 0x8A7A5A, false);
        g.pose().popPose();
    }

    private static int own(ItemStack price) {
        var p = Minecraft.getInstance().player;
        return p == null ? 0 : p.getAbilities().instabuild ? 64 : p.getInventory().countItem(price.getItem());
    }

    /** Three of its materials. */
    private void swatch(GuiGraphics g, Skin s, int x, int y) {
        String f = "textures/machine/" + (s.folder().isEmpty() ? "" : "skin/" + s.folder() + "/");
        if (cog) {
            g.blit(CtcCore.id(f + "grand.png"), x, y, 0, 0, 16, 16, 64, 64);
            g.blit(CtcCore.id(f + "grand_brass.png"), x, y + 12, 0, 0, 16, 5, 32, 32);
            g.blit(CtcCore.id(f + "grand_patina.png"), x + 13, y, 0, 0, 4, 12, 32, 32);
            return;
        }
        g.blit(CtcCore.id(f + "navy.png"), x, y, 0, 0, 16, 16, 16, 16);
        g.blit(CtcCore.id(f + "brass.png"), x, y + 12, 0, 0, 16, 5, 16, 16);
        g.blit(CtcCore.id(f + "copper.png"), x + 13, y, 0, 0, 4, 12, 16, 16);
    }

    private void machine(GuiGraphics g, Skin s, int cx, int cy, int w, int h) {
        double t = FoundryRenderer.clock >= 0 ? FoundryRenderer.clock : net.minecraft.Util.getMillis() % 3600000 / 1000.0;
        float size = (float) Math.min(h / (tall + wide * .3), w / (wide * 1.35)), tilt = 24, turn = (float) (t * 22 % 360) + 28;
        g.flush();
        g.enableScissor(cx - w / 2 - 2, cy - h / 2 - 2, cx + w / 2 + 2, cy + h / 2 + 2);
        g.pose().pushPose();
        g.pose().translate(cx, cy + 2, 60);
        g.pose().scale(size, -size, size);
        g.pose().mulPose(Axis.XP.rotationDegrees(tilt));
        g.pose().mulPose(Axis.YP.rotationDegrees(turn));
        g.pose().translate(0, -tall / 2, 0);
        Vec3 cam = new Vec3(0, 0, 60).xRot(tilt * net.minecraft.util.Mth.DEG_TO_RAD).yRot(-turn * net.minecraft.util.Mth.DEG_TO_RAD);
        Lighting.setupForEntityInInventory();
        FoundryRenderer.draw(g.pose(), g.bufferSource(), picture.apply(s.folder(), t), 240, 240, cam, -1);
        g.flush();
        Lighting.setupFor3DItems();
        g.pose().popPose();
        g.disableScissor();
    }

    /** True = the click was for the panel (or closed it). */
    public boolean click(double mx, double my, int sw, int sh) {
        if (!open) return false;
        int x = x(sw), y = y(sh), px = x + 131, pw = W - 141;
        if (!in(mx, my, x, y, W, H) || in(mx, my, x + W - 20, y + 5, 14, 14)) open = false;
        for (int i = 0; i < skins.size(); i++) if (in(mx, my, x + 9 + i % 2 * (CELL_W + 2), y + 22 + i / 2 * (CELL_H + 1), CELL_W, CELL_H)) {
            chosen = skins.get(i).ordinal();
            sound();
        }
        if (open && in(mx, my, px, y + 154, pw, 20)) {
            Minecraft.getInstance().gameMode.handleInventoryButtonClick(menu, MachineSkins.BUTTON + chosen);
            sound();
        }
        return true;
    }

    /** A click on the small button in the title bar. */
    public boolean clickTab(double mx, double my, int x, int y) {
        if (open || !in(mx, my, x, y, 36, 13)) return false;
        open = true;
        chosen = worn.get();
        sound();
        return true;
    }

    private static void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }
}
