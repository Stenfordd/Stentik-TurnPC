package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 3.2: the way to the Tier 1 arenas without building: three parkour routes ({@link SkyPath}) from the arrival hub, each
 * in the style of its arena. Fall off and you are back at your last checkpoint. The lodestone at the start of a route
 * takes everyone who has beaten its arena straight there, the one at its end takes you back to the hub.
 * Also: nobody can break or build on the routes, the hub, the arenas and the sealed ruins.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkyParkour {
    private static final String CHECKPOINT = "ctcSkyCheckpoint", ON_ROUTE = "ctcSkyOnRoute", LAST_Y = "ctcSkyLastY";
    private static final String[] ARENAS = { "steam_foreman", "gale_captain", "gear_warden", "star_cartographer", "tide_marshal", "eclipse_regent", "tempest_engine", "grand_horologist" };

    /** top, second top, beam, checkpoint floor, checkpoint rim, under the pads */
    private static final Block[][] STYLE = {
            { Blocks.WAXED_CUT_COPPER, Blocks.BRICKS, Blocks.WAXED_COPPER_BLOCK, Blocks.POLISHED_DEEPSLATE, Blocks.WAXED_CUT_COPPER, Blocks.CHAIN },
            { Blocks.SPRUCE_PLANKS, Blocks.WHITE_WOOL, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.CHAIN },
            { Blocks.DEEPSLATE_TILES, Blocks.GOLD_BLOCK, Blocks.CHISELED_DEEPSLATE, Blocks.DEEPSLATE_BRICKS, Blocks.GOLD_BLOCK, Blocks.CHAIN },
            { Blocks.BLUE_CONCRETE, Blocks.SEA_LANTERN, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.DEEPSLATE_TILES, Blocks.WAXED_CUT_COPPER, Blocks.CHAIN },
            { Blocks.PRISMARINE_BRICKS, Blocks.SEA_LANTERN, Blocks.DARK_PRISMARINE, Blocks.PRISMARINE_BRICKS, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.CHAIN },
            { Blocks.POLISHED_BLACKSTONE, Blocks.GOLD_BLOCK, Blocks.GILDED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GOLD_BLOCK, Blocks.CHAIN },
            { Blocks.POLISHED_DEEPSLATE, Blocks.LIGHT_BLUE_CONCRETE, Blocks.WAXED_CUT_COPPER, Blocks.POLISHED_DEEPSLATE, Blocks.WAXED_CUT_COPPER, Blocks.CHAIN },
            { Blocks.SMOOTH_QUARTZ, Blocks.GOLD_BLOCK, Blocks.PURPLE_CONCRETE, Blocks.CALCITE, Blocks.POLISHED_BLACKSTONE, Blocks.CHAIN } };

    private SkyParkour() {
    }

    // ------------------------------------------------------------------ the routes

    private record Spot(int route, int segment) {}

    private static List<List<SkyPath.Pad>> routes;
    private static final Map<Long, Spot> TOPS = new HashMap<>();

    static synchronized List<List<SkyPath.Pad>> routes() {
        if (routes == null) {
            List<List<SkyPath.Pad>> all = new ArrayList<>();
            for (int r = 0; r < SkyPath.ROUTES; r++) {
                List<SkyPath.Pad> pads = SkyPath.route(r);
                for (SkyPath.Pad p : pads) for (int[] b : p.blocks()) TOPS.put(BlockPos.asLong(b[0], p.y(), b[1]), new Spot(r, p.segment()));
                all.add(pads);
            }
            routes = all;
        }
        return routes;
    }

    private static Spot top(BlockPos pos) {
        routes();
        return TOPS.get(pos.asLong());
    }

    static SkyPath.Pad checkpoint(int route, int segment) {
        for (SkyPath.Pad p : routes().get(route)) if (p.kind() == 3 && p.segment() == segment) return p;
        return routes().get(route).get(0);
    }

    static int segments(int route) {
        List<SkyPath.Pad> pads = routes().get(route);
        return pads.get(pads.size() - 1).segment();
    }

    /** Keeps the drifting islets and wrecks off the routes. */
    static boolean near(int x, int z, int range) {
        for (List<SkyPath.Pad> route : routes()) for (SkyPath.Pad p : route) if (Math.abs(p.cx() - x) < range && Math.abs(p.cz() - z) < range) return true;
        return false;
    }

    // ------------------------------------------------------------------ building them

    /** The pieces of the routes near a player, once their chunks are in. */
    static void place(ServerLevel level, SkySites.Placed placed, int x, int z, int range) {
        for (int r = 0; r < SkyPath.ROUTES; r++)
            for (int s = 0; s <= segments(r); s++) {
                SkyPath.Pad c = checkpoint(r, s);
                if (Math.abs(c.cx() - x) > range || Math.abs(c.cz() - z) > range) continue;
                build(level, placed, r, s, false);
            }
    }

    private static void build(ServerLevel level, SkySites.Placed placed, int route, int segment, boolean load) {
        String key = "path" + route + "_" + segment;
        if (placed.keys.contains(key)) return;
        List<SkyPath.Pad> pads = new ArrayList<>();
        for (SkyPath.Pad p : routes().get(route)) if (p.segment() == segment) pads.add(p);
        for (SkyPath.Pad p : pads)
            for (int dx = -5; dx <= 5; dx += 10) for (int dz = -5; dz <= 5; dz += 10) {
                int cx = (int) p.cx() + dx >> 4, cz = (int) p.cz() + dz >> 4;
                if (load) level.getChunk(cx, cz);
                else if (!level.hasChunk(cx, cz)) return;   // again when the area is in
            }
        for (SkyPath.Pad p : pads) {   // room to jump, through whatever island or tree is in the way
            for (int[] b : p.blocks())
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = 1; y <= 4; y++) {
                    BlockPos at = new BlockPos(b[0] + dx, p.y() + y, b[1] + dz);
                    if (!level.getBlockState(at).isAir() && top(at) == null && !inside(at)) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
        }
        for (SkyPath.Pad p : pads) pad(level, route, p);
        placed.keys.add(key);
        placed.setDirty();
    }

    private static void pad(ServerLevel l, int route, SkyPath.Pad p) {
        Block[] s = STYLE[route];
        int cx = (int) Math.floor(p.cx()), cz = (int) Math.floor(p.cz()), y = p.y();
        BlockState chain = s[5].defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Y);
        for (int i = 0; i < p.blocks().length; i++) {
            int[] b = p.blocks()[i];
            BlockPos at = new BlockPos(b[0], y, b[1]);
            int dx = b[0] - cx, dz = b[1] - cz;
            BlockState st = switch (p.kind()) {
                case 0 -> s[i % 3 == 0 ? 1 : 0].defaultBlockState();
                case 1 -> s[1].defaultBlockState();
                case 2 -> {
                    BlockState beam = s[2].defaultBlockState();
                    if (beam.hasProperty(RotatedPillarBlock.AXIS)) beam = beam.setValue(RotatedPillarBlock.AXIS, p.blocks()[0][1] == p.blocks()[1][1] ? Direction.Axis.X : Direction.Axis.Z);
                    yield beam;
                }
                default -> s[dx * dx + dz * dz >= 8 ? 4 : 3].defaultBlockState();
            };
            l.setBlock(at, st, 2);
            boolean hang = p.kind() == 0 && i == 0 || p.kind() == 1 || p.kind() == 2 && (i == 0 || i == p.blocks().length - 1);
            if (hang) {
                l.setBlock(at.below(), chain, 2);
                if ((b[0] + b[1] & 1) == 0) l.setBlock(at.below(2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
            }
            if (p.kind() == 3 && dx * dx + dz * dz <= 4) l.setBlock(at.below(), s[3].defaultBlockState(), 2);
        }
        if (p.kind() != 3) return;
        l.setBlock(new BlockPos(cx, y - 2, cz), s[4].defaultBlockState(), 2);
        // the lamp in the middle of the floor; the first and the last have the lodestone that takes you across
        boolean ends = p.segment() == 0 || p.segment() == segments(route);
        l.setBlock(new BlockPos(cx, y, cz), (ends ? Blocks.LODESTONE : Blocks.SEA_LANTERN).defaultBlockState(), 2);
        for (int i = -1; i <= 1; i += 2) for (int j = -1; j <= 1; j += 2) {
            BlockPos post = new BlockPos(cx + i * 2, y + 1, cz + j * 2);
            l.setBlock(post, Blocks.SPRUCE_FENCE.defaultBlockState(), 2);
            l.setBlock(post.above(), Blocks.LANTERN.defaultBlockState(), 2);
        }
    }

    /** CI: builds the routes and looks whether every pad stands and has room above it. Returns what is wrong, or null. */
    public static String selfTest(ServerLevel sky) {
        for (int r = 0; r < SkyPath.ROUTES; r++) {
            String bad = SkyPath.check(r);
            if (bad != null) return "route " + r + ": " + bad;
            for (int s = 0; s <= segments(r); s++) build(sky, SkySites.placed(sky), r, s, true);
            for (SkyPath.Pad p : routes().get(r)) for (int[] b : p.blocks()) {
                BlockPos at = new BlockPos(b[0], p.y(), b[1]);
                if (sky.getBlockState(at).isAir()) return "no pad at " + at;
                for (int y = 1; y <= 3; y++) {
                    BlockState over = sky.getBlockState(at.above(y));
                    if (!over.isAir() && !(p.kind() == 3 && (over.is(Blocks.SPRUCE_FENCE) || over.is(Blocks.LANTERN)))) return over + " over the pad at " + at;
                }
                if (!guarded(sky, at)) return "not guarded: " + at;
            }
        }
        return guarded(sky, new BlockPos(90, 60, 0)) ? "too much is guarded" : null;
    }

    // ------------------------------------------------------------------ checkpoints

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SkyWorld.isIn(p) || p.isSpectator() || p.isPassenger()) return;
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        if (p.onGround()) {
            BlockPos feet = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
            Spot s = null;
            for (int dx = -1; dx <= 1 && s == null; dx++) for (int dz = -1; dz <= 1 && s == null; dz++) s = top(feet.offset(dx, 0, dz));   // standing on an edge too
            if (s == null) {
                data.remove(ON_ROUTE);   // on an island, the clouds or an arena: a fall from there is your own
                return;
            }
            data.putLong(ON_ROUTE, now);
            data.putDouble(LAST_Y, p.getY());
            SkyPath.Pad c = checkpoint(s.route, s.segment);
            int id = s.route * 100 + s.segment;
            boolean had = data.contains(CHECKPOINT);
            if ((!had || data.getInt(CHECKPOINT) != id) && Math.hypot(p.getX() - c.cx(), p.getZ() - c.cz()) < 4 && Math.abs(p.getY() - c.y() - 1) < 1.5) {
                data.putInt(CHECKPOINT, id);
                p.displayClientMessage(Component.translatable(s.segment == 0 ? "ctccore.sky.parkour.start" : "ctccore.sky.parkour.checkpoint",
                        s.segment == 0 ? Component.translatable("ctccore.sky.champion." + ARENAS[s.route]) : s.segment, segments(s.route)).withStyle(ChatFormatting.GOLD), true);
                p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.2f);
            }
            return;
        }
        if (!data.contains(ON_ROUTE) || !data.contains(CHECKPOINT) || p.getAbilities().flying || p.isCreative()) return;
        if (now - data.getLong(ON_ROUTE) > 400) data.remove(ON_ROUTE);   // flew away
        else if (p.getY() < data.getDouble(LAST_Y) - 9) {
            int id = data.getInt(CHECKPOINT);
            to(p, id / 100, id % 100);
            p.displayClientMessage(Component.translatable("ctccore.sky.parkour.back").withStyle(ChatFormatting.AQUA), true);
        }
    }

    static void to(ServerPlayer p, int route, int segment) {
        ServerLevel l = p.serverLevel();
        build(l, SkySites.placed(l), route, segment, true);
        SkyPath.Pad c = checkpoint(route, segment);
        l.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.8, 0.4, 0.2);
        p.fallDistance = 0;
        p.setDeltaMovement(0, 0, 0);
        p.teleportTo(l, c.cx(), c.y() + 1, c.cz() + 1.2, p.getYRot(), p.getXRot());
        p.hurtMarked = true;
        l.playSound(null, p.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.3f);
    }

    /** The lodestones at both ends of a route. */
    @SubscribeEvent
    public static void lodestone(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SkyWorld.isIn(p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        Spot s = top(event.getPos());
        if (s == null || !event.getLevel().getBlockState(event.getPos()).is(Blocks.LODESTONE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (s.route >= 3 && s.segment == 0 && p.isShiftKeyDown()) SkyHarbour.send(p, false);   // back to the High Harbour
        else if (s.segment == segments(s.route)) to(p, s.route, 0);
        else if (SkyRewards.hasCleared(p.serverLevel(), p.getUUID(), s.route)) to(p, s.route, segments(s.route));
        else p.displayClientMessage(Component.translatable("ctccore.sky.parkour.locked", Component.translatable("ctccore.sky.champion." + ARENAS[s.route])).withStyle(ChatFormatting.RED), true);
    }

    // ------------------------------------------------------------------ nobody takes the Sky apart

    /** Inside the box of the hub, an arena or a sealed ruin. */
    private static boolean inside(BlockPos p) {
        for (SkySites.Site s : SkySites.fixed()) {
            if (s.key().startsWith("target")) continue;
            int half = s.key().equals("hub") || s.key().startsWith("t5") ? 18 : s.key().startsWith("t1") ? 33 : s.key().startsWith("t2a") || s.key().startsWith("t3a") ? 41 : s.key().equals("harbour") ? 33 : 23;
            if (Math.abs(p.getX() - s.x()) <= half && Math.abs(p.getZ() - s.z()) <= half && p.getY() >= s.y() && p.getY() < s.y() + (s.key().startsWith("t2a") || s.key().startsWith("t3a") ? 110 : 60)) return true;
        }
        return false;
    }

    public static boolean guarded(Level level, BlockPos pos) {
        if (level.dimension() != SkyWorld.DIM) return false;
        if (inside(pos)) return true;
        for (int dy = -4; dy <= 2; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)   // the pads, what hangs under them, the room over them
            if (top(pos.offset(dx, dy, dz)) != null) return true;
        return false;
    }

    private static boolean free(net.minecraft.world.entity.player.Player p) {
        return p == null || p.isCreative();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void breaking(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || free(event.getPlayer()) || !guarded(l, event.getPos()) || SkyArena.node(event.getPos()) || SkyBoss.node(event.getPos())) return;
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.translatable("ctccore.sky.guarded").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void placing(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !(event.getEntity() instanceof ServerPlayer p) || free(p) || !guarded(l, event.getPos())) return;
        event.setCanceled(true);
        p.displayClientMessage(Component.translatable("ctccore.sky.guarded").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void bucket(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getItemStack().getItem() instanceof net.minecraft.world.item.BucketItem) || free(event.getEntity())) return;
        if (guarded(event.getLevel(), event.getPos().relative(event.getFace() == null ? Direction.UP : event.getFace()))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension() == SkyWorld.DIM) event.getAffectedBlocks().removeIf(p -> guarded(event.getLevel(), p));
    }
}
