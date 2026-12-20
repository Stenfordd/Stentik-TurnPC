package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.FurnaceInfo;
import dev.stentik.ctccore.FurnaceMastery;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BlastFurnaceScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.FurnaceScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.gui.screens.inventory.SmokerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 2.9 brass screens: Crafting Table, Furnace, Smoker, Blast Furnace, chests, barrels and shulker boxes get the steampunk
 * frame of the H panel. Only while the player wears a Steel helmet or better, and it can be switched off in H (Gear tab).
 * Slots, buttons and the recipe book stay vanilla; this only paints over the background and draws its own labels.
 * Furnaces also show the Power Chip (FE, speed, Amplifiers) and the furnace's Mastery, sent by FurnaceInfo.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class SteamScreens {
    private enum Kind { NONE, CRAFTING, FURNACE, SMOKER, BLAST, CHEST, SOPHISTICATED, INVENTORY }

    private static final Set<String> HELMETS = Set.of("steel_helmet", "titanium_helmet", "tungsten_helmet", "voidsteel_helmet", "cracked_voidsteel_helmet");
    private static final int TITLE = 0xFFFFE2A0, LABEL = 0xFFFFD68C, DIM = 0xFFC8AA6E, LINE = 0xFF785426;
    private static final int[][] FLAMES = {
            { 0xFFFFD25A, 0xFFFF8C28, 0xFFC83C14 },   // furnace
            { 0xFFFFBE5A, 0xFFE66E28, 0xFF963C1E },   // smoker
            { 0xFFDCFAFF, 0xFF6EBEFF, 0xFF325ADC } }; // blast furnace

    private static final String SOPHISTICATED_BASE = "net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase";
    private static FurnaceInfo.Data info;
    private static Screen infoFor;

    private SteamScreens() {
    }

    /** Called by FurnaceInfo when the server sends the open furnace's state. */
    public static void furnace(FurnaceInfo.Data d) {
        info = d;
        infoFor = Minecraft.getInstance().screen;
    }

    private static FurnaceInfo.Data info(Screen s) {
        return infoFor == s ? info : null;
    }

    public static boolean wearing() {
        var p = Minecraft.getInstance().player;
        if (p == null) return false;
        var id = BuiltInRegistries.ITEM.getKey(p.getItemBySlot(EquipmentSlot.HEAD).getItem());
        return id.getNamespace().equals(CtcCore.MODID) && HELMETS.contains(id.getPath());
    }

    private static Kind kind(AbstractContainerScreen<?> s) {
        Class<?> c = s.getClass();
        if (c == CraftingScreen.class) return Kind.CRAFTING;
        if (c == net.minecraft.client.gui.screens.inventory.InventoryScreen.class) return Kind.INVENTORY;
        if (c == FurnaceScreen.class) return Kind.FURNACE;
        if (c == SmokerScreen.class) return Kind.SMOKER;
        if (c == BlastFurnaceScreen.class) return Kind.BLAST;
        if (c == ContainerScreen.class || c == ShulkerBoxScreen.class) return Kind.CHEST;
        for (Class<?> x = c; x != null; x = x.getSuperclass())
            if (x.getName().equals(SOPHISTICATED_BASE)) return Kind.SOPHISTICATED;   // 2.9.3: drawn from inside their renderBg (SophisticatedScreenMixin)
        return Kind.NONE;
    }

    private static Kind active(AbstractContainerScreen<?> s) {
        Kind k = kind(s);
        if (k == Kind.NONE || !ClientPrefs.steamUi() || !wearing()) return Kind.NONE;
        return k;
    }

    private static boolean furnace(Kind k) {
        return k == Kind.FURNACE || k == Kind.SMOKER || k == Kind.BLAST;
    }

    // ------------------------------------------------------------------ background (before the buttons)

    public static void background(AbstractContainerScreen<?> s, GuiGraphics g, int mouseX, int mouseY) {
        Kind k = active(s);
        if (k == Kind.NONE) return;
        if (k == Kind.SOPHISTICATED) return;   // 2.9.3: their renderBg paints after this hook; SophisticatedScreenMixin calls sophisticatedBg

        Font font = Minecraft.getInstance().font;
        int left = s.getGuiLeft(), top = s.getGuiTop(), w = s.getXSize(), h = s.getYSize();
        g.pose().pushPose();
        CtcUi.panel(g, left, top, w, h);
        int hw = Math.max(56, font.width(s.getTitle()) + 20);
        if (k != Kind.INVENTORY) CtcUi.header(g, left + (w - hw) / 2, top + 3, hw, 12);   // the inventory has its own "Crafting" plate
        g.fill(left + 8, top + h - 27, left + w - 8, top + h - 26, LINE);   // between the inventory and the hotbar

        int big = -1;   // the output slot gets a larger socket
        switch (k) {
            case CRAFTING -> {
                CtcUi.inset(g, left + 25, top + 13, 126, 59);
                boolean result = s.getMenu().getSlot(0).hasItem();
                CtcUi.bar(g, left + 90, top + 39, 24, 8, result ? 1 : 0, 0xFFB040);
                gear(g, left + 160, top + 24, 5);
                gear(g, left + 162, top + 60, 3);
                big = 0;
            }
            case FURNACE, SMOKER, BLAST -> {
                var m = (AbstractFurnaceMenu) s.getMenu();
                CtcUi.inset(g, left + 26, top + 13, 120, 59);
                CtcUi.inset(g, left + 55, top + 35, 18, 17);
                if (m.isLit()) flame(g, left + 58, top + 37, m.getLitProgress(), FLAMES[k == Kind.SMOKER ? 1 : k == Kind.BLAST ? 2 : 0]);
                FurnaceInfo.Data d = info(s);
                boolean powered = d != null && d.power() > 0;
                CtcUi.bar(g, left + 79, top + 39, 28, 8, m.getBurnProgress(), powered ? 0x78C8FF : 0xFFB040);
                if (d != null) {
                    CtcUi.bar(g, left + 79, top + 58, 28, 8, masteryPart(d), 0xE8C860);
                    if (powered) {
                        CtcUi.inset(g, left + 7, top + 15, 11, 56);
                        int fh = Math.round(52 * Math.min(1f, d.energy() / 20_000f));
                        if (fh > 0) {
                            g.fill(left + 9, top + 69 - fh, left + 16, top + 69, 0xFFDC2828);
                            for (int y = top + 69 - fh; y < top + 69; y += 4) g.fill(left + 9, y, left + 16, y + 1, 0xFFFF7864);
                        }
                        for (int i = 0; i < 3; i++) {
                            CtcUi.socket(g, left + 150, top + 14 + i * 19, 18, 0);
                            if (i < d.amps().size()) {
                                ResourceLocation id = ResourceLocation.tryParse(d.amps().get(i));
                                if (id != null) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)), left + 151, top + 15 + i * 19);
                            }
                        }
                    }
                }
                big = 2;
            }
            case INVENTORY -> {
                CtcUi.inset(g, left + 24, top + 6, 53, 74);
                g.fill(left + 26, top + 8, left + 75, top + 78, 0xFF101218);
                boolean result = s.getMenu().getSlot(0).hasItem();
                CtcUi.bar(g, left + 134, top + 32, 18, 8, result ? 1 : 0, 0xFFB040);
                big = 0;
            }
            case CHEST -> {
                int rows = s.getMenu() instanceof ChestMenu c ? c.getRowCount() : 3;
                CtcUi.inset(g, left + 6, top + 15, w - 12, rows * 18 + 5);
            }
            default -> {
            }
        }
        List<Slot> slots = s.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            Slot sl = slots.get(i);
            if (!sl.isActive()) continue;
            if (i == big) CtcUi.socket(g, left + sl.x - 5, top + sl.y - 5, 26, 0);
            else CtcUi.socket(g, left + sl.x - 1, top + sl.y - 1, 18, 0);
        }
        if (k == Kind.INVENTORY && Minecraft.getInstance().player != null)   // the player model was under our paint: draw it again
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 26, top + 8, left + 75, top + 78,
                    30, 0.0625f, mouseX, mouseY, Minecraft.getInstance().player);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ Sophisticated Storage (frame only)

    private static java.lang.reflect.Field scrollField, countField;
    private static java.lang.reflect.Method slotBgMethod;
    private static boolean sophisticatedBroken;

    /**
     * Sophisticated chests and barrels: brass frame, header and player inventory sockets, then their own slot grid is drawn
     * again on top (with filter stripes and remembered items), so nothing they show is lost. With a scroll panel (very big
     * chests on a small screen) it stays their look.
     */
    public static void sophisticatedBg(AbstractContainerScreen<?> s, GuiGraphics g) {
        if (active(s) == Kind.SOPHISTICATED) sophisticated(s, g);
    }

    private static void sophisticated(AbstractContainerScreen<?> s, GuiGraphics g) {
        if (sophisticatedBroken) return;
        try {
            if (scrollField == null) {
                Class<?> base = Class.forName(SOPHISTICATED_BASE);
                scrollField = base.getDeclaredField("inventoryScrollPanel");
                scrollField.setAccessible(true);
                countField = base.getDeclaredField("visibleSlotsCount");
                countField.setAccessible(true);
                slotBgMethod = base.getMethod("drawSlotBg", GuiGraphics.class, int.class);
            }
            if (scrollField.get(s) != null) return;
            int left = s.getGuiLeft(), top = s.getGuiTop(), w = s.getXSize(), h = s.getYSize();
            g.pose().pushPose();
            CtcUi.panel(g, left, top, w, h);
            g.fill(left + 8, top + h - 27, left + w - 8, top + h - 26, LINE);
            for (Slot sl : s.getMenu().slots)
                if (sl.isActive() && sl.container instanceof net.minecraft.world.entity.player.Inventory)
                    CtcUi.socket(g, left + sl.x - 1, top + sl.y - 1, 18, 0);
            slotBgMethod.invoke(s, g, countField.getInt(s));
            g.pose().popPose();
        } catch (Throwable e) {
            sophisticatedBroken = true;   // their screen changed: stay with their look, never crash
            com.mojang.logging.LogUtils.getLogger().warn("CtC brass screens: Sophisticated Storage skin off ({})", e.toString());
        }
    }

    /** 2.9.1: the inventory draws its own dark "Crafting" label; gold text goes over it. */
    @SubscribeEvent
    public static void inventoryLabels(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> s = event.getContainerScreen();
        if (active(s) != Kind.INVENTORY) return;
        Font font = Minecraft.getInstance().font;
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0, 0, 50);
        CtcUi.header(g, 93, 3, font.width(s.getTitle()) + 8, 12);
        g.drawString(font, s.getTitle(), 97, 5, TITLE, true);
        g.pose().popPose();
    }

    /** Their labels are drawn by their own code in dark grey; gold text on a header plate goes over them. */
    @SubscribeEvent
    public static void sophisticatedLabels(net.neoforged.neoforge.client.event.ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> s = event.getContainerScreen();
        if (sophisticatedBroken || active(s) != Kind.SOPHISTICATED) return;
        try {
            if (scrollField == null || scrollField.get(s) != null) return;
        } catch (Throwable e) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        GuiGraphics g = event.getGuiGraphics();
        int w = s.getXSize(), h = s.getYSize();
        String title = font.plainSubstrByWidth(s.getTitle().getString(), w - 40);
        g.pose().pushPose();
        g.pose().translate(0, 0, 50);
        CtcUi.header(g, 4, 3, font.width(title) + 10, 12);
        g.drawString(font, title, 8, 5, TITLE, true);   // their own "Inventory" label stays (ours sat elsewhere = twice)
        g.pose().popPose();
    }

    private static float masteryPart(FurnaceInfo.Data d) {
        int l = Math.max(1, Math.min(5, d.level()));
        if (l >= 5) return 1;
        int a = FurnaceMastery.LEVELS[l], b = FurnaceMastery.LEVELS[l + 1];
        return Math.max(0, Math.min(1, (d.xp() - a) / (float) (b - a)));
    }

    /** A pixel flame 12 wide and 13 high, burnt down from the top as the fuel runs out. */
    private static void flame(GuiGraphics g, int x, int y, float lit, int[] cols) {
        int n = Math.max(1, (int) Math.ceil(13 * lit));
        for (int py = 13 - n; py < 13; py++) {
            int half = py >= 10 ? 6 : 1 + py / 2;
            int col = py < 5 ? cols[0] : py < 10 ? cols[1] : cols[2];
            g.fill(x + 6 - half, y + py, x + 6 + half, y + py + 1, col);
        }
    }

    /** A small brass cog, just for looks. */
    private static void gear(GuiGraphics g, int cx, int cy, int r) {
        int c = 0xFF8C6428;
        g.fill(cx - r, cy - r + 1, cx + r + 1, cy + r, c);
        g.fill(cx - r + 1, cy - r, cx + r, cy + r + 1, c);
        g.fill(cx - 1, cy - r - 2, cx + 2, cy + r + 3, c);
        g.fill(cx - r - 2, cy - 1, cx + r + 3, cy + 2, c);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF1E1C20);
    }

    // ------------------------------------------------------------------ labels (translated to the screen's corner)

    public static boolean labels(AbstractContainerScreen<?> s, GuiGraphics g) {
        Kind k = active(s);
        if (k == Kind.NONE || k == Kind.SOPHISTICATED || k == Kind.INVENTORY) return false;
        Font font = Minecraft.getInstance().font;
        int w = s.getXSize(), h = s.getYSize();
        g.drawString(font, s.getTitle(), (w - font.width(s.getTitle())) / 2, 5, TITLE, true);
        g.drawString(font, Component.translatable("container.inventory"), 8, h - 94, LABEL, true);
        FurnaceInfo.Data d = info(s);
        if (furnace(k) && d != null) {
            g.drawString(font, "Lv" + Math.max(1, d.level()), 110, 59, LABEL, true);
            if (d.power() > 1) g.drawString(font, "x" + d.power(), 86, 28, 0xFF96D2FF, true);
            if (d.power() > 0) g.drawString(font, "FE", 7, 5, DIM, true);
        }
        return true;
    }

    // ------------------------------------------------------------------ tooltips for the furnace extras

    @SubscribeEvent
    public static void tips(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> s) || !furnace(active(s))) return;
        FurnaceInfo.Data d = info(s);
        if (d == null || !s.getMenu().getCarried().isEmpty()) return;
        int mx = event.getMouseX() - s.getGuiLeft(), my = event.getMouseY() - s.getGuiTop();
        List<Component> tip = new ArrayList<>();
        if (in(mx, my, 79, 58, 28, 8) || in(mx, my, 108, 57, 20, 11)) {
            int l = Math.max(1, d.level());
            tip.add(Component.literal("Furnace Mastery Lv" + l).withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal(l >= 5 ? d.xp() + " XP (max)" : d.xp() + " / " + FurnaceMastery.LEVELS[l + 1] + " XP").withStyle(ChatFormatting.GRAY));
        } else if (d.power() > 0 && in(mx, my, 7, 15, 11, 56)) {
            tip.add(Component.literal(d.energy() + " / 20000 FE").withStyle(ChatFormatting.RED));
            tip.add(Component.literal("Uses " + 10 * d.power() + " FE/t while cooking").withStyle(ChatFormatting.GRAY));
        } else if (d.power() > 0 && in(mx, my, 79, 26, 28, 22)) {
            tip.add(Component.literal("Powered: cooks x" + d.power()).withStyle(ChatFormatting.AQUA));
        } else if (d.power() > 0 && in(mx, my, 150, 14, 18, 57)) {
            tip.add(Component.literal("Amplifiers: " + d.amps().size() + " / 3").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("Right-click the furnace with an Amplifier to add one").withStyle(ChatFormatting.GRAY));
        }
        if (!tip.isEmpty()) event.getGuiGraphics().renderComponentTooltip(Minecraft.getInstance().font, tip, event.getMouseX(), event.getMouseY());
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
