package dev.stentik.ctccore.client;

import com.mojang.blaze3d.platform.InputConstants;

import dev.stentik.ctccore.ChipToolMenu;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** 2.5 Void filter menu: the vanilla dispenser layout (3x3 = the filter) plus the Maledictus Silk Touch switch; 2.6 opened from the Chip panel. */
public class ChipToolScreen extends AbstractContainerScreen<ChipToolMenu> {
    private static final ResourceLocation BG = ResourceLocation.withDefaultNamespace("textures/gui/container/dispenser.png");
    public static final KeyMapping KEY = new KeyMapping("key.ctccore.chip_menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.ctccore");   // 2.6: H (K clashed with Iris shaders), opens the Chip panel
    private Button silk;

    public ChipToolScreen(ChipToolMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override
    protected void init() {
        super.init();
        silk = addRenderableWidget(new SteamButton(leftPos + 120, topPos + 34, 52, 20, silkLabel(),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)));
        silk.visible = menu.hasSilk();
    }

    private Component silkLabel() {
        return Component.translatable(menu.silkOn() ? "ctccore.chipmenu.silk_on" : "ctccore.chipmenu.silk_off");
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (silk != null) {
            silk.setMessage(silkLabel());
            silk.visible = menu.hasSilk();
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        // 2.8.2 steampunk: brass frame, plates, sockets for the filter, plain plates for the inventory
        CtcUi.panel(g, leftPos, topPos, imageWidth, imageHeight);
        CtcUi.inset(g, leftPos + 5, topPos + 3, imageWidth - 10, 13);
        CtcUi.inset(g, leftPos + 5, topPos + inventoryLabelY - 3, imageWidth - 10, 13);
        for (var sl : menu.slots) {
            if (sl.container instanceof net.minecraft.world.entity.player.Inventory) CtcUi.inset(g, leftPos + sl.x - 1, topPos + sl.y - 1, 18, 18);
            else CtcUi.socket(g, leftPos + sl.x - 3, topPos + sl.y - 3, 22, menu.hasVoid() ? 0xFFB07CFF : 0);
        }
        if (!menu.hasVoid()) g.fill(leftPos + 61, topPos + 16, leftPos + 115, topPos + 70, 0xA0303030);   // no Void Chip: the filter is off
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xE8C860, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xC9A860, false);
        if (menu.hasVoid()) g.drawString(font, Component.translatable("ctccore.chipmenu.delete"), 8, 30, 0xC77DFF, false);
        if (menu.hasSilk()) g.drawString(font, Component.translatable("ctccore.chipmenu.silk"), 120, 24, 0x7FD0F0, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        renderTooltip(g, mx, my);
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(KEY);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Keys {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            while (KEY.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null)
                    Minecraft.getInstance().setScreen(new ChipPanelScreen());
            }
        }
    }
}
