package dev.stentik.ctccore;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;

import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 3.3: any Create schematic for the Tunnel Bore. Place it as for the Schematicannon, then sneak + right-click the bore with
 * it: the bore builds it where its outline stands, the way you look, once (set a longer length and it goes on repeating it).
 */
public final class BoreSchematic {
    private BoreSchematic() {
    }

    /**
     * What the bore builds without any plan, id = -1 - index (new ones go to the end, the numbers are saved): the group's own
     * metro, made by tools/sky/metro.py and metro2.py. r, u = the cell of the track's floor where the piece begins.
     */
    enum Piece {
        TUNNEL("ctc_metro", "Tunnel", 6, 0), STATION("metro_station", "Station", 12, 0), CROSSING("metro_crossing", "Crossing", 15, 0), EXIT("metro_exit", "Exit", 10, 0), WORKSHOP("metro_depot", "Workshop", 15, 0),
        TURN_LEFT("metro_turn_left", "Turn 45 left", 26, 0, 30, -18, 0, 0), TURN_RIGHT("metro_turn_right", "Turn 45 right", 6, 0, 30, 18, 0, 0),
        CURVE_LEFT("metro_curve_left", "Turn 90 left", 22, 0, 22, -23, 0, -1), CURVE_RIGHT("metro_curve_right", "Turn 90 right", 6, 0, 22, 23, 0, 1),
        SWITCH_LEFT("metro_switch_left", "Switch left", 22, 0), SWITCH_RIGHT("metro_switch_right", "Switch right", 6, 0),
        RAMP_DOWN("metro_ramp_down", "Ramp down", 6, 10, 44, 0, -10, 0), RAMP_UP("metro_ramp_up", "Ramp up", 6, 0, 44, 0, 10, 0), GLASS("metro_glass", "Glass tunnel", 6, 0),
        DEPOT_2("metro_depot_2", "Depot, 2 tracks", 11, 0), DEPOT_3("metro_depot_3", "Depot, 3 tracks", 18, 0), DEPOT_4("metro_depot_4", "Depot, 4 tracks", 18, 0), DEPOT_5("metro_depot_5", "Depot, 5 tracks", 25, 0),
        DEPOT_6("metro_depot_6", "Depot, 6 tracks", 25, 0),
        SPLIT("metro_split", "Split", 9, 0), DOUBLE("metro_double", "Double tunnel", 9, 0), DOUBLE_GLASS("metro_double_glass", "Double glass tunnel", 9, 0),
        DOUBLE_LEFT("metro_double_left", "Double turn 90 left", 22, 0, 22, -23, 0, -1), DOUBLE_RIGHT("metro_double_right", "Double turn 90 right", 9, 0, 22, 23, 0, 1), MERGE("metro_merge", "Merge", 9, 0),
        // only digs: a small quarry for stone, from the floor the bore stands on
        MINE_5("", "Mine 5 x 5", 2, -1), MINE_7("", "Mine 7 x 7", 3, -1), MINE("", "Mine 9 x 9", 4, -1), MINE_BIG("", "Mine 15 x 15", 7, -1),
        // nobody chooses these: what tunnel, glass and turns become while the line runs at 45 degrees
        SLANT_LEFT("metro_slant_left", "Tunnel", 10, 0), SLANT_RIGHT("metro_slant_right", "Tunnel", 10, 0), SLANT_GLASS_LEFT("metro_slant_glass_left", "Glass tunnel", 10, 0), SLANT_GLASS_RIGHT("metro_slant_glass_right", "Glass tunnel", 10, 0),
        IN_LEFT("metro_in_left", "Turn 45 left", 9, 0, 30, 17, 0, 0), IN_RIGHT("metro_in_right", "Turn 45 right", 23, 0, 30, -17, 0, 0),
        OUT_LEFT("metro_out_left", "Turn 45 left", 26, 0, 14, -27, 0, -1), OUT_RIGHT("metro_out_right", "Turn 45 right", 9, 0, 14, 27, 0, 1);

        final String file, title;
        final int r, u;
        /** Where the line goes on: {along, right, up, quarter turns to the right}, null = straight behind it. */
        final int[] out;
        private TunnelPlan.Copy copy;
        private boolean tried;

        Piece(String file, String title, int r, int u, int... out) {
            this.file = file;
            this.title = title;
            this.r = r;
            this.u = u;
            this.out = out.length == 0 ? null : out;
        }

        int id() {
            return TunnelPlan.METRO - ordinal();
        }

        /** The side way of a switch, like out. */
        int[] branch() {
            return this == SWITCH_LEFT ? CURVE_LEFT.out : this == SWITCH_RIGHT ? CURVE_RIGHT.out : null;
        }

