package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 3.6 Foundry: a smeltery of 5 x 5 with a casting table in front of it. The Core stands on the ground in the middle of the
 * front; one right-click builds the rest out of the inventory. Every floor on top melts more: Titanium, Tungsten, VoidSteel.
 * While it stands, its blocks are invisible and the Core draws the whole machine (client/FoundryRenderer).
 */
public final class Foundry {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed"), LIT = BlockStateProperties.LIT;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 9);
    /** Height of one, two and three floors. */
    public static final int[] TOP = { 0, 5, 9, 14 };

    public static final DeferredBlock<Core> CORE = CtcCore.BLOCKS.register("foundry_core", () -> new Core(props(MapColor.METAL).lightLevel(s -> s.getValue(LIT) ? 14 : 0)));
    public static final DeferredBlock<Part> CASING = part("foundry_casing", MapColor.METAL), GLASS = CtcCore.BLOCKS.register("foundry_glass", () -> new Part(props(MapColor.NONE).sound(SoundType.GLASS))),
            TITANIUM = part("titanium_casing", MapColor.COLOR_LIGHT_BLUE), ARC = part("arc_core", MapColor.COLOR_LIGHT_BLUE), VOID = part("void_casing", MapColor.COLOR_PURPLE),
            CLAW = CtcCore.BLOCKS.register("void_claw", () -> new Claw(props(MapColor.COLOR_PURPLE))), RIFT = part("rift_core", MapColor.COLOR_PURPLE);
    public static final DeferredBlock<Table> TABLE = CtcCore.BLOCKS.register("casting_table", () -> new Table(props(MapColor.METAL)));
    public static final List<DeferredItem<? extends Item>> ITEMS = new ArrayList<>();
    static {
        for (var b : List.of(CORE, CASING, GLASS, TABLE, TITANIUM, ARC, VOID, CLAW, RIFT)) {
            String id = b.getId().getPath();
            Rarity r = b == RIFT || b == CLAW || b == VOID ? Rarity.EPIC : b == ARC || b == TITANIUM ? Rarity.RARE : Rarity.COMMON;
            ITEMS.add(CtcCore.ITEMS.register(id, () -> new BlockItem(b.get(), new Item.Properties().rarity(r)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.translatable("block.ctccore." + id + ".desc").withStyle(ChatFormatting.GRAY));
                }
            }));
        }
    }
    public static final DeferredItem<Item> BLANK_MOLD = CtcCore.ITEMS.registerSimpleItem("blank_mold");
    public static final List<DeferredItem<MoldItem>> MOLDS = new ArrayList<>();
    static {
        for (var m : FoundryRecipes.Mold.values()) MOLDS.add(CtcCore.ITEMS.register(m.getSerializedName() + "_mold", () -> new MoldItem(m)));
    }
    public static final Supplier<BlockEntityType<FoundryBE>> BE = CtcCore.BLOCK_ENTITIES.register("foundry_core", () -> BlockEntityType.Builder.of(FoundryBE::new, CORE.get()).build(null));
    public static final Supplier<MenuType<FoundryMenu>> MENU = CtcCore.MENUS.register("foundry", () -> IMenuTypeExtension.create(FoundryMenu::new));

    private Foundry() {
    }

    static void init() {
        FoundryRecipes.init();
        Materials.ALL.addAll(ITEMS);
        Materials.ALL.add(BLANK_MOLD);
        Materials.ALL.addAll(MOLDS);
    }

    private static BlockBehaviour.Properties props(MapColor c) {
        return BlockBehaviour.Properties.of().mapColor(c).strength(3.5f, 1200f).requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()
                .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false);
    }

    private static DeferredBlock<Part> part(String id, MapColor c) {
        return CtcCore.BLOCKS.register(id, () -> new Part(props(c)));
    }

    public static class MoldItem extends Item {
        public final FoundryRecipes.Mold mold;

        MoldItem(FoundryRecipes.Mold m) {
            super(new Item.Properties().stacksTo(16));
            mold = m;
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.translatable("ctccore.foundry.mold").withStyle(ChatFormatting.GRAY));
        }
    }

    // ------------------------------------------------------------------ which block belongs to which Foundry

    private static final Map<Level, Map<BlockPos, FoundryBE>> PARTS = new WeakHashMap<>();

    static synchronized Map<BlockPos, FoundryBE> parts(Level l) {
        return PARTS.computeIfAbsent(l, k -> new HashMap<>());
    }

    /** The standing Foundry this block is a part of, or null. */
    public static synchronized FoundryBE at(Level l, BlockPos p) {
        if (l == null) return null;
        Map<BlockPos, FoundryBE> m = PARTS.get(l);
        FoundryBE be = m == null ? null : m.get(p);
        return be == null || be.isRemoved() ? null : be;
    }

    static void broken(Level l, BlockPos p) {
        FoundryBE be = l.isClientSide ? null : at(l, p);
        if (be != null) be.recheck = true;
    }

    // ------------------------------------------------------------------ the shape

    /** One block of the machine, seen from its middle on the ground: x to the right, z to the front. */
    public record Spot(int x, int y, int z, Block block, int table) {
        public BlockPos in(BlockPos core, Direction front) {
            return Foundry.at(core, front, x, y, z);
        }
    }

    public static BlockPos at(BlockPos core, Direction front, int x, int y, int z) {
        return core.relative(front, z - 2).relative(front.getCounterClockWise(), x).above(y);
    }

    private static final Map<Integer, List<Spot>> SPOTS = new HashMap<>();

    /** The blocks of one floor, from the bottom up; the Core itself is not in it. */
    public static synchronized List<Spot> spots(int floor) {
        return SPOTS.computeIfAbsent(floor, f -> {
            List<Spot> out = new ArrayList<>();
            int y0 = TOP[f - 1], n = f == 3 ? 1 : TOP[f] - y0;
            for (int y = 0; y < n; y++) for (int z = 2; z >= -2; z--) for (int x = -2; x <= 2; x++) {
                boolean ring = Math.max(Math.abs(x), Math.abs(z)) == 2, corner = Math.abs(x) == 2 && Math.abs(z) == 2;
                if (!ring && !(f == 1 && y == 0) || f == 1 && y == 0 && x == 0 && z == 2) continue;
                boolean window = !corner && (f == 1 ? y == 2 || y == 3 : f == 2 && (y == 1 || y == 2));
                Block b = window ? GLASS.get() : f == 1 ? CASING.get() : f == 3 ? VOID.get() : x == 0 && z == 2 && y == 0 ? ARC.get() : TITANIUM.get();
                out.add(new Spot(x, y0 + y, z, b, -1));
            }
            if (f == 1) for (int i = 0; i < 10; i++) out.add(new Spot(i % 5 - 2, 0, 3 + i / 5, TABLE.get(), i));
            if (f == 3) {
                for (int[] c : new int[][] { { -2, 2 }, { 2, 2 }, { -2, -2 }, { 2, -2 } }) out.add(new Spot(c[0], y0 + 1, c[1], CLAW.get(), -1));
                out.add(new Spot(0, y0 + 1, 2, RIFT.get(), -1));
            }
            return List.copyOf(out);
        });
    }

    static boolean drive(Spot s) {
        return s.y == 1 && s.z == 0 && Math.abs(s.x) == 2;
    }

    static boolean right(Level l, BlockPos core, Direction front, Spot s) {
        BlockState st = l.getBlockState(s.in(core, front));
        if (s.table >= 0) return st.is(s.block) && st.getValue(PART) == s.table && st.getValue(BlockStateProperties.HORIZONTAL_FACING) == front;
        return st.is(s.block) || drive(s) && Seismic.CREATE && st.is(CreateMachines.FOUNDRY_DRIVE.get());
    }

    /** What still has to be placed for this floor; blocks that stand in the way count under air. */
    public static Map<Block, Integer> missing(Level l, BlockPos core, Direction front, int floor) {
        Map<Block, Integer> out = new LinkedHashMap<>();
        for (Spot s : spots(floor)) if (!right(l, core, front, s)) {
            if (s.table > 0) { out.putIfAbsent(s.block, 1); continue; }
            out.merge(s.block, 1, Integer::sum);
        }
        int inside = blocked(l, core, front, floor);
        if (inside > 0) out.put(net.minecraft.world.level.block.Blocks.AIR, inside);
        return out;
    }

    private static int blocked(Level l, BlockPos core, Direction front, int floor) {
        int n = 0;
        for (int y = Math.max(1, TOP[floor - 1]); y < TOP[floor]; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (!l.getBlockState(at(core, front, x, y, z)).isAir()) n++;
        return n;
    }

    static int floors(Level l, BlockPos core, Direction front) {
        int f = 0;
        while (f < 3 && missing(l, core, front, f + 1).isEmpty()) f++;
        return f;
    }

    /** Builds a floor out of the player's inventory and says what is still missing. */
    static void build(Level l, BlockPos core, Direction front, int floor, Player p) {
        boolean free = p.getAbilities().instabuild;
        int placed = 0;
        for (Spot s : spots(floor)) {
            if (right(l, core, front, s) || s.table > 0) continue;
            List<Spot> all = s.table < 0 ? List.of(s) : spots(floor).stream().filter(q -> q.table >= 0).toList();
            boolean room = true;
            for (Spot q : all) {
                BlockPos at = q.in(core, front);
                BlockState now = l.getBlockState(at);
                if (!now.canBeReplaced() || !l.mayInteract(p, at) || !l.isUnobstructed(q.block.defaultBlockState(), at, CollisionContext.empty())) room = false;
            }
            if (!room) continue;
            if (!free) {
                int slot = -1;
                for (int i = 0; i < p.getInventory().getContainerSize() && slot < 0; i++) if (p.getInventory().getItem(i).is(s.block.asItem())) slot = i;
                if (slot < 0) continue;
                p.getInventory().getItem(slot).shrink(1);
            }
            for (Spot q : all) l.setBlock(q.in(core, front), q.table < 0 ? q.block.defaultBlockState()
                    : q.block.defaultBlockState().setValue(PART, q.table).setValue(BlockStateProperties.HORIZONTAL_FACING, front), 3);
            placed++;
        }
        if (placed > 0) l.playSound(null, core, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
        Map<Block, Integer> left = missing(l, core, front, floor);
        if (left.isEmpty()) return;
        var text = Component.translatable("ctccore.foundry.missing").withStyle(ChatFormatting.GOLD);
        boolean first = true;
        for (var e : left.entrySet()) {
            text.append(first ? " " : ", ").append(e.getKey() == net.minecraft.world.level.block.Blocks.AIR ? Component.translatable("ctccore.foundry.in_the_way", e.getValue())
                    : Component.literal(e.getValue() + " ").append(e.getKey().getName()));
            first = false;
        }
        p.displayClientMessage(text, false);
    }

    /** Which floor this item is for (2 and 3 are built on by clicking the Foundry with one of their blocks), 0 = none. */
    static int floorOf(ItemStack s, int now) {
        if (s.is(TITANIUM.get().asItem()) || s.is(ARC.get().asItem()) || s.is(GLASS.get().asItem()) && now == 1) return 2;
        return s.is(VOID.get().asItem()) || s.is(CLAW.get().asItem()) || s.is(RIFT.get().asItem()) ? 3 : 0;
    }

    static InteractionResult use(Level l, BlockPos pos, Player p, BlockHitResult hit) {
        FoundryBE be = at(l, pos);
        if (be == null) {
            lost(l, pos);
            return InteractionResult.PASS;
        }
        if (!l.isClientSide) {
            BlockState s = l.getBlockState(pos);
            if (s.is(TABLE.get()) && be.take(p, hit.getLocation())) return InteractionResult.SUCCESS;
            p.openMenu(be, be.getBlockPos());
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** Walls that lost their Core without a word (another mod carried it away) can be seen again. */
    private static void lost(Level l, BlockPos pos) {
        BlockState me = l.getBlockState(pos);
        if (l.isClientSide || !me.hasProperty(FORMED) || !me.getValue(FORMED)) return;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-6, -13, -6), pos.offset(6, 13, 6))) {
            BlockState s = l.getBlockState(p);
            if (s.getBlock() instanceof Part && s.getValue(FORMED) && at(l, p) == null) l.setBlock(p, s.setValue(FORMED, false), 2);
        }
    }

    static ItemInteractionResult useItem(ItemStack held, Level l, BlockPos pos, Player p) {
        FoundryBE be = at(l, pos);
        int f = be == null ? 0 : floorOf(held, be.floors);
        if (f <= be0(be)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!l.isClientSide) {
            if (f == be.floors + 1) {
                build(l, be.getBlockPos(), be.front(), f, p);
                be.recheck = true;
            } else p.displayClientMessage(Component.translatable("ctccore.foundry.first_floor2").withStyle(ChatFormatting.GOLD), true);
        }
        return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }

    private static int be0(FoundryBE be) {
        return be == null ? 9 : be.floors;
    }

    static void capabilities(RegisterCapabilitiesEvent e) {
        List<Block> all = new ArrayList<>(List.of(CASING.get(), GLASS.get(), TITANIUM.get(), ARC.get(), VOID.get(), CLAW.get(), RIFT.get(), TABLE.get(), CORE.get()));
        if (Seismic.CREATE) all.add(CreateMachines.FOUNDRY_DRIVE.get());
        Block[] b = all.toArray(new Block[0]);
        e.registerBlock(Capabilities.ItemHandler.BLOCK, (l, p, s, x, side) -> { FoundryBE be = at(l, p); return be == null ? null : be.automation; }, b);
        e.registerBlock(Capabilities.EnergyStorage.BLOCK, (l, p, s, x, side) -> { FoundryBE be = at(l, p); return be == null || be.floors < 2 ? null : be.energy; }, b);
        e.registerBlock(Capabilities.FluidHandler.BLOCK, (l, p, s, x, side) -> { FoundryBE be = at(l, p); return be == null || be.floors < 3 ? null : be.pipe; }, b);
    }

    // ------------------------------------------------------------------ the blocks

    /** A block of the walls. */
    public static class Part extends Block {
        public Part(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(FORMED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FORMED);
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return s.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
        }

        @Override
        protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
            return true;
        }

        @Override
        protected float getShadeBrightness(BlockState s, BlockGetter l, BlockPos p) {
            return 1f;
        }

        @Override
        protected boolean skipRendering(BlockState s, BlockState next, Direction side) {
            return s.is(GLASS.get()) && next.is(this) || super.skipRendering(s, next, side);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
            return use(l, pos, p, hit);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
            return useItem(held, l, pos, p);
        }

        @Override
        protected void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
            super.onRemove(s, l, pos, now, moved);
            if (!s.is(now.getBlock())) broken(l, pos);
        }
    }

    /** One of the four claws on top; alone it is a small spike. */
    public static class Claw extends Part {
        private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);

        public Claw(Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }
    }

    /** The table with the three molds: one item, ten blocks. part = x + 5 z, seen from the front of the Foundry. */
    public static class Table extends Part {
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 9, 16);

        public Table(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(PART, 0).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(PART, BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return SHAPE;
        }

        private static BlockPos part(BlockPos at, BlockState s, int i) {
            Direction front = s.getValue(BlockStateProperties.HORIZONTAL_FACING);
            int me = s.getValue(PART);
            return at.relative(front.getCounterClockWise(), i % 5 - me % 5).relative(front, i / 5 - me / 5);
        }

        /** The clicked block becomes the middle of the back row: against the Core it lands right by itself. */
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            Direction front = c.getHorizontalDirection().getOpposite();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockState n = c.getLevel().getBlockState(c.getClickedPos().relative(d));
                if (n.is(CORE.get())) front = n.getValue(BlockStateProperties.HORIZONTAL_FACING);
            }
            BlockState s = defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front).setValue(PART, 2);
            for (int i = 0; i < 10; i++) if (!c.getLevel().getBlockState(part(c.getClickedPos(), s, i)).canBeReplaced(c)) return null;
            return s;
        }

        @Override
        public void setPlacedBy(Level l, BlockPos pos, BlockState s, net.minecraft.world.entity.LivingEntity who, ItemStack stack) {
            if (!l.isClientSide) for (int i = 0; i < 10; i++) if (i != s.getValue(PART)) l.setBlock(part(pos, s, i), s.setValue(PART, i), 3);
        }

        @Override
        protected void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
            if (!s.is(now.getBlock())) for (int i = 0; i < 10; i++) {
                BlockPos q = part(pos, s, i);
                BlockState o = l.getBlockState(q);
                if (!q.equals(pos) && o.is(this) && o.getValue(PART) == i && o.getValue(BlockStateProperties.HORIZONTAL_FACING) == s.getValue(BlockStateProperties.HORIZONTAL_FACING))
                    l.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3 | 32);
            }
            super.onRemove(s, l, pos, now, moved);
        }
    }

    /** The heart of it, in the middle of the front, on the ground. */
    public static class Core extends BaseEntityBlock {
        public static final MapCodec<Core> CODEC = simpleCodec(Core::new);

        public Core(Properties p) {
            super(p);
            registerDefaultState(defaultBlockState().setValue(FORMED, false).setValue(LIT, false).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FORMED, LIT, BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, c.getHorizontalDirection().getOpposite());
        }

        @Override
        protected RenderShape getRenderShape(BlockState s) {
            return s.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
        }

        @Override
        protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, BlockPos p) {
            return true;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
            return new FoundryBE(pos, s);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
            return createTickerHelper(type, BE.get(), level.isClientSide ? (l, p, st, be) -> be.clientTick() : (l, p, st, be) -> be.tick());
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
            if (!(l.getBlockEntity(pos) instanceof FoundryBE be)) return InteractionResult.PASS;
            if (be.floors > 0) return use(l, pos, p, hit);
            if (!l.isClientSide) {
                build(l, pos, be.front(), 1, p);
                be.recheck = true;
                be.hint();
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
            if (s.getValue(FORMED)) return useItem(held, l, pos, p);
            // a block of the walls in the hand: build on as well, do not put it on the Core
            return held.is(CASING.get().asItem()) || held.is(GLASS.get().asItem()) || held.is(TABLE.get().asItem())
                    ? result(useWithoutItem(s, l, pos, p, hit)) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        private static ItemInteractionResult result(InteractionResult r) {
            return r == InteractionResult.PASS ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : r == InteractionResult.CONSUME ? ItemInteractionResult.CONSUME : ItemInteractionResult.SUCCESS;
        }

        @Override
        protected void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
            if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof FoundryBE be) be.destroyed();
            super.onRemove(s, l, pos, now, moved);
        }
    }

    /** For the hands of the player: which of the three places on the table was hit (0 left, 2 right). */
    static int place(BlockPos core, Direction front, Vec3 hit) {
        Vec3 m = Vec3.atBottomCenterOf(core);
        Direction r = front.getCounterClockWise();
        double x = (hit.x - m.x) * r.getStepX() + (hit.z - m.z) * r.getStepZ();
        return x < -0.8 ? 0 : x > 0.8 ? 2 : 1;
    }
}
