package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class StationScreen extends AbstractContainerScreen<StationMenu> {
    private static final ResourceLocation TEXTURE = CtcCore.id("textures/gui/research_station.png");
    private static final int INFO_X = 48, INFO_Y = 18, INFO_W = 96, INFO_H = 60;
    private static final int TEXT = 0xE8C860, DIM = 0xC9A860, GOOD = 0x6FE39B, BAD = 0xFF8A80, GOLD = 0xF0C060;
    private Button button, arrow;
    private dev.stentik.ctccore.client.SkinPanel skins;

    public StationScreen(StationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 206;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        if (skins == null) skins = dev.stentik.ctccore.client.StationRenderer.skins(menu);
        button = addRenderableWidget(new dev.stentik.ctccore.client.SteamButton(leftPos + INFO_X, topPos + 88, INFO_W - 18, 16,
                Component.translatable("ctccore.station.implant"), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
        }));
        // with an Amplifier in the chip slot: which chip of the gear it goes to
        arrow = addRenderableWidget(new dev.stentik.ctccore.client.SteamButton(leftPos + INFO_X + INFO_W - 16, topPos + 88, 16, 16,
                Component.literal("\u25B6"), b -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1);
        }));
        arrow.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ctccore.station.target")));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // 2.8.2 steampunk: brass frame, riveted plates, sockets, a glass gauge (sprites shared with the Chip panel)
        int x = leftPos, y = topPos;
        dev.stentik.ctccore.client.CtcUi.panel(g, x, y, imageWidth, imageHeight);
        dev.stentik.ctccore.client.CtcUi.inset(g, x + 5, y + 3, imageWidth - 10, 13);
        skins.tab(g, font, tab(), y + 3, mouseX, mouseY);
        dev.stentik.ctccore.client.CtcUi.inset(g, x + 5, y + inventoryLabelY - 3, imageWidth - 10, 13);
        // energy gauge (left), filled from the bottom
        dev.stentik.ctccore.client.CtcUi.inset(g, x + 6, y + 17, 14, 78);
        int h = 72 * Math.min(menu.energy(), ResearchStationBlockEntity.CAPACITY) / ResearchStationBlockEntity.CAPACITY;
        g.fill(x + 9, y + 92 - h, x + 17, y + 92, 0xFFE8483C);
        g.fill(x + 9, y + 92 - h, x + 11, y + 92, 0xFFFF9A84);
        g.fill(x + 7, y + 17, x + 19, y + 19, 0xFFB8862E);
        g.fill(x + 7, y + 93, x + 19, y + 95, 0xFFB8862E);
        // the station's slots as sockets, the empty ones show what goes in
        int[][] at = { { StationMenu.GEAR_X, StationMenu.GEAR_Y }, { StationMenu.CHIP_X, StationMenu.CHIP_Y }, { StationMenu.FUEL_X, StationMenu.FUEL_Y },
                { StationMenu.OUT_X, StationMenu.OUT_Y }, { StationMenu.REFUND_X, StationMenu.REFUND_Y } };
        for (int i = 0; i < at.length; i++) {
            dev.stentik.ctccore.client.CtcUi.socket(g, x + at[i][0] - 4, y + at[i][1] - 4, 24, 0);
            if (!menu.slots.get(i).hasItem()) {
                com.mojang.blaze3d.systems.RenderSystem.enableBlend();
                g.setColor(1f, 1f, 1f, 0.35f);
                g.blit(TEXTURE, x + at[i][0], y + at[i][1], at[i][0], at[i][1], 16, 16);
                g.setColor(1f, 1f, 1f, 1f);
                com.mojang.blaze3d.systems.RenderSystem.disableBlend();
            }
        }
        // info plate and the progress tube under it
        dev.stentik.ctccore.client.CtcUi.inset(g, x + INFO_X - 2, y + INFO_Y - 2, INFO_W + 4, INFO_H + 4);
        dev.stentik.ctccore.client.CtcUi.bar(g, x + INFO_X - 2, y + 79, INFO_W + 4, 8, menu.progress() / (float) ResearchStationBlockEntity.DURATION, 0xFFB07CFF);
        // player inventory slots
        for (int i = STATION_SLOTS(); i < menu.slots.size(); i++) {
            var sl = menu.slots.get(i);
            dev.stentik.ctccore.client.CtcUi.inset(g, x + sl.x - 1, y + sl.y - 1, 18, 18);
        }
    }

    private int tab() {
        return leftPos + imageWidth - 43;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (skins.click(mx, my, width, height) || skins.clickTab(mx, my, tab(), topPos + 3)) return true;
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (skins.open && (key == 256 || minecraft.options.keyInventory.matches(key, scan))) { skins.open = false; return true; }
        return super.keyPressed(key, scan, mods);
    }

    private static int STATION_SLOTS() {
        return 5;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, DIM, false);

        // info panel: what is in the gear now and what pressing the button will change
        List<Component> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        int status = menu.status();
        ItemStack gearStack = menu.gear();
        Gear gear = Gear.of(gearStack);
        if (status == ResearchStationBlockEntity.NOT_FORMED) {
            lines.add(Component.translatable("ctccore.station.status.8", menu.missing())); colors.add(BAD);
            lines.add(Component.translatable("ctccore.station.build.short")); colors.add(DIM);
        } else {
            if (gear != Gear.NONE) {
                List<ChipType> chips = ChipType.of(gearStack);
                lines.add(Component.translatable("ctccore.chips", chips.size(), Gear.slots(gearStack))
                        .append("  ").append(Component.translatable("ctccore.upgrades.short", Chips.amps(gearStack).size(), Gear.upgradeSlots(gearStack)))); colors.add(TEXT);
                boolean extract = ResearchStationBlockEntity.extractor(menu.chip());
                boolean amp = menu.chip().getItem() instanceof AmplifierItem || extract;
                for (int i = 0; i < chips.size(); i++) {
                    ChipType c = chips.get(i);
                    int lvl = Chips.rawLevel(gearStack, c);
                    boolean aimed = amp && !chips.isEmpty() && Math.floorMod(menu.target(), chips.size()) == i;
                    lines.add(Component.literal(aimed ? "\u25B6 " : "\u25C6 ").append(Component.translatable("item.ctccore." + c.id + "_chip"))
                            .append(c.leveled() ? " " + Chips.ROMAN[lvl] : "")); colors.add(c.color);
                }
                if (menu.chip().getItem() instanceof AmplifierItem a && !chips.isEmpty()) {
                    ChipType t = chips.get(Math.floorMod(menu.target(), chips.size()));
                    int lvl = Chips.rawLevel(gearStack, t);
                    if (Chips.canAmplify(gearStack, t, a.tier)) {
                        lines.add(Component.translatable("ctccore.station.amp", Component.translatable("item.ctccore." + t.id + "_chip"),
                                Chips.ROMAN[lvl], Chips.ROMAN[lvl + 1])); colors.add(GOOD);
                    }
                }
                if (extract && !chips.isEmpty()) {   // 2.9.1: take the chosen chip back out
                    ChipType t = chips.get(Math.floorMod(menu.target(), chips.size()));
                    lines.add(Component.translatable("ctccore.station.extract", Component.translatable("item.ctccore." + t.id + "_chip"),
                            String.format("%,d", ResearchStationBlockEntity.ENERGY_PER_IMPLANT))); colors.add(GOLD);
                    if (Chips.ampCount(gearStack, t) > 0) {
                        lines.add(Component.translatable("ctccore.station.extract_amps")); colors.add(DIM);
                    }
                }
                if (ResearchStationBlockEntity.donor(menu.chip())) {   // 2.6 chip transfer
                    ItemStack from = menu.chip();
                    lines.add(Component.translatable("ctccore.station.transfer", ChipType.of(from).size(), Chips.amps(from).size(),
                            ResearchStationBlockEntity.transferSockets(from, gearStack), String.format("%,d", ResearchStationBlockEntity.TRANSFER_ENERGY))); colors.add(GOLD);
                    lines.add(Component.translatable("ctccore.station.transfer_warn")); colors.add(BAD);
                }
                if (LeadLining.is(menu.chip()) && LeadLining.fits(gearStack) && !LeadLining.lined(gearStack)) {
                    lines.add(Component.translatable("ctccore.station.lining")); colors.add(GOOD);
                }
                int socketTier = Materials.socketTier(menu.chip());
                if (socketTier > 0) {
                    int have = Gear.sockets(gearStack), max = Gear.maxSockets(gearStack);
                    if (have >= max) {
                        lines.add(Component.translatable("ctccore.station.socket_full", max)); colors.add(BAD);
                    } else if (socketTier != have + 1) {
                        lines.add(Component.translatable("ctccore.station.socket_needs", Chips.ROMAN[have + 1].isEmpty() ? "I" : Chips.ROMAN[have + 1])); colors.add(BAD);
                    } else {
                        lines.add(Component.translatable("ctccore.station.socket_slot", Gear.slots(gearStack) + 1,
                                String.format("%,d", ResearchStationBlockEntity.SOCKET_ENERGY[socketTier]))); colors.add(GOOD);
                    }
                }
                if (menu.chip().getItem() instanceof ChipItem chipItem && ChipType.canAdd(gearStack, chipItem.type)) {
                    ChipType t = chipItem.type;
                    lines.add(Component.literal("+ ").append(Component.translatable(Chips.effectKey(t, gearStack)))); colors.add(GOOD);
                    String extra = Chips.extraKey(t, gearStack);
                    if (extra != null) { lines.add(Component.literal("+ ").append(Component.translatable(extra))); colors.add(GOOD); }
                    if (chips.size() >= Gear.slots(gearStack)) {
                        lines.add(Component.translatable("ctccore.station.replaces", Component.translatable("item.ctccore." + chips.get(0).id + "_chip"),
                                chips.get(0).refund().getHoverName())); colors.add(GOLD);
                    }
                }
            }
            lines.add(Component.translatable("ctccore.station.status." + status));
            colors.add(status == ResearchStationBlockEntity.OK || status == ResearchStationBlockEntity.WORKING ? GOOD : BAD);
        }
        // 2.9.3: long chip texts used to run out of the plate. The status line stays pinned at the bottom,
        // everything above it is clipped to the plate and scrolls with the mouse wheel.
        int width = (int) ((INFO_W - 6) / 0.75f);
        int last = lines.size() - 1;
        int statusH = last >= 0 ? font.wordWrapHeight(lines.get(last), width) : 0;
        int viewH = (int) ((INFO_H - 6) / 0.75f) - statusH - 2;
        int total = 0;
        for (int i = 0; i < last; i++) total += font.wordWrapHeight(lines.get(i), width) + 1;
        maxScroll = Math.max(0, total - viewH);
        scroll = Math.min(scroll, maxScroll);
        g.pose().pushPose();
        g.pose().translate(INFO_X + 3, INFO_Y + 3, 0);
        g.pose().scale(0.75f, 0.75f, 1f);
        int y = -scroll;
        for (int i = 0; i < last; i++) {   // only whole rows that fit in the view are drawn
            for (var row : font.split(lines.get(i), width)) {
                if (y >= 0 && y + font.lineHeight <= viewH) g.drawString(font, row, 0, y, colors.get(i), false);
                y += font.lineHeight;
            }
            y += 1;
        }
        g.pose().popPose();
        if (last >= 0) {
            g.pose().pushPose();
            g.pose().translate(INFO_X + 3, INFO_Y + INFO_H - 3 - statusH * 0.75f, 0);
            g.pose().scale(0.75f, 0.75f, 1f);
            g.drawWordWrap(font, lines.get(last), 0, 0, width, colors.get(last));
            g.pose().popPose();
        }
        if (maxScroll > 0) {   // small scroll hint on the right edge
            int barH = Math.max(6, (int) ((INFO_H - 10) * (viewH / (float) (viewH + maxScroll))));
            int barY = INFO_Y + 2 + (int) ((INFO_H - 10 - barH) * (scroll / (float) maxScroll));
            g.fill(INFO_X + INFO_W - 2, barY, INFO_X + INFO_W - 1, barY + barH, 0xAAE0C070);
        }
    }

    private int scroll, maxScroll;

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= leftPos + INFO_X && mouseX < leftPos + INFO_X + INFO_W && mouseY >= topPos + INFO_Y && mouseY < topPos + INFO_Y + INFO_H) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (scrollY * 9)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        button.active = menu.status() == ResearchStationBlockEntity.OK;
        boolean extract = ResearchStationBlockEntity.extractor(menu.chip());
        arrow.visible = menu.chip().getItem() instanceof AmplifierItem || extract;
        arrow.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(extract ? "ctccore.station.extract_target" : "ctccore.station.target")));
        button.setMessage(Component.translatable(extract ? "ctccore.station.extract_btn" : arrow.visible ? "ctccore.station.amplify"
                : ResearchStationBlockEntity.donor(menu.chip()) ? "ctccore.station.transfer_btn"
                : LeadLining.is(menu.chip()) ? "ctccore.station.lining_btn" : "ctccore.station.implant"));
        if (skins.open) {
            super.render(g, -999, -999, partialTick);
            skins.render(g, font, width, height, mouseX, mouseY);
            return;
        }
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (mouseX >= leftPos + 8 && mouseX < leftPos + 18 && mouseY >= topPos + 19 && mouseY < topPos + 93) {
            g.renderTooltip(font, Component.literal(String.format("%,d / %,d FE", menu.energy(), ResearchStationBlockEntity.CAPACITY)), mouseX, mouseY);
        }
    }
}
