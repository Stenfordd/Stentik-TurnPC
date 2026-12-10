package dev.stentik.ctccore.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.ChipType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * 2.8 Phase 3: chip implants on the GeckoLib mobs (the drill's Breakers, Disruptors and the Siege Warden), the same
 * 3D implant the vanilla elites wear. While the mob is drawn its head and body bones are noted; afterwards the
 * implant is drawn on them, moved to the mob's neck and scaled to its size.
 */
public class GeoChipLayer<T extends LivingEntity & GeoAnimatable> extends GeoRenderLayer<T> {
    private final Matrix4f headPose = new Matrix4f(), bodyPose = new Matrix4f();
    private final Matrix3f headNormal = new Matrix3f(), bodyNormal = new Matrix3f();
    private boolean head, body;
    private float neckX, neckY, neckZ;

    public GeoChipLayer(GeoRenderer<T> renderer) {
        super(renderer);
    }

    @Override
    public void renderForBone(PoseStack pose, T animatable, GeoBone bone, RenderType renderType, MultiBufferSource buffers, VertexConsumer buffer,
            float partialTick, int light, int overlay) {
        if (bone.getName().equals("head")) {
            headPose.set(pose.last().pose());
            headNormal.set(pose.last().normal());
            neckX = bone.getPivotX();
            neckY = bone.getPivotY();
            neckZ = bone.getPivotZ();
            head = true;
        } else if (bone.getName().equals("body")) {
            bodyPose.set(pose.last().pose());
            bodyNormal.set(pose.last().normal());
            body = true;
        }
    }

    @Override
    public void render(PoseStack pose, T e, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
            int light, int overlay) {
        boolean h = head, b = body;
        head = body = false;
        List<ChipType> chips = EliteLayers.chips(e);
        if (chips.isEmpty() || e.isInvisible() || !h) return;
        String id = chips.size() >= 2 ? "chip_humanoid_combo" : "chip_humanoid_assault";
        BakedGeoModel implant = GeckoLibCache.getBakedModels().get(ChipImplants.geo(id));
        if (implant == null) return;
        float age = e.tickCount + partialTick;
        implant.getBone("combo_halo").ifPresent(x -> x.setRotZ(age * 0.05f));
        int c1 = chips.get(0).color, c2 = chips.get(chips.size() > 1 ? 1 : 0).color;
        float k = 0.85f + 0.15f * (float) Math.sin(age * 0.12f);
        float scale = Math.max(0.8f, neckY / 24f);   // the implant is made for a player-sized neck (24 px up)
        for (GeoBone top : implant.topLevelBones()) {
            boolean onHead = top.getName().equals("head");
            if (!onHead && !b) continue;
            pose.pushPose();
            pose.last().pose().set(onHead ? headPose : bodyPose);
            pose.last().normal().set(onHead ? headNormal : bodyNormal);
            // the implant's own neck (0, 24, 0) onto the mob's neck, scaled around it
            pose.translate(neckX / 16f, neckY / 16f, neckZ / 16f);
            pose.scale(scale, scale, scale);
            pose.translate(0, -24 / 16f, 0);
            ChipImplants.bone(pose, top, buffers.getBuffer(RenderType.entityCutoutNoCull(ChipImplants.tex(id))), light, overlay, 0xFFFFFFFF);
            ChipImplants.bone(pose, top, buffers.getBuffer(RenderType.eyes(ChipImplants.tex(id + "_tint1"))), 0xF000F0, OverlayTexture.NO_OVERLAY,
                    ChipImplants.shade(c1, k));
            if (chips.size() >= 2)
                ChipImplants.bone(pose, top, buffers.getBuffer(RenderType.eyes(ChipImplants.tex(id + "_tint2"))), 0xF000F0, OverlayTexture.NO_OVERLAY,
                        ChipImplants.shade(c2, k));
            pose.popPose();
        }
    }
}
