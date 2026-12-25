package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.schematics.client.SchematicRenderer;

import dev.stentik.ctccore.TunnelBore;
import dev.stentik.ctccore.TunnelPlan;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.createmod.catnip.render.DefaultSuperRenderTypeBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 3.3: draws what the Tunnel Bore is going to build: small and turning in its screen, and in the world where it will stand. */
public final class BoreGhost {
    /** Where a bore's next piece is to be shown. */
    public record Spot(int id, BlockPos at, Direction dir) {
    }

    private static final Map<Integer, TunnelBore.Model> MODELS = new HashMap<>();
    private static final Map<Integer, Long> ASKED = new HashMap<>();
    /** by plan and direction */
    private static final Map<Integer, SchematicRenderer> RENDERERS = new HashMap<>();
    private static final Map<BlockPos, Spot> SHOWN = new HashMap<>();

    private BoreGhost() {
    }

    public static void got(TunnelBore.Model m) {
        MODELS.put(m.id(), m);
    }

    static TunnelBore.Model model(int id) {
        if (id == 0) return null;
        TunnelBore.Model m = MODELS.get(id);
        if (m == null) {
            long now = System.currentTimeMillis();
            if (now - ASKED.getOrDefault(id, 0L) > 5000) {
                ASKED.put(id, now);
                PacketDistributor.sendToServer(new TunnelBore.Ask(id));
            }
        }
        return m;
    }

    static boolean shown(BlockPos bore) {
        return SHOWN.containsKey(bore);
    }

    /** spot = null: do not show it any more. */
    static void show(BlockPos bore, Spot spot) {
        if (spot == null) SHOWN.remove(bore);
        else SHOWN.put(bore, spot);
    }

    private static SchematicRenderer renderer(int id, Direction dir) {
        TunnelBore.Model m = model(id);
        var mc = Minecraft.getInstance();
        if (m == null || mc.level == null) return null;
        return RENDERERS.computeIfAbsent(id * 4 + dir.get2DDataValue(), k -> {
            SchematicLevel l = new SchematicLevel(BlockPos.ZERO, mc.level);
            Rotation turn = switch (Math.floorMod(dir.get2DDataValue() - m.dir(), 4)) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
            int i = 0;
            for (int a = 0; a < m.len(); a++) for (int u = 0; u < m.h(); u++) for (int r = 0; r < m.w(); r++) {
                var s = Block.stateById(m.states()[m.at()[i++]]);
                if (!s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID)) l.setBlock(TunnelPlan.cell(BlockPos.ZERO, dir, a, r + m.shear() * a, u), s.rotate(turn), 0);
            }
            boolean empty = java.util.Arrays.stream(m.states()).allMatch(x -> Block.stateById(x).isAir());   // a mine: a frame shows its size
            if (empty) for (int u = 0; u < m.h(); u++) for (int r = 0; r < m.w(); r++) if (u == 0 || r == 0 || u == m.h() - 1 || r == m.w() - 1)
                l.setBlock(TunnelPlan.cell(BlockPos.ZERO, dir, 0, r, u), net.minecraft.world.level.block.Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), 0);
            return new SchematicRenderer(l);
        });
    }

    /** In a box of the screen, turning slowly. Returns false while the blocks are still on their way. */
    static boolean draw(GuiGraphics g, int id, int x, int y, int w, int h, float time) {
        TunnelBore.Model m = model(id);
        SchematicRenderer r = renderer(id, Direction.SOUTH);
        if (r == null) return false;
        g.flush();
        g.enableScissor(x, y, x + w, y + h);
        PoseStack ms = g.pose();
        ms.pushPose();
        float big = (float) Math.sqrt(m.w() * m.w() + m.len() * m.len()), s = Math.min(w / big, h / (m.h() * 0.9f + big * 0.42f));
        ms.translate(x + w / 2f, y + h / 2f, 200);
        ms.scale(s, -s, s);
        ms.mulPose(Axis.XP.rotationDegrees(26));
        ms.mulPose(Axis.YP.rotationDegrees(time * 0.9f));
        ms.translate((m.w() + m.shear() * m.len()) / 2f - 1, -m.h() / 2f, -m.len() / 2f);   // going south, "right" is west: x runs from 0 down
        RenderSystem.enableDepthTest();
        var buffer = DefaultSuperRenderTypeBuffer.getInstance();
        r.render(ms, buffer);
        buffer.draw();
        ms.popPose();
        g.disableScissor();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        return true;
    }

    /** In the world: the bores that are to show it, and the plan in the hand. */
    public static void world(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        SHOWN.keySet().removeIf(p -> mc.level.isLoaded(p) && !(mc.level.getBlockState(p).getBlock() instanceof TunnelBore));
        Vec3 cam = event.getCamera().getPosition();
        for (Spot s : SHOWN.values()) draw(event.getPoseStack(), s, cam);
        var held = mc.player.getMainHandItem();
        TunnelPlan.Data d = held.getItem() instanceof TunnelPlan ? held.get(TunnelPlan.DATA.get()) : null;
        if (d != null && d.plan() != 0 && d.dim().equals(mc.level.dimension().location().toString())) draw(event.getPoseStack(), new Spot(d.plan(), d.at(), d.facing()), cam);
    }

    private static void draw(PoseStack ms, Spot s, Vec3 cam) {
        if (s.at.getCenter().distanceToSqr(cam) > 160 * 160) return;
        SchematicRenderer r = renderer(s.id, s.dir);
        if (r == null) return;
        ms.pushPose();
        ms.translate(s.at.getX() - cam.x, s.at.getY() - cam.y, s.at.getZ() - cam.z);
        var buffer = DefaultSuperRenderTypeBuffer.getInstance();
        r.render(ms, buffer);
        buffer.draw();
        ms.popPose();
        RenderSystem.enableCull();
    }

    public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        MODELS.clear();
        ASKED.clear();
        RENDERERS.clear();
        SHOWN.clear();
    }
}
