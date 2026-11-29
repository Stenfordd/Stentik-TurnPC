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

    /** Client-only glowing markers: an invisible glowing Shulker is a 1x1 block whose outline shows through walls (also with shaders). */
    private static final List<net.minecraft.world.entity.Entity> markers = new java.util.ArrayList<>();
    private static int nextId = -424200;

    static void show(List<BlockPos> where, int total) {
        clear();
        shown = where;
        until = System.currentTimeMillis() + 10000;
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (mc.level != null) {
            for (BlockPos pos : where) {
                var m = new net.minecraft.world.entity.monster.Shulker(net.minecraft.world.entity.EntityType.SHULKER, mc.level) {
                    @Override
                    public boolean isPickable() {
                        return false;   // clicks go to the chest behind it
                    }

                    @Override
                    public boolean canBeCollidedWith() {
                        return false;
                    }
                };
                m.setId(nextId--);
                m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                m.setInvisible(true);
                m.setGlowingTag(true);
                m.setSilent(true);
                m.setNoAi(true);
                mc.level.addEntity(m);
                markers.add(m);
            }
        }
        if (p == null) return;
        if (where.isEmpty()) {
            p.displayClientMessage(Component.literal("Not in any storage within " + ItemFinder.RADIUS + " blocks."), true);
            return;
        }
        BlockPos first = where.stream().min(java.util.Comparator.comparingDouble(b -> b.distSqr(p.blockPosition()))).get();
        String name = mc.level == null ? "storage" : mc.level.getBlockState(first).getBlock().getName().getString();
        String at = name + " at " + first.getX() + " " + first.getY() + " " + first.getZ();
        p.displayClientMessage(Component.literal(where.size() == 1 ? "Found " + total + " in " + at + " (glowing)."
                : "Found " + total + " in " + where.size() + " storages (glowing), nearest: " + at + "."), true);
    }

    private static void clear() {
        Minecraft mc = Minecraft.getInstance();
        for (var m : markers) {
            if (mc.level != null) mc.level.removeEntity(m.getId(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
        markers.clear();
        shown = List.of();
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
        public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            if (!markers.isEmpty() && System.currentTimeMillis() > until) clear();
        }
    }
}
