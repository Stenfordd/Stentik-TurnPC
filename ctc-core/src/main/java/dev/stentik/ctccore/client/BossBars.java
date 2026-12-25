package dev.stentik.ctccore.client;

import java.util.Map;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** Own boss bars for the Ender Dragon, the Wither and the Void Herald (Cataclysm bosses already bring theirs). */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class BossBars {
    private BossBars() {}

    private static final Map<String, String> BARS = Map.of(
            "entity.minecraft.ender_dragon", "ender_dragon",
            "entity.minecraft.wither", "wither",
            "entity.ctccore.void_herald", "void_herald",
            "entity.ctccore.awakened_herald", "void_herald");

    private static String key(Component name) {
        if (name.getContents() instanceof TranslatableContents t) return t.getKey();
        for (Component c : name.getSiblings()) if (c.getContents() instanceof TranslatableContents t) return t.getKey();
        return "";
    }

    /** 2.8: a portrait of the boss left of its bar (the Gemini pixel banners). */
    private static final Map<String, String> ICONS = Map.ofEntries(
            Map.entry("entity.minecraft.ender_dragon", "ender_dragon_ctc"),
            Map.entry("entity.minecraft.wither", "wither_ctc"),
            Map.entry("entity.ctccore.void_herald", "void_herald"),
            Map.entry("entity.ctccore.awakened_herald", "void_herald"),
            Map.entry("entity.ctccore.lunar_sentinel", "lunar_sentinel"),
            Map.entry("entity.ctccore.martian_warden", "martian_warden"),
            Map.entry("entity.ctccore.venusian_oracle", "venusian_oracle"),
            Map.entry("entity.ctccore.solar_herald", "solar_herald"),
            Map.entry("entity.ctccore.siege_warden", "siege_warden"),
            Map.entry("ctccore.sky.champion.steam_foreman", "sky_t1_steam_foreman"),
            Map.entry("ctccore.sky.champion.gale_captain", "sky_t1_gale_captain"),
            Map.entry("ctccore.sky.champion.gear_warden", "sky_t1_gear_warden"),
            Map.entry("entity.cataclysm.ignis", "cataclysm_ignis"),
            Map.entry("entity.cataclysm.the_harbinger", "cataclysm_harbinger"),
            Map.entry("entity.cataclysm.the_leviathan", "cataclysm_leviathan"),
            Map.entry("entity.cataclysm.ancient_remnant", "cataclysm_ancient_remnant"),
            Map.entry("entity.cataclysm.maledictus", "cataclysm_maledictus"),
            Map.entry("entity.cataclysm.ender_guardian", "cataclysm_ender_guardian"),
            Map.entry("entity.cataclysm.netherite_monstrosity", "cataclysm_netherite_monstrosity"));

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void icon(CustomizeGuiOverlayEvent.BossEventProgress event) {
        String icon = ICONS.get(key(event.getBossEvent().getName()));
        if (icon == null) return;
        int x = event.getX() - (BARS.containsKey(key(event.getBossEvent().getName())) ? 62 : 24), y = event.getY() - 6;
        event.getGuiGraphics().blit(CtcCore.id("textures/gui/boss_banners/banner_" + icon + ".png"), x, y, 20, 20, 0, 0, 64, 64, 64, 64);
    }

    @SubscribeEvent
    public static void bar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        if (boss.getName().getString().startsWith("Seismic Drill")) {   // 2.8.2: the drill's bar as a brass gauge
            event.setCanceled(true);
            GuiGraphics g = event.getGuiGraphics();
            int took = DrillHud.fight(g, event.getX() + 91, event.getY() - 8);   // 3.2: the whole panel instead of the bar
            if (took > 0) {
                event.setIncrement(took + 8);
                return;
            }
            int x = event.getX(), y = event.getY() + 1;
            CtcUi.bar(g, x - 6, y, 194, 10, boss.getProgress(), 0xFFE8A040);
            var font = Minecraft.getInstance().font;
            Component name = boss.getName();
            g.drawString(font, name, x + 91 - font.width(name) / 2, event.getY() - 9, 0xFFE8C860);
            event.setIncrement(event.getIncrement() + 4);
            return;
        }
        String bar = BARS.get(key(boss.getName()));
        if (bar == null) return;
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        ResourceLocation base = CtcCore.id("textures/gui/boss_bar/" + bar + "_base.png");
        ResourceLocation over = CtcCore.id("textures/gui/boss_bar/" + bar + "_overlay.png");
        int x = event.getX(), y = event.getY() + 12;
        int fill = (int) (boss.getProgress() * 182.0f);
        g.blit(base, x, y, 0, 0, 182, 5, 256, 16);
        if (fill > 0) g.blit(base, x, y, 0, 5, fill, 5, 256, 16);
        g.blit(over, x - 37, y - 11, 0, 0, 256, 32, 256, 32);
        var font = Minecraft.getInstance().font;
        Component name = boss.getName();
        int w = font.width(name);
        g.drawString(font, name, x + 91 - w / 2, event.getY() - 9, 0xFFFFFF);
        event.setIncrement(event.getIncrement() + 14);
    }
}
