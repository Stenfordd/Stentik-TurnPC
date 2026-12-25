package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.BlockHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.3 Tunnel Bore: digs a straight tunnel and builds it at the same time, slice by slice, after a {@link TunnelPlan}. The
 * machine itself stands still anywhere within 128 blocks of the start: rotation from behind (faster rotation, faster
 * tunnel), chests, vaults or any other storage on its other sides. The cutting head ({@link BoreHead}) drives through the
 * rock. Material comes out of the storage, what it digs goes in, and a list says which items are voided (all of them, or
 * everything above one stack). It stops with a sentence when something is missing and goes on by itself when it is there.
 * It never digs through blocks that cannot be broken (the Wall, bedrock) or that hold items.
 */
public class TunnelBore extends HorizontalKineticBlock implements IBE<TunnelBore.BE> {
    public static final double STRESS = 32;
    public static final int REACH = 128, VOIDS = 18;
    public static final int MAX_TUNNEL = 2048;
    static final String[] RINGS = { "7 x 7", "9 x 9", "15 x 15" };

    public TunnelBore(Properties p) {
        super(p);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(HORIZONTAL_FACING).getOpposite();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public Class<BE> getBlockEntityClass() {
        return BE.class;
    }

    @Override
    public BlockEntityType<? extends BE> getBlockEntityType() {
        return CreateMachines.BORE_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        for (int i = 0; i < 3; i++) if (stack.is(CreateMachines.RINGS.get(i).get())) {   // 3.5: a bigger cutter, for good
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof BE be)) return ItemInteractionResult.FAIL;
            if (be.cut > i) {
                player.displayClientMessage(Component.literal(be.cut == i + 1 ? "This Cutter Ring is in the bore already." : "There is a bigger Cutter Ring in the bore already.").withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.SUCCESS;
            }
            if (be.running) {
                player.displayClientMessage(Component.literal("Stop the bore first.").withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.SUCCESS;
            }
            be.ringOut((ServerPlayer) player);   // the smaller one comes back, the next ring is made of it
            be.cut = i + 1;
            be.setChanged();
            if (!player.getAbilities().instabuild) stack.shrink(1);
            player.displayClientMessage(Component.literal("The bore can dig " + RINGS[i] + " now.").withStyle(ChatFormatting.GREEN), true);
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 0.7f);
            return ItemInteractionResult.SUCCESS;
        }
        if (!(stack.getItem() instanceof TunnelPlan)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof BE be)) return ItemInteractionResult.FAIL;
        TunnelPlan.Data d = stack.get(TunnelPlan.DATA.get());
        if (d == null || d.plan() == 0) player.displayClientMessage(Component.literal("This plan is empty: copy a finished tunnel piece with it first.").withStyle(ChatFormatting.RED), true);
        else if (be.running) player.displayClientMessage(Component.literal("Stop the bore first.").withStyle(ChatFormatting.RED), true);
        else {
            ItemStack old = be.plan;
            be.setPlan(stack.split(1));
            if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
            level.playSound(null, pos, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1f, 1f);
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof BE be) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (p.isShiftKeyDown() && !be.running && !be.plan.isEmpty()) {
            if (!p.getInventory().add(be.plan)) p.drop(be.plan, false);
            be.setPlan(ItemStack.EMPTY);
        } else if (p.isShiftKeyDown() && !be.running && be.cut > 0 && p.getMainHandItem().isEmpty()) be.ringOut(p);
        else be.view(p, true);
        return InteractionResult.SUCCESS;
    }

    // 3.5.2: with items in it the bore is as hard as netherite and takes 10 seconds at least; whoever breaks it loses them all

    @Override
    protected float getDestroyProgress(BlockState state, Player player, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        float p = super.getDestroyProgress(state, player, level, pos);
        return level.getBlockEntity(pos) instanceof BE be && be.full() ? Math.min(p * state.getDestroySpeed(level, pos) / 50, 1 / 200f) : p;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof BE be && be.full()) player.displayClientMessage(Component.literal("Break it and everything inside is gone. Take it out first.").withStyle(ChatFormatting.RED), true);
        super.attack(state, level, pos, player);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, net.minecraft.world.item.context.UseOnContext ctx) {
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof BE be) || !be.full()) return super.onSneakWrenched(state, ctx);
        if (!ctx.getLevel().isClientSide && ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.literal("There are items in the bore. Take them out first.").withStyle(ChatFormatting.RED), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!level.isClientSide && !now.is(state.getBlock()) && level.getBlockEntity(pos) instanceof BE be) {
            be.stop(null);
            if (!be.plan.isEmpty()) Block.popResource(level, pos, be.plan);
            for (ItemStack s : be.hold) Block.popResource(level, pos, s);
            be.hold.clear();
            if (be.cut > 0) Block.popResource(level, pos, new ItemStack(CreateMachines.RINGS.get(be.cut - 1).get()));
            be.cut = 0;
        }
        super.onRemove(state, level, pos, now, moved);
    }

    static void stress() {
        com.simibubi.create.api.stress.BlockStressValues.IMPACTS.register(CreateMachines.BORE.get(), () -> STRESS);
    }

    // ================= what Create knows about blocks (the same rules as for its schematics) =================

    static CompoundTag data(ServerLevel l, BlockState s, BlockEntity be) {
        CompoundTag t = be == null ? null : BlockHelper.prepareBlockEntityData(l, s, be);
        if (t != null) for (String k : new String[] { "x", "y", "z" }) t.remove(k);
        return t == null || t.isEmpty() ? null : t;
    }

    /** The items a block costs, empty for air, null when it cannot be built. */
    static List<ItemStack> cost(BlockState s, BlockEntity be) {
        if (s.isAir() || s == TunnelPlan.KEEP) return List.of();
        ItemRequirement r = ItemRequirement.of(s, be);
        if (r.isInvalid()) return null;
        List<ItemStack> out = new ArrayList<>();
        for (var x : r.getRequiredItems()) if (x.usage == ItemRequirement.ItemUseType.CONSUME && !x.stack.isEmpty()) TunnelPlan.add(out, x.stack, x.stack.getCount());
        return out;
    }

    // ================= the machine =================

    public static class BE extends KineticBlockEntity {
        ItemStack plan = ItemStack.EMPTY;
        /** 3.5: which Cutter Ring is in it: 0 = none, digs up to 5 x 5, 1 = 7 x 7, 2 = 9 x 9, 3 = 15 x 15 (and everything smaller). Building needs none. */
        int cut;
        final BoreStock stock = new BoreStock(this);
        private boolean wasFull;
        boolean running;
        int done, limit = 256;
        /** 0..1: how far the head is through the next slice; dug = cells of it that are gone already. */
        float part;
        int dug;
        boolean paid;
        String status = "No plan: it builds the CtC metro, choose a piece. Add storage and rotation, then press Start.";
        boolean bad;
        final Map<Item, Boolean> voids = new java.util.LinkedHashMap<>();   // true = keep one stack
        /** Dug items that did not fit yet. */
        final List<ItemStack> hold = new ArrayList<>();
        private BoreHead head;
        private final Map<UUID, Long> viewers = new HashMap<>();
        private int retry;

        public BE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
            super.addBehaviours(behaviours);
        }

        /** Only for pictures: turns without a shaft. */
        float show;

        private float speed() {
            return show != 0 ? show : getSpeed();
        }

        /** Schematic Mode: the piece is built once, the whole of it. Tunnel Mode: again and again until the limit, any number of blocks. */
        boolean once;
        /** Without a plan: how far the start is moved to the right and up. */
        int side, up;

        /** 3.4, without a plan: which built-in piece is next, how much of the line stands already, and what comes after it {piece, length}. */
        int piece = TunnelPlan.METRO, offset;
        /** 3.5: where the line got to by curves and ramps: moved by bend, turned by way quarters to the right; offset runs on from there. */
        BlockPos bend = BlockPos.ZERO;
        int way;
        /** -1, 1: the line runs at 45 degrees to the left or right of that way. */
        int slant;
        /** The length of everything that is built already. */
        int line;
        /** Ends where the line can go on too, behind the side way of a switch: {x, y, z of bend, way, tracks, slant}. */
        final List<int[]> ends = new ArrayList<>();
        final List<int[]> then = new ArrayList<>();
        static final int ROUTE = 16;

        boolean builtIn() {
            TunnelPlan.Data d = plan.get(TunnelPlan.DATA.get());
            return d == null || d.plan() == 0;
        }

        /** What is built becomes a part of the line, the next piece starts right behind it. */
        private void behind() {
            BoreSchematic.Piece p = BoreSchematic.piece(piece);
            line += done;
            if (!builtIn()) offset += done;
            else if (done > 0) {
                boolean whole = done >= limit;
                if (whole && p.branch() != null) {
                    if (ends.size() >= 8) ends.remove(0);
                    ends.add(place(p.branch(), 1, 0));
                }
                if (whole && p.out != null) go(place(p.out, 1, p.slantOut()));
                else if (p.shear() != 0) go(place(new int[] { done, done * p.shear(), 0, 0 }, 1, p.shear()));
                else offset += done;
            }
            done = dug = 0;
            part = 0;
            paid = false;
        }

        private Direction dir() {
            Direction d = getBlockState().getValue(HORIZONTAL_FACING);
            return Direction.from2DDataValue(Math.floorMod(d.get2DDataValue() + way, 4));
        }

        private int[] place(int[] out, int tracks, int slant) {
            Direction d = dir();
            BlockPos b = bend.relative(d, offset + out[0]).relative(d.getClockWise(), out[1]).above(out[2]);
            return new int[] { b.getX(), b.getY(), b.getZ(), Math.floorMod(way + out[3], 4), tracks, slant };
        }

        private void go(int[] to) {
            bend = new BlockPos(to[0], to[1], to[2]);
            way = to[3];
            slant = to[5];
            offset = 0;
        }

        /** Goes on at the next open end: behind the side way of a switch, and later back again where it was. */
        void side() {
            if (running || !builtIn()) return;
            if (once && done > 0 && done < limit) {
                say("Finish the " + BoreSchematic.piece(piece).title.toLowerCase(java.util.Locale.ROOT) + " first, half of it stands already.", true);
                return;
            }
            int now = done > 0 ? BoreSchematic.piece(piece).tracksOut() : BoreSchematic.piece(piece).tracksIn();
            behind();
            if (ends.isEmpty()) return;
            int[] to = ends.remove(0);
            ends.add(place(new int[] { 0, 0, 0, 0 }, now, slant));
            go(to);
            then.clear();
            take((to[4] == 2 ? BoreSchematic.Piece.DOUBLE : BoreSchematic.Piece.TUNNEL).id(), 256);
            say("The line goes on at its other end, going " + dir().getName() + ".", false);
        }

        boolean open() {
            BoreSchematic.Piece p = BoreSchematic.piece(piece);
            return builtIn() && (!ends.isEmpty() || p != null && p.branch() != null && done >= limit);
        }

        /** The next piece, in the form that fits to where the line runs. */
        private void take(int id, int length) {
            BoreSchematic.Piece p = BoreSchematic.piece(id).choice().at(slant);
            TunnelPlan.Copy c = p == null ? null : BoreSchematic.built(p.id());
            if (c == null) return;
            piece = p.id();
            once = !p.endless();
            limit = once ? c.len : Math.max(1, length);
            setChanged();
        }

        /** Another piece on the screen. */
        void piece(int id) {
            if (running || !builtIn() || BoreSchematic.piece(id) == null || id == BoreSchematic.piece(piece).choice().id() && done < limit) return;
            if (once && done > 0 && done < limit) {
                say("Finish the " + BoreSchematic.piece(piece).title.toLowerCase(java.util.Locale.ROOT) + " first, half of it stands already.", true);
                return;
            }
behind();
            take(id, 256);
            then.clear();   // it was planned behind another piece
            say("Next: " + BoreSchematic.piece(id).title + ". Press Start.", false);
        }

        /** The piece before or after this one on the screen that fits to where the line is. */
        void browse(int by) {
            int n = BoreSchematic.Piece.MINE_BIG.ordinal() + 1, now = BoreSchematic.piece(piece).choice().ordinal();
            int[] end = end(false);
            for (int i = 1; i < n; i++) {
                var p = BoreSchematic.Piece.values()[Math.floorMod(now + by * i, n)];
                if (end[0] != 0 && p.tracksIn() != end[0] || p.at(end[1]) == null) continue;
                piece(p.id());
                return;
            }
        }

        /** How the line ends, with everything on the list or without: {tracks (0 = nothing stands yet), slant}. */
        private int[] end(boolean list) {
            var p = BoreSchematic.piece(piece);
            if (!list) return done > 0 ? new int[] { p.tracksOut(), p.slantOut() } : new int[] { line > 0 ? p.tracksIn() : 0, slant };
            int[] end = { p.tracksOut(), p.slantOut() };
            for (int[] x : then) {
                p = BoreSchematic.piece(x[0]).at(end[1]);
                if (p != null) end = new int[] { p.tracksOut(), p.slantOut() };
            }
            return end;
        }

        /** One more piece behind everything that is planned; length only counts for those that can have any. */
        void then(int id, int length) {
            BoreSchematic.Piece p = BoreSchematic.piece(id);
            if (!builtIn() || p == null || !p.shown()) return;
            int[] last = then.isEmpty() ? null : then.get(then.size() - 1), end = end(true);
            length = p.endless() ? Math.max(1, Math.min(MAX_TUNNEL, length)) : 0;
            if (p.tracksIn() != end[0]) say(end[0] == 1 ? "The line has one track there: add a Split first." : "The line has two tracks there: add a Merge first.", true);
            else if (p.at(end[1]) == null) say("The line runs at 45 degrees there: add one more Turn 45 first.", true);
            else if (p.endless() && last != null && last[0] == id) last[1] = Math.min(MAX_TUNNEL, last[1] + length);
            else if (then.size() < ROUTE) then.add(new int[] { id, length });
            else say("The list is full, " + ROUTE + " pieces.", true);
            setChanged();
        }

        String route() {
            StringBuilder b = new StringBuilder();
            for (int[] x : then) b.append(b.isEmpty() ? "" : ", ").append(BoreSchematic.piece(x[0]).title).append(BoreSchematic.piece(x[0]).endless() ? " " + x[1] : "");
            return b.toString();
        }

        /** The plan in the machine, or the built-in metro right in front of it. */
        TunnelPlan.Data data() {
            TunnelPlan.Data d = plan.get(TunnelPlan.DATA.get());
            if (d != null && d.plan() != 0) return d;
            TunnelPlan.Copy c = level instanceof ServerLevel ? BoreSchematic.built(piece) : null;
            if (c == null) return null;
            BoreSchematic.Piece p = BoreSchematic.piece(piece);
            Direction first = getBlockState().getValue(HORIZONTAL_FACING), dir = dir();
            BlockPos track = worldPosition.relative(first).relative(first.getClockWise(), side).above(up - 1).offset(bend);   // under the first track of the line, or behind its last bend
            return new TunnelPlan.Data(piece, level.dimension().location().toString(), track.relative(dir, offset).relative(dir.getClockWise(), -p.r).below(p.u), dir.get2DDataValue(), c.w, c.h, c.len);
        }

        /** Moves the start before anything is built. */
        void nudge(int right, int higher) {
            if (running || done > 0 || part > 0 || line > 0 && builtIn()) return;
            TunnelPlan.Data d = plan.get(TunnelPlan.DATA.get());
            if (d == null || d.plan() == 0) {
                side = Math.max(-32, Math.min(32, side + right));
                up = Math.max(-32, Math.min(32, up + higher));
            } else plan.set(TunnelPlan.DATA.get(), new TunnelPlan.Data(d.plan(), d.dim(), d.at().relative(d.facing().getClockWise(), right).above(higher), d.dir(), d.w(), d.h(), d.len()));
            setChanged();
        }

        void mode() {
            if (running) return;
            TunnelPlan.Data d = data();
            if (builtIn() && !once && (!BoreSchematic.piece(piece).endless() || BoreSchematic.piece(piece).mine())) return;
            once = !once;
            limit = once && d != null ? d.len() : 256;
            setChanged();
        }

        void setPlan(ItemStack s) {
            if (builtIn()) behind();
            plan = s;
            piece = TunnelPlan.METRO;
            done = dug = 0;
            part = 0;
            paid = false;
            boolean was = once;
            once = false;
            if (was) limit = 256;
            say(s.isEmpty() ? "No plan: it builds the CtC metro, choose a piece. Add storage and rotation, then press Start." : "Ready. Add storage and rotation, then press Start.", false);
            setChanged();
        }

        private void say(String text, boolean bad) {
            if (status.equals(text) && this.bad == bad) return;
            status = text;
            this.bad = bad;
            setChanged();
        }

        void stop(String why) {
            running = false;
            if (why != null) say(why, false);
            if (head != null) head.discard();
            head = null;
            setChanged();
        }

        void ringOut(ServerPlayer p) {
            if (cut <= 0) return;
            ItemStack s = new ItemStack(CreateMachines.RINGS.get(cut - 1).get());
            cut = 0;
            setChanged();
            if (!p.getInventory().add(s)) p.drop(s, false);
            level.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1f, 0.8f);
        }

        /** 3.5.2: it only digs; what comes out stays in the machine and never goes to the chests, those are for building. */
        boolean digs() {
            return builtIn() && BoreSchematic.piece(piece).mine();
        }

        /** Its own storage only opens while it turns. */
        boolean turning() {
            return speed() != 0;
        }

        /** Is something in it? The client only knows this much, for how long it takes to break it. */
        boolean full() {
            return level != null && level.isClientSide ? wasFull : !stock.isEmpty();
        }

        /** Dug items into the machine itself; the void list counts here too. */
        void bank(ItemStack s) {
            Boolean keep = voids.get(s.getItem());
            long n = s.getCount();
            if (keep != null) n = keep ? Math.min(n, s.getMaxStackSize() - stock.count(s.getItem())) : 0;
            stock.add(s, n);
        }

        /** Out of the machine into the player's inventory: how = 0 a stack, 1 one, 2 everything that fits. */
        void give(ServerPlayer p, ItemStack s, int how) {
            if (!turning()) return;
            var inv = new net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper(p.getInventory());
            for (int i = 0; i < (how == 2 ? 64 : 1); i++) {
                ItemStack out = stock.take(s, how == 1 ? 1 : 64, true);
                if (out.isEmpty()) return;
                int n = out.getCount(), rest = ItemHandlerHelper.insertItemStacked(inv, out, false).getCount();
                stock.take(s, n - rest, false);
                if (rest > 0) return;
            }
        }

        /** Which Cutter Ring is missing for this piece, or null. */
        String ring() {
            int need = builtIn() && BoreSchematic.piece(piece).mine() ? piece == BoreSchematic.Piece.MINE_BIG.id() ? 3 : piece == BoreSchematic.Piece.MINE.id() ? 2 : piece == BoreSchematic.Piece.MINE_7.id() ? 1 : 0 : 0;
            return need <= cut ? null : "To dig " + RINGS[need - 1] + " right-click the bore with the Cutter Ring " + RINGS[need - 1] + ".";
        }

        String start() {
            TunnelPlan.Data d = data();
            if (d == null || d.plan() == 0) return "Put a Tunnel Plan in first.";
            if (!d.dim().equals(level.dimension().location().toString())) return "This plan starts in another dimension.";
            if (builtIn() && done >= limit) {   // the same again, right behind it
                if (!then.isEmpty()) {
                    behind();
                    int[] x = then.remove(0);
                    take(x[0], x[1]);
                } else if (once) {
                    behind();
                    take(piece, 0);
                }
                d = data();
            }
            if (done == 0 && line == 0 && d.at().distSqr(worldPosition) > REACH * REACH) return "Too far away: the bore has to stand within " + REACH + " blocks of the start.";
            if (TunnelPlan.Store.get((ServerLevel) level).plan(d.plan()) == null) return "This plan is lost, please copy the tunnel again.";
            if (once && done >= limit) return "The schematic is finished.";
            if (done >= limit) return "It has reached its length. Set a longer one to go on.";
            String ring = ring();
            if (ring != null) return ring;
            running = true;
            retry = 0;
            say("Starting...", false);
            return null;
        }

        /** Ticks for one slice at this speed: 64 RPM about 6 seconds, 256 RPM 1.5 seconds. */
        static int ticks(float speed) {
            return speed == 0 ? 0 : Math.max(20, Math.round(8000 / Math.abs(speed)));
        }

        /** The big mine takes out more than twice as much with every slice. */
        private int slow(int ticks) {
            return builtIn() && piece == BoreSchematic.Piece.MINE_BIG.id() ? ticks * 5 / 2 : ticks;
        }

        /** 3.5: while it only digs it wants a lot more: SU per RPM: 32 for 5 x 5, 64 for 7 x 7, 128 for 9 x 9, 384 for 15 x 15 (at 64 RPM 2 048, 4 096, 8 192 and 24 576). */
        float impact() {
            if (!running || !builtIn()) return (float) STRESS;
            return piece == BoreSchematic.Piece.MINE_7.id() ? 64 : piece == BoreSchematic.Piece.MINE.id() ? 128 : piece == BoreSchematic.Piece.MINE_BIG.id() ? 384 : (float) STRESS;
        }

        @Override
        public float calculateStressApplied() {
            return lastStressApplied = impact();
        }

        @Override
        public void tick() {
            super.tick();
            if (!(level instanceof ServerLevel l)) return;
            if (wasFull == stock.isEmpty()) {
                wasFull = !wasFull;
                sendData();
            }
            if (hasNetwork() && lastStressApplied != impact()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
                sendData();
            }
            if (!viewers.isEmpty() && l.getGameTime() % 10 == 0) {
                viewers.values().removeIf(t -> l.getGameTime() - t > 50);
                for (UUID u : viewers.keySet()) if (l.getPlayerByUUID(u) instanceof ServerPlayer p) view(p, false);
            }
            if (!running) return;
            if (l.getServer().getPlayerCount() == 0) return;
            TunnelPlan.Data d = data();
            TunnelPlan.Copy c = d == null ? null : TunnelPlan.Store.get(l).plan(d.plan());
            if (c == null) {
                stop("This plan is lost, please copy the tunnel again.");
                return;
            }
            // the machine and the head keep each other loaded
            if (l.getGameTime() % 40 == 0) {
                ticket(l, worldPosition);
                ticket(l, TunnelPlan.cell(d, c, done, c.w / 2, 0));
                if (c.w > 32) for (int r : new int[] { 0, c.w - 1 }) ticket(l, TunnelPlan.cell(d, c, done, r, 0));
            }
            if (!l.isLoaded(TunnelPlan.cell(d, c, done + 1, 0, 0)) || !l.isLoaded(TunnelPlan.cell(d, c, done + 1, c.w - 1, 0))) {
                for (int r : new int[] { 0, c.w / 2, c.w - 1 }) ticket(l, TunnelPlan.cell(d, c, done, r, 0));
                return;
            }
            head(l, d, c);
            if (speed() == 0) {
                say(isOverStressed() ? "Overstressed: it needs more power." : "Waiting for rotation (shaft at the back).", true);
                return;
            }
            if (l.hasNeighborSignal(worldPosition)) {
                say("Paused by redstone.", false);
                return;
            }
            if (retry > 0) {
                retry--;
                return;
            }
            String stop = step(l, d, c, 1f / slow(ticks(speed())));
            if (stop != null) {
                say(stop, true);
                retry = 40;
            }
        }

        /** One step of the work; part of a slice (1 = a whole one). Returns why it cannot go on, or null. */
        String step(ServerLevel l, TunnelPlan.Data d, TunnelPlan.Copy c, float add) {
            Direction dir = d.facing();
            var turn = c.turn(dir);
            if (!hold.isEmpty()) {
                if (digs()) hold.replaceAll(s -> {
                    bank(s);
                    return ItemStack.EMPTY;
                });
                hold.replaceAll(this::store);
                hold.removeIf(ItemStack::isEmpty);
                if (!hold.isEmpty()) return "The storage is full: add more, or void " + hold.get(0).getHoverName().getString() + ".";
            }
            if (!paid) {
                // quickly past what is finished already
                boolean same = true;
                for (int u = 0; u < c.h && same; u++) for (int r = 0; r < c.w && same; r++)
                    same = c.cell(done, r, u).state() == TunnelPlan.KEEP || l.getBlockState(TunnelPlan.cell(d, c, done, r, u)) == c.cell(done, r, u).state().rotate(turn);
                if (same) {
                    rails(l, d, c, dir);
                    next(l, d);
                    return null;
                }
                String stop = check(l, d, c, dir);
                if (stop != null) return stop;
                List<ItemStack> need = new ArrayList<>();
                for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                    TunnelPlan.Cell k = c.cell(done, r, u);
                    if (l.getBlockState(TunnelPlan.cell(d, c, done, r, u)) != k.state().rotate(turn)) for (ItemStack s : k.cost()) TunnelPlan.add(need, s, s.getCount());
                }
                String missing = missing(need);
                if (missing != null) return missing;
                for (ItemStack s : need) take(s, s.getCount(), false);
                paid = true;
                dug = 0;
                part = 0;
                fluids(l, d, c, dir);
                setChanged();
            }
            part += add;
            int all = c.w * c.h, until = Math.min(all, (int) Math.ceil(all * Math.min(1, part * 1.15f)));
            BlockState chip = null;
            while (dug < until) {   // from the top, row by row
                BlockPos p = TunnelPlan.cell(d, c, done, dug % c.w, c.h - 1 - dug / c.w);
                BlockState s = l.getBlockState(p);
                BlockState want = c.cell(done, dug % c.w, c.h - 1 - dug / c.w).state().rotate(turn);
                dug++;
                if (s.isAir() || s == want || want == TunnelPlan.KEEP) continue;
                chip = s;
                for (ItemStack x : Block.getDrops(s, l, p, l.getBlockEntity(p), null, new ItemStack(Items.NETHERITE_PICKAXE))) {
                    if (digs()) {
                        bank(x);
                        continue;
                    }
                    ItemStack rest = store(x);
                    if (!rest.isEmpty()) TunnelPlan.add(hold, rest, rest.getCount());
                }
                l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            BlockPos mid = TunnelPlan.cell(d, c, done, c.w / 2, c.h / 2);
            if (l.getGameTime() % 4 == 0) {
                if (chip != null) l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, chip), mid.getX() + 0.5, mid.getY(), mid.getZ() + 0.5, 24, c.w * 0.25, c.h * 0.25, c.w * 0.25, 0.1);
                l.playSound(null, mid, chip == null ? SoundEvents.GRINDSTONE_USE : chip.getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.7f, 0.6f);
            }
            say("Digging: " + (done + 1) + " of " + limit + " blocks.", false);
            if (part < 1) return null;
            // build it: full blocks first, then what hangs on them
            for (int pass = 0; pass < 2; pass++) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                TunnelPlan.Cell k = c.cell(done, r, u);
                BlockPos p = TunnelPlan.cell(d, c, done, r, u);
                BlockState want = k.state().rotate(turn);
                if (want.isAir() || want == TunnelPlan.KEEP || l.getBlockState(p) == want || want.isCollisionShapeFullBlock(l, p) == (pass == 1)) continue;
                BlockHelper.placeSchematicBlock(l, want, p, k.cost().isEmpty() ? ItemStack.EMPTY : k.cost().get(0).copy(), k.nbt() == null ? null : k.nbt().copy());
            }
            if (wet()) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {   // what ran in while it was open
                BlockPos p = TunnelPlan.cell(d, c, done, r, u);
                if (c.cell(done, r, u).state().isAir() && !l.getBlockState(p).getFluidState().isEmpty()) l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            if (digs()) stock.squeeze(l);
            rails(l, d, c, dir);
            l.playSound(null, mid, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1f, 0.7f);
            next(l, d);
            return null;
        }

        private boolean wet() {
            return builtIn() && BoreSchematic.piece(piece).wet();
        }

        /** The curves whose second end stands since this slice. */
        private void rails(ServerLevel l, TunnelPlan.Data d, TunnelPlan.Copy c, Direction dir) {
            int in = done % c.len, base = done - in;
            for (TunnelPlan.Rail k : c.rails) if (k.last() == in) join(l, TunnelPlan.cell(d, c, base + k.from()[0], k.from()[1], k.from()[2]), TunnelPlan.world(dir, k.fromAxis()),
                    TunnelPlan.cell(d, c, base + k.to()[0], k.to()[1], k.to()[2]), TunnelPlan.world(dir, k.toAxis()), k.girder(), k.material());
        }

        private static void join(ServerLevel l, BlockPos a, Vec3 axisA, BlockPos b, Vec3 axisB, boolean girder, String material) {
            l.getChunk(a);
            l.getChunk(b);
            var turn = com.simibubi.create.content.trains.track.TrackBlock.HAS_BE;
            for (BlockPos p : new BlockPos[] { a, b }) {
                BlockState s = l.getBlockState(p);
                if (!(s.getBlock() instanceof com.simibubi.create.content.trains.track.ITrackBlock) || !s.hasProperty(turn)) return;
                if (!s.getValue(turn)) l.setBlock(p, s.setValue(turn, true), Block.UPDATE_ALL);
            }
            if (!(l.getBlockEntity(a) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity one) || !(l.getBlockEntity(b) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity two)) return;
            BlockState sa = l.getBlockState(a), sb = l.getBlockState(b);
            var ta = (com.simibubi.create.content.trains.track.ITrackBlock) sa.getBlock();
            var tb = (com.simibubi.create.content.trains.track.ITrackBlock) sb.getBlock();
            var curve = new com.simibubi.create.content.trains.track.BezierConnection(net.createmod.catnip.data.Couple.create(a, b),
                    net.createmod.catnip.data.Couple.create(ta.getCurveStart(l, a, sa, axisA), tb.getCurveStart(l, b, sb, axisB)), net.createmod.catnip.data.Couple.create(axisA.normalize(), axisB.normalize()),
                    net.createmod.catnip.data.Couple.create(ta.getUpNormal(l, a, sa), tb.getUpNormal(l, b, sb)), true, girder, com.simibubi.create.content.trains.track.TrackMaterial.deserialize(material));
            one.addConnection(curve);
            two.addConnection(curve.secondary());
        }

        void next(ServerLevel l, TunnelPlan.Data d) {
            done++;
            paid = false;
            part = 0;
            dug = 0;
            setChanged();
            if (done >= limit && builtIn() && !then.isEmpty()) {   // the next one on the list, without stopping
                String was = BoreSchematic.piece(piece).title;
                behind();
                int[] x = then.remove(0);
                take(x[0], x[1]);
                say(was + " finished, now: " + BoreSchematic.piece(piece).title + ".", false);
                if (head != null) head.discard();   // it has another size
                head = null;
                l.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1f, 1.4f);
                String ring = ring();
                if (ring != null) {
                    stop(null);
                    say(ring, true);
                }
                return;
            }
            if (done >= limit) {
                stop(once && builtIn() ? "The " + BoreSchematic.piece(piece).title.toLowerCase(java.util.Locale.ROOT) + " is finished. Choose what comes next." : once ? "Done: " + done + " of " + d.len() + " blocks of the schematic." : "Done: " + done + " blocks of tunnel.");
                l.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1f, 1f);
                for (ServerPlayer p : l.players()) if (p.blockPosition().closerThan(TunnelPlan.cell(d.at(), d.facing(), done, 0, 0), 96) || p.blockPosition().closerThan(worldPosition, 64))
                    p.sendSystemMessage(Component.literal("Tunnel Bore: " + (once ? "the " + (builtIn() ? BoreSchematic.piece(piece).title.toLowerCase(java.util.Locale.ROOT) : "schematic") + " is built." : done + " blocks of tunnel are finished.")).withStyle(ChatFormatting.GOLD));
            }
        }

        /** Blocks the bore must not touch. */
        private String check(ServerLevel l, TunnelPlan.Data d, TunnelPlan.Copy c, Direction dir) {
            for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                BlockPos p = TunnelPlan.cell(d, c, done, r, u);
                if (c.cell(done, r, u).state() == TunnelPlan.KEEP) continue;
                if (l.isOutsideBuildHeight(p)) return "The tunnel would leave the world here.";
                BlockState s = l.getBlockState(p);
                if (s.getDestroySpeed(l, p) < 0 || p.equals(worldPosition)) return s.getBlock().getName().getString() + " is in the way and cannot be broken (" + p.toShortString() + ").";
                if (l.getBlockEntity(p) != null) {
                    if (BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("gravestone")) return "Somebody's grave is in the way (" + p.toShortString() + ").";
                    IItemHandler h = l.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
                    if (h != null) for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty())
                        return s.getBlock().getName().getString() + " with items in it is in the way (" + p.toShortString() + ").";
                }
            }
            return null;
        }

        /** Water and lava around the next two slices become rock before they can run in; loose sand above is held up. */
        private void fluids(ServerLevel l, TunnelPlan.Data d, TunnelPlan.Copy c, Direction dir) {
            if (wet()) {   // glass: only what is dug next is closed, the water outside stays
                for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                    if (c.cell(done + 1, r, u).state() == TunnelPlan.KEEP) continue;
                    BlockPos p = TunnelPlan.cell(d, c, done + 1, r, u);
                    BlockState s = l.getBlockState(p);
                    if (!s.getFluidState().isEmpty() && s.getCollisionShape(l, p).isEmpty()) l.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                return;
            }
            for (int a = 0; a <= 1; a++) for (int u = -1; u <= c.h; u++) for (int r = -1; r <= c.w; r++) {
                boolean inside = u >= 0 && u < c.h && r >= 0 && r < c.w;
                if (a == 0 && inside && c.cell(done, r, u).state() != TunnelPlan.KEEP) continue;
                BlockPos p = TunnelPlan.cell(d, c, done + a, r, u);
                BlockState s = l.getBlockState(p);
                if (!s.getFluidState().isEmpty() && s.getCollisionShape(l, p).isEmpty() || u == c.h && s.getBlock() instanceof FallingBlock)
                    l.setBlock(p, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        // ---------- storage ----------

        private List<IItemHandler> storage() {
            List<IItemHandler> out = new ArrayList<>();
            Direction back = getBlockState().getValue(HORIZONTAL_FACING).getOpposite();
            for (Direction s : Direction.values()) {
                if (s == back) continue;
                IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(s), s.getOpposite());
                if (h != null && !out.contains(h)) out.add(h);
            }
            return out;
        }

        int count(ItemStack s) {
            int n = 0;
            for (IItemHandler h : storage()) for (int i = 0; i < h.getSlots(); i++) if (ItemStack.isSameItem(h.getStackInSlot(i), s)) n += h.getStackInSlot(i).getCount();
            return n;
        }

        /** Takes up to that many out of the storage. */
        private int take(ItemStack s, int n, boolean simulate) {
            int got = 0;
            for (IItemHandler h : storage()) for (int i = 0; i < h.getSlots() && got < n; i++) while (got < n && ItemStack.isSameItem(h.getStackInSlot(i), s)) {
                int x = h.extractItem(i, n - got, simulate).getCount();
                got += x;
                if (x == 0 || simulate) break;
            }
            return got;
        }

        private String missing(List<ItemStack> need) {
            StringBuilder b = new StringBuilder();
            int kinds = 0;
            for (ItemStack s : need) {
                int have = take(s, s.getCount(), true);
                if (have >= s.getCount()) continue;
                if (++kinds <= 3) b.append(b.isEmpty() ? "" : ", ").append(s.getCount() - have).append("x ").append(s.getHoverName().getString());
            }
            return kinds == 0 ? null : (storage().isEmpty() ? "No storage next to the bore. Missing: " : "Missing: ") + b + (kinds > 3 ? " and " + (kinds - 3) + " more" : "") + ".";
        }

        /** Puts dug items away: voided, into the storage, and the rest comes back. */
        private ItemStack store(ItemStack s) {
            Boolean keep = voids.get(s.getItem());
            if (keep != null) {
                int room = keep ? Math.max(0, s.getMaxStackSize() - count(s)) : 0;
                if (room <= 0) return ItemStack.EMPTY;
                if (s.getCount() > room) s = s.copyWithCount(room);
            }
            for (IItemHandler h : storage()) {
                s = ItemHandlerHelper.insertItemStacked(h, s, false);
                if (s.isEmpty()) return s;
            }
            return s;
        }

        // ---------- the head ----------

        private static final net.minecraft.server.level.TicketType<ChunkPos> TICKET = net.minecraft.server.level.TicketType.create("ctccore_tunnel_bore",
                java.util.Comparator.comparingLong(ChunkPos::toLong), 100);

        private static void ticket(ServerLevel l, BlockPos p) {
            ChunkPos c = new ChunkPos(p);
            l.getChunkSource().addRegionTicket(TICKET, c, 2, c);
        }

        /** The part of this slice that is really dug: {first column, first row, width, height}. */
        private int[] slice(TunnelPlan.Copy c) {
            int r0 = c.w, r1 = -1, u0 = c.h, u1 = -1;
            for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) if (c.cell(done, r, u).state() != TunnelPlan.KEEP) {
                r0 = Math.min(r0, r);
                r1 = Math.max(r1, r);
                u0 = Math.min(u0, u);
                u1 = Math.max(u1, u);
            }
            return r1 < 0 ? new int[] { 0, 0, c.w, c.h } : new int[] { r0, u0, r1 - r0 + 1, u1 - u0 + 1 };
        }

        private void head(ServerLevel l, TunnelPlan.Data d, TunnelPlan.Copy c) {
            Direction dir = d.facing();
            int[] now = slice(c);
            Vec3 at = TunnelPlan.box(TunnelPlan.cell(d.at(), dir, 0, now[0] + c.shear * done, now[1]), dir, done, now[2], now[3], 1).getCenter();
            at = new Vec3(at.x, d.at().getY() + now[1], at.z).add(dir.getStepX() * (part - 0.5), 0, dir.getStepZ() * (part - 0.5));
            if (head == null || head.isRemoved()) {
                head = new BoreHead(CreateMachines.BORE_HEAD.get(), l);
                head.moveTo(at.x, at.y, at.z, dir.toYRot(), 0);
                head.setup(worldPosition, now[2], now[3], dir);
                l.addFreshEntity(head);
            }
            head.setPos(at);
            head.line(c.shear != 0 ? 0 : builtIn() ? offset + done : done);
            head.size(now[2], now[3]);
            head.turning(running && speed() != 0 && retry == 0 ? speed() : 0);
        }

        // ---------- the screen ----------

        /** For pictures. */
        public void picture(ServerPlayer p) {
            view(p, true);
        }

        void view(ServerPlayer p, boolean open) {
            viewers.put(p.getUUID(), viewers.containsKey(p.getUUID()) && !open ? viewers.get(p.getUUID()) : level.getGameTime());
            TunnelPlan.Data d = data();
            TunnelPlan.Copy c = d == null ? null : TunnelPlan.Store.get((ServerLevel) level).plan(d.plan());
            List<ItemStack> need = new ArrayList<>(), list = new ArrayList<>();
            List<Integer> have = new ArrayList<>(), keep = new ArrayList<>();
            if (c != null) for (ItemStack s : c.cost()) {
                if (need.size() >= 18) break;
                need.add(s.copyWithCount(1));
                have.add(s.getCount());
                have.add(count(s));
            }
            voids.forEach((i, k) -> {
                list.add(new ItemStack(i));
                keep.add(k ? 1 : 0);
            });
            List<ItemStack> in = new ArrayList<>(), into = new ArrayList<>();
            List<Long> many = new ArrayList<>();
            List<Integer> marks = new ArrayList<>();
            for (BoreStock.Slot s : stock.slots) {
                if (in.size() >= 400) break;
                Item to = s.one.isComponentsPatchEmpty() ? stock.bigger(level, s.one.getItem()) : null;
                in.add(s.one);
                many.add(s.n);
                into.add(to == null ? ItemStack.EMPTY : new ItemStack(to));
                marks.add((stock.pressed(s.one.getItem()) ? 1 : 0) | (to != null && BoreStock.ring(to) > cut ? BoreStock.ring(to) << 1 : 0));
            }
            PacketDistributor.sendToPlayer(p, new View(worldPosition, open, running, bad, done, limit, slow(ticks(speed())), status,
                    d == null || d.plan() == 0 ? "No plan" : (d.plan() < 0 ? BoreSchematic.piece(d.plan()).title + ", " : "") + d.w() + " x " + d.h() + " x " + d.len() + ", " + d.facing().getName(), need, have, list, keep,
                    once, d == null ? 0 : d.plan(), d == null ? worldPosition : d.at(), d == null ? 0 : d.dir(), d == null ? 0 : d.len(), line, route(), open(), in, many, into, marks));
        }

        void act(ServerPlayer p, int action, ItemStack s, int value) {
            if (p.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 64 || !p.mayBuild()) return;
            viewers.put(p.getUUID(), level.getGameTime());
            switch (action) {
                case Act.START -> {
                    if (running) stop("Stopped. Press Start to go on.");
                    else {
                        String no = start();
                        if (no != null) say(no, true);
                    }
                }
                case Act.MODE -> mode();
                case Act.PIECE -> browse(value == 1 ? 1 : -1);
                case Act.THEN -> then(-(value & 255), value >> 8);
                case Act.CLEAR -> then.clear();
                case Act.SIDE -> side();
                case Act.LEFT, Act.RIGHT -> nudge(action == Act.LEFT ? -1 : 1, 0);
                case Act.UP, Act.DOWN -> nudge(0, action == Act.UP ? 1 : -1);
                case Act.LENGTH -> {   // Tunnel Mode only, a schematic is always built whole
                    if (!once) limit = Math.max(1, Math.min(MAX_TUNNEL, value));
                }
                case Act.VOID -> {   // not in the list -> void all -> keep one stack -> not in the list
                    if (s.isEmpty()) return;
                    Boolean now = voids.get(s.getItem());
                    if (now == null) {
                        if (voids.size() < VOIDS) voids.put(s.getItem(), false);
                    } else if (!now) voids.put(s.getItem(), true);
                    else voids.remove(s.getItem());
                }
                case Act.PRESS -> {
                    if (s.isEmpty() || stock.bigger(level, s.getItem()) == null) return;
                    stock.press.put(s.getItem(), !stock.pressed(s.getItem()));
                    stock.squeeze(level);
                }
                case Act.TAKE -> give(p, s, value);
                case Act.UNVOID -> voids.remove(s.getItem());
                default -> { }
            }
            setChanged();
            if (action != Act.STAY) view(p, false);
        }

        // ---------- saving ----------

        @Override
        protected void write(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.write(tag, lookup, clientPacket);
            tag.putBoolean("running", running);
            if (clientPacket) {
                tag.putBoolean("full", !stock.isEmpty());
                return;
            }
            tag.put("stock", stock.save(lookup));
            if (!plan.isEmpty()) tag.put("plan", plan.save(lookup));
            tag.putInt("done", done);
            tag.putInt("cut", cut);
            tag.putInt("limit", limit);
            tag.putBoolean("once", once);
            tag.putInt("piece", piece);
            tag.putInt("offset", offset);
            tag.putInt("line", line);
            tag.put("bend", net.minecraft.nbt.NbtUtils.writeBlockPos(bend));
            tag.putInt("way", way);
            tag.putInt("slant", slant);
            tag.putIntArray("ends", ends.stream().flatMapToInt(java.util.Arrays::stream).toArray());
            tag.putIntArray("then", then.stream().flatMapToInt(java.util.Arrays::stream).toArray());
            tag.putInt("side", side);
            tag.putInt("up", up);
            tag.putInt("dug", dug);
            tag.putFloat("part", part);
            tag.putBoolean("paid", paid);
            tag.putString("status", status);
            ListTag v = new ListTag();
            voids.forEach((i, k) -> {
                CompoundTag t = new CompoundTag();
                t.putString("item", BuiltInRegistries.ITEM.getKey(i).toString());
                t.putBoolean("keep", k);
                v.add(t);
            });
            tag.put("voids", v);
            ListTag o = new ListTag();
            for (ItemStack s : hold) if (!s.isEmpty()) for (int n = s.getCount(); n > 0; n -= 64) o.add(s.copyWithCount(Math.min(64, n)).save(lookup));
            tag.put("hold", o);
        }

        @Override
        protected void read(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.read(tag, lookup, clientPacket);
            running = tag.getBoolean("running");
            if (clientPacket) {
                wasFull = tag.getBoolean("full");
                return;
            }
            stock.load(tag.getCompound("stock"), lookup);
            plan = tag.contains("plan") ? ItemStack.parse(lookup, tag.get("plan")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
            done = tag.getInt("done");
            limit = tag.contains("limit") ? tag.getInt("limit") : 256;
            once = tag.getBoolean("once");
            cut = Math.max(0, Math.min(3, tag.getInt("cut")));
            piece = tag.contains("piece") && BoreSchematic.piece(tag.getInt("piece")) != null ? tag.getInt("piece") : TunnelPlan.METRO;
            offset = tag.getInt("offset");
            line = tag.contains("line") ? tag.getInt("line") : offset;
            bend = net.minecraft.nbt.NbtUtils.readBlockPos(tag, "bend").orElse(BlockPos.ZERO);
            way = tag.getInt("way");
            slant = tag.getInt("slant");
            ends.clear();
            int[] open = tag.getIntArray("ends");
            for (int i = 0; i + 5 < open.length; i += 6) ends.add(java.util.Arrays.copyOfRange(open, i, i + 6));
            then.clear();
            int[] list = tag.getIntArray("then");
            for (int i = 0; i + 1 < list.length; i += 2) if (BoreSchematic.piece(list[i]) != null) then.add(new int[] { list[i], list[i + 1] });
            side = tag.getInt("side");
            up = tag.getInt("up");
            dug = tag.getInt("dug");
            part = tag.getFloat("part");
            paid = tag.getBoolean("paid");
            if (tag.contains("status")) status = tag.getString("status");
            voids.clear();
            for (Tag t : tag.getList("voids", Tag.TAG_COMPOUND)) {
                Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(((CompoundTag) t).getString("item")));
                if (i != Items.AIR) voids.put(i, ((CompoundTag) t).getBoolean("keep"));
            }
            hold.clear();
            for (Tag t : tag.getList("hold", Tag.TAG_COMPOUND)) ItemStack.parse(lookup, t).ifPresent(s -> TunnelPlan.add(hold, s, s.getCount()));
        }

        @Override
        public void remove() {
            if (head != null) head.discard();
            super.remove();
        }
    }

    // ================= network =================

    /** What the screen shows. need: one of every item, have: count for one piece, count in the storage, and so on. stock: what is in the bore itself, many: how many, into: what nine of them press into, marks: 1 = pressed, 2 * ring = the Cutter Ring it needs first. */
    public record View(BlockPos pos, boolean open, boolean running, boolean bad, int done, int limit, int ticks, String status, String plan, List<ItemStack> need, List<Integer> have,
            List<ItemStack> voids, List<Integer> keep, boolean once, int id, BlockPos at, int dir, int len, int offset, String route, boolean ends,
            List<ItemStack> stock, List<Long> many, List<ItemStack> into, List<Integer> marks) implements CustomPacketPayload {
        public static final Type<View> TYPE = new Type<>(CtcCore.id("bore_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = new StreamCodec<>() {
            @Override
            public View decode(RegistryFriendlyByteBuf b) {
                return new View(b.readBlockPos(), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(), b.readUtf(),
                        ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b), b.readList(x -> x.readVarInt()), ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b), b.readList(x -> x.readVarInt()),
                        b.readBoolean(), b.readVarInt(), b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(), b.readBoolean(),
                        ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b), b.readList(x -> x.readVarLong()), ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(b), b.readList(x -> x.readVarInt()));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf b, View v) {
                b.writeBlockPos(v.pos).writeBoolean(v.open).writeBoolean(v.running).writeBoolean(v.bad);
                b.writeVarInt(v.done).writeVarInt(v.limit).writeVarInt(v.ticks).writeUtf(v.status).writeUtf(v.plan);
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, v.need);
                b.writeCollection(v.have, (x, i) -> x.writeVarInt(i));
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, v.voids);
                b.writeCollection(v.keep, (x, i) -> x.writeVarInt(i));
                b.writeBoolean(v.once).writeVarInt(v.id).writeBlockPos(v.at).writeVarInt(v.dir).writeVarInt(v.len).writeVarInt(v.offset).writeUtf(v.route).writeBoolean(v.ends);
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, v.stock);
                b.writeCollection(v.many, (x, i) -> x.writeVarLong(i));
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(b, v.into);
                b.writeCollection(v.marks, (x, i) -> x.writeVarInt(i));
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Act(BlockPos pos, int action, ItemStack item, int value) implements CustomPacketPayload {
        public static final int STAY = 0, START = 1, VOID = 4, UNVOID = 5, MODE = 6, LENGTH = 7, LEFT = 9, RIGHT = 10, UP = 11, DOWN = 12, PIECE = 13, THEN = 14, CLEAR = 15, SIDE = 16, PRESS = 17, TAKE = 18;
        public static final Type<Act> TYPE = new Type<>(CtcCore.id("bore_act"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Act::pos, net.minecraft.network.codec.ByteBufCodecs.VAR_INT,
                Act::action, ItemStack.OPTIONAL_STREAM_CODEC, Act::item, net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Act::value, Act::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The client asks once for the blocks of a plan (to draw it). */
    public record Ask(int id) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(CtcCore.id("bore_ask"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Ask::id, Ask::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** The blocks of a plan: states = the kinds, at = which kind stands in which cell (along the tunnel, up, to the right). */
    public record Model(int id, int w, int h, int len, int dir, int shear, int[] states, int[] at) implements CustomPacketPayload {
        public static final Type<Model> TYPE = new Type<>(CtcCore.id("bore_model"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Model> CODEC = new StreamCodec<>() {
            @Override
            public Model decode(RegistryFriendlyByteBuf b) {
                return new Model(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByte(), b.readVarIntArray(), b.readVarIntArray());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf b, Model m) {
                b.writeVarInt(m.id).writeVarInt(m.w).writeVarInt(m.h).writeVarInt(m.len).writeVarInt(m.dir).writeByte(m.shear).writeVarIntArray(m.states).writeVarIntArray(m.at);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static Model model(ServerLevel l, int id) {
        TunnelPlan.Copy c = TunnelPlan.Store.get(l).plan(id);
        return c == null ? null : new Model(id, c.w, c.h, c.len, c.dir.get2DDataValue(), c.shear, c.cells.stream().mapToInt(x -> Block.getId(x.state())).toArray(), c.at);
    }

    static void payloads(net.neoforged.neoforge.network.registration.PayloadRegistrar r) {
        r.playToClient(View.TYPE, View.CODEC, (v, c) -> c.enqueueWork(() -> dev.stentik.ctccore.client.BoreScreen.show(v)));
        r.playToServer(Act.TYPE, Act.CODEC, TunnelBore::handle);
        r.playToClient(Model.TYPE, Model.CODEC, (m, c) -> c.enqueueWork(() -> dev.stentik.ctccore.client.BoreGhost.got(m)));
        r.playToServer(Ask.TYPE, Ask.CODEC, (a, c) -> c.enqueueWork(() -> {
            Model m = c.player() instanceof ServerPlayer p ? model(p.serverLevel(), a.id) : null;
            if (m != null) PacketDistributor.sendToPlayer((ServerPlayer) c.player(), m);
        }));
    }

    private static void handle(Act a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && p.level().isLoaded(a.pos) && p.level().getBlockEntity(a.pos) instanceof BE be) be.act(p, a.action, a.item, a.value);
        });
    }

    // ================= CI =================

    /** For pictures: a bore at work after the piece between two corners, with everything it needs next to it. */
    public static void demo(ServerLevel l, BlockPos at, BlockPos a, BlockPos b, Direction dir, BlockPos start, int ahead) {
        if (!(TunnelPlan.copy(l, a, b, dir) instanceof TunnelPlan.Copy c)) return;
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(at.above(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(at.east(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        if (!(l.getBlockEntity(at) instanceof BE be)) return;
        int i = 0;
        for (ItemStack s : c.cost()) for (int n = s.getCount(); n > 0; n -= 64) if (i < 54 && l.getBlockEntity(i < 27 ? at.above() : at.east()) instanceof net.minecraft.world.Container x) x.setItem(i++ % 27, s.copyWithCount(Math.min(64, n)));
        ItemStack plan = new ItemStack(CreateMachines.PLAN.get());
        plan.set(TunnelPlan.DATA.get(), new TunnelPlan.Data(TunnelPlan.Store.get(l).put(c), l.dimension().location().toString(), start, dir.get2DDataValue(), c.w, c.h, c.len));
        be.setPlan(plan);
        for (Item x : new Item[] { Items.COBBLESTONE, Items.DIRT, Items.GRANITE }) be.voids.put(x, x == Items.COBBLESTONE);
        be.done = ahead;
        be.show = 40;
        be.start();
    }

    /** Copies a small piece with track, stairs and a lantern, lets the bore build two more of them out of a chest, east and then turned to the south. */
    static String selfTest(ServerLevel l, BlockPos o) {
        for (int x = -2; x <= 4; x++) for (int z = -2; z <= 4; z++) l.getChunk((o.getX() >> 4) + x, (o.getZ() >> 4) + z);
        for (BlockPos p : BlockPos.betweenClosed(o.offset(-6, -3, -6), o.offset(40, 9, 40))) l.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockState track = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:track")).defaultBlockState();
        for (int a = 0; a < 3; a++) for (int r = 0; r < 5; r++) for (int u = 0; u < 5; u++) {
            boolean wall = r == 0 || r == 4 || u == 0 || u == 4;
            BlockState s = wall ? (a == 1 ? Blocks.STONE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState() : Blocks.AIR.defaultBlockState();
            if (r == 1 && u == 1) s = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.NORTH);
            if (r == 2 && u == 1) s = track.setValue(com.simibubi.create.content.trains.track.TrackBlock.SHAPE, com.simibubi.create.content.trains.track.TrackShape.XO);
            if (r == 2 && u == 3 && a == 1) s = Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
            l.setBlock(TunnelPlan.cell(o, Direction.EAST, a, r, u), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        Object made = TunnelPlan.copy(l, o, o.offset(2, 4, 4), Direction.EAST);
        if (!(made instanceof TunnelPlan.Copy c)) return "copy: " + made;
        if (c.w != 5 || c.h != 5 || c.len != 3) return "size " + c.w + " " + c.h + " " + c.len;
        int id = TunnelPlan.Store.get(l).put(c);
        CompoundTag saved = TunnelPlan.Store.get(l).save(new CompoundTag(), l.registryAccess());
        TunnelPlan.Copy again = TunnelPlan.Store.load(saved, l.registryAccess()).plan(id);
        if (again == null || again.cells.size() != c.cells.size() || again.cost().size() != c.cost().size()) return "the plan does not survive saving";
        BlockPos at = o.offset(-3, 1, 2), chest = at.above();
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (!(l.getBlockEntity(at) instanceof BE be) || !(l.getBlockEntity(chest) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box)) return "no bore";
        for (Direction dir : new Direction[] { Direction.EAST, Direction.SOUTH }) {
            BlockPos start = dir == Direction.EAST ? o.offset(3, 0, 0) : o.offset(20, 0, 8);
            ItemStack plan = new ItemStack(CreateMachines.PLAN.get());
            plan.set(TunnelPlan.DATA.get(), new TunnelPlan.Data(id, l.dimension().location().toString(), start, dir.get2DDataValue(), 5, 5, 3));
            be.setPlan(plan);
            be.limit = 6;
            String no = be.start();
            if (no != null) return no;
            box.clearContent();
            be.voids.clear();
            be.voids.put(Items.COBBLESTONE, true);
            if (be.step(l, be.data(), c, 1) == null) return "it built without material";
            int slot = 0;
            for (ItemStack s : c.cost()) box.setItem(slot++, s.copyWithCount(s.getCount() * 2));
            l.setBlock(TunnelPlan.cell(start, dir, 4, 5, 2), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int i = 0; i < 40 && be.running; i++) {
                String s = be.step(l, be.data(), c, 0.5f);
                if (s != null) return dir + ": " + s;
            }
            if (be.running) return "not finished: " + be.done;
            for (int a = 0; a < 6; a++) for (int r = 0; r < 5; r++) for (int u = 0; u < 5; u++) {
                BlockState is = l.getBlockState(TunnelPlan.cell(start, dir, a, r, u)), want = c.cell(a, r, u).state().rotate(c.turn(dir));
                if (is.getBlock() != want.getBlock() || is.is(Blocks.STONE_BRICK_STAIRS) && is != want) return dir + " " + a + " " + r + " " + u + ": " + is + " instead of " + want;
            }
            if (!l.getBlockState(TunnelPlan.cell(start, dir, 4, 5, 2)).is(Blocks.COBBLESTONE)) return "water was not walled off";
            int cobble = box.countItem(Items.COBBLESTONE);
            if (cobble != 64) return "cobblestone: " + cobble + " (one stack should stay)";
            for (ItemStack s : c.cost()) if (box.countItem(s.getItem()) != 0) return "left over: " + s;
        }
        l.setBlock(TunnelPlan.cell(o.offset(20, 0, 8), Direction.SOUTH, 6, 2, 2), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        be.limit = 12;
        be.start();
        String rock = be.step(l, be.data(), c, 1);
        if (rock == null || !rock.contains("cannot be broken")) return "bedrock: " + rock;
        l.removeBlock(at, false);
        l.removeBlock(chest, false);
        return null;
    }
}
