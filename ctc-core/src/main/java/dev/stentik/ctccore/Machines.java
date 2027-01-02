package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 3.7: what the Research Station and the Assembly Bay share. A core on the ground in the middle of the front, one right-click builds
 * the rest out of the inventory; while it stands, its blocks are invisible, the core draws the whole machine and every block is a port.
 */
public final class Machines {
    public static final BooleanProperty FORMED = Foundry.FORMED;

    private Machines() {
    }

    /** One block, seen from the middle on the ground: x to the right, z to the front. */
    public record Spot(int x, int y, int z, Block block) {}

    /** reach = from the middle to the wall, top = height; everything inside the walls has to be air. */
    public static final class Shape {
        public final int reach, top;
        private final Consumer<List<Spot>> fill;
        private List<Spot> spots;
        private List<int[]> air;

        public Shape(int reach, int top, Consumer<List<Spot>> fill) {
            this.reach = reach;
            this.top = top;
            this.fill = fill;
        }

        public synchronized List<Spot> spots() {
            if (spots == null) {
                List<Spot> l = new ArrayList<>();
                fill.accept(l);
                Set<Long> used = new HashSet<>();
                for (Spot s : l) used.add(BlockPos.asLong(s.x, s.y, s.z));
                air = new ArrayList<>();
                for (int y = 1; y < top - 1; y++) for (int x = 1 - reach; x < reach; x++) for (int z = 1 - reach; z < reach; z++)
                    if (!used.contains(BlockPos.asLong(x, y, z))) air.add(new int[] { x, y, z });
                spots = List.copyOf(l);
            }
            return spots;
        }

        List<int[]> air() {
            spots();
            return air;
        }
    }

    // ------------------------------------------------------------------ which block belongs to which machine

    private static final Map<Level, Map<BlockPos, Big>> PARTS = new WeakHashMap<>();

    /** The standing machine this block is a part of, or null. */
    public static synchronized Big at(Level l, BlockPos p) {
        Map<BlockPos, Big> m = l == null ? null : PARTS.get(l);
        Big be = m == null ? null : m.get(p);
        return be == null || be.isRemoved() ? null : be;
    }

    private static synchronized void register(Big be, boolean on) {
        Map<BlockPos, Big> m = PARTS.computeIfAbsent(be.getLevel(), k -> new HashMap<>());
        m.values().removeIf(b -> b == be || b.isRemoved());
        if (on) for (BlockPos p : be.all()) m.put(p, be);
    }

    // ------------------------------------------------------------------ building

    /** What still has to be placed; blocks in the way inside count under air. */
    public static Map<Block, Integer> missing(Big be) {
        Map<Block, Integer> out = new LinkedHashMap<>();
        for (Spot s : be.shape().spots()) if (!be.getLevel().getBlockState(be.at(s.x, s.y, s.z)).is(s.block)) out.merge(s.block, 1, Integer::sum);
        int n = inTheWay(be);
        if (n > 0) out.put(Blocks.AIR, n);
        return out;
    }

    private static int inTheWay(Big be) {
        int n = 0;
        if (be.formed && be.loose()) return 0;
        for (int[] a : be.shape().air()) {
            BlockState s = be.getLevel().getBlockState(be.at(a[0], a[1], a[2]));
            if (!s.isAir() && !s.is(Blocks.LIGHT)) n++;   // a Floodlight puts its light everywhere
        }
        return n;
    }

    /** Builds out of the player's inventory and says what is still missing. */
    static void build(Big be, Player p) {
        Level l = be.getLevel();
        int placed = 0;
        if (inTheWay(be) == 0) for (Spot s : be.shape().spots()) {
            BlockPos at = be.at(s.x, s.y, s.z);
            BlockState now = l.getBlockState(at), put = be.put(s);
            if (now.is(s.block) || !now.canBeReplaced() || !l.mayInteract(p, at) || !l.isUnobstructed(put, at, CollisionContext.empty())) continue;
            if (!p.getAbilities().instabuild) {
                int slot = -1;
                for (int i = 0; i < p.getInventory().getContainerSize() && slot < 0; i++) if (p.getInventory().getItem(i).is(s.block.asItem())) slot = i;
                if (slot < 0) continue;
                p.getInventory().getItem(slot).shrink(1);
            }
            l.setBlock(at, put, 3);
            placed++;
        }
        if (placed > 0) l.playSound(null, be.getBlockPos(), SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1f, 0.9f);
        be.recheck = true;
        be.hint();
        Map<Block, Integer> left = missing(be);
        if (left.isEmpty()) return;
        var text = Component.translatable("ctccore.foundry.missing").withStyle(ChatFormatting.GOLD);
        boolean first = true;
        for (var e : left.entrySet()) {
            text.append(first ? " " : ", ").append(e.getKey() == Blocks.AIR ? Component.translatable("ctccore.foundry.in_the_way", e.getValue())
                    : Component.literal(e.getValue() + " ").append(e.getKey().getName()));
            first = false;
        }
        p.displayClientMessage(text, false);
    }

