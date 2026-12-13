package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Elite look: the vanilla mob stays as it is, a chip, glowing eyes and circuit lines are drawn over it
 * (frame lit normally, glow full-bright and tinted with the chip colour; several chips cycle the colour).
 * The client knows the chips from the elite's name ("Ember Kinetic Zombie"), which the server sets.
 * The Wither gets its own pre-coloured layer below half health.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class EliteLayers {
    private EliteLayers() {}
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    static ResourceLocation tex(String n) {
        return ResourceLocation.fromNamespaceAndPath(CtcCore.MODID, "textures/entity/elite/" + n + ".png");
    }

    /** Chips of an elite, read from its name; empty for everything else. */
    static List<ChipType> chips(LivingEntity e) {
        List<ChipType> out = new ArrayList<>();
        if (e.getCustomName() == null) return out;
        for (String w : e.getCustomName().getString().split(" ")) {
            ChipType c = ChipType.byId(w.toLowerCase(java.util.Locale.ROOT));
            if (c == null) break;   // the chip words come first, then the mob's name
            if (!out.contains(c)) out.add(c);
        }
        return out;
    }

    static class Elite<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        final RenderType frame, glow;

        Elite(RenderLayerParent<T, M> parent, String kind) {
            super(parent);
            frame = RenderType.entityCutoutNoCull(tex(kind + "_frame"));
            glow = RenderType.eyes(tex(kind + "_glow"));
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            List<ChipType> chips = chips(e);
            if (chips.isEmpty() || e.isInvisible()) return;
            int color = chips.get((int) (age / 30) % chips.size()).color;
            // a slow pulse so it reads as alive
            float k = 0.8f + 0.2f * (float) Math.sin(age * 0.12f);
            int r = (int) ((color >> 16 & 255) * k), g = (int) ((color >> 8 & 255) * k), b = (int) ((color & 255) * k);
            getParentModel().renderToBuffer(pose, buf.getBuffer(frame), light, LivingEntityRenderer.getOverlayCoords(e, 0), 0xFFFFFFFF);
            getParentModel().renderToBuffer(pose, buf.getBuffer(glow), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFF000000 | r << 16 | g << 8 | b);
        }
    }

    /**
     * Every other mob that can become an elite (spiders, slimes, magma cubes, blazes, phantoms, guardians, Northstar mobs...):
     * no hand-drawn chip fits their model, so the mob itself glows faintly in the chip colour.
     */
    static class Aura<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        Aura(RenderLayerParent<T, M> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            List<ChipType> chips = chips(e);
            if (chips.isEmpty() || e.isInvisible()) return;
            ResourceLocation texture = getTextureLocation(e);
            if (texture == null) return;
            int color = chips.get((int) (age / 30) % chips.size()).color;
            float k = 0.30f + 0.12f * (float) Math.sin(age * 0.12f);
            int r = (int) ((color >> 16 & 255) * k), g = (int) ((color >> 8 & 255) * k), b = (int) ((color & 255) * k);
            getParentModel().renderToBuffer(pose, buf.getBuffer(RenderType.eyes(texture)), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFF000000 | r << 16 | g << 8 | b);
        }
    }

    static class WitherPhase<M extends EntityModel<WitherBoss>> extends RenderLayer<WitherBoss, M> {
        static final RenderType FRAME = RenderType.entityCutoutNoCull(tex("wither_frame")), GLOW = RenderType.eyes(tex("wither_glow"));

        WitherPhase(RenderLayerParent<WitherBoss, M> parent) { super(parent); }

        @Override
        public void render(PoseStack pose, MultiBufferSource buf, int light, WitherBoss w, float limb, float limbAmount, float partial,
                           float age, float headYaw, float headPitch) {
            if (w.getInvulnerableTicks() > 0 || w.getHealth() > w.getMaxHealth() * 0.5f) return;
            getParentModel().renderToBuffer(pose, buf.getBuffer(FRAME), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            getParentModel().renderToBuffer(pose, buf.getBuffer(GLOW), 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
    }

    /** 2.8: the 3D chip implants replace the painted chip (zombie / skeleton / ...) and the glow of the other mobs. */
    private static ChipImplants.Style style(EntityType<?> type, String kind) {
        if (kind == null) {
            if (List.of(EntityType.RAVAGER, EntityType.HOGLIN, EntityType.ZOGLIN).contains(type)) return ChipImplants.Style.QUAD_LARGE;
            if (List.of(EntityType.SLIME, EntityType.MAGMA_CUBE).contains(type)) return ChipImplants.Style.CUBE;
            return List.of(EntityType.SPIDER, EntityType.CAVE_SPIDER).contains(type) ? ChipImplants.Style.DORSAL : ChipImplants.Style.DRONES;
        }
        return switch (kind) {
            case "skeleton" -> ChipImplants.Style.SKELETON;
            case "creeper" -> ChipImplants.Style.DORSAL;
            case "enderman" -> ChipImplants.Style.DRONES;
            default -> ChipImplants.Style.HUMANOID;
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(EntityRenderersEvent.AddLayers event, EntityType<?> type, String kind) {
        try {
            if (event.getRenderer((EntityType) type) instanceof LivingEntityRenderer r) r.addLayer(new ChipImplants(r, style(type, kind)));
        } catch (Throwable t) {
            LOG.warn("CtC: no elite layer for {}: {}", type, t.toString());
        }
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void layers(EntityRenderersEvent.AddLayers event) {
        // 2.8: the 3.0 overlay mobs for the showcase (/ctcshowcase)
        for (EntityType<?> t : List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.SKELETON, EntityType.PILLAGER, EntityType.VINDICATOR,
                EntityType.SPIDER, EntityType.BLAZE)) {
            try {
                if (event.getRenderer((EntityType) t) instanceof LivingEntityRenderer r) r.addLayer(new OverlayMobs(r));
            } catch (Throwable ex) {
                LOG.warn("CtC: no overlay layer for {}: {}", t, ex.toString());
            }
        }
        java.util.Set<EntityType<?>> done = new java.util.HashSet<>();
        for (EntityType<?> t : List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED)) { add(event, t, "zombie"); done.add(t); }
        for (EntityType<?> t : List.of(EntityType.SKELETON, EntityType.STRAY, EntityType.WITHER_SKELETON, EntityType.BOGGED)) { add(event, t, "skeleton"); done.add(t); }
        for (EntityType<?> t : List.of(EntityType.PIGLIN, EntityType.PIGLIN_BRUTE, EntityType.ZOMBIFIED_PIGLIN)) { add(event, t, "humanoid"); done.add(t); }
        for (EntityType<?> t : List.of(EntityType.ZOMBIE_VILLAGER, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER, EntityType.ILLUSIONER)) { add(event, t, "villager"); done.add(t); }
        add(event, EntityType.WITCH, "witch");
        add(event, EntityType.CREEPER, "creeper");
        add(event, EntityType.ENDERMAN, "enderman");
        done.addAll(List.of(EntityType.WITCH, EntityType.CREEPER, EntityType.ENDERMAN, EntityType.WITHER, EntityType.ENDER_DRAGON));
        // the rest of the mobs that can become elites (vanilla and Northstar monsters) glow instead
        for (EntityType<?> t : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            if (done.contains(t) || t.getCategory() != net.minecraft.world.entity.MobCategory.MONSTER) continue;
            String ns = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t).getNamespace();
            if (!ns.equals("minecraft") && !ns.equals("northstar")) continue;
            try {
                if (event.getRenderer((EntityType) t) instanceof LivingEntityRenderer r) r.addLayer(new ChipImplants(r, style(t, null)));
            } catch (Throwable ex) {
                LOG.warn("CtC: no elite aura for {}: {}", t, ex.toString());
            }
        }
        try {
            // Phase 3B: Gemini's 3D chip overlay instead of the painted second-phase layer
            if (event.getRenderer(EntityType.WITHER) instanceof LivingEntityRenderer r) r.addLayer(new WitherOverlay(r));
        } catch (Throwable t) {
            LOG.warn("CtC: no wither phase layer: {}", t.toString());
        }
    }
}
