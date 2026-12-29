package dev.stentik.ctccore.client;

import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.Armors;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Pictures only (branch metro-shots): draws ConceptScene in the game and films it picture by picture. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ConceptView {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("ctccore/clienttest");
    private static final Map<String, ConceptScene.Pic> PICS = new HashMap<>();
    private static final boolean[] BUILT = new boolean[4];
    private static final double[][] MAN = { { -4.1, 3.9, -125 }, { 5.7, 1.6, 90 }, { 3.75, 2.7, 125 }, { 5.7, 1.6, 90 } };   // someone next to it, for the size
    private static volatile int scene = -1;
    private static double time;
    private static double[] still;
    private static ConceptScene model;
    private static RemotePlayer man;
    private static int manScene = -1;
    private static String film;
    private static volatile boolean rolling;
    private static int frame;
    private static Process enc;
    private static OutputStream pipe;

    private ConceptView() {
    }

    static BlockPos at(int s) {
        return new BlockPos(6000, -60, s * 300);
    }

    static void still(ServerPlayer p, double[] c) {
        go(p, (int) c[0]);
        still = new double[] { c[2], c[3], c[4], c[5], c[6], c[7] };
        time = c[1];
        film = null;
    }

    static void film(ServerPlayer p, int s, String name) {
        go(p, s);
        still = null;
        time = 0;
        film = name;
    }

    static boolean filming() {
        return rolling;
    }

    static void roll() {
        if (film == null) return;
        frame = 0;
        rolling = true;
    }

    private static void go(ServerPlayer p, int s) {
        p.setGameMode(GameType.SPECTATOR);
        p.serverLevel().setDayTime(12400);
        p.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, p.server);
        BlockPos o = at(s);
        p.teleportTo(p.serverLevel(), o.getX() + 8, o.getY() + 5, o.getZ() + 10, 140, 10);
        if (!BUILT[s]) hall(p.serverLevel(), o, s == 0 ? 18 : 12);
        BUILT[s] = true;
        scene = s;
    }

    private static BlockState block(String id, Block or) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        return (b == Blocks.AIR ? or : b).defaultBlockState();
    }

    /** A plain factory hall around it. */
    private static void hall(ServerLevel l, BlockPos o, int high) {
        int R = high > 14 ? 20 : 16;
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), post = Blocks.POLISHED_DEEPSLATE.defaultBlockState(), iron = block("create:industrial_iron_block", Blocks.POLISHED_BLACKSTONE), glass = Blocks.LIGHT_GRAY_STAINED_GLASS.defaultBlockState();
        BlockState tile = Blocks.POLISHED_TUFF.defaultBlockState(), line = Blocks.TUFF_BRICKS.defaultBlockState(), roof = Blocks.DEEPSLATE_TILES.defaultBlockState(), light = Blocks.LIGHT.defaultBlockState();
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
            boolean edge = Math.max(Math.abs(x), Math.abs(z)) == R;
            l.setBlock(o.offset(x, -1, z), Math.floorMod(x + 3, 6) == 0 || Math.floorMod(z + 3, 6) == 0 ? line : tile, 2);
            l.setBlock(o.offset(x, high, z), Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0 ? iron : roof, 2);
            for (int y = 0; y < high; y++) {
                BlockPos b = o.offset(x, y, z);
                if (edge) {
                    int k = Math.abs(x) == R ? z : x, q = Math.floorMod(k, 8);
                    boolean pillar = q == 0 || q == 1 || q == 7;
                    l.setBlock(b, pillar ? q == 0 ? iron : post : y >= 3 && y < high - 2 ? glass : y == 2 || y == high - 2 ? iron : wall, 2);
                } else if (!l.getBlockState(b).isAir()) l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        for (int x = -12; x <= 12; x += 6) for (int z = -12; z <= 12; z += 6) for (int y = 2; y < high; y += 5) l.setBlock(o.offset(x, y, z), light.setValue(LightBlock.LEVEL, 13), 2);
        // lamps on chains and a few things a factory has
        for (int x = -8; x <= 8; x += 16) for (int z = -8; z <= 8; z += 8) {
            for (int y = high - 1; y > high - 4; y--) l.setBlock(o.offset(x, y, z), Blocks.CHAIN.defaultBlockState(), 2);
            l.setBlock(o.offset(x, high - 4, z), Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 2);
        }
        BlockState vault = block("create:andesite_casing", Blocks.IRON_BLOCK), brass = block("create:brass_casing", Blocks.GOLD_BLOCK), copper = block("create:copper_casing", Blocks.COPPER_BLOCK), crate = Blocks.BARREL.defaultBlockState();
        int[][] pile = { { -14, 0, -13 }, { -13, 0, -14 }, { -14, 1, -14 }, { -14, 0, -14 }, { 13, 0, -14 }, { 14, 0, -14 }, { 14, 0, -13 }, { 14, 1, -14 }, { 12, 0, -14 }, { -14, 0, -4 }, { -14, 0, -5 }, { 14, 0, 4 } };
        for (int i = 0; i < pile.length; i++) l.setBlock(o.offset(pile[i][0], pile[i][1], pile[i][2]), new BlockState[] { vault, copper, crate, brass }[i % 4], 2);
    }

    private static ConceptScene.Pic pic(String n) {
        return PICS.computeIfAbsent(n, k -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(CtcCore.id("textures/" + k + ".png")); NativeImage i = NativeImage.read(in)) {
                int[] a = new int[i.getWidth() * i.getHeight()];
                for (int y = 0; y < i.getHeight(); y++) for (int x = 0; x < i.getWidth(); x++) {
                    int c = i.getPixelRGBA(x, y);   // stored the other way round
                    a[y * i.getWidth() + x] = c & 0xFF00FF00 | (c & 255) << 16 | c >> 16 & 255;
                }
                return new ConceptScene.Pic(i.getWidth(), i.getHeight(), a);
            } catch (Exception e) {
                LOG.error("clienttest no picture {}", k, e);
                return new ConceptScene.Pic(1, 1, new int[] { -1 });
            }
        });
    }

    @SubscribeEvent
    public static void before(RenderFrameEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (scene < 0 || mc.player == null || mc.level == null) return;
        try {
            if (model == null) try (var in = mc.getResourceManager().open(CtcCore.id("concept/drill.txt"))) { String drill = new String(in.readAllBytes(), StandardCharsets.UTF_8); try (var two = mc.getResourceManager().open(CtcCore.id("concept/bore.txt"))) { model = new ConceptScene(ConceptView::pic, drill, new String(two.readAllBytes(), StandardCharsets.UTF_8)); } }
            if (rolling) time = frame / 30.0;
            model.still = still;
            model.build(scene, time);
            mc.options.fov().set(54);
            mc.options.fovEffectScale().set(0.0);
            mc.options.getCameraType();
            BlockPos o = at(scene);
            double dx = model.toX - model.camX, dy = model.toY - model.camY, dz = model.toZ - model.camZ;
            var p = mc.player;
            if (p.distanceToSqr(Vec3.atLowerCornerOf(o)) > 10000) return;
            float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
            p.setDeltaMovement(Vec3.ZERO);
            p.setPos(o.getX() + model.camX, o.getY() + model.camY - p.getEyeHeight(), o.getZ() + model.camZ);
            p.xo = p.xOld = p.getX(); p.yo = p.yOld = p.getY(); p.zo = p.zOld = p.getZ();
            p.setYRot(yaw); p.yRotO = yaw; p.setXRot(pitch); p.xRotO = pitch; p.yHeadRot = p.yHeadRotO = yaw; p.yBob = p.yBobO = yaw; p.xBob = p.xBobO = pitch;
            someone(mc, o);
        } catch (Exception x) {
            LOG.error("clienttest concept", x);
            scene = -1;
        }
    }

    private static void someone(Minecraft mc, BlockPos o) {
        if (man == null || manScene != scene || man.isRemoved()) {
            if (man != null) man.discard();
            man = new RemotePlayer(mc.level, new GameProfile(new UUID(7, 6), "Engineer"));
            man.setId(-4242);
            var set = Armors.SETS.get("titanium");
            for (int i = 0; set != null && i < 4; i++) man.setItemSlot(EquipmentSlot.values()[5 - i], new ItemStack(set[i].get()));
            manScene = scene;
            mc.level.addEntity(man);
        }
        double[] m = MAN[scene];
        man.setPos(o.getX() + m[0], o.getY(), o.getZ() + m[1]);
        man.xo = man.xOld = man.getX(); man.yo = man.yOld = man.getY(); man.zo = man.zOld = man.getZ();
        float y = (float) m[2];
        man.setYRot(y); man.yRotO = y; man.yBodyRot = man.yBodyRotO = y; man.yHeadRot = man.yHeadRotO = y;
        man.setCustomNameVisible(false);
        float hit = scene == 2 ? (float) Math.max(0, Math.min(1, (time - 2.5) / 0.4)) : 0;
        man.attackAnim = man.oAttackAnim = hit >= 1 ? 0 : hit;
    }

    private static final Map<String, RenderType> TYPES = new HashMap<>();

    private static RenderType type(String key) {
        return TYPES.computeIfAbsent(key, k -> {
            String n = k.substring(1);
            ResourceLocation t = CtcCore.id("textures/" + (n.contains("/") ? n : "concept/" + n) + ".png");
            return k.charAt(0) == 'o' ? RenderType.entityCutoutNoCull(t) : k.charAt(0) == 't' ? RenderType.entityTranslucentEmissive(t) : RenderType.eyes(t);
        });
    }

    private static void quad(VertexConsumer v, PoseStack.Pose m, float[] d, int i) {
        for (int c = 0; c < 4; c++, i += 9) v.addVertex(m, d[i], d[i + 1], d[i + 2]).setColor(d[i + 5], d[i + 6], d[i + 7], d[i + 8]).setUv(d[i + 3], d[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 1, 0);
    }

    private record Clear(String key, float[] d, int i, double far) {}

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent e) {
        if (scene < 0 || model == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Vec3 cam = e.getCamera().getPosition();
        BlockPos o = at(scene);
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(o.getX() - cam.x, o.getY() - cam.y, o.getZ() - cam.z);
        MultiBufferSource.BufferSource buf = Minecraft.getInstance().renderBuffers().bufferSource();
        List<Clear> clear = new ArrayList<>();
        for (var l : model.out.entrySet()) {
            float[] d = l.getValue().d;
            int n = l.getValue().n;
            if (l.getKey().charAt(0) == 'o') {
                RenderType t = type(l.getKey());
                VertexConsumer v = buf.getBuffer(t);
                for (int i = 0; i < n; i += 36) quad(v, pose.last(), d, i);
                buf.endBatch(t);
            } else if (l.getKey().charAt(0) == 't') for (int i = 0; i < n; i += 36) {
                double x = 0, y = 0, z = 0;
                for (int c = 0; c < 4; c++) { x += d[i + c * 9] / 4; y += d[i + c * 9 + 1] / 4; z += d[i + c * 9 + 2] / 4; }
                clear.add(new Clear(l.getKey(), d, i, (x - model.camX) * (x - model.camX) + (y - model.camY) * (y - model.camY) + (z - model.camZ) * (z - model.camZ)));
            }
        }
        clear.sort((a, b) -> Double.compare(b.far, a.far));
        for (int i = 0; i < clear.size(); ) {
            String k = clear.get(i).key;
            RenderType t = type(k);
            VertexConsumer v = buf.getBuffer(t);
            for (; i < clear.size() && clear.get(i).key.equals(k); i++) quad(v, pose.last(), clear.get(i).d, clear.get(i).i);
            buf.endBatch(t);
        }
        for (var l : model.out.entrySet()) if (l.getKey().charAt(0) == 'a') {
            RenderType t = type(l.getKey());
            VertexConsumer v = buf.getBuffer(t);
            for (int i = 0; i < l.getValue().n; i += 36) quad(v, pose.last(), l.getValue().d, i);
            buf.endBatch(t);
        }
        pose.popPose();
    }

    @SubscribeEvent
    public static void after(RenderFrameEvent.Post e) {
        if (!rolling) return;
        Minecraft mc = Minecraft.getInstance();
        try (NativeImage i = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w = i.getWidth(), h = i.getHeight();
            if (enc == null) {
                LOG.info("clienttest film {} {}x{}", film, w, h);
                enc = new ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgba", "-s", w + "x" + h, "-r", "30", "-i", "-",
                        "-c:v", "libx264", "-crf", "22", "-preset", "slow", "-pix_fmt", "yuv420p", "-movflags", "+faststart", "screenshots/" + film + ".mp4")
                        .directory(mc.gameDirectory).redirectErrorStream(true).redirectOutput(new java.io.File(mc.gameDirectory, "ffmpeg.log")).start();
                pipe = new java.io.BufferedOutputStream(enc.getOutputStream(), 1 << 20);
            }
            int[] a = i.getPixelsRGBA();
            ByteBuffer b = ByteBuffer.allocate(a.length * 4).order(ByteOrder.LITTLE_ENDIAN);
            b.asIntBuffer().put(a);
            pipe.write(b.array());
            if (++frame >= ConceptScene.length(scene) * 30) {
                pipe.close();
                LOG.info("clienttest film {} done {} ({})", film, frame, enc.waitFor());
                end();
            }
        } catch (Exception x) {
            LOG.error("clienttest film", x);
            end();
        }
    }

    private static void end() {
        enc = null;
        pipe = null;
        film = null;
        rolling = false;
    }
}
