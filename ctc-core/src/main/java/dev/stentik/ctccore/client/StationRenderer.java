package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.ResearchStationBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** 3.7: the Research Station with the gear and the chip in it. */
public class StationRenderer extends MachineRenderer<ResearchStationBlockEntity> {
    static final Map<String, StationModel> WALLS = new HashMap<>();

    public StationRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    /** Pictures: the next screen opens with the Skins tab on this skin. */
    static int nextSkin = -1;

    /** The Skins tab of its screen. */
    public static SkinPanel skins(dev.stentik.ctccore.StationMenu menu) {
        SkinPanel p = new SkinPanel(menu.containerId, menu.skins, () -> menu.station.skin(), 5.6, 5.4, (skin, t) -> {
            StationModel m = new StationModel(skin);
            m.camera(t, 0, 0, 60);
            return List.of(WALLS.computeIfAbsent(skin + true, k -> new StationModel(skin).walls(true)), m.moving(1, 0, 0, 0, false, false));
        });
        if (nextSkin >= 0) { p.open = true; p.chosen = nextSkin; nextSkin = -1; }
        return p;
    }

    private static double done(ResearchStationBlockEntity be, float partial) {
        return be.running ? Math.min(1, (be.progress + partial) / ResearchStationBlockEntity.DURATION) : 0;
    }

    @Override
    List<Mesh> meshes(ResearchStationBlockEntity be, float partial, Look l) {
        boolean on = be.lit();
        double done = done(be, partial), work = be.running ? Mesh.step(0, .06, done) * (1 - Mesh.step(.96, 1, done)) : 0, flash = Math.max(0, 1 - (net.minecraft.Util.getMillis() - be.finished) / 1300.0);
        StationModel m = new StationModel(l.skin());
        m.camera(l.time(), l.cam().x, l.cam().y, l.cam().z);
        m.moving(on || be.running ? 1 : 0, work, done, flash, !gear(be).isEmpty(), l.near()).wave((net.minecraft.Util.getMillis() - be.landed) / 1300.0);
        return List.of(WALLS.computeIfAbsent(l.skin() + on, k -> new StationModel(l.skin()).walls(on)), m);
    }

    /** What floats in the middle: the piece in work, or the finished one until it is taken. */
    private static ItemStack gear(ResearchStationBlockEntity be) {
        ItemStack s = be.items.getStackInSlot(ResearchStationBlockEntity.SLOT_GEAR);
        return s.isEmpty() ? be.items.getStackInSlot(ResearchStationBlockEntity.SLOT_OUT) : s;
    }

    @Override
    void items(ResearchStationBlockEntity be, float partial, Look l, PoseStack pose, MultiBufferSource buffers) {
        item(be, gear(be), 0, StationModel.GEAR_Y + .05 * Math.sin(l.time() * 1.7), 0, 1.25, l.time() * .55 + .3, l, pose, buffers);
        double[] c = StationModel.chip(l.time(), done(be, partial));
        item(be, be.items.getStackInSlot(ResearchStationBlockEntity.SLOT_CHIP), c[0], c[1], c[2], c[3], l.time() * 2.1, l, pose, buffers);
    }

    private static void item(ResearchStationBlockEntity be, ItemStack s, double x, double y, double z, double size, double turn, Look l, PoseStack pose, MultiBufferSource buffers) {
        if (s.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation((float) (turn % (Math.PI * 2))));
        pose.scale((float) size, (float) size, (float) size);
        Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, Math.max(l.block(), 200) | l.sky() << 16, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), 0);
        pose.popPose();
    }

    @Override
    int color(Block b) {
        return b == CtcCore.CASING.get() ? 0x8A7BFF : 0x96DCFF;
    }
}