        /** Any length of it can be built, the pieces repeat. */
        boolean endless() {
            return this == TUNNEL || this == GLASS || this == DOUBLE || this == DOUBLE_GLASS || mine() || shear() != 0;
        }

        /** Takes the rock out and builds nothing. */
        boolean mine() {
            return ordinal() >= MINE_5.ordinal() && ordinal() <= MINE_BIG.ordinal();
        }

        /** Water around it stays where it is. */
        boolean wet() {
            return this == GLASS || this == DOUBLE_GLASS || this == SLANT_GLASS_LEFT || this == SLANT_GLASS_RIGHT;
        }

        /** At 45 degrees every slice stands one block further to the left (-1) or right (1) than the one before. */
        int shear() {
            return this == SLANT_LEFT || this == SLANT_GLASS_LEFT ? -1 : this == SLANT_RIGHT || this == SLANT_GLASS_RIGHT ? 1 : 0;
        }

        boolean shown() {
            return ordinal() <= MINE_BIG.ordinal();
        }

        int tracksIn() {
            return ordinal() > SPLIT.ordinal() && ordinal() <= MERGE.ordinal() ? 2 : 1;
        }

        int tracksOut() {
            return this == SPLIT || tracksIn() == 2 && this != MERGE ? 2 : 1;
        }

        /** Which way the line runs behind it: 0 = along the bore, -1 and 1 = at 45 degrees to the left and right. */
        int slantOut() {
            return this == TURN_LEFT ? -1 : this == TURN_RIGHT ? 1 : shear();
        }

        /** The same thing for a line that runs at 45 degrees; null when there is none. */
        Piece at(int slant) {
            if (slant == 0) return this;
            return switch (this) {
                case TUNNEL -> slant < 0 ? SLANT_LEFT : SLANT_RIGHT;
                case GLASS -> slant < 0 ? SLANT_GLASS_LEFT : SLANT_GLASS_RIGHT;
                case TURN_LEFT -> slant < 0 ? OUT_LEFT : IN_LEFT;
                case TURN_RIGHT -> slant < 0 ? IN_RIGHT : OUT_RIGHT;
                default -> null;
            };
        }

        /** The one on the screen. */
        Piece choice() {
            return switch (this) {
                case SLANT_LEFT, SLANT_RIGHT -> TUNNEL;
                case SLANT_GLASS_LEFT, SLANT_GLASS_RIGHT -> GLASS;
                case IN_LEFT, OUT_LEFT -> TURN_LEFT;
                case IN_RIGHT, OUT_RIGHT -> TURN_RIGHT;
                default -> this;
            };
        }
    }

    static Piece piece(int id) {
        int i = TunnelPlan.METRO - id;
        return i >= 0 && i < Piece.values().length ? Piece.values()[i] : null;
    }

    /** The blocks of a built-in piece. Null when it cannot be built here. */
    /** For the screen: which way a piece runs at 45 degrees (-1 left, 1 right). */
    public static int shear(int id) {
        Piece p = piece(id);
        return p == null ? 0 : p.shear();
    }

