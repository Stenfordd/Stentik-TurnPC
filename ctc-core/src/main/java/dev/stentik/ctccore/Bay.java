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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 3.7 the Assembly Bay: a floor of 9 x 9 with a crane and four arms. It builds the big machines: Seismic Drill, Tunnel Bore, Sky Beacon. */
public final class Bay {
    public static final DeferredBlock<Core> CORE = CtcCore.BLOCKS.register("assembly_bay", () -> new Core(props()));
    public static final DeferredBlock<Machines.Part> PLATE = part("bay_plate", Block.box(0, 0, 0, 16, 6.5, 16)), GIRDER = part("bay_girder", Block.box(1, 0, 1, 15, 16, 15)),
            ARM = part("assembly_arm", Block.box(1, 0, 1, 15, 14, 15)), CRANE = part("bay_crane", Block.box(1, 0, 1, 15, 16, 15));
    public static final List<DeferredItem<? extends Item>> ITEMS = new ArrayList<>();
    static {
        for (var b : List.of(CORE, PLATE, GIRDER, ARM, CRANE)) {
            String id = b.getId().getPath();
            ITEMS.add(CtcCore.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties().rarity(b == CORE ? Rarity.RARE : Rarity.COMMON)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.translatable("block.ctccore." + id + ".desc").withStyle(ChatFormatting.GRAY));
                }
            }));
        }
    }
    public static final Supplier<BlockEntityType<BayBE>> BE = CtcCore.BLOCK_ENTITIES.register("assembly_bay", () -> BlockEntityType.Builder.of(BayBE::new, CORE.get()).build(null));
    public static final Supplier<MenuType<BayMenu>> MENU = CtcCore.MENUS.register("assembly_bay", () -> IMenuTypeExtension.create(BayMenu::new));

    /** The floor with the core in the middle of its front edge, a post in every corner, a frame on top with the crane in the back, and the arms. */
    public static final Machines.Shape SHAPE = new Machines.Shape(4, 9, l -> {
        for (int z = 4; z >= -4; z--) for (int x = -4; x <= 4; x++) if (x != 0 || z != 4) l.add(new Machines.Spot(x, 0, z, PLATE.get()));
        for (int y = 1; y < 8; y++) for (int[] c : new int[][] { { -4, 4 }, { 4, 4 }, { -4, -4 }, { 4, -4 } }) l.add(new Machines.Spot(c[0], y, c[1], GIRDER.get()));
        for (int z = 4; z >= -4; z--) for (int x = -4; x <= 4; x++) if (Math.max(Math.abs(x), Math.abs(z)) == 4) l.add(new Machines.Spot(x, 8, z, x == 0 && z == -4 ? CRANE.get() : GIRDER.get()));
        for (int[] c : new int[][] { { -3, 3 }, { 3, 3 }, { -3, -3 }, { 3, -3 } }) l.add(new Machines.Spot(c[0], 1, c[1], ARM.get()));
    });

    private Bay() {
    }

    static void init() {
        Materials.ALL.addAll(ITEMS);
    }

    private static BlockBehaviour.Properties props() {
        return Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.METAL).strength(3.5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    private static DeferredBlock<Machines.Part> part(String id, VoxelShape shape) {
        return CtcCore.BLOCKS.register(id, () -> new Machines.Part(props(), shape));
    }

    static void capabilities(RegisterCapabilitiesEvent e) {
        Block[] b = { CORE.get(), PLATE.get(), GIRDER.get(), ARM.get(), CRANE.get() };
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (l, p, s, x, side) -> Machines.at(l, p) instanceof BayBE be ? be.automation : null, b);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, x, side) -> Machines.at(l, p) instanceof BayBE be ? be.energy : null, b);
    }

    public static class Core extends Machines.Core {
        public static final MapCodec<Core> CODEC = simpleCodec(Core::new);

        public Core(Properties p) {
            super(p, () -> List.of(PLATE.get(), GIRDER.get(), ARM.get(), CRANE.get()));
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new BayBE(pos, s);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            return createTickerHelper(type, BE.get(), level.isClientSide ? (l, p, st, be) -> be.clientTick() : (l, p, st, be) -> be.tick());
        }
    }
}
