package dev.stentik.ctccore.client;

import dev.stentik.ctccore.BossChips;
import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.Chips22;
import dev.stentik.ctccore.Gear;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.GatherEvents;
import dev.stentik.ctccore.VoidRapier;
import dev.stentik.ctccore.VoidsteelGear;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 2.0 HUD:
 * - right of the hotbar (2.6): small chip lights for the held tool (gathering chips, Terra, Ember, Silk, Overclock, wide dig),
 *   green on, red off / cooling down, orange running; then the counters (Combo, Momentum, Static, Moon jump)
 * - under the crosshair: the Voidstep Rapier blink recharging (violet bar), "ready" flash when it is back
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class Hud {
    private static long readyFlash;
    private static boolean wasCooling;

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(CtcCore.MODID, "gather_mode"), Hud::gatherMode);
        event.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath(CtcCore.MODID, "rapier"), Hud::rapier);
    }

    // ------------------------------------------------------------------ 2.6 chip indicators next to the hotbar

    private record Ind(ItemStack icon, int dot, String text) {
    }

    private static final int GREEN = 0xFF4CD964, RED = 0xFFE0443A, ORANGE = 0xFFFF8A2A;
    private static final java.util.Map<String, long[]> COUNTERS = new java.util.LinkedHashMap<>();   // what -> {stacks, color, time}

    /** Called by ChipPanel.Counter: Combo x5, Static x3, Moon jump... shown for 2.5 s after the last update. */
    public static void counter(String what, int stacks, int color) {
        COUNTERS.put(what, new long[] { stacks, color, System.currentTimeMillis() });
    }

    private static ItemStack chip(ChipType t) {
        return new ItemStack(CtcCore.CHIP_ITEMS.get(t).get());
    }

    private static java.util.List<Ind> indicators(net.minecraft.world.entity.player.Player p) {
        java.util.List<Ind> out = new java.util.ArrayList<>();
        ItemStack tool = p.getMainHandItem();
        if (!tool.isEmpty()) {
            boolean off = GatherEvents.off(tool);
            boolean vs = VoidsteelGear.hasBuiltins(tool);
            for (ChipType t : new ChipType[] { ChipType.QUARRY, ChipType.VEIN, ChipType.LUMBER, ChipType.HARVEST }) {
                boolean chipIn = ChipType.implanted(tool, t) && t.fits(tool);
                boolean builtin = vs && (VoidsteelGear.builtin(tool, t) || VoidsteelGear.path(tool).equals("voidsteel_pickaxe") && (t == ChipType.VEIN || t == ChipType.QUARRY));
                if (!chipIn && !builtin) continue;
                boolean on = !off && (vs ? VoidsteelGear.builtin(tool, t) : ChipType.has(tool, t));
                String txt = t == ChipType.QUARRY && on ? (2 * GatherEvents.quarryRadius(tool) + 1) + "" : "";
                out.add(new Ind(chip(t), on ? GREEN : RED, txt));
            }
            if (Gear.of(tool) == Gear.TOOL) {
                for (ChipType t : new ChipType[] { ChipType.TERRA, ChipType.EMBER })
                    if (ChipType.implanted(tool, t)) out.add(new Ind(chip(t), !off && ChipType.has(tool, t) ? GREEN : RED, ""));
                if (ChipType.implanted(tool, ChipType.MALEDICTUS))
                    out.add(new Ind(chip(ChipType.MALEDICTUS), ChipType.has(tool, ChipType.MALEDICTUS) && Boolean.TRUE.equals(tool.get(CtcCore.SILK_MODE.get())) ? GREEN : RED, "Silk"));
                if (ChipType.implanted(tool, ChipType.HARBINGER)) {
                    var oc = p.getEffect(CtcCore.OVERCLOCK);
                    var oh = p.getEffect(CtcCore.OVERHEATED);
                    float cd = p.getCooldowns().getCooldownPercent(tool.getItem(), 0);
                    if (!ChipType.has(tool, ChipType.HARBINGER)) out.add(new Ind(chip(ChipType.HARBINGER), RED, ""));
                    else if (oc != null) out.add(new Ind(chip(ChipType.HARBINGER), ORANGE, (oc.getDuration() / 20 + 1) + "s"));
                    else if (oh != null || cd > 0) out.add(new Ind(chip(ChipType.HARBINGER), RED, Math.round(cd * BossChips.OVERCLOCK_COOLDOWN / 20f) + "s"));
                    else out.add(new Ind(chip(ChipType.HARBINGER), GREEN, ""));
                }
            }
            if (Chips22.digToggle(tool)) out.add(new Ind(tool.copyWithCount(1), off ? RED : VoidsteelGear.active(tool, ChipType.QUARRY) ? 0xFF808080 : GREEN, ""));   // grey: Quarry does the digging
        }
        return out;
    }

    private static void gatherMode(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        java.util.List<Ind> list = indicators(mc.player);
        long now = System.currentTimeMillis();
        COUNTERS.values().removeIf(c -> now - c[2] > 2500);
        if (list.isEmpty() && COUNTERS.isEmpty()) return;
        int x = g.guiWidth() / 2 + 91 + 6, y = g.guiHeight() - 20;
        if (mc.options.attackIndicator().get() == net.minecraft.client.AttackIndicatorStatus.HOTBAR) x += 22;
        if (mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT && !mc.player.getOffhandItem().isEmpty()) x += 29;   // offhand slot on the right
        for (Ind i : list) {
            g.fill(x, y, x + 14, y + 14, 0x90000000);
            var pose = g.pose();
            pose.pushPose();
            pose.translate(x + 1, y + 1, 0);
            pose.scale(0.75f, 0.75f, 1);
            g.renderItem(i.icon(), 0, 0);
            pose.popPose();
            g.fill(x + 10, y, x + 14, y + 4, i.dot());   // the status light
            int w = 14;
            if (!i.text().isEmpty()) {
                pose.pushPose();
                pose.translate(0, 0, 200);
                g.drawString(mc.font, i.text(), x + 16, y + 3, i.dot() & 0xFFFFFF | 0xFF000000, true);
                pose.popPose();
                w += 2 + mc.font.width(i.text());
            }
            x += w + 3;
        }
        for (var e : COUNTERS.entrySet()) {
            long[] c = e.getValue();
            String t = c[0] < 0 ? e.getKey() : e.getKey() + " \u00d7" + c[0];
            g.drawString(mc.font, t, x, y + 3, (int) c[1] | 0xFF000000, true);
            x += mc.font.width(t) + 6;
        }
    }

    private static void rapier(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !mc.options.getCameraType().isFirstPerson()) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!VoidRapier.is(stack)) { wasCooling = false; return; }
        float left = mc.player.getCooldowns().getCooldownPercent(stack.getItem(), delta.getGameTimeDeltaPartialTick(true));
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 + 9;
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        if (left > 0) {
            wasCooling = true;
            int w = 24, filled = Math.round(w * (1 - left));
            g.fill(cx - w / 2 - 1, cy - 1, cx + w / 2 + 1, cy + 3, 0xA0000000);
            g.fill(cx - w / 2, cy, cx - w / 2 + filled, cy + 2, 0xFFB278F6);
        } else if (wasCooling) {
            wasCooling = false;
            readyFlash = now + 12;
        }
        if (now < readyFlash) {
            Component t = Component.translatable("ctccore.hud.blink_ready");
            g.drawString(mc.font, t, cx - mc.font.width(t) / 2, cy, 0xDCBCFF, true);
        }
    }
}
