package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 3.8 the Grand Cog: an eight-sided platform of 15 x 15 that turns SU into Matter, goods and help for the whole base. */
public final class GrandCog {
    public static final DeferredBlock<Core> CORE = CtcCore.BLOCKS.register("grand_cog", () -> new Core(props().noLootTable()));
    public static final DeferredBlock<Machines.Part> CASING = CtcCore.BLOCKS.register("grand_casing", () -> new Floor(props())),
            GLASS = CtcCore.BLOCKS.register("grand_glass", () -> new Machines.Glass(props())),
            RING = CtcCore.BLOCKS.register("grand_ring", () -> new Machines.Part(props().lightLevel(s -> s.getValue(Machines.FORMED) ? 13 : 0)));
    public static final List<DeferredItem<? extends Item>> ITEMS = new ArrayList<>();
    static {
        for (var b : List.of(CORE, CASING, GLASS, RING)) {
            String id = b.getId().getPath();
            ITEMS.add(CtcCore.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties().rarity(b == CORE ? Rarity.EPIC : Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.translatable("block.ctccore." + id + ".desc").withStyle(ChatFormatting.GRAY));
                }
            }));
        }
    }
    public static final Supplier<BlockEntityType<CogBE>> BE = CtcCore.BLOCK_ENTITIES.register("grand_cog", () -> BlockEntityType.Builder.of(CogBE::new, CORE.get()).build(null));

    /** The floor without its corners, glass around a Beacon in the middle, four pillars, a crown on top, and what stands on the floor. */
    public static final Machines.Shape SHAPE = new Machines.Shape(7, 13, l -> {
        for (int z = 7; z >= -7; z--) for (int x = -7; x <= 7; x++) {
            if (Math.abs(x) + Math.abs(z) > 10 || x == 0 && z == 7) continue;
            l.add(new Machines.Spot(x, 0, z, x == 0 && z == 0 ? Blocks.BEACON : Math.max(Math.abs(x), Math.abs(z)) == 1 ? GLASS.get() : CASING.get()));
        }
        for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
            for (int y = 1; y < 11; y++) l.add(new Machines.Spot(x * 4, y, z * 4, CASING.get()));   // the pillar
            for (int y = 1; y < 3; y++) { l.add(new Machines.Spot(x * 5, y, z * 4, CASING.get())); l.add(new Machines.Spot(x * 4, y, z * 5, CASING.get())); l.add(new Machines.Spot(x * 5, y, z * 5, CASING.get())); }   // its foot
        }
        for (int q = -2; q <= 2; q += 4) { for (int z = -7; z <= -4; z++) l.add(new Machines.Spot(q, 1, z, CASING.get())); for (int z = -5; z <= -4; z++) l.add(new Machines.Spot(q, 2, z, CASING.get())); }   // the belts and their houses
        for (int q = -7; q <= 7; q += q == -5 ? 10 : 1) for (int y = 1; y < 3; y++) l.add(new Machines.Spot(q, y, 0, q == -7 && y == 2 ? drive() : CASING.get()));   // shaft left, FE right
        for (int x = 2; x <= 4; x++) l.add(new Machines.Spot(x, 1, 6, CASING.get()));   // the desk, its button on the right
        for (int z = -5; z <= 5; z++) for (int x = -5; x <= 5; x++) { double d = Math.sqrt(x * x + z * z); if (d > 3.9 && d < 4.95) l.add(new Machines.Spot(x, 11, z, RING.get())); }
    });

    public static final Supplier<MenuType<CogMenu>> MENU = CtcCore.MENUS.register("grand_cog", () -> IMenuTypeExtension.create(CogMenu::new));

    private GrandCog() {
    }

    static void init() {
        Materials.ALL.addAll(ITEMS);
    }

    /** Where the shaft goes in; without Create it is one more casing. */
    static Block drive() {
        return Seismic.CREATE ? CreateMachines.COG_DRIVE.get() : CASING.get();
    }

    static void capabilities(RegisterCapabilitiesEvent e) {
        Block[] b = { CORE.get(), CASING.get(), GLASS.get(), RING.get() };
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (l, p, s, x, side) -> Machines.at(l, p) instanceof CogBE be ? be.automation : null, b);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, x, side) -> Machines.at(l, p) instanceof CogBE be ? be.energy : null, b);
    }

    /** The steps to the platform are half a block high once it stands. */
    private static final VoxelShape STEP = Block.box(0, 0, 0, 16, 8, 16);

    public static class Floor extends Machines.Part {
        public Floor(Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            if (s.getValue(Machines.FORMED) && l instanceof Level w && Machines.at(w, p) instanceof CogBE be && (p.equals(be.at(-1, 0, 7)) || p.equals(be.at(1, 0, 7)))) return STEP;
            return super.getShape(s, l, p, c);
        }
    }

    private static BlockBehaviour.Properties props() {
        return Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.METAL).strength(5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK);
    }

    public static class Core extends Machines.Core {
        public static final MapCodec<Core> CODEC = simpleCodec(Core::new);

        public Core(Properties p) {
            super(p, () -> List.of(CASING.get(), GLASS.get(), RING.get(), drive(), Blocks.BEACON));
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return s.getValue(Machines.FORMED) ? STEP : super.getShape(s, l, p, c);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new CogBE(pos, s);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            return createTickerHelper(type, BE.get(), level.isClientSide ? (l, p, st, be) -> be.clientTick() : (l, p, st, be) -> be.tick());
        }
    }
}
