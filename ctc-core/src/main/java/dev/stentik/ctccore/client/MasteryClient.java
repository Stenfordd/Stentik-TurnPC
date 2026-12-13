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
            while (KEY.consumeClick()) {
                var mc = Minecraft.getInstance();
                if (mc.player != null && mc.screen == null) PacketDistributor.sendToServer(Mastery.Ability.INSTANCE);
            }
        }

        /** Level-coloured name and the Mastery line under it. */
        @SubscribeEvent(priority = EventPriority.HIGH)
        private static void combatTip(ItemStack s, List<Component> lines) {
            int at = Math.min(1, lines.size());
            if (dev.stentik.ctccore.CombatMastery.awake(s)) {
                int lvl = dev.stentik.ctccore.CombatMastery.level(s), next = dev.stentik.ctccore.CombatMastery.next(s);
                if (!lines.isEmpty()) lines.set(0, lines.get(0).copy().withStyle(st -> st.withColor(Mastery.COLORS[lvl])));
                Component tail = next == 0 ? Component.translatable("ctccore.armory.coming_soon").withStyle(ChatFormatting.LIGHT_PURPLE)
                        : Component.translatable("ctccore.mastery.tip_xp", dev.stentik.ctccore.CombatMastery.xp(s), next).withStyle(ChatFormatting.DARK_GRAY);
                lines.add(at, Component.translatable(dev.stentik.ctccore.CombatMastery.weapon(s) ? "ctccore.armory.tip_w" : "ctccore.armory.tip_a", lvl)
                        .withStyle(st -> st.withColor(Mastery.COLORS[lvl])).append("  ").append(tail));
            } else if (dev.stentik.ctccore.CombatMastery.trial(s) != null) {
                int[] t = dev.stentik.ctccore.CombatMastery.trial(s);
                lines.add(at, Component.translatable("ctccore.armory.tip_trial", t[0], t[1], t[2], dev.stentik.ctccore.CombatMastery.TRIAL).withStyle(ChatFormatting.YELLOW));
            }
        }

        public static void tooltip(ItemTooltipEvent event) {
            ItemStack s = event.getItemStack();
            if (dev.stentik.ctccore.CombatMastery.gear(s)) {   // 2.8 Weapon / Armor Mastery
                combatTip(s, event.getToolTip());
                return;
            }
            if (!Mastery.tool(s)) return;
            int lvl = Mastery.level(s);
            int xp = Mastery.xp(s);
            if (lvl <= 0 && xp <= 0) return;
            List<Component> lines = event.getToolTip();
            if (!lines.isEmpty() && lvl > 0) lines.set(0, lines.get(0).copy().withStyle(st -> st.withColor(Mastery.COLORS[lvl])));
            int stars = Mastery.stars(s);
            Component head = Component.translatable("ctccore.mastery.tip", lvl).append(stars > 0 ? " \u2605" + stars : "")
                    .withStyle(st -> st.withColor(Mastery.COLORS[Math.max(1, lvl)]));
            Component tail = lvl >= Mastery.MAX ? Component.translatable("ctccore.mastery.tip_max").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("ctccore.mastery.tip_xp", xp, Mastery.next(s)).withStyle(ChatFormatting.DARK_GRAY);
            int at = Math.min(1, lines.size());
            lines.add(at, head.copy().append(Component.literal("  ")).append(tail));
            int pts = Mastery.points(s);
            if (pts > 0) lines.add(at + 1, Component.translatable("ctccore.mastery.tip_points", pts).withStyle(ChatFormatting.YELLOW));
            if (Mastery.failSafe(s)) lines.add(at + 1, Component.translatable("ctccore.mastery.tip_failsafe").withStyle(ChatFormatting.DARK_AQUA));
            // Phase 3B: the growing Prospector
            if (Mastery.perk(s, Mastery.Perk.PROSPECTOR) > 0 || s.has(dev.stentik.ctccore.CtcCore.PROSPECTOR_NUGGETS.get())) {
                int t = Mastery.prospectorTier(s), n = s.getOrDefault(dev.stentik.ctccore.CtcCore.PROSPECTOR_NUGGETS.get(), 0);
                lines.add(at + 1, Component.literal("Prospector Tier " + Mastery.ROMAN[t] + (t >= 9 ? "  (max: an ingot's worth per find)"
                        : "  [" + n + " / " + Mastery.PROSPECTOR_TIERS[t + 1] + " nuggets]")).withStyle(ChatFormatting.GOLD));
            }
            if (lvl == Mastery.FOCUS && Mastery.home(s) >= Mastery.HOME_CAP && Mastery.far(s) <= 0)
                lines.add(at + 1, Component.translatable("ctccore.mastery.tip_far").withStyle(ChatFormatting.GRAY));
        }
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
