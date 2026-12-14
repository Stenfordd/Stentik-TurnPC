package dev.stentik.ctccore.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** 2.8.2: a vanilla button drawn with the brass button sprite. */
public class SteamButton extends Button {
    public SteamButton(int x, int y, int w, int h, Component label, OnPress press) {
        super(x, y, w, h, label, press, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        CtcUi.button(g, getX(), getY(), width, height, active ? 0xFF3FB950 : 0, active && isHoveredOrFocused());
        var font = Minecraft.getInstance().font;
        int c = active ? 0xFFF2F0E6 : 0xFF7A7C88;
        g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + (height - 8) / 2, c);
    }
}
