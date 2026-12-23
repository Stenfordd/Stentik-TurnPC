package dev.stentik.ctccore;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 2.8: the machines built on Create classes (Seismic Drill, Gate Winch). Only loaded when Create is there. */
public final class CreateMachines {
    public static final DeferredBlock<SeismicDrill> DRILL = CtcCore.BLOCKS.register("seismic_drill",
            () -> new SeismicDrill(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 1200.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    /** 3.2: the Astral Key while Deployers set its parts; every part shows on the item ("ctccore:parts"). */
    public static final DeferredItem<net.minecraft.world.item.Item> INCOMPLETE_KEY = CtcCore.ITEMS.register("incomplete_astral_key",
            () -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(new net.minecraft.world.item.Item.Properties()));

    public static float keyParts(net.minecraft.world.item.ItemStack stack) {
        var s = stack.get(com.simibubi.create.AllDataComponents.SEQUENCED_ASSEMBLY);
        return s == null ? 0 : s.step() / 10f;
    }

    public static final DeferredItem<BlockItem> DRILL_ITEM = CtcCore.ITEMS.register("seismic_drill",
            () -> new BlockItem(DRILL.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.literal("Place on an Anomaly Core. Fuel: coal, coal blocks or diesel; Blaze Cake = overcharged run").withStyle(ChatFormatting.GRAY));
                    lines.add(Component.literal("Right-click to start, defend it for 6 waves. Side shafts give rotation while it runs").withStyle(ChatFormatting.GRAY));
                }
            });
    public static final Supplier<BlockEntityType<SeismicDrill.DrillBE>> DRILL_BE = CtcCore.BLOCK_ENTITIES.register("seismic_drill",
            () -> BlockEntityType.Builder.of((pos, state) -> new SeismicDrill.DrillBE(CreateMachines.DRILL_BE.get(), pos, state), DRILL.get()).build(null));
    public static final DeferredBlock<GateWinch> WINCH = CtcCore.BLOCKS.register("gate_winch",
            () -> new GateWinch(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.NETHERITE_BLOCK).noOcclusion()));
    public static final Supplier<net.minecraft.world.level.block.entity.BlockEntityType<GateWinch.WinchBE>> WINCH_BE = CtcCore.BLOCK_ENTITIES.register("gate_winch",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of((pos, state) -> new GateWinch.WinchBE(CreateMachines.WINCH_BE.get(), pos, state), WINCH.get()).build(null));

    private CreateMachines() {
    }

    static void init() {
        Materials.ALL.add(DRILL_ITEM);
    }

    /** Create: the drill gives 64 SU per RPM at 32 RPM while running. Called from common setup. */
    static void stress() {
        com.simibubi.create.api.stress.BlockStressValues.CAPACITIES.register(DRILL.get(), () -> SeismicDrill.CAPACITY);
        com.simibubi.create.api.stress.BlockStressValues.RPM.register(DRILL.get(),
                new com.simibubi.create.api.stress.BlockStressValues.GeneratedRpm(SeismicDrill.RPM, false));
    }


    static void placeWinch(ServerLevel level, BlockPos p, int gate) {
        level.setBlock(p, WINCH.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(p) instanceof GateWinch.WinchBE be) be.gate = gate;
    }

    /** A Create machine block entity that is turning. */
    static boolean turning(net.minecraft.world.level.block.entity.BlockEntity be) {
        return be instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k && k.getSpeed() != 0;
    }

    /** /ctctest wave: the nearest running drill within 64 blocks sends its next wave now. */
    static boolean skipWave(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-64, -16, -64), at.offset(64, 16, 64))) {
            if (!(level.getBlockEntity(p) instanceof SeismicDrill.DrillBE be) || be.state != SeismicDrill.RUNNING) continue;
            if (be.wave < SeismicDrill.WAVES) be.t = be.wave * SeismicDrill.WAVE_TICKS + 39;
            return true;
        }
        return false;
    }

    static boolean isWinch(BlockState s) {
        return s.is(WINCH.get());
    }
}
