package dev.stentik.ctccore.client;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.MachineSkins;
import dev.stentik.ctccore.Machines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** 3.7: draws a whole machine from its core, and before it stands the blocks that are still missing as light. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public abstract class MachineRenderer<T extends Machines.Big> implements BlockEntityRenderer<T> {
    /** What the machine is drawn from: time in seconds, where the camera is seen from its middle, light of the place. */
    record Look(double time, Vec3 cam, boolean near, int block, int sky, String skin) {}

    /** The meshes; solid ones first. */
    abstract List<Mesh> meshes(T be, float partial, Look l);

    /** Items and other things of the game in it. */
    void items(T be, float partial, Look l, PoseStack pose, MultiBufferSource buffers) {
    }

    /** Colour of a missing block. */
    abstract int color(Block b);

    @Override
    public void render(T be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mc = Minecraft.getInstance();
        if (be.getLevel() == null) return;
        long game = be.getLevel().getGameTime();
        float yaw = -be.front().toYRot();
        Vec3 mid = be.point(0, 0, 0), cam = mc.gameRenderer.getMainCamera().getPosition().subtract(mid).yRot(-yaw * net.minecraft.util.Mth.DEG_TO_RAD);
        pose.pushPose();
        pose.translate(mid.x - be.getBlockPos().getX(), 0, mid.z - be.getBlockPos().getZ());
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        if (be.formed) {
            boolean ponder = be.getLevel() != mc.level;   // a Ponder scene: its clock stands still and it has no light of its own
            int block = 0, sky = 0, r = be.shape().reach + 1;
            for (int[] q : new int[][] { { 0, 1, r }, { r, 1, 0 }, { -r, 1, 0 }, { 0, be.shape().top + 1, 0 } }) {
                int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(be.point(q[0], q[1], q[2])));
                block = Math.max(block, l & 0xFFFF);
                sky = Math.max(sky, l >> 16 & 0xFFFF);
            }
            if (ponder) block = sky = 240;
            double time = FoundryRenderer.clock >= 0 ? FoundryRenderer.clock : ponder ? net.minecraft.Util.getMillis() % 3600000 / 1000.0 : (game % 72000 + partial) / 20.0;
            Look look = new Look(time, cam, cam.lengthSqr() < 40 * 40, block, sky, MachineSkins.Skin.of(be.skin()).folder());
            if (cam.lengthSqr() < 48 * 48) {   // before the windows, or the glass hides them
                items(be, partial, look, pose, buffers);
                if (buffers instanceof MultiBufferSource.BufferSource b) b.endBatch();
            }
            FoundryRenderer.draw(pose, buffers, meshes(be, partial, look), block, sky, cam, ponder ? -1 : 1);
        } else if (mc.player != null && be.getBlockPos().distToCenterSqr(mc.player.position()) < 32 * 32 && (game < be.hintUntil || holds(be, mc.player.getMainHandItem()))) ghosts(be, pose, buffers, (game % 40 + partial) / 40f);
        pose.popPose();
    }

    private boolean holds(T be, ItemStack h) {
        return !h.isEmpty() && be.shape().spots().stream().anyMatch(s -> h.is(s.block().asItem()));
    }

    private void ghosts(T be, PoseStack pose, MultiBufferSource buffers, float beat) {
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        var m = pose.last();
        float a = 0.20f + 0.08f * (float) Math.sin(beat * Math.PI * 2);
        for (var s : be.shape().spots()) {
            var st = be.getLevel().getBlockState(be.at(s.x(), s.y(), s.z()));
            if (st.is(s.block())) continue;
            int c = st.canBeReplaced() ? color(s.block()) : 0xFF2828;
            float x = s.x(), y = s.y(), z = s.z(), r = 0.36f, h = 0.86f;
            float[][] p = { { x - r, y + .14f, z - r }, { x + r, y + .14f, z - r }, { x + r, y + .14f, z + r }, { x - r, y + .14f, z + r }, { x - r, y + h, z - r }, { x + r, y + h, z - r }, { x + r, y + h, z + r }, { x - r, y + h, z + r } };
            for (int[] f : new int[][] { { 0, 1, 2, 3 }, { 7, 6, 5, 4 }, { 4, 5, 1, 0 }, { 6, 7, 3, 2 }, { 7, 4, 0, 3 }, { 5, 6, 2, 1 } })
                for (int k : f) v.addVertex(m, p[k][0], p[k][1], p[k][2]).setColor((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, a);
        }
    }

    /** One frame around the whole machine instead of one around a single invisible block. */
    @SubscribeEvent
    public static void outline(RenderHighlightEvent.Block e) {
        Machines.Big be = Machines.at(Minecraft.getInstance().level, e.getTarget().getBlockPos());
        if (be == null || !be.formed) return;
        e.setCanceled(true);
        double r = be.shape().reach + 0.5;
        LevelRenderer.renderLineBox(e.getPoseStack(), e.getMultiBufferSource().getBuffer(RenderType.lines()), new AABB(be.point(-r, 0, -r), be.point(r, be.shape().top, r)).move(e.getCamera().getPosition().scale(-1)), 0, 0, 0, 0.5f);
    }

    @Override
    public boolean shouldRenderOffScreen(T be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        return new AABB(be.getBlockPos()).inflate(be.shape().reach * 2 + 1, 0, be.shape().reach * 2 + 1).expandTowards(0, be.shape().top + 2, 0);
    }
}
