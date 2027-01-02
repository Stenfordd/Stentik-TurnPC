package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Foundry;
import dev.stentik.ctccore.FoundryBE;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** 3.6: draws the whole Foundry from its Core; before it stands, the blocks that are still missing as light. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class FoundryRenderer implements BlockEntityRenderer<FoundryBE> {
    private static final Map<String, FoundryModel> WALLS = new HashMap<>();
    private static final Map<Item, Mesh.Pic> PICS = new HashMap<>();
    private static final Map<String, RenderType> TYPES = new HashMap<>();
    /** The pictures of the self test stand still at this many seconds. */
    static double clock = -1;

    public FoundryRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(FoundryBE be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var mc = Minecraft.getInstance();
        if (be.getLevel() == null) return;
        long game = be.getLevel().getGameTime();
        float yaw = -be.front().toYRot();
        Vec3 mid = be.point(0, 0, 0), cam = mc.gameRenderer.getMainCamera().getPosition().subtract(mid).yRot(-yaw * net.minecraft.util.Mth.DEG_TO_RAD);
        pose.pushPose();
        pose.translate(mid.x - be.getBlockPos().getX(), 0, mid.z - be.getBlockPos().getZ());
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        int next = ghost(be, mc, game);
        if (next > 0) ghosts(be, next, pose, buffers, (game % 40 + partial) / 40f);
        if (be.floors <= 0) {
            pose.popPose();
            return;
        }
        double[] age = new double[4];
        boolean landing = false;
        for (int f = 1; f < 4; f++) {
            age[f] = (net.minecraft.Util.getMillis() - be.landed[f]) / 1000.0;
            if (f <= be.floors && age[f] < 3) landing = true;
            else age[f] = 1e6;
        }
        int all = 0, look = be.shown.look, sum = 0;
        for (int v : be.tanks) { all = Math.max(all, v); sum += v; }
        FoundryModel.Cast[] casts = new FoundryModel.Cast[3];
        for (int i = 0; i < 3; i++) {
            var p = be.places[i];
            boolean on = p.progress > 0 && !p.making.isEmpty();
            casts[i] = new FoundryModel.Cast(on ? Math.min(1, (p.progress + partial) / Math.max(1, p.time)) : -1, on ? pic(p.making) : null, p.metal.look == 2);
            if (on) all = Math.max(all, 200);
        }
        boolean work = be.status == FoundryBE.WORKING, hot = work || all > 0, near = cam.lengthSqr() < 40 * 40;
        String skin = dev.stentik.ctccore.MachineSkins.Skin.of(be.skin()).folder(), key = skin + (be.floors * 8 + look * 2 + (hot ? 1 : 0));
        Mesh walls = landing ? new FoundryModel(look, hot, skin).walls(be.floors, age) : WALLS.computeIfAbsent(key, k -> new FoundryModel(look, hot, skin).walls(be.floors, age));
        double full = all <= 0 ? 0 : Math.min(1, 0.1 + 0.9 * Math.min(1, sum / (double) FoundryBE.TANK / 1.5));
        boolean ponder = be.getLevel() != mc.level;   // a Ponder scene: its clock stands still and it has no light of its own
        double time = clock >= 0 ? clock : ponder ? net.minecraft.Util.getMillis() % 3600000 / 1000.0 : (game % 72000 + partial) / 20.0;
        Mesh moving = new FoundryModel(look, hot, skin).moving(be.floors, age, time, full, work, work && be.shown.floor >= 2, be.lastAngle + (be.angle - be.lastAngle) * partial, casts, near, cam.x, cam.y, cam.z);
        int sky = 0, block = 0;
        for (double[] q : new double[][] { { 0, 1, 6 }, { 5, 1, 0 }, { -5, 1, 0 }, { 0, Foundry.TOP[be.floors] + 1, 0 } }) {
            int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(be.point(q[0], q[1], q[2])));
            block = Math.max(block, l & 0xFFFF);
            sky = Math.max(sky, l >> 16 & 0xFFFF);
        }
        if (ponder) block = sky = 240;
        draw(pose, buffers, List.of(walls, moving), block, sky, cam, ponder ? -1 : 1);
        for (int i = 0; i < 3; i++) {
            ItemStack s = be.items.getStackInSlot(FoundryBE.OUT + i);
            if (s.isEmpty() || cam.lengthSqr() > 48 * 48) continue;
            pose.pushPose();
            pose.translate(FoundryModel.PLACE[i], 1.38 + 0.05 * Math.sin(time * 2 + i), FoundryModel.TABLE_Z);
            pose.mulPose(Axis.YP.rotationDegrees((float) (time * 40 % 360) + i * 25));
            mc.getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, Math.max(block, 160) | sky << 16, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), i);
            pose.popPose();
        }
        pose.popPose();
    }

    // ------------------------------------------------------------------ meshes

    static RenderType type(String key) {
        return TYPES.computeIfAbsent(key, k -> {
            ResourceLocation t = CtcCore.id("textures/" + (k.startsWith("block/", 1) || k.startsWith("entity/", 1) ? "" : "machine/") + k.substring(1) + ".png");
            return k.charAt(0) == 'o' ? RenderType.entityCutoutNoCull(t) : k.charAt(0) == 't' ? RenderType.entityTranslucent(t) : RenderType.eyes(t);
        });
    }

    private record Clear(String key, float[] d, int i, double far) {}

    /** up = where the game's light comes from (a Ponder scene has it upside down); the shading is in the mesh already.
     * Solid things, then what glows, then glass and smoke from the far side to the near one. */
    static void draw(PoseStack pose, MultiBufferSource buffers, List<Mesh> meshes, int block, int sky, Vec3 cam, float up) {
        List<Clear> clear = new ArrayList<>();
        for (char mode : new char[] { 'o', 'a' }) for (Mesh m : meshes) for (var l : m.out.entrySet()) {
            float[] d = l.getValue().d;
            int n = l.getValue().n;
            char is = l.getKey().charAt(0);
            if (up < 0 && l.getKey().equals("tshadow")) continue;   // Ponder and screens: nothing to throw it on
            if (is == mode) {
                VertexConsumer v = buffers.getBuffer(type(l.getKey()));
                for (int i = 0; i < n; i += Mesh.Layer.QUAD) if (!m.cull) quad(v, pose.last(), d, i, block, sky, up); else if (up < 0 || Mesh.faces(d, i, cam.x, cam.y, cam.z)) { if (is == 'a') turned(v, pose.last(), d, i); else quad(v, pose.last(), d, i, block, sky, up); }
            } else if (is == 't' && mode == 'o') for (int i = 0; i < n; i += Mesh.Layer.QUAD) {
                double x = 0, y = 0, z = 0;
                for (int c = 0; c < Mesh.Layer.QUAD; c += Mesh.Layer.V) { x += d[i + c] / 4; y += d[i + c + 1] / 4; z += d[i + c + 2] / 4; }
                clear.add(new Clear(l.getKey(), d, i, cam.distanceToSqr(x, y, z)));
            }
        }
        clear.sort((a, b) -> Double.compare(b.far, a.far));
        for (Clear c : clear) quad(buffers.getBuffer(type(c.key)), pose.last(), c.d, c.i, block, sky, up);
    }

    /** Corners the other way round: what glows is drawn from one side only, and for the game our front is the back. */
    private static void turned(VertexConsumer v, PoseStack.Pose m, float[] d, int i) {
        for (int c = 3; c >= 0; c--) {
            int k = i + c * Mesh.Layer.V;
            v.addVertex(m, d[k], d[k + 1], d[k + 2]).setColor(d[k + 5], d[k + 6], d[k + 7], d[k + 8]).setUv(d[k + 3], d[k + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
        }
    }

    private static void quad(VertexConsumer v, PoseStack.Pose m, float[] d, int i, int block, int sky, float up) {
        for (int c = 0; c < 4; c++, i += Mesh.Layer.V)
            v.addVertex(m, d[i], d[i + 1], d[i + 2]).setColor(d[i + 5], d[i + 6], d[i + 7], d[i + 8]).setUv(d[i + 3], d[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(Math.max(block, (int) (d[i + 9] * 16)) | sky << 16).setNormal(0, up, 0);
    }

    /** The picture of an item out of the atlas, for the glowing cast in the mold. */
    static Mesh.Pic pic(ItemStack s) {
        return PICS.computeIfAbsent(s.getItem(), k -> {
            var sprite = Minecraft.getInstance().getItemRenderer().getModel(s, null, null, 0).getParticleIcon(net.neoforged.neoforge.client.model.data.ModelData.EMPTY);
            int w = sprite.contents().width(), h = sprite.contents().height();
            int[] a = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = sprite.getPixelRGBA(0, x, y);   // stored the other way round
                a[y * w + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
            }
            return new Mesh.Pic(w, h, a);
        });
    }

    // ------------------------------------------------------------------ what is still missing

    /** The floor whose missing blocks are shown: after a click on the Core, or with a block of the next floor in the hand. */
    private static int ghost(FoundryBE be, Minecraft mc, long game) {
        if (mc.player == null || be.getBlockPos().distToCenterSqr(mc.player.position()) > 32 * 32) return 0;
        ItemStack h = mc.player.getMainHandItem();
        if (be.floors == 0) return game < be.hintUntil || h.is(Foundry.CASING.get().asItem()) || h.is(Foundry.GLASS.get().asItem()) || h.is(Foundry.TABLE.get().asItem()) ? 1 : 0;
        boolean two = h.is(Foundry.TITANIUM.get().asItem()) || h.is(Foundry.ARC.get().asItem()) || h.is(Foundry.GLASS.get().asItem());
        boolean three = h.is(Foundry.VOID.get().asItem()) || h.is(Foundry.CLAW.get().asItem()) || h.is(Foundry.RIFT.get().asItem());
        return be.floors == 1 && two ? 2 : be.floors == 2 && three ? 3 : 0;
    }

    private static final Map<Block, int[]> TINT = new HashMap<>();

    private static void ghosts(FoundryBE be, int floor, PoseStack pose, MultiBufferSource buffers, float beat) {
        if (TINT.isEmpty()) {
            TINT.put(Foundry.CASING.get(), new int[] { 255, 176, 80 });
            TINT.put(Foundry.GLASS.get(), new int[] { 150, 220, 255 });
            TINT.put(Foundry.TABLE.get(), new int[] { 255, 120, 60 });
            TINT.put(Foundry.TITANIUM.get(), new int[] { 110, 170, 230 });
            TINT.put(Foundry.ARC.get(), new int[] { 120, 255, 230 });
        }
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        var m = pose.last();
        float a = 0.20f + 0.08f * (float) Math.sin(beat * Math.PI * 2);
        for (var s : Foundry.spots(floor)) {
            var st = be.getLevel().getBlockState(s.in(be.getBlockPos(), be.front()));
            if (st.is(s.block()) || !st.canBeReplaced() && floor > 1) continue;
            int[] c = st.canBeReplaced() ? TINT.getOrDefault(s.block(), new int[] { 176, 110, 255 }) : new int[] { 255, 40, 40 };
            float x = s.x(), y = s.y(), z = s.z(), r = 0.36f, h = s.table() >= 0 ? 0.5f : 0.86f;
            float[][] p = { { x - r, y + .14f, z - r }, { x + r, y + .14f, z - r }, { x + r, y + .14f, z + r }, { x - r, y + .14f, z + r }, { x - r, y + h, z - r }, { x + r, y + h, z - r }, { x + r, y + h, z + r }, { x - r, y + h, z + r } };
            for (int[] f : new int[][] { { 0, 1, 2, 3 }, { 7, 6, 5, 4 }, { 4, 5, 1, 0 }, { 6, 7, 3, 2 }, { 7, 4, 0, 3 }, { 5, 6, 2, 1 } })
                for (int k : f) v.addVertex(m, p[k][0], p[k][1], p[k][2]).setColor(c[0] / 255f, c[1] / 255f, c[2] / 255f, a);
        }
    }

    /** One frame around the whole machine instead of one around a single invisible block. */
    @SubscribeEvent
    public static void outline(RenderHighlightEvent.Block e) {
        var l = Minecraft.getInstance().level;
        FoundryBE be = l == null ? null : Foundry.at(l, e.getTarget().getBlockPos());
        if (be == null || be.floors <= 0) return;
        e.setCanceled(true);
        Vec3 c = e.getCamera().getPosition();
        VertexConsumer v = e.getMultiBufferSource().getBuffer(RenderType.lines());
        LevelRenderer.renderLineBox(e.getPoseStack(), v, new AABB(be.point(-2.5, 0, -2.5), be.point(2.5, Foundry.TOP[be.floors], 2.5)).move(c.scale(-1)), 0, 0, 0, 0.5f);
        LevelRenderer.renderLineBox(e.getPoseStack(), v, new AABB(be.point(-2.5, 0, 2.5), be.point(2.5, 0.86, 4.5)).move(c.scale(-1)), 0, 0, 0, 0.5f);
    }

    @Override
    public boolean shouldRenderOffScreen(FoundryBE be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public AABB getRenderBoundingBox(FoundryBE be) {
        return new AABB(be.getBlockPos()).inflate(7, 0, 7).expandTowards(0, 17, 0);
    }
}
