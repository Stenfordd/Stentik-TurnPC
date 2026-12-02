package dev.stentik.ctccore;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** 2.2 HUD around the XP bar: Terra roots when rooted, the Martian berserk charge in place of the XP bar. */
public final class ChipHud {
    private static int rootTicks;

    private ChipHud() {
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent
        public static void register(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.EXPERIENCE_BAR, CtcCore.id("chip_bars"), (g, delta) -> draw(g));
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Ticks {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Player p = Minecraft.getInstance().player;
            boolean rooted = p != null && Chips.worn(p, EquipmentSlot.CHEST, ChipType.TERRA) > 0 && p.isShiftKeyDown() && p.onGround()
                    && p.getDeltaMovement().horizontalDistanceSqr() < 1e-4;
            rootTicks = rooted ? Math.min(40, rootTicks + 1) : 0;
        }
    }

    private static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || p.isSpectator()) return;
        int x = g.guiWidth() / 2 - 91, y = g.guiHeight() - 29;
        if (Chips.worn(p, EquipmentSlot.LEGS, ChipType.MARTIAN) > 0) {
            float charge = 1 - p.getHealth() / p.getMaxHealth();
            g.fill(x, y, x + 182, y + 5, 0xFF2A0E0A);
            g.fill(x, y, x + Math.round(182 * charge), y + 5, 0xFFD2452A);
            g.fill(x, y, x + Math.round(182 * charge), y + 1, 0xFFFF8A5C);
            if (charge > 0.05f) g.drawCenteredString(mc.font, "Berserk +" + Math.round(50 * charge) + "%", x + 91, y - 9, 0xFFFF7A50);
        }
        // 2.5 Harbinger Overclock: orange while it runs, red while the tool is overheated
        var oc = p.getEffect(CtcCore.OVERCLOCK);
        var oh = oc == null ? p.getEffect(CtcCore.OVERHEATED) : null;
        if (oc != null || oh != null) {
            float left = oc != null ? oc.getDuration() / (float) BossChips.OVERCLOCK_TICKS : oh.getDuration() / (float) BossChips.OVERHEAT_TICKS;
            int col = oc != null ? 0xFFFF8A2A : 0xFFC8352A, dark = oc != null ? 0xFF3A1E08 : 0xFF2A0A0A;
            int by = y - 4;
            g.fill(x, by, x + 182, by + 3, dark);
            g.fill(x, by, x + Math.round(182 * Math.min(1, left)), by + 3, col);
            g.drawCenteredString(mc.font, oc != null ? "Overclock " + (oc.getDuration() / 20 + 1) + "s" : "Overheated " + (oh.getDuration() / 20 + 1) + "s", x + 91, by - 10, col);
        }
        if (rootTicks > 0) {
            int grow = Math.min(20, rootTicks);   // roots grow in over the first second
            for (int i = 0; i < 182; i += 6) {
                int h = 1 + ((i * 7 + 3) % 4) * grow / 20;
                int col = (i / 6) % 2 == 0 ? 0xFF5B3A1E : 0xFF3F7A2A;
                g.fill(x + i, y - h, x + i + 2, y, col);
                g.fill(x + i + 3, y + 5, x + i + 5, y + 5 + h, col);
            }
            if (rootTicks >= 20) g.drawCenteredString(mc.font, "Rooted", x + 91, y - 18, 0xFF8FD16A);
        }
    }
}
