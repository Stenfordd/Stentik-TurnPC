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

/** Own boss bars for the Ender Dragon, the Wither and all of our bosses (Cataclysm bosses already bring theirs). */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class BossBars {
    private BossBars() {}

    private static final Map<String, String> BARS = Map.of(
            "entity.minecraft.ender_dragon", "ender_dragon",
            "entity.minecraft.wither", "wither",
            "entity.ctccore.void_herald", "void_herald",
            "entity.ctccore.awakened_herald", "void_herald");

    /** 3.6.1: our bosses' own bars (tools/bars/gen_boss.py), by the name on the bar; many of the names are plain text. */
    private static final Map<String, String> OURS = new java.util.HashMap<>();
    static {
        for (String id : new String[] { "steam_foreman", "gale_captain", "gear_warden", "star_cartographer", "tide_marshal", "eclipse_regent", "tempest_engine",
                "grand_horologist", "siege_warden", "lunar_sentinel", "martian_warden", "venusian_oracle", "solar_herald", "null_strider", "dune_devourer",
                "caustic_brewer", "helios_engine" }) {
            StringBuilder name = new StringBuilder();
            for (String w : id.split("_")) name.append(name.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            OURS.put(name.toString(), id);
            OURS.put("entity.ctccore." + id, id);
            OURS.put("ctccore.sky.champion." + id, id);
        }
        for (String k : new String[] { "ctccore.sky.high.seals", "ctccore.sky.arena.nodes", "ctccore.site.wave" }) OURS.put(k, "trial");
        for (String k : new String[] { "ctccore.endless.wave", "ctccore.endless.choose_bar" }) OURS.put(k, "endless");
    }

    /** The bar for a boss with this name, or null. */
    public static String ours(Component name) {
        String id = OURS.get(key(name));
        return id != null ? id : OURS.get(name.getString());
    }

    /** How full each bar looks (it follows softly) and the pale part that has just been lost. */
    private static final Map<java.util.UUID, float[]> SHOWN = new java.util.HashMap<>();

    /** The filling of a bar: what was lost stays pale for a moment, below 30 % it glows. */
    private static void fill(GuiGraphics g, net.minecraft.client.gui.components.LerpingBossEvent boss, ResourceLocation base, int x, int y) {
        long now = System.currentTimeMillis();
        float part = boss.getProgress();
        if (SHOWN.size() > 24) SHOWN.clear();
        float[] s = SHOWN.computeIfAbsent(boss.getId(), k -> new float[] { part, now % 1000000L, 0 });
        if (part >= s[0]) s[0] = part;   // healed or a new phase
        else if (part < s[2]) s[1] = now % 1000000L;   // hit: wait a little
        else if (Math.abs(now % 1000000L - s[1]) > 500) s[0] = Math.max(part, s[0] - 0.006f);
        s[2] = part;
        int fill = Math.round(part * 182), lost = Math.round(s[0] * 182);
        g.blit(base, x, y, 0, 0, 182, 5, 256, 16);
        if (lost > fill) g.fill(x + fill, y, x + lost, y + 5, 0xE0FFF0D8);
        if (fill <= 0) return;
        g.blit(base, x, y, 0, 5, fill, 5, 256, 16);
        if (part < 0.3f) g.fill(x, y, x + fill, y + 5, (int) (55 + 45 * Math.sin(now / 160.0)) << 24 | 0xFFFFFF);
        int glint = (int) (now / 7 % 700);
        for (int k = 0; k < 5; k++) if (glint - k >= 0 && glint - k + 8 < fill) g.fill(x + glint - k, y + k, x + glint - k + 8, y + k + 1, 0x30FFFFFF);
    }

    private static boolean own(GuiGraphics g, CustomizeGuiOverlayEvent.BossEventProgress event) {
        var boss = event.getBossEvent();
        String id = ours(boss.getName());
        if (id == null) return false;
        event.setCanceled(true);
        int x = event.getX(), y = event.getY() + 12;
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        fill(g, boss, CtcCore.id("textures/gui/boss_bar/" + id + "_base.png"), x, y);
        g.blit(CtcCore.id("textures/gui/boss_bar/" + id + "_overlay.png"), x - 37, y - 11, 0, 0, 256, 32, 256, 32);
        g.blit(CtcCore.id("textures/gui/boss_portraits/" + id + ".png"), x - 28, y - 10, 24, 24, 0, 0, 48, 48, 48, 48);
        var font = Minecraft.getInstance().font;
        Component name = boss.getName();
        if (boss.getColor() == net.minecraft.world.BossEvent.BossBarColor.PURPLE && !id.equals("endless"))
            name = name.copy().append(Component.literal("  Overclock").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
        g.drawString(font, name, x + 91 - font.width(name) / 2, event.getY() - 9, 0xFFF6E2C0);
        event.setIncrement(event.getIncrement() + 15);
        return true;
    }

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
        if (own(event.getGuiGraphics(), event)) return;
        String bar = BARS.get(key(boss.getName()));
        if (bar == null) return;
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        ResourceLocation base = CtcCore.id("textures/gui/boss_bar/" + bar + "_base.png");
        ResourceLocation over = CtcCore.id("textures/gui/boss_bar/" + bar + "_overlay.png");
        int x = event.getX(), y = event.getY() + 12;
        fill(g, boss, base, x, y);
        g.blit(over, x - 37, y - 11, 0, 0, 256, 32, 256, 32);
        var font = Minecraft.getInstance().font;
        Component name = boss.getName();
        int w = font.width(name);
        g.drawString(font, name, x + 91 - w / 2, event.getY() - 9, 0xFFFFFF);
        event.setIncrement(event.getIncrement() + 14);
    }
}
