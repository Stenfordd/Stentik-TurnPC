package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Energy;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/**
 * 2.3.4 looks: charged titanium armor glows (its blue lines are drawn again full-bright), and a chestplate with a
 * Jetpack Chip carries a brass jetpack on the back.
 */
public class PowerLayers extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation JETPACK = new ModelLayerLocation(CtcCore.id("jetpack"), "main");
    private static final ResourceLocation JET_TEX = CtcCore.id("textures/entity/jetpack.png");
    private static final ResourceLocation GLOW1 = CtcCore.id("textures/models/armor/titanium_glow_layer_1.png");
    private static final ResourceLocation GLOW2 = CtcCore.id("textures/models/armor/titanium_glow_layer_2.png");

    private final HumanoidModel<AbstractClientPlayer> outer, inner;
    private final ModelPart jetpack;

    public PowerLayers(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        outer = new HumanoidModel<>(models.bakeLayer(ArmorModels.layer("titanium", 1)));
        inner = new HumanoidModel<>(models.bakeLayer(ArmorModels.layer("titanium", 2)));
        jetpack = models.bakeLayer(JETPACK);
    }

    public static LayerDefinition jetpackLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition pack = root.addOrReplaceChild("pack", CubeListBuilder.create(), PartPose.ZERO);
        // the body is 8 wide, 12 tall, z -2..2; the chestplate sticks out to z 3
        pack.addOrReplaceChild("plate", CubeListBuilder.create().texOffs(0, 0).addBox(-3f, 1f, 3f, 6f, 8f, 1f), PartPose.ZERO);
        pack.addOrReplaceChild("tank_l", CubeListBuilder.create().texOffs(0, 10).addBox(0.5f, 0f, 4f, 3f, 9f, 3f), PartPose.ZERO);
        pack.addOrReplaceChild("tank_r", CubeListBuilder.create().texOffs(0, 10).mirror().addBox(-3.5f, 0f, 4f, 3f, 9f, 3f), PartPose.ZERO);
        pack.addOrReplaceChild("nozzle_l", CubeListBuilder.create().texOffs(14, 0).addBox(1f, 9f, 4.5f, 2f, 2f, 2f), PartPose.ZERO);
        pack.addOrReplaceChild("nozzle_r", CubeListBuilder.create().texOffs(14, 0).addBox(-3f, 9f, 4.5f, 2f, 2f, 2f), PartPose.ZERO);
        // tank caps and a cross pipe
        pack.addOrReplaceChild("cap_l", CubeListBuilder.create().texOffs(14, 5).addBox(1f, -1f, 4.5f, 2f, 1f, 2f), PartPose.ZERO);
        pack.addOrReplaceChild("cap_r", CubeListBuilder.create().texOffs(14, 5).addBox(-3f, -1f, 4.5f, 2f, 1f, 2f), PartPose.ZERO);
        pack.addOrReplaceChild("pipe", CubeListBuilder.create().texOffs(14, 9).addBox(-0.5f, 2f, 5f, 1f, 5f, 1f), PartPose.ZERO);
        pack.addOrReplaceChild("valve", CubeListBuilder.create().texOffs(14, 5).addBox(-1f, 3.5f, 5.5f, 2f, 1f, 1f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 32);
    }

    private static java.lang.reflect.Method curiosInv, findFirst;
    private static boolean curiosBroken;

    /** Sophisticated Backpacks draws the backpack on the back when it sits in the Curios back slot. */
    static boolean wearsBackpack(AbstractClientPlayer p) {
        if (curiosBroken) return false;
        try {
            if (curiosInv == null) {
                curiosInv = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class);
                findFirst = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                        .getMethod("findFirstCurio", java.util.function.Predicate.class);
            }
            var inv = (java.util.Optional<?>) curiosInv.invoke(null, p);
            if (inv.isEmpty()) return false;
            java.util.function.Predicate<ItemStack> backpack = s -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().contains("backpack");
            return ((java.util.Optional<?>) findFirst.invoke(inv.get(), backpack)).isPresent();
        } catch (Throwable e) {
            curiosBroken = true;
            return false;
        }
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (p.isInvisible()) return;
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        if (ChipType.has(chest, ChipType.JETPACK) && !wearsBackpack(p)) {   // a backpack on the back covers the jetpack
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            jetpack.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(JET_TEX)), light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        for (EquipmentSlot slot : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
            ItemStack s = p.getItemBySlot(slot);
            if (!(s.getItem() instanceof ArmorItem) || !Energy.titanium(s) || !Energy.charged(s)) continue;
            HumanoidModel<AbstractClientPlayer> m = slot == EquipmentSlot.LEGS ? inner : outer;
            getParentModel().copyPropertiesTo(m);
            m.setAllVisible(false);
            switch (slot) {
                case HEAD -> { m.head.visible = true; m.hat.visible = true; }
                case CHEST -> { m.body.visible = true; m.rightArm.visible = true; m.leftArm.visible = true; }
                case LEGS -> { m.body.visible = true; m.rightLeg.visible = true; m.leftLeg.visible = true; }
                case FEET -> { m.rightLeg.visible = true; m.leftLeg.visible = true; }
                default -> { }
            }
            m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(slot == EquipmentSlot.LEGS ? GLOW2 : GLOW1)), 0xF000F0, OverlayTexture.NO_OVERLAY);
        }
    }
}
