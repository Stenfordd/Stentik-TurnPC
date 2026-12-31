package dev.stentik.ctccore.client;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 3.6.1: other mods' grey screens in our brass and dark iron. Nothing of theirs is shipped: while such a screen is drawn its
 * own grey pictures are repainted in memory (grey shades only, everything coloured stays), and their dark grey writing turns gold.
 * It takes every container screen with a plain grey plate: anvil, enchanting, brewing, villagers, Farmer's Delight, the Sophisticated
 * chests and backpacks with all their tabs. A screen that has a look of its own (Create, AE2) has no such plate and is left alone.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class BrassSkin {
    private static final int INK = 0x404040, GOLD = 0xFFFFD68C;
    private static final Map<ResourceLocation, ResourceLocation> DONE = new HashMap<>();   // null value = leave it alone
    private static boolean painting, all, plate;   // plate: a grey plate was swapped in this frame

    private BrassSkin() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(ScreenEvent.Render.Pre e) {
        painting = e.getScreen() instanceof AbstractContainerScreen<?> s && SteamScreens.repaints(s);
        plate = false;
        all = painting && !SteamScreens.sophisticated((AbstractContainerScreen<?>) e.getScreen());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(ScreenEvent.Render.Post e) {
        painting = false;
    }

    /** Dark grey writing on our dark plates would not be readable. */
    public static int ink(int color) {
        return plate && painting && (color & 0xFFFFFF) == INK ? GOLD : color;
    }

    /** The one box they fill without a picture: the search field. */
    public static int box(int color) {
        return painting && color == 0xFF777777 ? 0xFF1C191F : color;
    }

    public static ResourceLocation swap(ResourceLocation tex) {
        if (!painting || !ours(tex)) return tex;
        if (!DONE.containsKey(tex)) DONE.put(tex, paint(tex));
        ResourceLocation r = DONE.get(tex);
        if (r == null) return tex;
        plate = true;
        return r;
    }

    private static boolean ours(ResourceLocation t) {
        String ns = t.getNamespace(), p = t.getPath();
        if (!p.startsWith("textures/gui/")) return false;
        if (ns.startsWith("sophisticated")) return true;
        return all && !ns.equals(CtcCore.MODID) && !ns.startsWith("jei") && !ns.startsWith("create");   // Create has its own style
    }

    private static ResourceLocation paint(ResourceLocation tex) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(tex)) {
            NativeImage m = NativeImage.read(in);
            boolean slots = tex.getPath().endsWith("slots_background.png");
            boolean icons = tex.getPath().endsWith("icons.png");
            if (!tex.getNamespace().startsWith("sophisticated") && !plain(m)) {
                m.close();
                return null;
            }
            int[] mark = signs(m, icons);
            boolean[] edge = edges(m);
            for (int y = 0; y < m.getHeight(); y++) for (int x = 0; x < m.getWidth(); x++) {
                int k = mark[y * m.getWidth() + x], p = m.getPixelRGBA(x, y);
                if (k == 1) m.setPixelRGBA(x, y, p & 0xFF000000 | (icons ? 0x5CB8E8 : 0x3C6EA0));   // an arrow, a letter: bright enough to be seen
                else if (!icons) m.setPixelRGBA(x, y, shade(p, x, y, slots || edge[y * m.getWidth() + x]));
            }
            ResourceLocation id = CtcCore.id("brass/" + tex.getNamespace() + "/" + tex.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(m));
            return id;
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("CtC brass screens: {} stays as it is ({})", tex, e.toString());
            return null;
        }
    }

    /**
     * Signs drawn in one dark grey (arrows, plus signs, letters) would sink into the dark plate, and by colour alone they are the
     * same as a slot's floor. A sign is a patch of such grey that stands on the bare plate, or in the icon sheet on nothing at all.
     */
    private static int[] signs(NativeImage m, boolean icons) {
        int w = m.getWidth(), h = m.getHeight();
        int[] out = new int[w * h];   // 0 = not looked at, 1 = sign, 2 = anything else
        int[] stack = new int[w * h];
        for (int i0 = 0; i0 < w * h; i0++) {
            if (out[i0] != 0 || !sign(m.getPixelRGBA(i0 % w, i0 / w), icons)) continue;
            java.util.ArrayList<Integer> patch = new java.util.ArrayList<>();
            boolean ok = true;
            int n = 0;
            stack[n++] = i0;
            out[i0] = 2;
            while (n > 0) {
                int i = stack[--n];
                patch.add(i);
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                    int x = i % w + dx, y = i / w + dy;
                    if (dx == 0 && dy == 0 || x < 0 || y < 0 || x >= w || y >= h) continue;
                    int q = m.getPixelRGBA(x, y), j = y * w + x;
                    if (sign(q, icons)) {
                        if (out[j] == 0) {
                            out[j] = 2;
                            stack[n++] = j;
                        }
                    } else if (icons ? q >>> 24 != 0 : (q & 0xFFFFFF) != 0xC6C6C6) ok = false;
                }
            }
            if (ok && patch.size() < 420) for (int i : patch) out[i] = 1;
        }
        return out;
    }

    private static boolean sign(int abgr, boolean icons) {
        int b = abgr >> 16 & 255, g = abgr >> 8 & 255, r = abgr & 255, l = (r + g + b) / 3;
        if (abgr >>> 24 == 0 || Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 14) return false;
        return icons ? l < 130 : l > 120 && l < 160;
    }

    // grey -> our colours: outline, slot shade, lines, slot floor, plate, light edge
    private static final int[][] RAMP = { { 0, 0x0D0B0F }, { 55, 0x120F14 }, { 85, 0x5E3C16 }, { 112, 0x4A3420 }, { 139, 0x1C191F }, { 165, 0x25222A }, { 198, 0x2B2830 }, { 225, 0x8A5E26 }, { 255, 0xB07C30 } };

    /** The plain grey plate of the game's own screens fills a good part of the picture. */
    private static boolean plain(NativeImage m) {
        int n = 0, seen = 0;
        for (int y = 0; y < m.getHeight(); y++) for (int x = 0; x < m.getWidth(); x++) {
            int p = m.getPixelRGBA(x, y);
            if (p >>> 24 == 0) continue;
            seen++;
            if ((p & 0xFFFFFF) == 0xC6C6C6) n++;
        }
        return n * 5 > seen;
    }

    /** Light pixels that touch a slot's floor. */
    private static boolean[] edges(NativeImage m) {
        int w = m.getWidth(), h = m.getHeight();
        boolean[] out = new boolean[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if ((m.getPixelRGBA(x, y) & 255) < 225) continue;
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int i = x + dx, j = y + dy;
                if (i >= 0 && j >= 0 && i < w && j < h && sign(m.getPixelRGBA(i, j), false)) out[y * w + x] = true;
            }
        }
        return out;
    }

    /** One pixel, ABGR as NativeImage keeps it. */
    static int shade(int abgr, int x, int y, boolean slots) {
        int a = abgr >>> 24, b = abgr >> 16 & 255, g = abgr >> 8 & 255, r = abgr & 255;
        if (a == 0 || Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 14) return abgr;
        int l = (r + g + b) / 3, i = 1;
        while (i < RAMP.length - 1 && RAMP[i][0] < l) i++;
        int[] p = RAMP[i - 1], q = RAMP[i];
        float t = Math.max(0, Math.min(1, (l - p[0]) / (float) (q[0] - p[0])));
        int cr = mix(p[1] >> 16, q[1] >> 16, t), cg = mix(p[1] >> 8, q[1] >> 8, t), cb = mix(p[1], q[1], t);
        if (slots && l > 200) { cr = 0x8A; cg = 0x5E; cb = 0x26; }   // slot edges stay behind the frame
        if (l >= 190 && l < 206) {   // the plate is not one flat colour
            int n = ((x * 73 ^ y * 151) >> 3 & 3) - 1;
            cr += n; cg += n; cb += n;
        }
        return a << 24 | cb << 16 | cg << 8 | cr;
    }

    private static int mix(int a, int b, float t) {
        return Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Reload {
        private Reload() {
        }

        @SubscribeEvent
        public static void listeners(RegisterClientReloadListenersEvent e) {
            e.registerReloadListener((ResourceManagerReloadListener) (ResourceManager m) -> {
                for (ResourceLocation r : DONE.values()) if (r != null) Minecraft.getInstance().getTextureManager().release(r);
                DONE.clear();
            });
        }
    }
}
