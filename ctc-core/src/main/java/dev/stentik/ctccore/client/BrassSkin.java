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
 * The Sophisticated chests and backpacks have it everywhere: slots, side tabs, buttons, upgrades, the scrolled view.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class BrassSkin {
    /** Pictures only: also the plain workstations and every other mod's grey screen. */
    public static boolean everywhere;

    private static final int INK = 0x404040, GOLD = 0xFFFFD68C;
    private static final Map<ResourceLocation, ResourceLocation> DONE = new HashMap<>();   // null value = leave it alone
    private static boolean painting, all;

    private BrassSkin() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void before(ScreenEvent.Render.Pre e) {
        painting = e.getScreen() instanceof AbstractContainerScreen<?> s && SteamScreens.repaints(s);
        all = painting && !SteamScreens.sophisticated((AbstractContainerScreen<?>) e.getScreen());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(ScreenEvent.Render.Post e) {
        painting = false;
    }

    /** Dark grey writing on our dark plates would not be readable. */
    public static int ink(int color) {
        return painting && (color & 0xFFFFFF) == INK ? GOLD : color;
    }

    public static ResourceLocation swap(ResourceLocation tex) {
        if (!painting || !ours(tex)) return tex;
        if (!DONE.containsKey(tex)) DONE.put(tex, paint(tex));
        ResourceLocation r = DONE.get(tex);
        return r == null ? tex : r;
    }

    private static boolean ours(ResourceLocation t) {
        String ns = t.getNamespace(), p = t.getPath();
        if (!p.startsWith("textures/gui/")) return false;
        if (ns.startsWith("sophisticated")) return !p.endsWith("/icons.png");
        return all && !ns.equals(CtcCore.MODID) && !ns.startsWith("jei") && !ns.startsWith("create") && !ns.equals("ae2");
    }

    private static ResourceLocation paint(ResourceLocation tex) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream in = mc.getResourceManager().open(tex)) {
            NativeImage m = NativeImage.read(in);
            boolean slots = tex.getPath().endsWith("slots_background.png");
            for (int y = 0; y < m.getHeight(); y++) for (int x = 0; x < m.getWidth(); x++) m.setPixelRGBA(x, y, shade(m.getPixelRGBA(x, y), x, y, slots));
            ResourceLocation id = CtcCore.id("brass/" + tex.getNamespace() + "/" + tex.getPath());
            mc.getTextureManager().register(id, new DynamicTexture(m));
            return id;
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().warn("CtC brass screens: {} stays as it is ({})", tex, e.toString());
            return null;
        }
    }

    // grey -> our colours: outline, slot shade, lines, slot floor, plate, light edge
    private static final int[][] RAMP = { { 0, 0x0D0B0F }, { 55, 0x120F14 }, { 85, 0x5E3C16 }, { 112, 0x4A3420 }, { 139, 0x1C191F }, { 165, 0x25222A }, { 198, 0x2B2830 }, { 225, 0x8A5E26 }, { 255, 0xC98F38 } };

    /** One pixel, ABGR as NativeImage keeps it. */
    static int shade(int abgr, int x, int y, boolean slots) {
        int a = abgr >>> 24, b = abgr >> 16 & 255, g = abgr >> 8 & 255, r = abgr & 255;
        if (a == 0 || Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 14) return abgr;
        int l = (r + g + b) / 3, i = 1;
        while (i < RAMP.length - 1 && RAMP[i][0] < l) i++;
        int[] p = RAMP[i - 1], q = RAMP[i];
        float t = Math.max(0, Math.min(1, (l - p[0]) / (float) (q[0] - p[0])));
        int cr = mix(p[1] >> 16, q[1] >> 16, t), cg = mix(p[1] >> 8, q[1] >> 8, t), cb = mix(p[1], q[1], t);
        if (slots && l > 200) { cr = 0x7A; cg = 0x52; cb = 0x22; }   // a hundred slots with bright edges would glare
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
