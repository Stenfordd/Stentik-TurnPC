package dev.stentik.ctccore.client;

import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.HeraldEcho;
import dev.stentik.ctccore.HeraldForm;
import dev.stentik.ctccore.LastFight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** 3.5: the bodies of the Void Herald, Awakened and the dark copies of the players. */
public final class HeraldRenderers {
    private HeraldRenderers() {
    }

    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        for (var e : HeraldForm.TYPES.entrySet()) {
            HeraldForm.Form f = e.getKey();
            event.registerEntityRenderer(e.getValue().get(), ctx -> new Body(ctx, f));
        }
        event.registerEntityRenderer(LastFight.HERALD_ECHO.get(), Echo::new);
    }

    static final class Body extends GeoEntityRenderer<HeraldForm> {
        Body(EntityRendererProvider.Context ctx, HeraldForm.Form f) {
            super(ctx, new DefaultedEntityGeoModel<HeraldForm>(CtcCore.id(f.id), false));
            withScale(f.scale);
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }

        /** The giant is much bigger than its hitbox. */
        @Override
        public boolean shouldRender(HeraldForm e, Frustum frustum, double x, double y, double z) {
            return e.form == HeraldForm.Form.TITAN || super.shouldRender(e, frustum, x, y, z);
        }

        @Override
        public boolean shouldShowName(HeraldForm e) {
            return false;
        }

        /** The void is dark; he is not. */
        @Override
        protected int getBlockLightLevel(HeraldForm e, net.minecraft.core.BlockPos pos) {
            return Math.max(e.form == HeraldForm.Form.TITAN ? 14 : 12, super.getBlockLightLevel(e, pos));
        }

        /** No red flash all over the giant. */
        @Override
        public int getPackedOverlay(HeraldForm e, float u, float partial) {
            return e.form == HeraldForm.Form.DUEL ? super.getPackedOverlay(e, u, partial) : net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        }
    }

    static final class Echo extends MobRenderer<HeraldEcho, PlayerModel<HeraldEcho>> {
        private static final ResourceLocation EYES = CtcCore.id("textures/entity/herald_echo_eyes.png");

        Echo(EntityRendererProvider.Context ctx) {
            super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
            addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)), new HumanoidArmorModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), ctx.getModelManager()));
            addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
            addLayer(new EyesLayer<>(this) {
                @Override
                public RenderType renderType() {
                    return RenderType.eyes(EYES);
                }
            });
        }

        @Override
        public ResourceLocation getTextureLocation(HeraldEcho e) {
            UUID id = e.owner();
            var level = Minecraft.getInstance().level;
            if (id != null && level != null && level.getPlayerByUUID(id) instanceof AbstractClientPlayer p) return p.getSkin().texture();
            return DefaultPlayerSkin.get(id == null ? e.getUUID() : id).texture();
        }

        @Override
        public void render(HeraldEcho e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            RenderType eyes = RenderType.eyes(EYES);
            super.render(e, yaw, partial, pose, type -> type == eyes ? buffers.getBuffer(type) : new Dark(buffers.getBuffer(type)), light);
        }
    }

    /** Everything drawn through this is almost black, with a touch of violet. */
    record Dark(VertexConsumer to) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            to.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            to.setColor(r * 62 / 255, g * 48 / 255, b * 92 / 255, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            to.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            to.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            to.setNormal(x, y, z);
            return this;
        }
    }
}
