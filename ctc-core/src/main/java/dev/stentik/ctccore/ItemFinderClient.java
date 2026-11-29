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
        var p = Minecraft.getInstance().player;
        if (p != null) p.displayClientMessage(where.isEmpty() ? Component.literal("Not in any storage within " + ItemFinder.RADIUS + " blocks.")
                : Component.literal("Found " + total + " in " + where.size() + " storage" + (where.size() == 1 ? "" : "s") + " (highlighted)."), true);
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
            if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || shown.isEmpty()) return;
            if (System.currentTimeMillis() > until) { shown = List.of(); return; }
            Minecraft mc = Minecraft.getInstance();
            Vec3 cam = event.getCamera().getPosition();
            // 1.21: the camera rotation is in the model view matrix, the event's pose stack does not have it at this stage
            PoseStack pose = new PoseStack();
            pose.mulPose(event.getModelViewMatrix());
            RenderSystem.clear(256, Minecraft.ON_OSX);   // depth: draw over everything (through walls)
            var buffers = mc.renderBuffers().bufferSource();
            var lines = buffers.getBuffer(RenderType.lines());
            float pulse = 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 150.0);
            for (BlockPos pos : shown)
                LevelRenderer.renderLineBox(pose, lines, new AABB(pos).inflate(0.02).move(-cam.x, -cam.y, -cam.z), 1f, 0.85f, 0.2f, pulse);
            buffers.endBatch(RenderType.lines());
        }
    }
}
