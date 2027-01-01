package dev.stentik.ctccore;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Test branch only: the ore scan as it was drawn up to 3.7.1, and a mine to look at it. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class OldOres {
    public static volatile List<BlockPos> ores = List.of();

    /** Lines without a depth test, so the boxes show through walls. */
    static final class XRayLines extends RenderType {
        static final RenderType TYPE = create("ctccore_xray_lines", com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR_NORMAL,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.LINES, 1536, false, false,
                CompositeState.builder()
                        .setShaderState(RENDERTYPE_LINES_SHADER)
                        .setLineState(new LineStateShard(java.util.OptionalDouble.of(3.0)))
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setWriteMaskState(COLOR_WRITE)
                        .setCullState(NO_CULL)
                        .setDepthTestState(NO_DEPTH_TEST)
                        .createCompositeState(false));

        private XRayLines(String n, com.mojang.blaze3d.vertex.VertexFormat f, com.mojang.blaze3d.vertex.VertexFormat.Mode m, int b, boolean c, boolean d, Runnable a, Runnable e) {
            super(n, f, m, b, c, d, a, e);
        }
    }


    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (ores.isEmpty()) return;
        if (mode != said) {   // what the picture looks like at every stage
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) saying = mode;
            if (saying == mode) System.out.println("CTC CLIENT stage " + event.getStage() + " mode " + mode + " stack " + com.mojang.blaze3d.systems.RenderSystem.getModelViewMatrix().toString().replaceAll("\\s+", " ")
                    + " event " + event.getModelViewMatrix().toString().replaceAll("\\s+", " ") + " pose " + event.getPoseStack().last().pose().toString().replaceAll("\\s+", " ") + " fbo " + org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING)
                    + " main " + Minecraft.getInstance().getMainRenderTarget().frameBufferId);
            if (saying == mode && event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) said = mode;
        }
        var want = mode == 7 ? RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS : mode == 8 ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (event.getStage() != want) return;
        if (mode >= 5) {
            Vec3 c = event.getCamera().getPosition();
            var mv = com.mojang.blaze3d.systems.RenderSystem.getModelViewStack();
            mv.pushMatrix();
            mv.set(event.getModelViewMatrix());
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            var id = new com.mojang.blaze3d.vertex.PoseStack();
            if (mode == 6) dev.stentik.ctccore.client.OldRibbon.boxes(OWN, id.last().pose(), ores, c);
            else {
                var l = OWN.getBuffer(XRayLines.TYPE);
                for (BlockPos pos : ores) LevelRenderer.renderLineBox(id, l, new AABB(pos).inflate(0.01).move(-c.x, -c.y, -c.z), 0.37f, 0.91f, 0.88f, 0.9f);
            }
            OWN.endBatch();
            mv.popMatrix();
            com.mojang.blaze3d.systems.RenderSystem.applyModelViewMatrix();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = event.getCamera().getPosition();
        var game = mc.renderBuffers().bufferSource();
        int md = mode;
        if (md == 0 || md == 1 || md == 3) {   // lines: as it was / everything flushed / own buffers
            var bf = md == 3 ? OWN : game;
            var lines = bf.getBuffer(XRayLines.TYPE);
            for (BlockPos pos : ores) LevelRenderer.renderLineBox(event.getPoseStack(), lines, new AABB(pos).inflate(0.01).move(-cam.x, -cam.y, -cam.z), 0.37f, 0.91f, 0.88f, 0.9f);
            if (md == 1) bf.endBatch(); else bf.endBatch(XRayLines.TYPE);
        } else {   // ribbons: everything flushed / own buffers
            var bf = md == 4 ? OWN : game;
            dev.stentik.ctccore.client.OldRibbon.boxes(bf, event.getPoseStack().last().pose(), ores, cam);
            bf.endBatch();
        }
    }

    public static volatile int mode;
    private static int said = -1, saying = -1;
    private static final net.minecraft.client.renderer.MultiBufferSource.BufferSource OWN = net.minecraft.client.renderer.MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 16));

    public static List<BlockPos> mine(net.minecraft.server.level.ServerLevel l, BlockPos o) {
        var out = new java.util.ArrayList<BlockPos>();
        var kinds = new net.minecraft.world.level.block.Block[] { net.minecraft.world.level.block.Blocks.DIAMOND_ORE, net.minecraft.world.level.block.Blocks.IRON_ORE, net.minecraft.world.level.block.Blocks.GOLD_ORE, net.minecraft.world.level.block.Blocks.REDSTONE_ORE, net.minecraft.world.level.block.Blocks.COAL_ORE };
        for (BlockPos q : BlockPos.betweenClosed(o.offset(-12, 0, -4), o.offset(12, 14, 20))) {
            int x = q.getX() - o.getX(), y = q.getY() - o.getY(), z = q.getZ() - o.getZ();
            boolean air = Math.abs(x) <= 1 && y >= 5 && y <= 7 && z >= 0 && z <= 11;
            boolean ore = !air && Math.abs(x) >= 3 && Math.abs(x) <= 5 && (x * 7 + y * 5 + z * 3) % 11 == 0 && y >= 3 && y <= 10 && z >= 2 && z <= 13 || !air && z == 14 && Math.abs(x) < 3 && y > 3 && y < 9 && (x + y) % 2 == 0;
            l.setBlock(q, air ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : ore ? kinds[out.size() % 5].defaultBlockState() : net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
            if (ore) out.add(q.immutable());
        }
        l.setBlock(o.offset(1, 6, 1), net.minecraft.world.level.block.Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, net.minecraft.core.Direction.WEST), 2);
        return out;
    }
}
