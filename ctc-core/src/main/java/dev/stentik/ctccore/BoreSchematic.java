package dev.stentik.ctccore;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;

import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
final class BoreSchematic {
    private BoreSchematic() {
    }

    /** What the bore builds without any plan, id = -1 - index: the group's own metro. All of them have the same ends and fit behind each other. */
    enum Piece {
        TUNNEL("ctc_metro", "Tunnel"), STATION("metro_station", "Station"), CROSSING("metro_crossing", "Crossing"), EXIT("metro_exit", "Exit"), DEPOT("metro_depot", "Depot");

        final String file, title;
        private TunnelPlan.Copy copy;
        private boolean tried;

        Piece(String file, String title) {
            this.file = file;
            this.title = title;
        }

        int id() {
            return TunnelPlan.METRO - ordinal();
        }
    }

    static Piece piece(int id) {
        int i = TunnelPlan.METRO - id;
        return i >= 0 && i < Piece.values().length ? Piece.values()[i] : null;
    }

    /** The blocks of a built-in piece. Null when it cannot be built here. */
    static TunnelPlan.Copy built(int id) {
        Piece p = piece(id);
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (p == null || server == null) return null;
        if (!p.tried) {
            p.tried = true;
            ServerLevel l = server.overworld();
            var t = l.getStructureManager().get(CtcCore.id(p.file)).orElse(null);
            if (t != null && read(l, t, ItemStack.EMPTY, BlockPos.ZERO, Direction.SOUTH, new BlockPos[2]) instanceof TunnelPlan.Copy c) p.copy = hollow(c);
        }
        return p.copy;
    }

    static TunnelPlan.Copy metro() {
        return built(TunnelPlan.METRO);
    }

    /** 3.4: the air that is not joined to the inside of the tunnel stays what it is: rock around the arch, not a pocket. */
    static TunnelPlan.Copy hollow(TunnelPlan.Copy c) {
        boolean[] in = new boolean[c.at.length];
        java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
        for (int u = c.h / 2 - 1; u < c.h; u++) if (c.cell(0, c.w / 2, u).state().isAir()) {
            todo.add(new int[] { 0, c.w / 2, u });
            in[(u * c.w) + c.w / 2] = true;
            break;
        }
        int[][] ways = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            for (int[] w : ways) {
                int a = p[0] + w[0], r = p[1] + w[1], u = p[2] + w[2];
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
        Object made = read(l, t, s, anchor, dir, box);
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
    static Object read(ServerLevel l, StructureTemplate t, ItemStack s, BlockPos anchor, Direction dir, BlockPos[] box) {
        if (t.getSize().getX() == 0) return "This schematic could not be read. Upload it again at the Schematic Table.";
        var settings = SchematicItem.getSettings(s, false);
        var level = new SchematicLevel(anchor, l);
        t.placeInWorld(level, anchor, anchor, settings, l.random, Block.UPDATE_CLIENTS);
        BlockPos end = anchor.offset(StructureTemplate.calculateRelativePosition(settings, new BlockPos(t.getSize()).offset(-1, -1, -1)));
        box[0] = new BlockPos(Math.min(anchor.getX(), end.getX()), Math.min(anchor.getY(), end.getY()), Math.min(anchor.getZ(), end.getZ()));
        box[1] = new BlockPos(Math.max(anchor.getX(), end.getX()), Math.max(anchor.getY(), end.getY()), Math.max(anchor.getZ(), end.getZ()));
        return TunnelPlan.copy(l, level, box[0], box[1], dir);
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
        Object made = read(l, t, s, o.offset(20, 0, 0), Direction.EAST, box);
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
        int[][] sizes = { { 13, 8, 17 }, { 25, 12, 35 }, { 31, 13, 31 }, { 21, 32, 41 }, { 31, 11, 45 } };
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
        hollow(ring);
        if (ring.cell(0, 0, 0).state() != TunnelPlan.KEEP || !ring.cell(1, 3, 3).state().isAir()) return "hollow: " + ring.cell(0, 0, 0).state() + " outside, " + ring.cell(1, 3, 3).state() + " inside";
        be.piece(Piece.STATION.id());
        if (!be.once || be.limit != 35 || !be.data().at().equals(o.offset(-11, 0, 19))) return "station: " + be.once + " " + be.limit + " " + be.data();
        be.then(Piece.TUNNEL.id());
        be.then(Piece.TUNNEL.id());
        be.then(Piece.EXIT.id());
        if (!be.route().equals("Tunnel 128, Exit")) return "route: " + be.route();
        be.running = true;
        be.done = 34;
        be.next(l, be.data());
        if (!be.running || be.once || be.limit != 128 || be.done != 0 || !be.data().at().equals(o.offset(-5, 0, 19 - 35)) || !be.route().equals("Exit")) return "after the station: " + be.limit + " " + be.data() + " " + be.route();
        be.stop(null);
        l.removeBlock(o.offset(0, 0, 20), false);
        return null;
    }
}
