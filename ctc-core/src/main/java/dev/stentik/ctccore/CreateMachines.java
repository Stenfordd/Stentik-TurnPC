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

    static {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BoreSchematic::click);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BoreSchematic::forget);
    }

    // 3.3: five parts and a frame for the Tunnel Bore, each from the Mechanical Crafter; Deployers put them together
    public static final java.util.List<DeferredItem<Item>> BORE_PARTS = java.util.stream.Stream.of("cutter_head", "void_chamber", "placer_array", "plan_reader", "drive_unit", "bore_frame")
            .map(CreateMachines::part).toList();
    /** 3.5: one of them in a bore lets it dig 7 x 7, 9 x 9 or 15 x 15 and everything smaller; each one is made of the one before. */
    public static final java.util.List<DeferredItem<Item>> RINGS = java.util.stream.Stream.of("cutter_ring_7", "cutter_ring_9", "cutter_ring_15").map(CreateMachines::part).toList();
    /** 3.5: 9, 81, 729, 6 561 and 59 049 stones in one block: what the Cutter Rings are made of. 3.5.1: also out of Cobblestone (tools/blocks/compressed.py). */
    public static final java.util.List<DeferredBlock<net.minecraft.world.level.block.Block>> COMPRESSED = java.util.stream.Stream.of("deepslate", "cobblestone")
            .flatMap(kind -> java.util.stream.Stream.of("", "double_", "triple_", "quadruple_", "pentuple_").map(tier -> compressed(tier + "compressed_" + kind, kind.equals("deepslate")))).toList();

    private static DeferredBlock<net.minecraft.world.level.block.Block> compressed(String id, boolean deep) {
        var b = CtcCore.BLOCKS.registerSimpleBlock(id, net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                .mapColor(deep ? net.minecraft.world.level.material.MapColor.DEEPSLATE : net.minecraft.world.level.material.MapColor.STONE).requiresCorrectToolForDrops()
                .strength(5f, 12f).sound(deep ? net.minecraft.world.level.block.SoundType.DEEPSLATE : net.minecraft.world.level.block.SoundType.STONE));
        Materials.ALL.add(CtcCore.ITEMS.registerSimpleBlockItem(b));
        return b;
    }

    public static final DeferredItem<Item> INCOMPLETE_BORE = CtcCore.ITEMS.register("incomplete_tunnel_bore",
            () -> new com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem(new Item.Properties()));

    private static DeferredItem<Item> part(String id) {
        return CtcCore.ITEMS.register(id, () -> new Item(new Item.Properties().stacksTo(16)) {
            @Override
            public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                lines.add(Component.translatable("item.ctccore." + id + ".desc").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    // 3.3: the Tunnel Bore, its plan and its cutting head
    public static final DeferredBlock<TunnelBore> BORE = CtcCore.BLOCKS.register("tunnel_bore",
            () -> new TunnelBore(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK)));
    public static final DeferredItem<BlockItem> BORE_ITEM = CtcCore.ITEMS.register("tunnel_bore", () -> new BlockItem(BORE.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Digs a straight tunnel where its front looks and builds it: the CtC metro, a Tunnel Plan").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("or any placed schematic (sneak + right-click it with the schematic)").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Rotation from behind, storage with the material on the other sides").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("With a Mine piece it only digs and keeps everything inside").withStyle(ChatFormatting.GRAY));
        }
    });
    public static final DeferredItem<TunnelPlan> PLAN = CtcCore.ITEMS.register("tunnel_plan", () -> new TunnelPlan(new Item.Properties().stacksTo(1)));
    public static final Supplier<BlockEntityType<TunnelBore.BE>> BORE_BE = CtcCore.BLOCK_ENTITIES.register("tunnel_bore",
            () -> BlockEntityType.Builder.of((pos, state) -> new TunnelBore.BE(CreateMachines.BORE_BE.get(), pos, state), BORE.get()).build(null));
    /** 3.6: where the shaft goes into the Foundry. */
    public static final DeferredBlock<FoundryDrive> FOUNDRY_DRIVE = CtcCore.BLOCKS.register("foundry_drive",
            () -> new FoundryDrive(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final Supplier<BlockEntityType<FoundryDrive.BE>> FOUNDRY_DRIVE_BE = CtcCore.BLOCK_ENTITIES.register("foundry_drive",
            () -> BlockEntityType.Builder.of((pos, state) -> new FoundryDrive.BE(CreateMachines.FOUNDRY_DRIVE_BE.get(), pos, state), FOUNDRY_DRIVE.get()).build(null));
    /** 3.8: the same for the Grand Cog, but a block of its own. */
    public static final DeferredBlock<CogDrive> COG_DRIVE = CtcCore.BLOCKS.register("grand_bearing",
            () -> new CogDrive(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion()));
    public static final Supplier<BlockEntityType<CogDrive.BE>> COG_DRIVE_BE = CtcCore.BLOCK_ENTITIES.register("grand_bearing",
            () -> BlockEntityType.Builder.of((pos, state) -> new CogDrive.BE(CreateMachines.COG_DRIVE_BE.get(), pos, state), COG_DRIVE.get()).build(null));
    public static final DeferredItem<BlockItem> COG_DRIVE_ITEM = CtcCore.ITEMS.register("grand_bearing", () -> new BlockItem(COG_DRIVE.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.translatable("block.ctccore.grand_bearing.desc").withStyle(ChatFormatting.GRAY));
        }
    });
    public static final Supplier<net.minecraft.world.entity.EntityType<BoreHead>> BORE_HEAD = CtcCore.ENTITY_TYPES.register("bore_head",
            () -> net.minecraft.world.entity.EntityType.Builder.<BoreHead>of(BoreHead::new, net.minecraft.world.entity.MobCategory.MISC).sized(1, 1).clientTrackingRange(12).updateInterval(2)
                    .fireImmune().noSave().noSummon().build("bore_head"));

    private CreateMachines() {
    }

    static void init() {
        Materials.ALL.add(DRILL_ITEM);
        Materials.ALL.add(BORE_ITEM);
        Materials.ALL.add(PLAN);
        Materials.ALL.addAll(BORE_PARTS);
        Materials.ALL.addAll(RINGS);
        Materials.ALL.add(COG_DRIVE_ITEM);
        TunnelPlan.init();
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
