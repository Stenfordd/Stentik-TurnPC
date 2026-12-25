package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/**
 * 3.3 Tunnel Plan: a copy of one finished piece of a tunnel for the Tunnel Bore. Right-click two opposite corners of the
 * piece, the second one while you look the way the tunnel goes on: the bore continues right behind that piece. Sneak +
 * right-click a block sets another start (that block is the lower left corner, in the way you look). The blocks are kept in
 * the world ({@link Store}), the item only knows the number of its plan, its size and the start.
 */
public class TunnelPlan extends Item {
    /** METRO = the plan that is built in: the CtC metro. */
    public static final int MAX = 32, MAX_LENGTH = 64, METRO = -1;
    /** In a built-in piece: whatever stands there stays. */
    static final BlockState KEEP = net.minecraft.world.level.block.Blocks.STRUCTURE_VOID.defaultBlockState();

    /** On the item: the first corner while it is being copied (plan 0), then the plan, its size and where the bore starts. */
    public record Data(int plan, String dim, BlockPos at, int dir, int w, int h, int len) {
        public static final Codec<Data> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("plan").forGetter(Data::plan), Codec.STRING.fieldOf("dim").forGetter(Data::dim),
                BlockPos.CODEC.fieldOf("at").forGetter(Data::at), Codec.INT.fieldOf("dir").forGetter(Data::dir), Codec.INT.fieldOf("w").forGetter(Data::w),
                Codec.INT.fieldOf("h").forGetter(Data::h), Codec.INT.fieldOf("len").forGetter(Data::len)).apply(i, Data::new));

        public Direction facing() {
            return Direction.from2DDataValue(dir);
        }
    }

    public static java.util.function.Supplier<net.minecraft.core.component.DataComponentType<Data>> DATA;

    static void init() {
        DATA = CtcCore.COMPONENTS.register("tunnel_plan", () -> net.minecraft.core.component.DataComponentType.<Data>builder().persistent(Data.CODEC)
                .networkSynchronized(ByteBufCodecs.fromCodec(Data.CODEC)).build());
    }

    public TunnelPlan(Properties p) {
        super(p);
    }

    // ================= the copied piece =================

    /** One kind of cell: a block, what has to be known about it (copycats ...) and the items it costs. */
    record Cell(BlockState state, CompoundTag nbt, List<ItemStack> cost) {
    }

    /** 3.5: a curve of track between two cells {along, right, up}; the axes say which way it leaves each of them. */
    record Rail(int[] from, net.minecraft.world.phys.Vec3 fromAxis, int[] to, net.minecraft.world.phys.Vec3 toAxis, boolean girder, String material) {
        /** The slice after which both ends stand. */
        int last() {
            return Math.max(from[0], to[0]);
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putIntArray("from", from);
            t.putIntArray("to", to);
            t.put("fromAxis", net.createmod.catnip.math.VecHelper.writeNBT(fromAxis));
            t.put("toAxis", net.createmod.catnip.math.VecHelper.writeNBT(toAxis));
            t.putBoolean("girder", girder);
            t.putString("material", material);
            return t;
        }

        static Rail load(CompoundTag t) {
            return new Rail(t.getIntArray("from"), net.createmod.catnip.math.VecHelper.readNBT(t.getList("fromAxis", Tag.TAG_DOUBLE)), t.getIntArray("to"),
                    net.createmod.catnip.math.VecHelper.readNBT(t.getList("toAxis", Tag.TAG_DOUBLE)), t.getBoolean("girder"), t.getString("material"));
        }
    }

    /** a runs along the tunnel, r to the right and u up. */
    static final class Copy {
        int w, h, len;
        /** At 45 degrees: how far to the right every slice stands from the one before. */
        int shear;
        Direction dir = Direction.NORTH;
        final List<Cell> cells = new ArrayList<>();
        final List<Rail> rails = new ArrayList<>();
        int[] at = new int[0];

        Cell cell(int a, int r, int u) {
            return cells.get(at[(Math.floorMod(a, len) * h + u) * w + r]);
        }

        /** What a whole piece costs. */
        List<ItemStack> cost() {
            List<ItemStack> out = new ArrayList<>();
            int[] n = new int[cells.size()];
            for (int i : at) n[i]++;
            for (int i = 0; i < n.length; i++) for (ItemStack s : cells.get(i).cost) add(out, s, s.getCount() * n[i]);
            out.sort((x, y) -> y.getCount() - x.getCount());
            return out;
        }

        Rotation turn(Direction to) {
            return switch (Math.floorMod(to.get2DDataValue() - dir.get2DDataValue(), 4)) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };
        }
    }

    static void add(List<ItemStack> out, ItemStack s, int count) {
        for (ItemStack o : out) if (ItemStack.isSameItemSameComponents(o, s)) {
            o.grow(count);
            return;
        }
        out.add(s.copyWithCount(count));
    }

    /** The cell (a slices ahead, r to the right, u up) of a tunnel that starts at this lower left corner. */
    public static BlockPos cell(BlockPos start, Direction dir, int a, int r, int u) {
        return start.relative(dir, a).relative(dir.getClockWise(), r).above(u);
    }

    /** The same with a slanted plan. */
    static BlockPos cell(Data d, Copy c, int a, int r, int u) {
        return cell(d.at, d.facing(), a, r + c.shear * a, u);
    }

    public static final class Store extends SavedData {
        private final Map<Integer, Copy> plans = new HashMap<>();
        private int next = 1;

        static Store get(ServerLevel l) {
            return l.getServer().overworld().getDataStorage().computeIfAbsent(new Factory<>(Store::new, Store::load, null), "ctccore_tunnel_plans");
        }

        Copy plan(int id) {
            return id < 0 ? BoreSchematic.built(id) : plans.get(id);
        }

        int put(Copy c) {
            plans.put(next, c);
            setDirty();
            return next++;
        }

        static Store load(CompoundTag tag, HolderLookup.Provider reg) {
            Store s = new Store();
            var blocks = reg.lookupOrThrow(Registries.BLOCK);
            for (Tag x : tag.getList("plans", Tag.TAG_COMPOUND)) {
                CompoundTag t = (CompoundTag) x;
                Copy c = new Copy();
                c.w = t.getInt("w");
                c.h = t.getInt("h");
                c.len = t.getInt("len");
                c.dir = Direction.from2DDataValue(t.getInt("dir"));
                c.at = t.getIntArray("at");
                for (Tag y : t.getList("cells", Tag.TAG_COMPOUND)) {
                    CompoundTag k = (CompoundTag) y;
                    List<ItemStack> cost = new ArrayList<>();
                    for (Tag z : k.getList("cost", Tag.TAG_COMPOUND)) ItemStack.parse(reg, z).ifPresent(cost::add);
                    c.cells.add(new Cell(NbtUtils.readBlockState(blocks, k.getCompound("state")), k.contains("nbt") ? k.getCompound("nbt") : null, cost));
                }
                for (Tag y : t.getList("rails", Tag.TAG_COMPOUND)) c.rails.add(Rail.load((CompoundTag) y));
                s.plans.put(t.getInt("id"), c);
            }
            s.next = Math.max(1, tag.getInt("next"));
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            ListTag l = new ListTag();
            plans.forEach((id, c) -> {
                CompoundTag t = new CompoundTag();
                t.putInt("id", id);
                t.putInt("w", c.w);
                t.putInt("h", c.h);
                t.putInt("len", c.len);
                t.putInt("dir", c.dir.get2DDataValue());
                t.putIntArray("at", c.at);
                ListTag cells = new ListTag();
                for (Cell k : c.cells) {
                    CompoundTag o = new CompoundTag();
                    o.put("state", NbtUtils.writeBlockState(k.state));
                    if (k.nbt != null) o.put("nbt", k.nbt);
                    ListTag cost = new ListTag();
                    for (ItemStack s : k.cost) if (!s.isEmpty()) cost.add(s.save(reg));
                    o.put("cost", cost);
                    cells.add(o);
                }
                t.put("cells", cells);
                ListTag rails = new ListTag();
                for (Rail k : c.rails) rails.add(k.save());
                t.put("rails", rails);
                l.add(t);
            });
            tag.put("plans", l);
            tag.putInt("next", next);
            return tag;
        }
    }

    /** Copies what stands between two corners. Returns the copy, or a sentence that says what is wrong. */
    static Object copy(ServerLevel l, BlockPos a, BlockPos b, Direction dir) {
        return copy(l, l, a, b, dir);
    }

    /** src = where the blocks are: the world itself or a schematic (BoreSchematic). */
    static Object copy(ServerLevel l, net.minecraft.world.level.BlockGetter src, BlockPos a, BlockPos b, Direction dir) {
        return copy(l, src, a, b, dir, false);
    }

    static Object copy(ServerLevel l, net.minecraft.world.level.BlockGetter src, BlockPos a, BlockPos b, Direction dir, boolean anySize) {
        BlockPos lo = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ())),
                hi = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        int dx = hi.getX() - lo.getX() + 1, dz = hi.getZ() - lo.getZ() + 1;
        Copy c = new Copy();
        c.dir = dir;
        c.len = dir.getAxis() == Direction.Axis.X ? dx : dz;
        c.w = dir.getAxis() == Direction.Axis.X ? dz : dx;
        c.h = hi.getY() - lo.getY() + 1;
        if (!anySize && (c.w > MAX || c.h > MAX)) return "Too big: a tunnel can be up to " + MAX + " blocks wide and high (this is " + c.w + " x " + c.h + ").";
        if (!anySize && c.len > MAX_LENGTH) return "Too long: one piece can be up to " + MAX_LENGTH + " blocks long (this is " + c.len + ").";
        if (c.w < 2 || c.h < 2) return "Too small: click two opposite corners of the whole tunnel piece.";
        BlockPos start = corner(lo, hi, dir);
        c.at = new int[c.w * c.h * c.len];
        Map<String, Integer> known = new LinkedHashMap<>();
        for (int i = 0, s = 0; s < c.len; s++) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++, i++) {
            BlockPos p = cell(start, dir, s, r, u);
            BlockState st = src.getBlockState(p);
            BlockEntity be = src.getBlockEntity(p);
            if (st.getBlock() instanceof com.simibubi.create.content.trains.track.FakeTrackBlock) st = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();   // where a curve runs
            if (!st.getFluidState().isEmpty() && st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) st = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            CompoundTag nbt = TunnelBore.data(l, st, be);
            String key = st + "|" + nbt;
            Integer k = known.get(key);
            if (k == null) {
                List<ItemStack> cost = TunnelBore.cost(st, be);
                if (cost == null) return "The bore cannot build " + st.getBlock().getName().getString() + " (at " + p.toShortString() + ").";
                known.put(key, k = c.cells.size());
                // the curves of a track are laid when both of its ends stand
                if (nbt != null && be instanceof com.simibubi.create.content.trains.track.TrackBlockEntity) nbt = null;
                c.cells.add(new Cell(st, nbt, cost));
            }
            if (be instanceof com.simibubi.create.content.trains.track.TrackBlockEntity track) for (var x : track.getConnections().values()) {
                int[] to = local(start, dir, x.getKey());
                if (!x.isPrimary() || to[0] < 0 || to[1] < 0 || to[2] < 0 || to[0] >= c.len || to[1] >= c.w || to[2] >= c.h) continue;
                c.rails.add(new Rail(new int[] { s, r, u }, local(dir, x.axes.getFirst()), to, local(dir, x.axes.getSecond()), x.hasGirder, x.getMaterial().id.toString()));
            }
            c.at[i] = k;
        }
        return c;
    }

    /** A place in the world as {along, right, up} of a tunnel that starts at this corner: the way back of {@link #cell}. */
    static int[] local(BlockPos start, Direction dir, BlockPos p) {
        BlockPos d = p.subtract(start);
        Direction right = dir.getClockWise();
        return new int[] { d.getX() * dir.getStepX() + d.getZ() * dir.getStepZ(), d.getX() * right.getStepX() + d.getZ() * right.getStepZ(), d.getY() };
    }

    /** A direction as x = to the right, y = up, z = along the tunnel. */
    private static net.minecraft.world.phys.Vec3 local(Direction dir, net.minecraft.world.phys.Vec3 v) {
        Direction right = dir.getClockWise();
        return new net.minecraft.world.phys.Vec3(v.x * right.getStepX() + v.z * right.getStepZ(), v.y, v.x * dir.getStepX() + v.z * dir.getStepZ());
    }

    static net.minecraft.world.phys.Vec3 world(Direction dir, net.minecraft.world.phys.Vec3 v) {
        Direction right = dir.getClockWise();
        return new net.minecraft.world.phys.Vec3(v.x * right.getStepX() + v.z * dir.getStepX(), v.y, v.x * right.getStepZ() + v.z * dir.getStepZ());
    }

    /** The lower left corner of the near end, looking along dir. */
    static BlockPos corner(BlockPos lo, BlockPos hi, Direction dir) {
        Direction right = dir.getClockWise();
        int x = dir.getStepX() + right.getStepX() > 0 ? lo.getX() : hi.getX(), z = dir.getStepZ() + right.getStepZ() > 0 ? lo.getZ() : hi.getZ();
        return new BlockPos(x, lo.getY(), z);
    }

    // ================= the item =================

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (ctx.getPlayer() == null) return InteractionResult.PASS;
        if (level.getBlockEntity(ctx.getClickedPos()) instanceof TunnelBore.BE && !ctx.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;   // goes into the bore
        if (!(level instanceof ServerLevel l) || !(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        ItemStack s = ctx.getItemInHand();
        Data d = s.get(DATA.get());
        BlockPos at = ctx.getClickedPos();
        String dim = l.dimension().location().toString();
        if (d != null && d.plan > 0) {
            if (!p.isShiftKeyDown()) {
                say(p, "This plan is ready: put it into a Tunnel Bore. Sneak + right-click sets another start.", ChatFormatting.GRAY);
                return InteractionResult.SUCCESS;
            }
            s.set(DATA.get(), new Data(d.plan, dim, at.immutable(), p.getDirection().get2DDataValue(), d.w, d.h, d.len));
            say(p, "New start set, " + p.getDirection().getName() + ". The outline shows the next piece.", ChatFormatting.GOLD);
            outline(p, s);
            return InteractionResult.SUCCESS;
        }
        if (d == null || !d.dim.equals(dim) || d.at.distManhattan(at) > MAX * 2 + MAX_LENGTH) {
            s.set(DATA.get(), new Data(0, dim, at.immutable(), 0, 0, 0, 0));
            say(p, "First corner set. Now right-click the opposite corner, looking the way the tunnel goes on.", ChatFormatting.GOLD);
            l.playSound(null, at, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5f, 1.2f);
            return InteractionResult.SUCCESS;
        }
        Direction dir = p.getDirection();
        Object made = copy(l, d.at, at, dir);
        if (!(made instanceof Copy c)) {
            s.remove(DATA.get());
            say(p, (String) made, ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }
        BlockPos lo = new BlockPos(Math.min(d.at.getX(), at.getX()), Math.min(d.at.getY(), at.getY()), Math.min(d.at.getZ(), at.getZ())),
                hi = new BlockPos(Math.max(d.at.getX(), at.getX()), Math.max(d.at.getY(), at.getY()), Math.max(d.at.getZ(), at.getZ()));
        s.set(DATA.get(), new Data(Store.get(l).put(c), dim, corner(lo, hi, dir).relative(dir, c.len), dir.get2DDataValue(), c.w, c.h, c.len));
        say(p, "Copied " + c.w + " x " + c.h + " x " + c.len + ". The bore goes on " + dir.getName() + ", right behind this piece.", ChatFormatting.GREEN);
        l.playSound(null, at, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
        outline(p, s);
        return InteractionResult.SUCCESS;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player.isShiftKeyDown() && s.has(DATA.get())) {
            if (!level.isClientSide) {
                s.remove(DATA.get());
                player.displayClientMessage(Component.literal("The plan is empty again.").withStyle(ChatFormatting.GRAY), true);
            }
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }
        return net.minecraft.world.InteractionResultHolder.pass(s);
    }

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    static AABB box(BlockPos start, Direction dir, int from, int w, int h, int len) {
        BlockPos a = cell(start, dir, from, 0, 0), b = cell(start, dir, from + len - 1, w - 1, h - 1);
        return new AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1,
                Math.max(a.getZ(), b.getZ()) + 1);
    }

    static void outline(ServerPlayer p, ItemStack s) {
        Data d = s.get(DATA.get());
        if (d == null || !d.dim.equals(p.level().dimension().location().toString()) || d.at.distSqr(p.blockPosition()) > 160 * 160) return;
        if (d.plan > 0) Guide.boxes(p, List.of(box(d.at, d.facing(), 0, d.w, d.h, d.len)), 0xFFB040, 60);
        else Guide.boxes(p, List.of(new AABB(d.at)), 0x58D8FF, 60);
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean selected) {
        if (selected && e instanceof ServerPlayer p && p.tickCount % 40 == 0 && s.has(DATA.get())) outline(p, s);
    }

    @Override
    public boolean isFoil(ItemStack s) {
        Data d = s.get(DATA.get());
        return d != null && d.plan > 0;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
        Data d = s.get(DATA.get());
        if (d == null || d.plan == 0) {
            lines.add(Component.literal("Right-click two opposite corners of a finished tunnel piece,").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("the second one while you look the way the tunnel goes on.").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(Component.literal(d.w + " wide, " + d.h + " high, " + d.len + " long, going " + d.facing().getName()).withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("Put it into a Tunnel Bore.").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Sneak + right-click a block: start there (lower left corner). In the air: clear.").withStyle(ChatFormatting.DARK_GRAY));
    }
}
