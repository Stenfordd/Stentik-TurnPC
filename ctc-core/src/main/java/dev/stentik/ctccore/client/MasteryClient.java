package dev.stentik.ctccore.client;

import java.util.List;
import java.util.UUID;

import com.mojang.blaze3d.platform.InputConstants;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Mastery;
import dev.stentik.ctccore.MiningClone;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** 2.7 Tool Mastery on the client: the ability key (G), the clone's renderer and the Mastery lines in tool tooltips. */
public final class MasteryClient {
    public static final KeyMapping KEY = new KeyMapping("key.ctccore.mastery_ability", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.ctccore");

    private MasteryClient() {
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(KEY);
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(CtcCore.MINING_CLONE.get(), CloneRenderer::new);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Game {
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            // 3.3: a tap = one ability, held for 0.4 s = both gadgets and their combo
            var mc = Minecraft.getInstance();
            boolean pressed = false;
            while (KEY.consumeClick()) pressed = true;
            if (mc.player == null || mc.screen != null) {
                held = -1;
                return;
            }
            if (pressed && held < 0) held = 0;
            if (held < 0) return;
            if (!KEY.isDown()) {
                if (held < HOLD) PacketDistributor.sendToServer(new Mastery.Ability(false));
                held = -1;
            } else if (held < HOLD && ++held == HOLD) PacketDistributor.sendToServer(new Mastery.Ability(true));
        }

        private static final int HOLD = 8;
        private static int held = -1;

        /** Level-coloured name and the Mastery line under it. */
        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void tooltip(ItemTooltipEvent event) {
            ItemStack s = event.getItemStack();
            if (dev.stentik.ctccore.CombatMastery.gear(s)) {   // 2.8 Weapon / Armor Mastery
                if (!Mastery.tool(s) || dev.stentik.ctccore.CombatMastery.awake(s)) ArmoryTips.add(s, event.getToolTip());
                if (!Mastery.tool(s)) return;   // an axe shows both
            }
            if (!Mastery.tool(s)) return;
            int lvl = Mastery.level(s);
            int xp = Mastery.xp(s);
            if (lvl <= 0 && xp <= 0) return;
            List<Component> lines = event.getToolTip();
            if (!lines.isEmpty() && lvl > 0) lines.set(0, lines.get(0).copy().withStyle(st -> st.withColor(Mastery.COLORS[lvl])));
            int at = Math.min(1, lines.size());
            int pts = Mastery.points(s);
            boolean prospect = Mastery.perk(s, Mastery.Perk.PROSPECTOR) > 0;
            int t = Mastery.prospectorTier(s), n = s.getOrDefault(dev.stentik.ctccore.CtcCore.PROSPECTOR_NUGGETS.get(), 0);
            if (!CompactTips.detailed()) {
                // 2.8.2 compact: the bar comes from CompactTips; here one line of short badges
                net.minecraft.network.chat.MutableComponent b = Component.empty();
                if (pts > 0) badge(b, "+" + pts + (pts == 1 ? " point" : " points"), ChatFormatting.YELLOW);
                if (Mastery.failSafe(s)) badge(b, "Fail-Safe", ChatFormatting.DARK_AQUA);
                if (prospect) {
                    Mastery.ProspectOre o = Mastery.prospectChoice(s);
                    badge(b, "Prospector " + Mastery.ROMAN[t] + (o != null ? " (" + o.id + ")" : ""), ChatFormatting.GOLD);
                }
                if (!b.getSiblings().isEmpty()) lines.add(at, b);
                return;
            }
            int stars = Mastery.stars(s);
            Component head = Component.translatable("ctccore.mastery.tip", lvl).append(stars > 0 ? " \u2605" + stars : "")
                    .withStyle(st -> st.withColor(Mastery.COLORS[Math.max(1, lvl)]));
            lines.add(at, head.copy().append(Component.literal("  ")).append(xpLine(s).copy().withStyle(ChatFormatting.DARK_GRAY)));
            if (pts > 0) lines.add(at + 1, Component.translatable("ctccore.mastery.tip_points", pts).withStyle(ChatFormatting.YELLOW));
            if (Mastery.failSafe(s)) lines.add(at + 1, Component.translatable("ctccore.mastery.tip_failsafe").withStyle(ChatFormatting.DARK_AQUA));
            if (prospect || s.has(dev.stentik.ctccore.CtcCore.PROSPECTOR_NUGGETS.get())) {
                Mastery.ProspectOre o = Mastery.prospectChoice(s);
                lines.add(at + 1, Component.literal("Prospector Tier " + Mastery.ROMAN[t] + ": " + Mastery.prospectorPerk(t)
                        + (t >= 9 ? "" : "  [" + n + " / " + Mastery.PROSPECTOR_TIERS[t + 1] + "]")
                        + "  \u00B7 " + (o == null ? "Auto" : o.id)).withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private static void badge(net.minecraft.network.chat.MutableComponent b, String text, ChatFormatting color) {
        if (!b.getSiblings().isEmpty()) b.append(Component.literal("  \u00B7  ").withStyle(ChatFormatting.DARK_GRAY));
        b.append(Component.literal(text).withStyle(color));
    }

    /** XP into the current level and the size of the level (the same numbers in the tooltip and in H). */
    public static int[] xpProgress(ItemStack s) {
        int lvl = Mastery.level(s), xp = Mastery.xp(s);
        if (lvl >= Mastery.MAX) return new int[] { 1, 1 };
        int from = lvl == 0 ? 0 : Mastery.XP[lvl - 1], to = Mastery.XP[lvl];
        return new int[] { Math.max(0, xp - from), to - from };
    }

    /** Past level 5 only off-world XP counts, and the home XP is full. */
    public static boolean farOnly(ItemStack s) {
        return Mastery.level(s) >= Mastery.FOCUS && Mastery.home(s) >= Mastery.HOME_CAP;
    }

    /** "0 / 3000 XP to level 6 (off-world only)". */
    public static Component xpLine(ItemStack s) {
        int lvl = Mastery.level(s);
        if (lvl >= Mastery.MAX) return Component.translatable("ctccore.mastery.tip_max");
        int[] p = xpProgress(s);
        return Component.literal(p[0] + " / " + p[1] + " XP to level " + (lvl + 1) + (farOnly(s) ? "  (only XP mined off-world counts)" : ""));
    }

    /** The clone looks like its owner (their skin) holding the tool; it fades into soul particles. */
    public static final class CloneRenderer extends LivingEntityRenderer<MiningClone, PlayerModel<MiningClone>> {
        public CloneRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.4f);
            addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
        }

        @Override
        public ResourceLocation getTextureLocation(MiningClone e) {
            UUID id = e.owner();
            var level = Minecraft.getInstance().level;
            if (id != null && level != null && level.getPlayerByUUID(id) instanceof AbstractClientPlayer p) return p.getSkin().texture();
            return DefaultPlayerSkin.get(id == null ? e.getUUID() : id).texture();
        }

        @Override
        protected boolean shouldShowName(MiningClone e) {
            return false;
        }
    }
}
