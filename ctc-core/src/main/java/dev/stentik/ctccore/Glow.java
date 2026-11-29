package dev.stentik.ctccore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Players who carry glowing gear light up the world around them: titanium, tungsten and Voidsteel armor (more pieces,
 * more light), those tools and weapons while held, and anything with an Ember Chip (held, or in worn armor).
 * Done with an invisible light block that follows the player's head, so it works without a dynamic-lights mod.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Glow {
    private Glow() {
    }

    private record Placed(ServerLevel level, BlockPos pos) {
    }

    private static final Map<UUID, Placed> LIT = new HashMap<>();

    static boolean glowingMetal(ItemStack s) {
        if (s.isEmpty()) return false;
        var id = BuiltInRegistries.ITEM.getKey(s.getItem());
        String path = id.getPath();
        return (id.getNamespace().equals("ctccore") || id.getNamespace().equals("ctc"))
                && (path.startsWith("titanium_") || path.startsWith("tungsten_") || path.startsWith("voidsteel_") || path.contains("voidsteel"))
                && !path.contains("ingot") && !path.contains("amplifier") && !path.contains("nugget") && !path.contains("unfinished");
    }

    static int level(ServerPlayer p) {
        int light = 0, pieces = 0;
        for (EquipmentSlot slot : Chips.ARMOR) {
            ItemStack s = p.getItemBySlot(slot);
            if (glowingMetal(s)) pieces++;
            if (ChipType.has(s, ChipType.EMBER)) light = Math.max(light, 11);
        }
        if (pieces > 0) light = Math.max(light, 7 + 2 * pieces);            // 9 / 11 / 13 / 15
        for (ItemStack s : new ItemStack[] { p.getMainHandItem(), p.getOffhandItem() }) {
            if (glowingMetal(s)) light = Math.max(light, 12);
            if (ChipType.has(s, ChipType.EMBER)) light = Math.max(light, 14);
        }
        return Math.min(15, light);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 3 != 0) return;
        int light = p.isSpectator() || !p.isAlive() ? 0 : level(p);
        Placed old = LIT.get(p.getUUID());
        BlockPos at = BlockPos.containing(p.getX(), p.getEyeY(), p.getZ());
        ServerLevel level = p.serverLevel();
        if (light > 0 && old != null && old.level == level && old.pos.equals(at)) {
            BlockState s = level.getBlockState(at);
            if (s.is(Blocks.LIGHT) && s.getValue(LightBlock.LEVEL) != light) level.setBlock(at, s.setValue(LightBlock.LEVEL, light), 2);
            return;
        }
        clear(p);
        if (light <= 0) return;
        BlockState here = level.getBlockState(at);
        boolean water = here.is(Blocks.WATER) && here.getFluidState().isSource();
        if (!here.isAir() && !water) return;
        level.setBlock(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light)
                .setValue(BlockStateProperties.WATERLOGGED, water), 2);
        LIT.put(p.getUUID(), new Placed(level, at.immutable()));
    }

    static void clear(ServerPlayer p) {
        Placed old = LIT.remove(p.getUUID());
        if (old == null) return;
        BlockState s = old.level.getBlockState(old.pos);
        if (s.is(Blocks.LIGHT)) old.level.setBlock(old.pos, s.getValue(BlockStateProperties.WATERLOGGED)
                ? Fluids.WATER.defaultFluidState().createLegacyBlock() : Blocks.AIR.defaultBlockState(), 2);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) clear(p);
    }
}