    static InteractionResult use(Level l, BlockPos pos, Player p) {
        Big be = at(l, pos);
        if (be == null) {
            lost(l, pos);
            return InteractionResult.PASS;
        }
        if (!l.isClientSide && !be.take(p, pos)) p.openMenu(be, be.getBlockPos());
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** Blocks that lost their core without a word (another mod carried it away, or an old 3 x 3 station) can be seen again. */
    static void lost(Level l, BlockPos pos) {
        BlockState me = l.getBlockState(pos);
        if (l.isClientSide || !me.hasProperty(FORMED) || !me.getValue(FORMED)) return;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-9, -9, -9), pos.offset(9, 9, 9))) {
            BlockState s = l.getBlockState(p);
            if (s.getBlock() instanceof Part && s.getValue(FORMED) && at(l, p) == null) l.setBlock(p, s.setValue(FORMED, false), 2);
        }
    }

    // ------------------------------------------------------------------ the machine

    /** The block entity of the core. */
    public abstract static class Big extends BlockEntity implements MenuProvider, MachineSkins.Skinned {
        public boolean formed;
        private int skin, hint, clock = (int) (Math.random() * 40);
        boolean recheck = true, dirty;
        /** Whether it knows by now if it stands; false right after loading. */
        protected boolean known;
        /** Client: until when the missing blocks are shown (game time), and when it was put together (milliseconds). */
        public long hintUntil, landed = -100000;

        protected Big(BlockEntityType<?> t, BlockPos pos, BlockState s) {
            super(t, pos, s);
        }

        public abstract Shape shape();

        /** A click on one of its blocks, true = something was taken and the screen stays closed. */
        protected boolean take(Player p, BlockPos where) {
            return false;
        }

        /** Once it stands, something else may stand in it. */
        protected boolean loose() {
            return false;
        }

        /** How this block is placed. */
        protected BlockState put(Spot s) {
            return s.block.defaultBlockState();
        }

        /** What falls out when the core is broken. */
        protected abstract List<ItemStack> contents();

        public Direction front() {
            return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        }

        public BlockPos at(int x, int y, int z) {
            return worldPosition.relative(front(), z - shape().reach).relative(front().getCounterClockWise(), x).above(y);
        }

        /** A point of the machine: from its middle on the ground, x to the right, z to the front. */
        public Vec3 point(double x, double y, double z) {
            Direction f = front(), r = f.getCounterClockWise();
            return Vec3.atBottomCenterOf(at(0, 0, 0)).add(r.getStepX() * x + f.getStepX() * z, y, r.getStepZ() * x + f.getStepZ() * z);
        }

        List<BlockPos> all() {
            List<BlockPos> out = new ArrayList<>();
            out.add(worldPosition);
            for (Spot s : shape().spots()) out.add(at(s.x, s.y, s.z));
            return out;
        }

        /** Saved, and sent to everybody who sees it. */
        void changed() {
            setChanged();
            dirty = true;
        }

        void hint() {
            hint = 400;
            dirty = true;
        }

        @Override
        public int skin() {
            return skin;
        }

        @Override
        public void skin(int i) {
            skin = i;
            changed();
        }

        private boolean loaded() {
            int r = shape().reach + 1;
            BlockPos m = at(0, 0, 0);
            return level.hasChunksAt(m.getX() - r, m.getY(), m.getZ() - r, m.getX() + r, m.getY(), m.getZ() + r);
        }

        /** Every tick on the server, before its own work. */
        final void base() {
            if (hint > 0 && --hint == 0) dirty = true;
            long now = clock++;
            if ((recheck || now % 40 == 0) && loaded()) {
                recheck = false;
                boolean is = missing(this).isEmpty();
                if (is != formed || !known) set(is, true);
                known = true;
            }
            if (dirty && now % 4 == 0) {
                dirty = false;
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
            }
        }

        private void set(boolean on, boolean core) {
            boolean was = formed;
            formed = on;
            for (Spot s : shape().spots()) {
                BlockPos p = at(s.x, s.y, s.z);
                BlockState st = level.getBlockState(p);
                Big owner = Machines.at(level, p);
                if (st.is(s.block) && st.hasProperty(FORMED) && st.getValue(FORMED) != on && (on || owner == this || owner == null)) level.setBlock(p, st.setValue(FORMED, on), 2 | 16);
            }
            if (core && getBlockState().getValue(FORMED) != on) level.setBlock(worldPosition, getBlockState().setValue(FORMED, on), 3);
            register(this, on);
            for (BlockPos p : all()) level.invalidateCapabilities(p);
            if (on && !was && core) {
                Vec3 m = point(0, 1, 0);
                level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.4f);
                level.playSound(null, m.x, m.y, m.z, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.6f, 0.6f);
            }
            changed();
        }

        void destroyed() {
            if (level == null || level.isClientSide) return;
            set(false, false);
            register(this, false);
            for (ItemStack s : contents()) if (!s.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), s);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null) synchronized (Machines.class) {
                Map<BlockPos, Big> m = PARTS.get(level);
                if (m != null) m.values().removeIf(b -> b == this);
            }
        }

        /** A redstone signal at any of its blocks. */
        boolean powered() {
            for (BlockPos p : all()) if (level.hasNeighborSignal(p)) return true;
            return false;
        }

        // ---------- data

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            CompoundTag t = new CompoundTag();
            t.putBoolean("formed", formed);
            t.putInt("skin", skin);
            tag.put("machine", t);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            CompoundTag t = tag.getCompound("machine");
            boolean was = formed;
            formed = t.getBoolean("formed");
            skin = t.getInt("skin");
            if (level != null && level.isClientSide) {
                hintUntil = t.getInt("hint") > 0 ? level.getGameTime() + t.getInt("hint") : 0;
                if (known && formed && !was) landed = net.minecraft.Util.getMillis();
                if (!known || was != formed) register(this, formed);
                known = true;
            }
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level.isClientSide) {
                register(this, formed);
                known = true;
            }
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
            CompoundTag t = saveCustomOnly(lookup);
            t.getCompound("machine").putInt("hint", hint);
            return t;
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }

    // ------------------------------------------------------------------ the blocks

    static BlockBehaviour.Properties open(BlockBehaviour.Properties p) {
        return p.noOcclusion().isViewBlocking((s, l, q) -> false).isSuffocating((s, l, q) -> false);
    }

    /** A block of the walls, the floor or the frame. */
    public static class Part extends Block {
        private final VoxelShape shape;

        public Part(Properties p, VoxelShape shape) {
            super(p);
            this.shape = shape;
            registerDefaultState(defaultBlockState().setValue(FORMED, false));
        }

        public Part(Properties p) {
            this(p, Shapes.block());
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FORMED);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
            return shape;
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
        protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
            return use(l, pos, p);
        }

        @Override
        protected void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
            super.onRemove(s, l, pos, now, moved);
            if (s.is(now.getBlock()) || l.isClientSide) return;
            Big be = at(l, pos);
            if (be != null) be.recheck = true;
        }
    }

    public static class Glass extends Part {
        public Glass(Properties p) {
            super(p);
        }

        @Override
        protected boolean skipRendering(BlockState s, BlockState next, Direction side) {
            return next.is(this) || super.skipRendering(s, next, side);
        }
    }

    /** The heart, in the middle of the front, on the ground. */
    public abstract static class Core extends BaseEntityBlock {
        private final Supplier<List<? extends Block>> parts;

        protected Core(Properties p, Supplier<List<? extends Block>> parts) {
            super(p);
            this.parts = parts;
            registerDefaultState(defaultBlockState().setValue(FORMED, false).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(FORMED, BlockStateProperties.HORIZONTAL_FACING);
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
        protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
            if (!(l.getBlockEntity(pos) instanceof Big be)) return InteractionResult.PASS;
            if (be.formed) return use(l, pos, p);
            if (!l.isClientSide) build(be, p);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }

        /** A block of the walls in the hand: build on as well, do not put it on the core. */
        @Override
        protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
            if (s.getValue(FORMED) || parts.get().stream().noneMatch(b -> held.is(b.asItem()))) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            useWithoutItem(s, l, pos, p, hit);
            return ItemInteractionResult.sidedSuccess(l.isClientSide);
        }

        @Override
        protected void onRemove(BlockState s, Level l, BlockPos pos, BlockState now, boolean moved) {
            if (!s.is(now.getBlock()) && l.getBlockEntity(pos) instanceof Big be) be.destroyed();
            super.onRemove(s, l, pos, now, moved);
        }
    }
}
