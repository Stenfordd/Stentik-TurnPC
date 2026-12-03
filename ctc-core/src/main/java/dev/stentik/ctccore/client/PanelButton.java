package dev.stentik.ctccore.client;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 2.7: a small chip button in the top right corner of the inventory opens the Chip panel, and H works with the inventory
 * open too. Drawn and clicked through screen events, so it follows the inventory when the recipe book moves it.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class PanelButton {
    private static final int SIZE = 14;

    private PanelButton() {
    }

    private static int x(InventoryScreen s) {
        return s.getGuiLeft() + s.getXSize() - SIZE - 3;
    }

    private static int y(InventoryScreen s) {
        return s.getGuiTop() + 3;
    }

    private static boolean over(InventoryScreen s, double mx, double my) {
        int x = x(s), y = y(s);
        return mx >= x && mx < x + SIZE && my >= y && my < y + SIZE;
    }

    private static void open(InventoryScreen from) {
        Minecraft.getInstance().setScreen(new ChipPanelScreen(from));
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen s)) return;
        var g = event.getGuiGraphics();
        int x = x(s), y = y(s);
        boolean hover = over(s, event.getMouseX(), event.getMouseY());
        g.fill(x, y, x + SIZE, y + SIZE, hover ? 0xFFE8C860 : 0xFF5A5A6A);
        g.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, 0xFF262630);
        g.pose().pushPose();
        g.pose().translate(x - 1, y - 1, 0);
        g.pose().scale(SIZE / 16f + 0.01f, SIZE / 16f + 0.01f, 1);
        g.renderItem(new ItemStack(CtcCore.CHIP_ITEMS.get(ChipType.KINETIC).get()), 0, 0);
        g.pose().popPose();
        if (hover) g.renderTooltip(Minecraft.getInstance().font,
                Component.translatable("ctccore.panel.title").append(" (").append(ChipToolScreen.KEY.getTranslatedKeyMessage()).append(")"),
                event.getMouseX(), event.getMouseY());
    }

    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() == 0 && event.getScreen() instanceof InventoryScreen s && over(s, event.getMouseX(), event.getMouseY())) {
            open(s);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        if (event.getScreen() instanceof InventoryScreen s && ChipToolScreen.KEY.matches(event.getKeyCode(), event.getScanCode())) {
            open(s);
            event.setCanceled(true);
        }
    }
}
