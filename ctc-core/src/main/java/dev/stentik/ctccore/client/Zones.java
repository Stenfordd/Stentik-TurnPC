package dev.stentik.ctccore.client;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Coloured zones in the world, only on this client: what to dig out (its blocks light up), what to leave alone (red) and
 * marked places. Made in {@link ZoneScreen} or pasted as text, one line each: dig|Name|ffaa33|x y z|x y z
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class Zones {
    static final int[] COLORS = { 0xFFAA33, 0x4FC3F7, 0x7ED957, 0xC77DFF, 0xFFE14D, 0xFF7AB8, 0x40E0C0, 0xFFFFFF };
    static final int RED = 0xFF4038;
    private static final int NEAR = 20;
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("ctccore-zones.json");
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    enum Kind {
        DIG, KEEP, MARK;

        Kind next() {
            return values()[(ordinal() + 1) % 3];
        }
    }

    static final class Zone {
        Kind kind = Kind.DIG;
        String name = "Zone", dim = "minecraft:overworld";
        int color = COLORS[0];
        int[] a = new int[3], b = new int[3];
        boolean on = true;

        int min(int i) {
            return Math.min(a[i], b[i]);
        }

        int max(int i) {
            return Math.max(a[i], b[i]);
        }

        int size(int i) {
            return max(i) - min(i) + 1;
        }

        long volume() {
            return (long) size(0) * size(1) * size(2);
        }

        boolean has(int x, int y, int z) {
            return x >= min(0) && x <= max(0) && y >= min(1) && y <= max(1) && z >= min(2) && z <= max(2);
        }

        int rgb() {
            return kind == Kind.KEEP ? RED : color;
        }

        String line() {
            return kind.name().toLowerCase(java.util.Locale.ROOT) + "|" + name.replace('|', ' ') + "|" + String.format("%06x", color & 0xFFFFFF)
                    + "|" + a[0] + " " + a[1] + " " + a[2] + "|" + b[0] + " " + b[1] + " " + b[2];
        }
    }

    private record Face(int x, int y, int z, Direction side, int rgb) {
    }

    private static Map<String, List<Zone>> all;
    private static List<Face> faces = List.of();
    private static int ticks;

    private Zones() {
    }

    // ------------------------------------------------------------------ keeping them

    /** The zones of this world or server. */
    static List<Zone> here() {
        if (all == null) {
            all = new TreeMap<>();
            try {
                Map<String, List<Zone>> m = Files.exists(FILE) ? GSON.fromJson(Files.readString(FILE), new TypeToken<TreeMap<String, List<Zone>>>() {
                }.getType()) : null;
                if (m != null) m.forEach((k, v) -> {
                    v.removeIf(z -> z == null || z.kind == null || z.name == null || z.dim == null || z.a == null || z.b == null || z.a.length != 3 || z.b.length != 3);
                    all.put(k, new ArrayList<>(v));
                });
            } catch (Exception e) {
                LOG.warn("Zones could not be read: {}", e.toString());
            }
        }
        var mc = Minecraft.getInstance();
        String key = mc.getSingleplayerServer() != null ? "world " + mc.getSingleplayerServer().getWorldData().getLevelName()
                : mc.getCurrentServer() != null ? "server " + mc.getCurrentServer().name : "other";
        return all.computeIfAbsent(key, k -> new ArrayList<>());
    }

    static void save() {
        ticks = 0;
        try {
            Files.writeString(FILE, GSON.toJson(all));
        } catch (Exception e) {
            LOG.warn("Zones could not be saved: {}", e.toString());
        }
    }

    static String dim() {
        var l = Minecraft.getInstance().level;
        return l == null ? "minecraft:overworld" : l.dimension().location().toString();
    }

    /** Reads pasted lines; what is no zone is skipped. A zone of the same name takes the place of the old one. Returns how many came in. */
    static int read(String text) {
        List<Zone> zones = here();
        int n = 0;
        for (String raw : text.split("\\R")) {
            Zone z = parse(raw.trim());
            if (z == null) continue;
            zones.removeIf(o -> o.name.equals(z.name) && o.dim.equals(z.dim));
            zones.add(z);
            n++;
        }
        if (n > 0) save();
        return n;
    }

    static Zone parse(String line) {
        String[] p = line.split("\\|");
        if (p.length < 4) return null;
        try {
            Zone z = new Zone();
            z.kind = Kind.valueOf(p[0].trim().toUpperCase(java.util.Locale.ROOT));
            z.name = p[1].trim().isEmpty() ? "Zone" : p[1].trim().substring(0, Math.min(32, p[1].trim().length()));
            z.color = Integer.parseInt(p[2].trim().replace("#", ""), 16) & 0xFFFFFF;
            z.dim = dim();
            String[] a = p[3].trim().split("\\s+"), b = (p.length > 4 ? p[4] : p[3]).trim().split("\\s+");
            for (int i = 0; i < 3; i++) {
                z.a[i] = Integer.parseInt(a[i]);
                z.b[i] = Integer.parseInt(b[i]);
            }
            return z;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Blocks of a zone that are still there, -1 when it is too big or not loaded. */
    static int left(Zone z) {
        var l = Minecraft.getInstance().level;
        if (l == null || !z.dim.equals(dim()) || z.volume() > 200_000) return -1;
        List<Zone> keep = here().stream().filter(k -> k.on && k.kind == Kind.KEEP && k.dim.equals(z.dim)).toList();
        int n = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = z.min(0); x <= z.max(0); x++) for (int c = z.min(2); c <= z.max(2); c++) {
            if (!l.hasChunk(x >> 4, c >> 4)) return -1;
            for (int y = z.min(1); y <= z.max(1); y++) if (solid(l.getBlockState(p.set(x, y, c))) && !in(keep, x, y, c)) n++;
        }
        return n;
    }

    private static boolean in(List<Zone> zones, int x, int y, int z) {
        for (Zone k : zones) if (k.has(x, y, z)) return true;
        return false;
    }

    private static boolean solid(BlockState s) {
        return !s.isAir() && !(s.getBlock() instanceof LiquidBlock);
    }

    // ------------------------------------------------------------------ showing them

    @SubscribeEvent
    public static void command(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("zones").executes(c -> {
            Minecraft.getInstance().tell(ZoneScreen::open);
            return 1;
        }));
    }

    /** Which faces near the player light up: the open sides of the blocks still in a zone. */
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            faces = List.of();
            return;
        }
        if (ticks++ % 8 != 0) return;
        List<Zone> shown = here().stream().filter(z -> z.on && z.kind != Kind.MARK && z.dim.equals(dim())).toList();
        if (shown.isEmpty()) {
            faces = List.of();
            return;
        }
        List<Zone> keep = shown.stream().filter(z -> z.kind == Kind.KEEP).toList();
        List<Face> out = new ArrayList<>();
        BlockPos me = mc.player.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), q = new BlockPos.MutableBlockPos();
        int[] c = { me.getX(), me.getY(), me.getZ() };
        for (Zone z : shown) {
            int[] lo = new int[3], hi = new int[3];
            for (int i = 0; i < 3; i++) {
                lo[i] = Math.max(z.min(i), c[i] - NEAR);
                hi[i] = Math.min(z.max(i), c[i] + NEAR);
            }
            for (int x = lo[0]; x <= hi[0]; x++) for (int y = lo[1]; y <= hi[1]; y++) for (int w = lo[2]; w <= hi[2]; w++) {
                if (!solid(mc.level.getBlockState(p.set(x, y, w))) || z.kind == Kind.DIG && in(keep, x, y, w)) continue;
                for (Direction d : Direction.values())
                    if (!mc.level.getBlockState(q.setWithOffset(p, d)).isSolidRender(mc.level, q)) out.add(new Face(x, y, w, d, z.rgb()));
                if (out.size() > 12_000) break;
            }
        }
        faces = out;
    }

    private static final class Fill extends RenderType {
        static final RenderType TYPE = create("ctccore_zone", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 65536, false, true,
                CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL)
                        .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Fill(String n, VertexFormat f, VertexFormat.Mode m, int b, boolean c, boolean d, Runnable a, Runnable e) {
            super(n, f, m, b, c, d, a, e);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        List<Zone> zones = here();
        if (zones.isEmpty()) return;
        String dim = dim();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        Matrix4f m = pose.last().pose();
        var buf = mc.renderBuffers().bufferSource();

        if (!faces.isEmpty()) {
            VertexConsumer v = buf.getBuffer(Fill.TYPE);
            float pulse = 0.30f + 0.06f * (float) Math.sin(System.currentTimeMillis() / 400.0);
            for (Face f : faces) face(v, m, f.x - cam.x, f.y - cam.y, f.z - cam.z, 1, 1, 1, f.side, f.rgb, pulse, 0.004);
            buf.endBatch(Fill.TYPE);
        }
        for (Zone z : zones) {
            if (!z.on || !z.dim.equals(dim)) continue;
            double x0 = z.min(0) - cam.x, y0 = z.min(1) - cam.y, z0 = z.min(2) - cam.z, x1 = z.max(0) + 1 - cam.x, y1 = z.max(1) + 1 - cam.y, z1 = z.max(2) + 1 - cam.z;
            double far = new Vec3(Math.max(Math.max(x0, -x1), 0), Math.max(Math.max(y0, -y1), 0), Math.max(Math.max(z0, -z1), 0)).length();
            if (far > 160) continue;
            VertexConsumer v = buf.getBuffer(GuideLines.Ribbon.TYPE);
            double[] xs = { x0, x1 }, ys = { y0, y1 }, zs = { z0, z1 };
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                GuideLines.ribbon(v, m, new Vec3(x0, ys[i], zs[j]), new Vec3(x1, ys[i], zs[j]), 0.05f, z.rgb(), 0.85f);
                GuideLines.ribbon(v, m, new Vec3(xs[i], y0, zs[j]), new Vec3(xs[i], y1, zs[j]), 0.05f, z.rgb(), 0.85f);
                GuideLines.ribbon(v, m, new Vec3(xs[i], ys[j], z0), new Vec3(xs[i], ys[j], z1), 0.05f, z.rgb(), 0.85f);
            }
            if (z.kind == Kind.MARK) for (Direction d : Direction.values())
                face(v, m, x0, y0, z0, x1 - x0, y1 - y0, z1 - z0, d, z.rgb(), 0.14f, 0);
            buf.endBatch(GuideLines.Ribbon.TYPE);
            if (far > 0.5 && far < (z.kind == Kind.MARK ? 40 : 90))
                label(pose, buf, mc.font, z.name, (x0 + x1) / 2, z.kind == Kind.MARK ? y1 + 0.45 : (y0 + y1) / 2, (z0 + z1) / 2, z.rgb(), e);
        }
        buf.endBatch();
    }

    private static void label(PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buf, Font font, String s, double x, double y, double z, int rgb, RenderLevelStageEvent e) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(e.getCamera().rotation());
        float k = 0.022f * (float) Math.max(1, Math.sqrt(x * x + y * y + z * z) / 9);
        pose.scale(k, -k, k);
        var at = pose.last().pose();
        font.drawInBatch(s, -font.width(s) / 2f, 0, 0x01000000 | rgb, false, at, buf, Font.DisplayMode.SEE_THROUGH, 0x90101014, LightTexture.FULL_BRIGHT);
        if (buf instanceof net.minecraft.client.renderer.MultiBufferSource.BufferSource b) b.endBatch();   // the box first, then the letters over it
        font.drawInBatch(s, -font.width(s) / 2f, 0, 0xFF000000 | rgb, false, at, buf, Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static void face(VertexConsumer v, Matrix4f m, double x, double y, double z, double w, double h, double l, Direction d, int rgb, float alpha, double out) {
        double x0 = x - out, y0 = y - out, z0 = z - out, x1 = x + w + out, y1 = y + h + out, z1 = z + l + out;
        double[][] q = switch (d) {
            case DOWN -> new double[][] { { x0, y0, z0 }, { x1, y0, z0 }, { x1, y0, z1 }, { x0, y0, z1 } };
            case UP -> new double[][] { { x0, y1, z0 }, { x0, y1, z1 }, { x1, y1, z1 }, { x1, y1, z0 } };
            case NORTH -> new double[][] { { x0, y0, z0 }, { x0, y1, z0 }, { x1, y1, z0 }, { x1, y0, z0 } };
            case SOUTH -> new double[][] { { x0, y0, z1 }, { x1, y0, z1 }, { x1, y1, z1 }, { x0, y1, z1 } };
            case WEST -> new double[][] { { x0, y0, z0 }, { x0, y0, z1 }, { x0, y1, z1 }, { x0, y1, z0 } };
            case EAST -> new double[][] { { x1, y0, z0 }, { x1, y1, z0 }, { x1, y1, z1 }, { x1, y0, z1 } };
        };
        for (double[] p : q) v.addVertex(m, (float) p[0], (float) p[1], (float) p[2]).setColor(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (alpha * 255));
    }
}
