package dev.stentik.ctccore.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.util.RenderUtil;

/**
 * 2.8 Phase 2 chip implants: instead of painted dots, elites wear a small 3D GeckoLib implant (scanner and core,
 * full visor, split combo visor with a halo, a dorsal node, or orbiting drones) tinted in their chip colours.
 * The implant follows the mob's head and body.
 */
public class ChipImplants<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    /** scout / assault: humanoids, combo: 2 chips, dorsal: four-legged, drones: everything else. */
    public enum Style {
        HUMANOID("chip_humanoid_scout", false), SKELETON("chip_humanoid_assault", false), DORSAL("chip_dorsal_node", true), DRONES("chip_orbital_drones", true),
        /** Phase 3: on the back of big four-legged mobs (Ravager, Hoglin, Zoglin) and a clamp on top of slimes and magma cubes. */
        QUAD_LARGE("chip_quadruped_large", false), CUBE("chip_cube_core", false);

        final String id;
        final boolean twoTints;

        Style(String id, boolean twoTints) {
            this.id = id;
            this.twoTints = twoTints;
        }
    }

    private final Style style;

    public ChipImplants(RenderLayerParent<T, M> parent, Style style) {
        super(parent);
        this.style = style;
    }

    static ResourceLocation geo(String id) {
        return CtcCore.id("geo/entity/" + id + ".geo.json");
    }

    static ResourceLocation tex(String id) {
        return CtcCore.id("textures/entity/" + id + ".png");
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T e, float limb, float limbAmount, float partial, float age,
            float headYaw, float headPitch) {
        List<ChipType> chips = EliteLayers.chips(e);
        if (chips.isEmpty() || e.isInvisible() || e.isBaby()) return;
        boolean combo = chips.size() >= 2 && (style == Style.HUMANOID || style == Style.SKELETON);
        String id = combo ? "chip_humanoid_combo" : style.id;
        boolean two = combo || style.twoTints;
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(geo(id));
        if (model == null) return;
        // follow the vanilla head and body
        if (getParentModel() instanceof HeadedModel h) model.getBone("head").ifPresent(b -> RenderUtil.matchModelPartRot(h.getHead(), b));
        if (getParentModel() instanceof HumanoidModel<?> h) model.getBone("body").ifPresent(b -> RenderUtil.matchModelPartRot(h.body, b));
        model.getBone("orbital_ring").ifPresent(b -> b.setRotY(age * 0.06f));
        model.getBone("combo_halo").ifPresent(b -> b.setRotZ(age * 0.05f));
        int c1 = chips.get(0).color, c2 = chips.get(chips.size() > 1 ? 1 : 0).color;
        float k = 0.85f + 0.15f * (float) Math.sin(age * 0.12f);
        pose.pushPose();
        // back from the vanilla model space (flipped, origin at the neck) to the entity's feet
        pose.translate(0, 1.501f, 0);
        pose.scale(-1, -1, 1);
        // 3.6.1: a magma cube pulls apart when it jumps, the chip rides on its top slice
        if (e instanceof net.minecraft.world.entity.monster.MagmaCube c) pose.translate(0, Math.max(0, net.minecraft.util.Mth.lerp(partial, c.oSquish, c.squish)) * 4 * 1.7f / 16, 0);
        // the pack is made for a Ravager's back, a hoglin's is 6 pixels lower
        if (e instanceof net.minecraft.world.entity.monster.hoglin.Hoglin || e instanceof net.minecraft.world.entity.monster.Zoglin) pose.translate(0, -6 / 16f, 0);
        int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
        draw(pose, model, buffers.getBuffer(RenderType.entityCutoutNoCull(tex(id))), light, overlay, 0xFFFFFFFF);
        draw(pose, model, buffers.getBuffer(RenderType.eyes(tex(id + "_tint1"))), 0xF000F0, OverlayTexture.NO_OVERLAY, shade(c1, k));
        if (two) draw(pose, model, buffers.getBuffer(RenderType.eyes(tex(id + "_tint2"))), 0xF000F0, OverlayTexture.NO_OVERLAY, shade(c2, k));
        pose.popPose();
    }

    static int shade(int color, float k) {
        int r = (int) ((color >> 16 & 255) * k), g = (int) ((color >> 8 & 255) * k), b = (int) ((color & 255) * k);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static void draw(PoseStack pose, BakedGeoModel model, VertexConsumer vc, int light, int overlay, int color) {
        for (GeoBone bone : model.topLevelBones()) bone(pose, bone, vc, light, overlay, color);
    }

    static void bone(PoseStack pose, GeoBone bone, VertexConsumer vc, int light, int overlay, int color) {
        if (bone.isHidden()) return;
        pose.pushPose();
        RenderUtil.prepMatrixForBone(pose, bone);
        for (GeoCube cube : bone.getCubes()) {
            pose.pushPose();
            RenderUtil.translateToPivotPoint(pose, cube);
            RenderUtil.rotateMatrixAroundCube(pose, cube);
            RenderUtil.translateAwayFromPivotPoint(pose, cube);
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) continue;
                Vector3f normal = n.transform(new Vector3f(quad.normal()));
                for (GeoVertex v : quad.vertices()) {
                    Vector4f p = m.transform(new Vector4f(v.position().x(), v.position().y(), v.position().z(), 1f));
                    vc.addVertex(p.x(), p.y(), p.z(), color, v.texU(), v.texV(), overlay, light, normal.x(), normal.y(), normal.z());
                }
            }
            pose.popPose();
        }
        for (GeoBone child : bone.getChildBones()) bone(pose, child, vc, light, overlay, color);
        pose.popPose();
    }
}
