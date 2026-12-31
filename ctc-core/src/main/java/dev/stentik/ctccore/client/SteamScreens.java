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

    /** 3.6.1: this screen keeps its own shape, only its grey pictures become brass ({@link BrassSkin}). */
    static boolean repaints(AbstractContainerScreen<?> s) {
        if (!ClientPrefs.steamUi() || !wearing()) return false;
        Kind k = kind(s);
        return sophisticated(s) || k == Kind.NONE && BrassSkin.everywhere;
    }

    static boolean sophisticated(AbstractContainerScreen<?> s) {
        return kind(s) == Kind.SOPHISTICATED || s.getClass().getName().startsWith("net.p3pp3rf1y.");   // their settings screens too
    }

    private static final Set<String> HELMETS = Set.of("steel_helmet", "titanium_helmet", "tungsten_helmet", "voidsteel_helmet", "cracked_voidsteel_helmet");
    private static final int TITLE = 0xFFFFE2A0, LABEL = 0xFFFFD68C, DIM = 0xFFC8AA6E, LINE = 0xFF785426;
    private static final int[][] FLAMES = {
            { 0xFFFFD25A, 0xFFFF8C28, 0xFFC83C14 },   // furnace
            { 0xFFFFBE5A, 0xFFE66E28, 0xFF963C1E },   // smoker
            { 0xFFDCFAFF, 0xFF6EBEFF, 0xFF325ADC } }; // blast furnace

    private static final int[] POWER_FLAME = { 0xFFDCFAFF, 0xFF78D2FF, 0xFF2878DC };   // on FE
    private static final int FE_MAX = 20_000;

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
        if (k != Kind.INVENTORY) CtcUi.header(g, left + (w - hw) / 2, top + (furnace(k) ? 2 : 3), hw, 12);   // the inventory has its own "Crafting" plate
        g.fill(left + 8, top + h - 27, left + w - 8, top + h - 26, LINE);   // between the inventory and the hotbar

        int big = -1;   // the output slot gets a larger socket
        boolean noFuel = false;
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
                FurnaceInfo.Data d = info(s);
                boolean powered = d != null && d.power() > 0;
                CtcUi.inset(g, left + 43, top + 15, 103, 57);
                CtcUi.inset(g, left + 55, top + 35, 18, 17);
                if (m.isLit()) flame(g, left + 58, top + 37, powered ? 1 : m.getLitProgress(), powered ? POWER_FLAME : FLAMES[k == Kind.SMOKER ? 1 : k == Kind.BLAST ? 2 : 0]);
                CtcUi.bar(g, left + 79, top + 34, 28, 8, m.getBurnProgress(), powered ? 0x78C8FF : 0xFFB040);
                if (d != null) CtcUi.bar(g, left + 79, top + 49, 28, 8, masteryPart(d), 0xE8C860);
                if (powered) {
                    CtcUi.inset(g, left + 6, top + 15, 15, 56);
                    int fh = Math.round(40 * Math.min(1f, d.energy() / (float) FE_MAX));
                    g.fill(left + 9, top + 28, left + 18, top + 69, 0xFF140A0C);
                    if (fh > 0) {
                        g.fill(left + 9, top + 69 - fh, left + 18, top + 69, 0xFFDC2828);
                        for (int y = top + 69 - fh; y < top + 69; y += 4) g.fill(left + 9, y, left + 18, y + 1, 0xFFFF7864);
                    }
                    for (int i = 0; i < 3; i++) {
                        CtcUi.socket(g, left + 150, top + 16 + i * 18, 18, 0);
                        if (i < d.amps().size()) {
                            ResourceLocation id = ResourceLocation.tryParse(d.amps().get(i));
                            if (id != null) g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)), left + 151, top + 17 + i * 18);
                        }
                    }
                    if (!s.getMenu().getSlot(1).hasItem()) {   // no fuel needed: a bolt instead of the empty fuel slot
                        noFuel = true;
                        bolt(g, left + 56, top + 53);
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
            if (!sl.isActive() || noFuel && i == 1) continue;
            if (i == big) CtcUi.socket(g, left + sl.x - 5, top + sl.y - 5, 26, 0);
            else CtcUi.socket(g, left + sl.x - 1, top + sl.y - 1, 18, 0);
        }
        if (k == Kind.INVENTORY && Minecraft.getInstance().player != null)   // the player model was under our paint: draw it again
            net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 26, top + 8, left + 75, top + 78,
                    30, 0.0625f, mouseX, mouseY, Minecraft.getInstance().player);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ Sophisticated Storage (frame only)

    private static java.lang.reflect.Field scrollField, countField, searchField;
    private static java.lang.reflect.Method lineMethod, searchOpen, titleRoom;
    private static boolean sophisticatedBroken;

    /**
     * Sophisticated chests and barrels: brass frame, header and sockets for every slot; their filter stripes are drawn after
     * this by their own code. 3.6.1: tabs, buttons and the scrolled view are repainted by BrassSkin.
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
                lineMethod = base.getDeclaredMethod("getSlotsOnLine");
                lineMethod.setAccessible(true);
                searchField = base.getDeclaredField("searchBox");
                searchField.setAccessible(true);
                searchOpen = searchField.getType().getDeclaredMethod("isExpandedOrFocused");
                searchOpen.setAccessible(true);
                titleRoom = base.getDeclaredMethod("getTitleMaxWidth");
                titleRoom.setAccessible(true);
            }
            if (scrollField.get(s) != null) return;
            int left = s.getGuiLeft(), top = s.getGuiTop(), w = s.getXSize(), h = s.getYSize();
            g.pose().pushPose();
            CtcUi.panel(g, left, top, w, h);
            g.fill(left + 8, top + h - 27, left + w - 8, top + h - 26, LINE);
            for (Slot sl : s.getMenu().slots)
                if (sl.isActive() && sl.container instanceof net.minecraft.world.entity.player.Inventory)
                    CtcUi.socket(g, left + sl.x - 1, top + sl.y - 1, 18, 0);
            int n = countField.getInt(s), line = Math.max(1, (Integer) lineMethod.invoke(s));
            for (int i = 0; i < n; i++) CtcUi.socket(g, left + 7 + i % line * 18, top + 17 + i / line * 18, 18, 0);   // 3.6.1: ours, theirs were white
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
        int room = w - 40;
        try {   // 3.0.1: an open search box lies over the title; our plate hid the first letters typed into it
            Object box = searchField.get(s);
            if (box != null && (Boolean) searchOpen.invoke(box)) return;
            room = Math.max(0, Math.min(room, (Integer) titleRoom.invoke(s)));
        } catch (Throwable e) {
            return;   // better no plate than one over their search box
        }
        String title = font.plainSubstrByWidth(s.getTitle().getString(), room);
        if (title.isEmpty()) return;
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

    /** 3.0.1: a blue lightning bolt, 16x16, where a powered furnace would have its fuel. */
    private static void bolt(GuiGraphics g, int x, int y) {
        String[] px = { ".....xxxx", "....xxxx.", "...xxxx..", "..xxxx...", ".xxxxxxx.", "xxxxxxx..", "...xxx...", "..xxx....", "..xx.....", ".xx......", ".x......." };
        for (int r = 0; r < px.length; r++)
            for (int c = 0; c < px[r].length(); c++)
                if (px[r].charAt(c) == 'x') {
                    g.fill(x + 4 + c, y + 4 + r, x + 5 + c, y + 5 + r, 0xFF10243C);
                    g.fill(x + 3 + c, y + 3 + r, x + 4 + c, y + 4 + r, r < 5 ? 0xFFC8F0FF : 0xFF6EBEFF);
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
        g.drawString(font, s.getTitle(), (w - font.width(s.getTitle())) / 2, furnace(k) ? 4 : 5, TITLE, true);
        g.drawString(font, Component.translatable("container.inventory"), 8, h - 94, LABEL, true);
        FurnaceInfo.Data d = info(s);
        if (furnace(k) && d != null) {
            int l = Math.max(1, d.level());
            small(g, font, "Lv" + l + (l >= 5 ? " max" : "  " + d.xp() + "/" + FurnaceMastery.LEVELS[l + 1]), 76, 60, 68, LABEL);
            if (d.power() > 1) g.drawString(font, "x" + d.power(), 86, 22, 0xFF96D2FF, true);
            if (d.power() > 0) {
                g.drawString(font, "FE", 8, 18, DIM, true);
                small(g, font, "Amps", 150, 8, 18, DIM);
            }
        }
        return true;
    }

    /** Text shrunk to fit that width. */
    private static void small(GuiGraphics g, Font font, String text, int x, int y, int width, int color) {
        float k = Math.min(1f, width / (float) font.width(text));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - k) * 4, 0);
        g.pose().scale(k, k, 1);
        g.drawString(font, text, 0, 0, color, true);
        g.pose().popPose();
    }

    // ------------------------------------------------------------------ tooltips for the furnace extras

    private static boolean drawingTip;

    @SubscribeEvent
    public static void tips(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> s)) return;
        List<Component> tip = tip(s, event.getMouseX(), event.getMouseY());
        if (tip.isEmpty()) return;
        drawingTip = true;
        event.getGuiGraphics().renderComponentTooltip(Minecraft.getInstance().font, tip, event.getMouseX(), event.getMouseY());
        drawingTip = false;
    }

    /** 3.6.1: JEI's "Show Recipes" over the middle of the furnace lay on top of our tooltips; ours says it in its last line. */
    @SubscribeEvent
    public static void onlyOurs(net.neoforged.neoforge.client.event.RenderTooltipEvent.Pre event) {
        if (drawingTip || !(Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> s)) return;
        if (event.getItemStack().isEmpty() && !tip(s, event.getX(), event.getY()).isEmpty()) event.setCanceled(true);
    }

    private static List<Component> tip(AbstractContainerScreen<?> s, int mouseX, int mouseY) {
        List<Component> tip = new ArrayList<>();
        if (!furnace(active(s))) return tip;
        FurnaceInfo.Data d = info(s);
        if (d == null || !s.getMenu().getCarried().isEmpty()) return tip;
        int mx = mouseX - s.getGuiLeft(), my = mouseY - s.getGuiTop();
        if (in(mx, my, 79, 49, 28, 8) || in(mx, my, 76, 59, 68, 11)) {
            int l = Math.max(1, d.level());
            tip.add(Component.literal("Furnace Mastery Lv" + l).withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal(l >= 5 ? d.xp() + " XP (max)" : d.xp() + " / " + FurnaceMastery.LEVELS[l + 1] + " XP").withStyle(ChatFormatting.GRAY));
        } else if (d.power() > 0 && in(mx, my, 6, 15, 15, 56)) {
            tip.add(Component.literal(String.format(java.util.Locale.ROOT, "%,d / %,d FE", d.energy(), FE_MAX).replace(',', ' ')).withStyle(ChatFormatting.RED));
            tip.add(Component.literal("Uses " + 10 * d.power() + " FE/t while cooking").withStyle(ChatFormatting.GRAY));
        } else if (d.power() > 0 && in(mx, my, 79, 20, 28, 22)) {
            tip.add(Component.literal("Powered: cooks x" + d.power()).withStyle(ChatFormatting.AQUA));
        } else if (d.power() > 0 && in(mx, my, 150, 7, 18, 63)) {
            tip.add(Component.literal("Amplifiers: " + d.amps().size() + " / 3").withStyle(ChatFormatting.GOLD));
            tip.add(Component.literal("Right-click the furnace with an Amplifier to add one").withStyle(ChatFormatting.GRAY));
        }
        else if (d.power() > 0 && !s.getMenu().getSlot(1).hasItem() && in(mx, my, 55, 52, 18, 18))
            tip.add(Component.literal("Runs on FE, no fuel needed").withStyle(ChatFormatting.AQUA));
        if (!tip.isEmpty() && in(mx, my, 78, 32, 28, 23) && net.neoforged.fml.ModList.get().isLoaded("jei"))   // their click area
            tip.add(Component.literal("Click: show recipes").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