    static TunnelPlan.Copy built(int id) {
        Piece p = piece(id);
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (p == null || server == null) return null;
        if (p.mine() && p.copy == null) {
            TunnelPlan.Copy c = new TunnelPlan.Copy();
            c.w = c.h = p.r * 2 + 1;
            c.len = 1;
            c.cells.add(new TunnelPlan.Cell(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), null, java.util.List.of()));
            c.at = new int[c.w * c.h];
            p.copy = c;
        }
        if (p.mine()) return p.copy;
        if (!p.tried) {
            p.tried = true;
            ServerLevel l = server.overworld();
            var t = l.getStructureManager().get(CtcCore.id(p.file)).orElse(null);
            if (t != null && read(l, t, ItemStack.EMPTY, BlockPos.ZERO, Direction.SOUTH, new BlockPos[2], true) instanceof TunnelPlan.Copy c) {
                c.shear = p.shear();
                p.copy = hollow(c, p.r, p.u + 2);
            }
        }
        return p.copy;
    }

    static TunnelPlan.Copy metro() {
        return built(TunnelPlan.METRO);
    }

    /** 3.4: the air that is not joined to the inside of the tunnel stays what it is: rock around the arch, not a pocket. */
    static TunnelPlan.Copy hollow(TunnelPlan.Copy c, int r0, int u0) {
        boolean[] in = new boolean[c.at.length];
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        for (int u = u0; u < c.h; u++) if (c.cell(0, r0, u).state().isAir()) {
            todo.add(new int[] { 0, r0, u });
            in[(u * c.w) + r0] = true;
            break;
        }
        int[][] ways = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            for (int[] w : ways) {
                int a = p[0] + w[0], r = p[1] + w[1] - w[0] * c.shear, u = p[2] + w[2];
                if (a < 0 || r < 0 || u < 0 || a >= c.len || r >= c.w || u >= c.h) continue;
                int i = (a * c.h + u) * c.w + r;
                if (in[i] || !c.cells.get(c.at[i]).state().isAir()) continue;
                in[i] = true;
                todo.add(new int[] { a, r, u });
            }
        }
        int keep = c.cells.size();
        c.cells.add(new TunnelPlan.Cell(TunnelPlan.KEEP, null, java.util.List.of()));
        for (int i = 0; i < c.at.length; i++) if (!in[i] && c.cells.get(c.at[i]).state().isAir()) c.at[i] = keep;
        return c;
    }

    static void forget(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        for (Piece p : Piece.values()) {
            p.copy = null;
            p.tried = false;
        }
    }

    static void click(PlayerInteractEvent.RightClickBlock event) {
        var p = event.getEntity();
        ItemStack s = event.getItemStack();
        if (!p.isShiftKeyDown() || !(s.getItem() instanceof SchematicItem) || !(event.getLevel().getBlockEntity(event.getPos()) instanceof TunnelBore.BE be)) return;
        event.setUseItem(TriState.FALSE);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(p instanceof ServerPlayer sp) || !(event.getLevel() instanceof ServerLevel l)) return;
        String no = put(l, be, sp, s);
        if (no != null) sp.displayClientMessage(Component.literal(no).withStyle(ChatFormatting.RED), true);
    }

    private static String put(ServerLevel l, TunnelBore.BE be, ServerPlayer p, ItemStack s) {
        if (be.running) return "Stop the bore first.";
        if (!s.getOrDefault(AllDataComponents.SCHEMATIC_DEPLOYED, false) || !s.has(AllDataComponents.SCHEMATIC_ANCHOR)) return "Place the schematic in the world first, like for the Schematicannon.";
        StructureTemplate t = SchematicItem.loadSchematic(l, s);
        BlockPos anchor = s.get(AllDataComponents.SCHEMATIC_ANCHOR);
        Direction dir = p.getDirection();
        BlockPos[] box = new BlockPos[2];
        Object made = read(l, t, s, anchor, dir, box, false);
        if (!(made instanceof TunnelPlan.Copy c)) return (String) made;
        BlockPos start = TunnelPlan.corner(box[0], box[1], dir);
        if (TunnelPlan.box(start, dir, 0, c.w, c.h, c.len).contains(be.getBlockPos().getCenter())) return "The bore stands in the way of the schematic: put it outside.";
        ItemStack plan = be.plan;
        if (plan.isEmpty() && !p.isCreative()) {
            for (int i = 0; i < p.getInventory().getContainerSize() && plan.isEmpty(); i++)
                if (p.getInventory().getItem(i).getItem() instanceof TunnelPlan) plan = p.getInventory().getItem(i).split(1);
            if (plan.isEmpty()) return "You need a Tunnel Plan with you, the bore writes the schematic on it.";
        }
        if (plan.isEmpty()) plan = new ItemStack(CreateMachines.PLAN.get());
        plan.set(TunnelPlan.DATA.get(), new TunnelPlan.Data(TunnelPlan.Store.get(l).put(c), l.dimension().location().toString(), start, dir.get2DDataValue(), c.w, c.h, c.len));
        be.setPlan(plan);
        be.once = true;
        be.limit = c.len;
        be.setChanged();
        TunnelPlan.outline(p, plan);
        l.playSound(null, be.getBlockPos(), SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1f, 1f);
        p.displayClientMessage(Component.literal("Schematic in: " + c.w + " x " + c.h + " x " + c.len + ", built once going " + dir.getName() + ".").withStyle(ChatFormatting.GREEN), true);
        return null;
    }

    /** The blocks of a schematic as a plan; box gets its two corners in the world. */
    static Object read(ServerLevel l, StructureTemplate t, ItemStack s, BlockPos anchor, Direction dir, BlockPos[] box, boolean anySize) {
        if (t.getSize().getX() == 0) return "This schematic could not be read. Upload it again at the Schematic Table.";
        var settings = SchematicItem.getSettings(s, false);
        var level = new SchematicLevel(anchor, l);
        t.placeInWorld(level, anchor, anchor, settings, l.random, Block.UPDATE_CLIENTS);
        BlockPos end = anchor.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(t.getSize()).offset(-1, -1, -1)));
        box[0] = new BlockPos(Math.min(anchor.getX(), end.getX()), Math.min(anchor.getY(), end.getY()), Math.min(anchor.getZ(), end.getZ()));
        box[1] = new BlockPos(Math.max(anchor.getX(), end.getX()), Math.max(anchor.getY(), end.getY()), Math.max(anchor.getZ(), end.getZ()));
        return TunnelPlan.copy(l, level, box[0], box[1], dir, anySize);
    }

    /** CI: a small house as a schematic, turned by a quarter, comes out with its door and its size. */
    static String selfTest(ServerLevel l, BlockPos o) {
        var stone = net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 3, 6))) {
            boolean wall = p.getX() == o.getX() || p.getX() == o.getX() + 4 || p.getZ() == o.getZ() || p.getZ() == o.getZ() + 6 || p.getY() == o.getY() + 3;
            l.setBlock(p, wall ? stone : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        l.setBlock(o.offset(2, 1, 3), net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(l, o, new net.minecraft.core.Vec3i(5, 4, 7), true, net.minecraft.world.level.block.Blocks.AIR);
        ItemStack s = new ItemStack(net.minecraft.world.item.Items.PAPER);
        s.set(AllDataComponents.SCHEMATIC_ROTATION, net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
        BlockPos[] box = new BlockPos[2];
        Object made = read(l, t, s, o.offset(20, 0, 0), Direction.EAST, box, false);
        if (!(made instanceof TunnelPlan.Copy c)) return "schematic: " + made;
        if (c.w != 5 || c.h != 4 || c.len != 7) return "schematic size " + c.w + " " + c.h + " " + c.len;
        if (!c.cell(3, 2, 1).state().is(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE) || !c.cell(0, 0, 0).state().is(net.minecraft.world.level.block.Blocks.STONE_BRICKS) || !c.cell(2, 2, 1).state().isAir()) return "schematic blocks are wrong";
        if (metro() == null || metro().w != 13 || metro().h != 8 || metro().len != 17) return "the built-in metro is " + (metro() == null ? "missing" : metro().w + " " + metro().h + " " + metro().len);
        l.setBlock(o.offset(0, 0, 20), CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);   // looks north
        if (!(l.getBlockEntity(o.offset(0, 0, 20)) instanceof TunnelBore.BE be)) return "no bore";
        var d = be.data();
        if (d == null || d.plan() != TunnelPlan.METRO || !d.at().equals(o.offset(-6, -1, 19)) || d.facing() != Direction.NORTH) return "default plan: " + d;
        be.nudge(1, 0);
        be.nudge(0, 1);
        if (!be.data().at().equals(o.offset(-5, 0, 19))) return "moved to " + be.data();
        be.mode();
        if (!be.once || be.limit != 17) return "Schematic Mode: " + be.once + " " + be.limit;
        // the pieces behind each other: a station, then more tunnel by itself
        int[][] sizes = { { 13, 8, 17 }, { 25, 12, 35 }, { 31, 13, 31 }, { 21, 32, 41 }, { 31, 11, 45 }, { 33, 8, 30 }, { 33, 8, 30 }, { 29, 8, 29 }, { 29, 8, 29 }, { 29, 8, 29 }, { 29, 8, 29 }, { 13, 18, 44 }, { 13, 18, 44 },
                { 13, 8, 17 }, { 23, 11, 92 }, { 30, 11, 120 }, { 37, 11, 120 }, { 44, 11, 148 }, { 51, 11, 148 }, { 19, 8, 16 }, { 19, 8, 17 }, { 19, 8, 17 }, { 32, 8, 32 }, { 32, 8, 32 }, { 19, 8, 16 }, { 5, 5, 1 }, { 7, 7, 1 }, { 9, 9, 1 }, { 15, 15, 1 }, { 21, 8, 12 }, { 21, 8, 12 },
                { 21, 8, 12 }, { 21, 8, 12 }, { 33, 8, 30 }, { 33, 8, 30 }, { 36, 8, 21 }, { 36, 8, 21 } };
        for (Piece k : Piece.values()) {
            var x = built(k.id());
            int[] z = sizes[k.ordinal()];
            if (x == null || x.w != z[0] || x.h != z[1] || x.len != z[2]) return k + ": " + (x == null ? "missing" : x.w + " " + x.h + " " + x.len);
        }
        TunnelPlan.Copy ring = new TunnelPlan.Copy();   // the metro's own walls are of mods the test server does not have
        ring.w = ring.h = 7;
        ring.len = 2;
        ring.cells.add(new TunnelPlan.Cell(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), null, java.util.List.of()));
        ring.cells.add(new TunnelPlan.Cell(stone, null, java.util.List.of()));
        ring.at = new int[7 * 7 * 2];
        for (int i = 0; i < ring.at.length; i++) ring.at[i] = Math.max(Math.abs(i % 7 - 3), Math.abs(i / 7 % 7 - 3)) == 2 ? 1 : 0;
        ring.at[3] = 1;   // something under the middle, the search starts above it
        hollow(ring, 3, 0);
        if (ring.cell(0, 0, 0).state() != TunnelPlan.KEEP || !ring.cell(1, 3, 3).state().isAir()) return "hollow: " + ring.cell(0, 0, 0).state() + " outside, " + ring.cell(1, 3, 3).state() + " inside";
        be.piece(Piece.STATION.id());
        if (!be.once || be.limit != 35 || !be.data().at().equals(o.offset(-11, 0, 19))) return "station: " + be.once + " " + be.limit + " " + be.data();
        be.then(Piece.TUNNEL.id(), 64);
        be.then(Piece.TUNNEL.id(), 64);
        be.then(Piece.EXIT.id(), 0);
        if (!be.route().equals("Tunnel 128, Exit")) return "route: " + be.route();
        be.running = true;
        be.done = 34;
        be.next(l, be.data());
        if (!be.running || be.once || be.limit != 128 || be.done != 0 || !be.data().at().equals(o.offset(-5, 0, 19 - 35)) || !be.route().equals("Exit")) return "after the station: " + be.limit + " " + be.data() + " " + be.route();
        be.stop(null);
        String line = line(l, be, o.offset(0, 0, 20));
        l.removeBlock(o.offset(0, 0, 20), false);
        if (line != null) return line;
        line = mine(l, o.offset(0, 0, 20));
        return line == null ? rails(l, o.offset(48, 0, 0)) : line;
    }

    /** 3.5: only digging: everything stays in the bore, nothing gets into the chest and nothing is built. */
    private static String mine(ServerLevel l, BlockPos at) {
        var stone = net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, -1, -6), at.offset(6, 10, -1))) l.setBlock(p, stone, Block.UPDATE_CLIENTS);
        l.removeBlock(at, false);
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);   // looks north
        l.setBlock(at.above(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be) || !(l.getBlockEntity(at.above()) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity box)) return "no bore";
        be.piece(Piece.MINE.id());
        if (be.start() == null) return "mine: no Cutter Ring needed";
        be.cut = 2;
        if (be.once || !be.data().at().equals(at.offset(-4, 0, -1))) return "mine: " + be.once + " " + be.data();
        be.limit = 3;
        if (be.calculateStressApplied() != 32) return "mine: at rest it wants " + be.calculateStressApplied();
        String no = be.start();
        if (be.calculateStressApplied() != 128) return "mine: it only wants " + be.calculateStressApplied();
        for (int i = 0; i < 20 && no == null && be.running; i++) no = be.step(l, be.data(), built(be.piece), 0.5f);
        if (no != null || be.running) return "mine: " + no + " at " + be.done;
        long n = be.stock.count(net.minecraft.world.item.Items.COBBLED_DEEPSLATE);
        if (!box.isEmpty()) return "mine: something got into the chest";
        boolean clean = true;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, 0, -3), at.offset(4, 8, -1))) clean &= l.getBlockState(p).isAir();
        if (n != 9 * 9 * 3 || !clean || !l.getBlockState(at.offset(0, -1, -2)).is(net.minecraft.world.level.block.Blocks.DEEPSLATE)) return "mine: " + n + " deepslate, empty " + clean;
        String pressed = press(l, at, be);
        if (pressed != null) return pressed;
        box.clearContent();
        l.removeBlock(at.above(), false);
        l.removeBlock(at, false);
        return null;
    }

    /** 3.5.2: the bore's own storage: pressing loses nothing and stops at the ring or where the tick is gone, it only opens while it turns, survives saving, and is hard to break. */
    private static String press(ServerLevel l, BlockPos at, TunnelBore.BE be) {
        var stock = be.stock;
        var cobble = net.minecraft.world.item.Items.COBBLESTONE;
        for (int kind = 0; kind < 2; kind++) for (int cut = 0; cut <= 3; cut++) {
            var raw = kind == 0 ? net.minecraft.world.item.Items.COBBLED_DEEPSLATE : cobble;
            stock.slots.clear();
            stock.press.clear();
            be.cut = cut;
            long stones = 3 * 59049L + 4321, sum = 0, each = 1;
            stock.add(new ItemStack(raw), stones);
            stock.squeeze(l);
            if (stock.count(raw) != stones) return "press: it is off and works";
            stock.press.put(raw, true);
            stock.squeeze(l);
            sum = stock.count(raw);
            for (int t = 0; t < 5; t++) {
                long n = stock.count(CreateMachines.COMPRESSED.get(kind * 5 + t).get().asItem());
                sum += n * (each *= 9);
                if (t < cut + 1 && n > 8 || t > cut + 1 && n > 0 || t == cut + 1 && n == 0) return "press: " + n + " of step " + t + " with ring " + cut;
            }
            if (sum != stones || stock.count(raw) > 8) return "press: " + stones + " stones became " + sum + " with ring " + cut;
        }
        // without the tick on the Compressed ones it stops there; other things with a way back get pressed too, the rest does not
        var first = CreateMachines.COMPRESSED.get(5).get().asItem();
        stock.slots.clear();
        stock.press.clear();
        stock.press.put(cobble, true);
        stock.press.put(first, false);
        stock.press.put(net.minecraft.world.item.Items.RAW_IRON, true);
        stock.press.put(net.minecraft.world.item.Items.SAND, true);
        stock.add(new ItemStack(cobble), 900);
        stock.add(new ItemStack(net.minecraft.world.item.Items.RAW_IRON), 20);
        stock.add(new ItemStack(net.minecraft.world.item.Items.SAND), 40);
        stock.squeeze(l);
        if (stock.count(first) != 100 || stock.count(net.minecraft.world.item.Items.RAW_IRON_BLOCK) != 2 || stock.count(net.minecraft.world.item.Items.RAW_IRON) != 2 || stock.count(net.minecraft.world.item.Items.SAND) != 40)
            return "press: " + stock.count(first) + " Compressed Cobblestone, " + stock.count(net.minecraft.world.item.Items.RAW_IRON_BLOCK) + " raw iron blocks";
        // the void list
        be.voids.clear();
        be.voids.put(net.minecraft.world.item.Items.DIRT, false);
        be.voids.put(net.minecraft.world.item.Items.GRAVEL, true);
        for (int i = 0; i < 3; i++) {
            be.bank(new ItemStack(net.minecraft.world.item.Items.DIRT, 50));
            be.bank(new ItemStack(net.minecraft.world.item.Items.GRAVEL, 50));
        }
        be.voids.clear();
        if (stock.count(net.minecraft.world.item.Items.DIRT) != 0 || stock.count(net.minecraft.world.item.Items.GRAVEL) != 64) return "stock: void list " + stock.count(net.minecraft.world.item.Items.GRAVEL);
        // saved and loaded
        var other = new BoreStock(be);
        other.load(stock.save(l.registryAccess()), l.registryAccess());
        if (other.count(first) != 100 || other.pressed(first) || !other.pressed(cobble) || other.slots.size() != stock.slots.size()) return "stock: it does not survive saving";
        // only open while it turns
        var out = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at, Direction.UP);
        var hand = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
        hand.getInventory().clearContent();
        if (out == null || out.getSlots() != 0) return "stock: open without rotation";
        be.give(hand, new ItemStack(first), 2);
        if (stock.count(first) != 100 || !hand.getInventory().isEmpty()) return "stock: a hand gets in without rotation";
        be.show = 64;
        be.give(hand, new ItemStack(first), 1);
        be.give(hand, new ItemStack(first), 0);
        if (stock.count(first) != 35 || hand.getInventory().countItem(first) != 65) return "stock: " + stock.count(first) + " left, " + hand.getInventory().countItem(first) + " in the hand";
        be.give(hand, new ItemStack(first), 2);
        if (stock.count(first) != 0 || hand.getInventory().countItem(first) != 100) return "stock: not everything came out";
        int slots = out.getSlots(), sand = -1;
        for (int i = 0; i < slots; i++) if (out.getStackInSlot(i).is(net.minecraft.world.item.Items.SAND)) sand = i;
        if (sand < 0 || out.extractItem(sand, 64, true).getCount() != 40 || out.extractItem(sand, 64, false).getCount() != 40 || out.getSlots() != slots - 1 || out.insertItem(0, new ItemStack(cobble), false).isEmpty()) return "stock: the pipe side is wrong";
        // breaking it
        hand.getInventory().clearContent();
        hand.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.NETHERITE_PICKAXE));
        float full = l.getBlockState(at).getDestroyProgress(hand, l, at);
        stock.slots.clear();
        float empty = l.getBlockState(at).getDestroyProgress(hand, l, at);
        hand.getInventory().clearContent();
        if (full <= 0 || full > 1 / 199f || empty < full * 3) return "stock: breaking it full " + full + ", empty " + empty;
        // and gone with the machine
        stock.add(new ItemStack(net.minecraft.world.item.Items.DIAMOND), 100);
        l.removeBlock(at, false);
        if (!l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(4), e -> e.getItem().is(net.minecraft.world.item.Items.DIAMOND)).isEmpty()) return "stock: it dropped its items";
        return null;
    }

    private static void finish(TunnelBore.BE be) {
        be.done = be.limit;
    }

    /** 3.5: round corners, down, the side way of a switch and one or two tracks. */
    private static String line(ServerLevel l, TunnelBore.BE old, BlockPos at) {
        l.removeBlock(at, false);
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);   // looks north
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return "no bore";
        BlockPos floor = at.offset(0, -1, -1);   // under the first track
        be.piece(Piece.CURVE_LEFT.id());
        if (!be.once || be.limit != 29 || !be.data().at().equals(floor.offset(-22, 0, 0))) return "curve: " + be.limit + " " + be.data();
        finish(be);
        be.piece(Piece.TUNNEL.id());
        // north, 22 on and 23 to the left: now it goes west
        BlockPos next = floor.offset(-23, 0, -22);
        if (be.data().facing() != Direction.WEST || !be.data().at().equals(next.offset(0, 0, 6))) return "behind the curve: " + be.data() + " not " + next;
        be.done = 40;
        be.piece(Piece.RAMP_DOWN.id());
        next = next.offset(-40, 0, 0);
        if (!be.data().at().equals(next.offset(0, -10, 6))) return "ramp: " + be.data() + " not " + next;
        finish(be);
        be.piece(Piece.SWITCH_RIGHT.id());
        next = next.offset(-44, -10, 0);
        if (!be.data().at().equals(next.offset(0, 0, 6))) return "switch: " + be.data() + " not " + next;
        finish(be);
        be.side();
        // going west, right is north
        if (be.data().facing() != Direction.NORTH || !be.data().at().equals(next.offset(-22 - 6, 0, -23))) return "side way: " + be.data() + " of " + next;
        be.side();
        if (be.data().facing() != Direction.WEST || !be.data().at().equals(next.offset(-29, 0, 6))) return "straight on again: " + be.data();
        be.browse(-1);
        if (be.piece != Piece.MINE_BIG.id()) return "browsing back to " + piece(be.piece);
        be.browse(1);
        if (be.piece != Piece.TUNNEL.id()) return "browsing on to " + piece(be.piece);
        be.then(Piece.DOUBLE.id(), 0);
        if (!be.then.isEmpty()) return "two tracks behind one";
        // 45 degrees: 20 on, half a turn to the right, 10 at an angle, half a turn back; and the same with another half turn on top
        BlockPos from = next.offset(-29, 0, 0);
        be.limit = 20;
        be.then(Piece.TURN_RIGHT.id(), 0);
        be.then(Piece.STATION.id(), 0);
        be.then(Piece.TUNNEL.id(), 10);
        be.then(Piece.TURN_LEFT.id(), 0);
        be.then(Piece.TUNNEL.id(), 5);
        be.then(Piece.TURN_LEFT.id(), 0);
        be.then(Piece.TUNNEL.id(), 7);
        be.then(Piece.TURN_LEFT.id(), 0);
        be.then(Piece.TUNNEL.id(), 3);
        if (!be.route().equals("Turn 45 right, Tunnel 10, Turn 45 left, Tunnel 5, Turn 45 left, Tunnel 7, Turn 45 left, Tunnel 3")) return "a route with turns: " + be.route();
        be.running = true;
        String[] want = { "TURN_RIGHT", "SLANT_RIGHT", "IN_LEFT", "TUNNEL", "TURN_LEFT", "SLANT_LEFT", "OUT_LEFT", "TUNNEL" };
        // going west: right is north. along (x-) and right (z-) of the first track of each of them
        int[][] at45 = { { 20, 0 }, { 50, 18 }, { 60, 28 }, { 90, 45 }, { 95, 45 }, { 125, 27 }, { 132, 20 }, { 146, -7 } };
        for (int i = 0; i < want.length; i++) {
            be.done = be.limit - 1;
            be.next(l, be.data());
            Piece k = piece(be.piece);
            BlockPos track = TunnelPlan.cell(be.data().at(), be.data().facing(), 0, k.r, 0), hope = from.offset(-at45[i][0], 0, -at45[i][1]);
            if (!k.name().equals(want[i]) || !track.equals(hope)) return "turn " + i + ": " + k + " " + track.subtract(from) + " instead of " + want[i] + " " + hope.subtract(from);
        }
        if (be.data().facing() != Direction.SOUTH) return "the last turn goes " + be.data().facing();
        be.stop(null);
        be.done = 0;
        be.piece(Piece.TUNNEL.id());
        be.then.clear();
        be.then(Piece.SPLIT.id(), 0);
        be.then(Piece.DOUBLE.id(), 100);
        be.then(Piece.DEPOT_6.id(), 0);
        if (!be.route().equals("Split, Double tunnel 100")) return "one and two tracks: " + be.route();
        CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
        BlockPos was = be.data().at();
        be.loadWithComponents(t, l.registryAccess());
        if (!be.data().at().equals(was) || be.data().facing() != Direction.SOUTH) return "it forgets where the line is: " + be.data();
        return null;
    }

    /** 3.5: a quarter turn and a slope of Create track, built by the bore out of a plan, going east and going north. */
    private static String rails(ServerLevel l, BlockPos o) {
        var track = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:track")).defaultBlockState();
        var shape = com.simibubi.create.content.trains.track.TrackBlock.SHAPE;
        var turn = com.simibubi.create.content.trains.track.TrackBlock.HAS_BE;
        var zo = track.setValue(shape, com.simibubi.create.content.trains.track.TrackShape.ZO);
        var xo = track.setValue(shape, com.simibubi.create.content.trains.track.TrackShape.XO);
        TunnelPlan.Copy c = new TunnelPlan.Copy();   // south, 12 wide, 3 high, 12 long
        c.dir = Direction.SOUTH;
        c.w = 12;
        c.h = 3;
        c.len = 12;
        for (var s : new net.minecraft.world.level.block.state.BlockState[] { net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState(), zo.setValue(turn, true), xo.setValue(turn, true) })
            c.cells.add(new TunnelPlan.Cell(s, null, java.util.List.of()));
        c.at = new int[12 * 3 * 12];
        for (int a = 0; a < 12; a++) for (int r = 0; r < 12; r++) c.at[a * 36 + r] = 1;
        c.at[12 + 1] = 2;                    // slice 0, column 1, one up
        c.at[9 * 36 + 12 + 10] = 3;          // slice 9, column 10
        c.rails.add(new TunnelPlan.Rail(new int[] { 0, 1, 1 }, new net.minecraft.world.phys.Vec3(0, 0, 1), new int[] { 9, 10, 1 }, new net.minecraft.world.phys.Vec3(-1, 0, 0), false, "create:andesite"));
        TunnelPlan.Store store = TunnelPlan.Store.get(l);
        int id = store.put(c);
        if (TunnelPlan.Store.load(store.save(new CompoundTag(), l.registryAccess()), l.registryAccess()).plan(id).rails.size() != 1) return "rails: not saved";
        for (Direction dir : new Direction[] { Direction.EAST, Direction.NORTH }) {
            BlockPos start = o.offset(dir == Direction.EAST ? 0 : 20, 0, dir == Direction.EAST ? 0 : 40), at = start.relative(dir, -3).above();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.getChunk((start.getX() >> 4) + x, (start.getZ() >> 4) + z);
            l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), Block.UPDATE_ALL);
            if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return "rails: no bore";
            ItemStack plan = new ItemStack(CreateMachines.PLAN.get());
            plan.set(TunnelPlan.DATA.get(), new TunnelPlan.Data(id, l.dimension().location().toString(), start, dir.get2DDataValue(), 12, 3, 12));
            be.setPlan(plan);
            be.limit = 12;
            String no = be.start();
            for (int i = 0; i < 60 && be.running && no == null; i++) no = be.step(l, be.data(), c, 0.6f);
            if (no != null) return "rails: " + no;
            BlockPos p = TunnelPlan.cell(start, dir, 0, 1, 1), q = TunnelPlan.cell(start, dir, 9, 10, 1);
            if (!(l.getBlockEntity(p) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity a) || !(l.getBlockEntity(q) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity b)) return "rails: no tracks going " + dir + ": " + l.getBlockState(p) + " " + l.getBlockState(q);
            var k = a.getConnections().get(q);
            if (k == null || !k.isPrimary() || !b.getConnections().containsKey(p) || b.getConnections().get(p).isPrimary()) return "rails: not joined going " + dir;
            a.validateConnections();
            b.validateConnections();
            if (a.getConnections().size() != 1 || b.getConnections().size() != 1) return "rails: Create does not like them going " + dir;
            // like a hand-laid quarter turn: a quarter circle with a radius of 8.5 to 9
            if (k.getLength() < 12.5 || k.getLength() > 15) return "rails: " + k.getLength() + " long going " + dir;
            // and back from the world into a plan
            if (!(TunnelPlan.copy(l, start, TunnelPlan.cell(start, dir, 11, 11, 2), dir) instanceof TunnelPlan.Copy again) || again.rails.size() != 1) return "rails: not copied";
            var x = again.rails.get(0);
            if (!java.util.Arrays.equals(x.from(), new int[] { 0, 1, 1 }) || !java.util.Arrays.equals(x.to(), new int[] { 9, 10, 1 }) || x.fromAxis().distanceTo(new net.minecraft.world.phys.Vec3(0, 0, 1)) > 0.01
                    || x.toAxis().distanceTo(new net.minecraft.world.phys.Vec3(-1, 0, 0)) > 0.01) return "rails: copied as " + java.util.Arrays.toString(x.to()) + " " + x.toAxis();
            l.removeBlock(at, false);
        }
        return null;
    }
}
