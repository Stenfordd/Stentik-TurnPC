package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 3.1 Wall Breacher: blows a lasting passage through the Wall and the land around it where nothing can be built (13 blocks
 * on the base side, 53 on the Wilds side). Used from the hand anywhere close enough to the Wall, also underground: the
 * floor of the passage is where the player stands. First click shows the outline, the second starts a 10 s countdown.
 * Free inside: 11 wide and 9 high. There players can place and break anything (tracks, lamps); the walls of the passage,
 * its asphalt and the Wall itself do not break. Built from Gemini's modules (data/ctccore/structure/breach), 15 wide.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class WallBreach {
    /** From the line of the Wall: 14 blocks into the base, 54 out into the Wilds. */
    static final int BASE = WallWorks.HALF + WallWorks.NO_BUILD + 1, WILDS = WallWorks.HALF + WallWorks.BELT + 1, LENGTH = BASE + WILDS + 1;
    static final int WIDTH = 15, MID = 7, HEIGHT = 9, APART = 100;
    static final int ROAD = 0, TUNNEL = 1, BRIDGE = 2;

    // ---------- blocks and item ----------

    /** A line on the road: it lies along x or z; the edge line is on one side ("flip" = the other one). */
    public static class Marked extends Block {
        public static final BooleanProperty FLIP = BooleanProperty.create("flip");

        public Marked(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_AXIS, net.minecraft.core.Direction.Axis.Z).setValue(FLIP, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(BlockStateProperties.HORIZONTAL_AXIS, FLIP);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, ctx.getHorizontalDirection().getAxis());
        }

        @Override
        protected BlockState rotate(BlockState s, Rotation r) {
            if (r != Rotation.CLOCKWISE_90 && r != Rotation.COUNTERCLOCKWISE_90) return s;
            return s.cycle(BlockStateProperties.HORIZONTAL_AXIS);
        }
    }

    private static BlockBehaviour.Properties road() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f).noLootTable().sound(SoundType.DEEPSLATE);
    }

    public static final DeferredBlock<Block> ASPHALT = CtcCore.BLOCKS.registerSimpleBlock("asphalt", road());
    public static final DeferredBlock<Marked> ASPHALT_LINE = CtcCore.BLOCKS.register("asphalt_line", () -> new Marked(road()));
    public static final DeferredBlock<Marked> ASPHALT_EDGE = CtcCore.BLOCKS.register("asphalt_edge", () -> new Marked(road()));
    static final List<DeferredItem<BlockItem>> ROAD_ITEMS = List.of(CtcCore.ITEMS.registerSimpleBlockItem(ASPHALT), CtcCore.ITEMS.registerSimpleBlockItem(ASPHALT_LINE),
            CtcCore.ITEMS.registerSimpleBlockItem(ASPHALT_EDGE));
    public static final DeferredItem<Item> BREACHER = CtcCore.ITEMS.register("wall_breacher",
            () -> new Breacher(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    static void init() {
        Materials.ALL.add(BREACHER);
    }

    public static class Breacher extends Item {
        public Breacher(Properties p) {
            super(p);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            if (ctx.getPlayer() == null) return InteractionResult.PASS;
            if (ctx.getPlayer() instanceof ServerPlayer p) click(p, ctx.getItemInHand());
            return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack s = player.getItemInHand(hand);
            if (player instanceof ServerPlayer p) click(p, s);
            return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Opens a lasting passage through the Wall, 11 wide and 9 high").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Right-click close to the Wall: outline, again: 10 s countdown").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("The floor is where you stand, it works underground too").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("One use").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    // ---------- one passage ----------

    static final class Breach {
        /** Stretch of the Wall, offset on it, Y of the road. */
        int seg, off, floor;
        /** Slices built so far; from the Wilds side or from the base side. */
        int done;
        boolean fromWilds;
        /** Road, tunnel or bridge for every stretch of 8 slices (empty until the building starts). */
        int[] kinds = {};

        boolean finished() {
            return done >= LENGTH;
        }

        /** A spot by its place across the passage (0-14), height and distance from the Wall's line (positive = base side). */
        BlockPos at(int mx, int y, int t) {
            WallWorks.Frame f = WallWorks.frame(seg);
            return new BlockPos(f.lineX(off) + f.xx() * (mx - MID) + f.nx() * t, y, f.lineZ(off) + f.xz() * (mx - MID) + f.nz() * t);
        }

        int across(int x, int z) {
            WallWorks.Frame f = WallWorks.frame(seg);
            return (x - f.lineX(off)) * f.xx() + (z - f.lineZ(off)) * f.xz() + MID;
        }

        int depth(int x, int z) {
            WallWorks.Frame f = WallWorks.frame(seg);
            return (x - f.lineX(off)) * f.nx() + (z - f.lineZ(off)) * f.nz();
        }

        /** 0 = not part of it, 1 = the free space inside, 2 = its walls, floor and roof. */
        int part(BlockPos p) {
            int mx = across(p.getX(), p.getZ()), t = depth(p.getX(), p.getZ()), y = p.getY() - floor;
            if (mx < 0 || mx >= WIDTH || t > BASE || t < -WILDS || y < 0 || y > HEIGHT + 2) return 0;
            return mx >= 2 && mx <= 12 && y >= 1 && y <= HEIGHT ? 1 : 2;
        }
    }

    /** The passage a spot belongs to and its part there (0 when none). */
    static int part(MinecraftServer server, BlockPos p) {
        for (Breach b : WallWorks.get(server).breaches) {
            int k = b.part(p);
            if (k != 0) return k;
        }
        return 0;
    }

    // ---------- planning ----------

    private record Preview(Breach breach, long until) {
    }

    private record Countdown(Breach breach, long at) {
    }

    private static final Map<UUID, Preview> PREVIEWS = new HashMap<>();
    private static final List<Countdown> COUNTDOWNS = new ArrayList<>();

    private static void say(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    static void click(ServerPlayer p, ItemStack stack) {
        if (p.getCooldowns().isOnCooldown(stack.getItem())) return;
        p.getCooldowns().addCooldown(stack.getItem(), 15);
        ServerLevel l = p.serverLevel();
        WallWorks w = WallWorks.get(l.getServer());
        if (l.dimension() != Level.OVERWORLD || !w.built) {
            say(p, "There is no Wall here to break through.", ChatFormatting.GRAY);
            return;
        }
        Preview old = PREVIEWS.remove(p.getUUID());
        if (old != null && l.getGameTime() < old.until && p.isShiftKeyDown()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new Guide.Lines(List.of(), 0.12f, 0, 0));
            say(p, "Cancelled.", ChatFormatting.GRAY);
            return;
        }
        Object made = plan(l, w, p.blockPosition());
        if (made instanceof String why) {
            say(p, why, ChatFormatting.RED);
            return;
        }
        Breach b = (Breach) made;
        if (old != null && l.getGameTime() < old.until && old.breach.seg == b.seg && Math.abs(old.breach.off - b.off) <= 3 && Math.abs(old.breach.floor - b.floor) <= 1) {
            b = old.breach;   // exactly what the outline showed
            if (!p.isCreative()) stack.shrink(1);
            COUNTDOWNS.add(new Countdown(b, l.getGameTime() + 200));
            outline(p, b, 0xFF4030, 200);
            for (ServerPlayer o : l.players()) if (o.distanceToSqr(Vec3.atCenterOf(b.at(MID, b.floor, 0))) < 120 * 120)
                o.sendSystemMessage(Component.literal(p.getScoreboardName() + " set off a Wall Breacher. Get away from the outline, 10 seconds!").withStyle(ChatFormatting.RED));
            return;
        }
        PREVIEWS.put(p.getUUID(), new Preview(b, l.getGameTime() + 600));
        outline(p, b, 0xFFC040, 600);
        BlockPos end = b.at(MID, b.floor + 1, b.fromWilds ? BASE : -WILDS);
        say(p, "The passage comes out at " + end.getX() + " " + end.getY() + " " + end.getZ() + ". Right-click again to blow it open, sneak + right-click to cancel.", ChatFormatting.GOLD);
        l.playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.7f, 0.8f);
    }

    private static void outline(ServerPlayer p, Breach b, int color, int ticks) {
        BlockPos a = b.at(2, b.floor + 1, BASE), c = b.at(12, b.floor + HEIGHT, -WILDS), wa = b.at(2, b.floor + 1, WallWorks.HALF), wc = b.at(12, b.floor + HEIGHT, -WallWorks.HALF);
        Guide.boxes(p, List.of(box(a, c), box(wa, wc)), color, ticks);
    }

    private static AABB box(BlockPos a, BlockPos b) {
        return new AABB(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1,
                Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    /** The passage from where the player stands, or a text saying why there can be none. */
    static Object plan(ServerLevel l, WallWorks w, BlockPos from) {
        Breach b = new Breach();
        int bestT = Integer.MAX_VALUE;
        for (int i = 0; i < Wall.POINTS.length; i++) {
            WallWorks.Frame f = WallWorks.frame(i);
            int o = (from.getX() - f.ax()) * f.dx() + (from.getZ() - f.az()) * f.dz(), t = (from.getX() - f.ax()) * f.nx() + (from.getZ() - f.az()) * f.nz();
            if (o < 0 || o > f.len() || Math.abs(t) >= Math.abs(bestT)) continue;
            bestT = t;
            b.seg = i;
            b.off = o;
        }
        if (bestT == Integer.MAX_VALUE) return "Too far from the Wall, or too close to one of its corners.";
        // a few blocks of slack: from where the game lets nobody build any more
        int slack = bestT > 0 ? bestT - BASE - 4 : -bestT - WILDS - 4;
        if (slack > 0) return "Too far from the Wall: " + slack + (slack == 1 ? " block" : " blocks") + " closer.";
        if (Math.abs(bestT) <= WallWorks.HALF) return "Stand in front of the Wall, not on it.";
        b.fromWilds = bestT < 0;
        b.floor = from.getY() - 1;
        if (b.floor < l.getMinBuildHeight() + 10) return "Too deep, the bedrock is in the way.";
        if (b.floor > WallWorks.TOP - 40) return "Too high up.";
        for (int t = -WILDS; t <= BASE; t++) for (int mx : new int[] { 0, WIDTH - 1 }) {
            BlockPos p = b.at(mx, 0, t);
            if (Math.abs(Wall.distance(p.getX(), p.getZ()) - Math.abs(t)) > 0.6) return "Too close to a corner of the Wall.";
        }
        for (int c : w.towers(b.seg)) if (Math.abs(c - b.off) < WallWorks.TOWER / 2 + 10) return "A tower of the Wall stands here. Go " + (WallWorks.TOWER / 2 + 10 - Math.abs(c - b.off)) + " blocks further along.";
        BlockPos mid = b.at(MID, 0, 0);
        for (WallWorks.Gate g : w.gates) if (Math.hypot(g.x - mid.getX(), g.z - mid.getZ()) < APART) return "Too close to a gate (at least " + APART + " blocks).";
        for (Breach o : w.breaches) if (o.at(MID, 0, 0).closerThan(mid, APART)) return "Too close to another passage (at least " + APART + " blocks).";
        for (Countdown c : COUNTDOWNS) if (c.breach.at(MID, 0, 0).closerThan(mid, APART)) return "Too close to another passage (at least " + APART + " blocks).";
        for (int t : new int[] { BASE, -WILDS }) {
            BlockPos e = b.at(MID, b.floor + 1, t);
            l.getChunk(e);
            for (int mx = 2; mx <= 12; mx += 2) for (int y = 1; y <= HEIGHT; y += 2)
                if (!l.getFluidState(b.at(mx, b.floor + y, t)).isEmpty()) return (t < 0 == b.fromWilds ? "This end" : "The other end") + " of the passage would be under water. Try another height or spot.";
        }
        return b;
    }

    // ---------- building ----------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel l = server.overworld();
        WallWorks w = WallWorks.get(server);
        for (Iterator<Countdown> it = COUNTDOWNS.iterator(); it.hasNext();) {
            Countdown c = it.next();
            long left = c.at - l.getGameTime();
            BlockPos mid = c.breach.at(MID, c.breach.floor + 3, c.breach.fromWilds ? -WallWorks.HALF - 4 : WallWorks.HALF + 4);
            if (left > 0) {
                if (left % 10 == 0) l.playSound(null, mid, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 5f, left % 20 == 0 ? 0.7f : 1.0f);
                if (left % 20 == 0) for (ServerPlayer p : l.players()) if (p.distanceToSqr(Vec3.atCenterOf(mid)) < 120 * 120)
                    say(p, "Wall Breacher: " + left / 20, left <= 60 ? ChatFormatting.RED : ChatFormatting.GOLD);
                continue;
            }
            it.remove();
            w.breaches.add(c.breach);
            w.setDirty();
            l.playSound(null, mid, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8f, 0.5f);
            for (ServerPlayer p : l.players()) if (p.distanceToSqr(Vec3.atCenterOf(mid)) < 120 * 120) Momentum.burst(p, null, "THE WALL IS BREACHED", 0xFF8030, 8);
        }
        if (l.getGameTime() % 3 != 0 || !w.built || !w.redo.isEmpty()) return;
        for (Breach b : w.breaches) if (!b.finished()) {
            step(l, b);
            w.setDirty();
            if (b.finished()) finished(l, b);
            return;   // one at a time
        }
    }

    private static void finished(ServerLevel l, Breach b) {
        Vec3 c = Vec3.atCenterOf(b.at(MID, b.floor + 1, 0));
        for (ServerPlayer p : l.players()) {
            if (p.distanceToSqr(c) > 160 * 160) continue;
            p.sendSystemMessage(Component.literal("The passage through the Wall is open. Inside you can place and break anything: tracks, lamps, signals.").withStyle(ChatFormatting.GREEN));
            Seismic.advancement(p, "wall_breached");
        }
        if (net.neoforged.fml.ModList.get().isLoaded("bluemap") && net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer()) BlueMapPlaces.update(l.getServer());
    }

    /** All stretches of 8 slices outside the Wall: 0 on the base side, 1-6 on the Wilds side. */
    private static int stretch(int t) {
        return t > 0 ? 0 : 1 + Math.min(5, (-t - WallWorks.HALF - 1) / 8);
    }

    private static boolean loaded(ServerLevel l, Breach b) {
        boolean ok = true;
        for (int t = -WILDS; t <= BASE; t += 8) for (int mx : new int[] { 0, WIDTH - 1 }) {
            BlockPos p = b.at(mx, 0, t);
            ok &= WallWorks.ready(l, p.getX(), p.getZ());
        }
        return ok;
    }

    /** What the land needs: a tunnel under ground or water, a bridge over holes, else an open road. */
    private static int[] survey(ServerLevel l, Breach b) {
        int[] all = new int[7], covered = new int[7], low = new int[7], wet = new int[7], out = new int[7];
        for (int t = -WILDS; t <= BASE; t++) {
            if (Math.abs(t) <= WallWorks.HALF) continue;
            int k = stretch(t);
            for (int mx = 0; mx < WIDTH; mx++) {
                BlockPos p = b.at(mx, b.floor, t);
                all[k]++;
                if (l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1 > b.floor + HEIGHT) covered[k]++;
                if (!l.getBlockState(p.below()).isSolid() && !l.getBlockState(p.below(2)).isSolid()) low[k]++;
                for (int y = 1; y <= HEIGHT; y += 2) if (!l.getFluidState(p.above(y)).isEmpty()) {
                    wet[k]++;
                    break;
                }
            }
        }
        for (int k = 0; k < 7; k++) out[k] = wet[k] > 0 || covered[k] * 5 >= all[k] ? TUNNEL : low[k] * 10 >= all[k] * 3 ? BRIDGE : ROAD;
        return out;
    }

    static void step(ServerLevel l, Breach b) {
        if (!loaded(l, b)) return;
        if (b.kinds.length != 7) b.kinds = survey(l, b);
        int t = b.fromWilds ? -WILDS + b.done : BASE - b.done;
        slice(l, b, t);
        b.done++;
        Vec3 c = Vec3.atCenterOf(b.at(MID, b.floor + 4, t));
        l.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 5, 3, 3, 3, 0);
        l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.x, c.y, c.z, 12, 4, 3, 4, 0.03);
        if (b.done % 3 == 0) l.playSound(null, BlockPos.containing(c), Math.abs(t) <= WallWorks.HALF ? SoundEvents.NETHERITE_BLOCK_BREAK : SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.BLOCKS, 3f, 0.7f + l.random.nextFloat() * 0.3f);
    }

    private static void slice(ServerLevel l, Breach b, int t) {
        WallWorks.Frame f = WallWorks.frame(b.seg);
        boolean wall = Math.abs(t) <= WallWorks.HALF;
        int kind = wall ? TUNNEL : b.kinds[stretch(t)], mz = Math.floorMod(t, 8), base = b.floor;
        String name = kind == BRIDGE ? "breach_bridge" : kind == ROAD ? "breach_road" : "breach_tunnel";
        if (wall) {
            name = "breach_wall";
            mz = t + WallWorks.HALF;
        } else if (kind == TUNNEL) {
            // the last 4 slices of a tunnel before an open stretch are its portal (arch to the outside)
            int k = stretch(t);
            if (k >= 1 && k < 6 && b.kinds[k + 1] != TUNNEL) {
                int first = -WallWorks.HALF - 1 - 8 * k + 1;   // its slice furthest from the Wall
                if (t < first + 4) {
                    name = "breach_portal";
                    mz = t - first;
                }
            }
            if (k >= 2 && b.kinds[k - 1] != TUNNEL) {
                int last = -WallWorks.HALF - 1 - 8 * (k - 1);   // its slice next to the Wall
                if (t > last - 4) {
                    name = "breach_portal";
                    mz = last - t;
                }
            }
        }
        if (kind == BRIDGE) base -= 4;
        WallModules.Module m = WallModules.get(l.getServer(), "breach/" + name);
        boolean mirrored = f.rot() == Rotation.CLOCKWISE_180 || f.rot() == Rotation.COUNTERCLOCKWISE_90;
        for (int mx = 0; mx < WIDTH; mx++) {
            BlockPos column = b.at(mx, 0, t);
            // an open road through a hillside: the ground above it goes too
            if (!wall && kind != TUNNEL && mx >= 2 && mx <= 12)
                for (int y = Math.min(b.floor + 40, l.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ())); y > b.floor + HEIGHT; y--) clear(l, column.atY(y));
            for (int y = 0; y < m.sy; y++) {
                BlockPos p = column.atY(base + y);
                BlockState s = m.get(mx, y, mz, f.rot());
                boolean free = mx >= 2 && mx <= 12 && p.getY() > b.floor;
                if (s == null) {
                    if (free) clear(l, p);
                    continue;
                }
                if (s.is(ASPHALT_EDGE.get())) s = s.setValue(Marked.FLIP, (mx > MID) != mirrored);
                l.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            // a road stands on something
            if (!wall && kind == ROAD) for (int y = b.floor - 1; y >= b.floor - 3; y--)
                if (!l.getBlockState(column.atY(y)).isSolid()) l.setBlock(column.atY(y), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    private static void clear(ServerLevel l, BlockPos p) {
        if (!l.getBlockState(p).isAir()) l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private WallBreach() {
    }
}
