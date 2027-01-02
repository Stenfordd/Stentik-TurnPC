package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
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
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 3.8 the Grand Cog: an eight-sided platform of 11 x 11 that turns SU into Matter, goods and help for the whole base. */
public final class GrandCog {
    public static final DeferredBlock<Core> CORE = CtcCore.BLOCKS.register("grand_cog", () -> new Core(props()));
    public static final DeferredBlock<Machines.Part> CASING = CtcCore.BLOCKS.register("grand_casing", () -> new Machines.Part(props())),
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

    /** The floor without its corners, glass around a Beacon in the middle, four pillars, a crown of sixteen rings on top, and what stands on the floor. */
    public static final Machines.Shape SHAPE = new Machines.Shape(5, 11, l -> {
        for (int z = 5; z >= -5; z--) for (int x = -5; x <= 5; x++) {
            if (Math.abs(x) + Math.abs(z) > 7 || x == 0 && z == 5) continue;
            l.add(new Machines.Spot(x, 0, z, x == 0 && z == 0 ? Blocks.BEACON : Math.max(Math.abs(x), Math.abs(z)) == 1 ? GLASS.get() : CASING.get()));
        }
        for (int y = 1; y < 10; y++) for (int x = -3; x <= 3; x += 6) for (int z = -3; z <= 3; z += 6) l.add(new Machines.Spot(x, y, z, CASING.get()));
        for (int q = -1; q <= 1; q += 2) { for (int z = -5; z <= -3; z++) l.add(new Machines.Spot(q, 1, z, CASING.get())); l.add(new Machines.Spot(q, 2, -3, CASING.get())); for (int x = 4; x <= 5; x++) l.add(new Machines.Spot(q * x, 1, 0, CASING.get())); }
        l.add(new Machines.Spot(2, 1, 5, CASING.get()));
        for (int z = -3; z <= 3; z++) for (int x = -3; x <= 3; x++) if (Math.max(Math.abs(x), Math.abs(z)) == 3 && Math.abs(x) + Math.abs(z) < 5 || Math.abs(x) == 2 && Math.abs(z) == 2) l.add(new Machines.Spot(x, 10, z, RING.get()));
    });

    private GrandCog() {
    }

    static void init() {
    }

    private static BlockBehaviour.Properties props() {
        return Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.METAL).strength(5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK);
    }

    public static class Core extends Machines.Core {
        public static final MapCodec<Core> CODEC = simpleCodec(Core::new);

        public Core(Properties p) {
            super(p, () -> List.of(CASING.get(), GLASS.get(), RING.get(), Blocks.BEACON));
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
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
