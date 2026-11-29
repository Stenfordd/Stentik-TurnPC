package dev.stentik.ctccore;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ItemFinderClient {
    public static final KeyMapping KEY = new KeyMapping("key.ctccore.find_item", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.ctccore");
    /** JEI fills this in (the ingredient under the mouse), see CtcJeiPlugin. */
    public static java.util.function.Supplier<ItemStack> jeiHovered = () -> ItemStack.EMPTY;
    private static List<BlockPos> shown = List.of();
    private static long until;

    private ItemFinderClient() {
    }

    static void show(List<BlockPos> where, int total) {
        shown = where;
        until = System.currentTimeMillis() + 10000;
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null) return;
        if (where.isEmpty()) {
            p.displayClientMessage(Component.literal("Not in any storage within " + ItemFinder.RADIUS + " blocks."), true);
            return;
        }
        BlockPos first = where.stream().min(java.util.Comparator.comparingDouble(b -> b.distSqr(p.blockPosition()))).get();
        String name = "storage";
        if (mc.level != null) {
            var be = mc.level.getBlockEntity(first);
            name = be instanceof net.minecraft.world.MenuProvider mp ? mp.getDisplayName().getString()
                    : mc.level.getBlockState(first).getBlock().getName().getString();
            name = name.replaceAll("%(\\d+\\$)?s", "").trim();   // Sophisticated names carry wood/tier placeholders
            if (name.isEmpty()) name = "storage";
        }
        String at = name + " at " + first.getX() + " " + first.getY() + " " + first.getZ();
        p.displayClientMessage(Component.literal(where.size() == 1 ? "Found " + total + " in " + at + " (highlighted)."
                : "Found " + total + " in " + where.size() + " storages (highlighted), nearest: " + at + "."), true);
    }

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

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        @SubscribeEvent
        public static void keys(RegisterKeyMappingsEvent event) {
            event.register(KEY);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Events {
        @SubscribeEvent
        public static void key(ScreenEvent.KeyPressed.Pre event) {
            if (!KEY.matches(event.getKeyCode(), event.getScanCode())) return;
            ItemStack item = ItemStack.EMPTY;
            if (event.getScreen() instanceof AbstractContainerScreen<?> s && s.getSlotUnderMouse() != null) item = s.getSlotUnderMouse().getItem();
            if (item.isEmpty()) item = jeiHovered.get();
            if (item.isEmpty()) return;
            PacketDistributor.sendToServer(new ItemFinder.Find(item.copyWithCount(1)));
            event.setCanceled(true);
        }

        @SubscribeEvent
        public static void render(RenderLevelStageEvent event) {
            // AFTER_PARTICLES runs inside the level render, where the camera rotation is already applied
            // (AFTER_LEVEL comes after it has been popped, which drew the boxes in the wrong place)
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || shown.isEmpty()) return;
            if (System.currentTimeMillis() > until) { shown = List.of(); return; }
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = event.getCamera().getPosition();
            PoseStack pose = event.getPoseStack();
            var buffers = mc.renderBuffers().bufferSource();
            var lines = buffers.getBuffer(XRayLines.TYPE);
            float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 150.0);
            for (BlockPos pos : shown) {
                var state = mc.level.getBlockState(pos);
                String path = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                boolean moving = path.matches(".*(hopper|chute|belt|funnel|tunnel|depot|conveyor|pipe|deployer|basin).*");
                float r = moving ? 0.35f : 1f, g = moving ? 0.75f : 0.85f, b = moving ? 1f : 0.2f;
                // the block's own shape, so a belt shows as a belt and a hopper as a hopper
                var shape = state.getShape(mc.level, pos);
                java.util.List<AABB> boxes = shape.isEmpty() ? java.util.List.of(new AABB(0, 0, 0, 1, 1, 1)) : shape.toAabbs();
                for (AABB box : boxes)
                    LevelRenderer.renderLineBox(pose, lines, box.move(pos).inflate(0.02).move(-cam.x, -cam.y, -cam.z), r, g, b, pulse);
            }
            buffers.endBatch(XRayLines.TYPE);
        }
    }
}
