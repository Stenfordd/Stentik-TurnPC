package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.Vec3;

/** Pictures only (branch metro-shots). */
public final class PlanetPictures {
    public static final String[] PLANETS = { "moon", "mars", "venus", "mercury" };
    private static CtcGeoMob boss;

    public static BlockPos site(ServerPlayer p, int n) {
        ServerLevel l = p.serverLevel();
        PlanetSites.Site s = new PlanetSites.Site();
        s.x = 6000 + n * 128;
        s.z = 0;
        BlockPos c = new BlockPos(s.x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, s.x + 60, 0) - 1, 0);
        if (!l.getBlockState(c).is(Blocks.LODESTONE)) {
            for (int cx = s.x - 48 >> 4; cx <= s.x + 48 >> 4; cx++) for (int cz = -3; cz <= 3; cz++) l.getChunk(cx, cz);
            PlanetSites.build(l, s, PLANETS[n]);
            c = s.centre();
        }
        return c;
    }

    /** The site where it really stands, on Northstar's ground. */
    public static BlockPos real(ServerPlayer p, int n, double x, double y, double z, double tx, double ty, double tz) {
        ServerLevel l = p.server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("northstar", PLANETS[n])));
        PlanetSites.Site s = PlanetSites.get(l).at(0, 0);
        if (!s.built && REAL[n] == null) {
            for (int cx = s.x - 48 >> 4; cx <= s.x + 48 >> 4; cx++) for (int cz = s.z - 48 >> 4; cz <= s.z + 48 >> 4; cz++) l.getChunk(cx, cz);
            PlanetSites.build(l, s, PLANETS[n]);
            REAL[n] = s.centre();
        }
        BlockPos o = REAL[n];
        double dx = tx - x, dy = ty - y, dz = tz - z;
        p.teleportTo(l, o.getX() + x, o.getY() + y - p.getEyeHeight(), o.getZ() + z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        return o;
    }

    private static final BlockPos[] REAL = new BlockPos[4];

    private static CtcGeoMob put(ServerLevel l, CtcGeoMob.Kind k, double x, double y, double z, float yaw) {
        CtcGeoMob m = GeoMobs.create(k, l);
        m.moveTo(x, y, z, yaw, 0);
        m.yBodyRot = m.yHeadRot = yaw;
        m.setNoAi(true);
        m.setPersistenceRequired();
        m.setSilent(true);
        l.addFreshEntity(m);
        return m;
    }

    public static void clear(ServerLevel l, BlockPos c) {
        for (var m : l.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(c).inflate(40))) m.discard();
    }

    /** The champion and two of the small ones, on their floor. */
    public static void group(ServerPlayer p, int n, BlockPos c) {
        ServerLevel l = p.serverLevel();
        clear(l, c);
        put(l, PlanetMobs.champion(PLANETS[n]), c.getX() + 0.5, c.getY() + 1 + (n == 3 ? 1 : 0), c.getZ() - 1.5, 12);
        put(l, PlanetMobs.small(PLANETS[n]), c.getX() - 3, c.getY() + 1 + (n == 3 ? 1 : 0), c.getZ() + 1.5, -16);
        put(l, PlanetMobs.small(PLANETS[n]), c.getX() + 4, c.getY() + 1 + (n == 3 ? 1 : 0), c.getZ() + 1.2, 30);
    }

    /** One real attack. */
    public static void attack(ServerPlayer p, int n, BlockPos c, int step) {
        ServerLevel l = p.serverLevel();
        clear(l, c);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setInvulnerable(true);
        boss = GeoMobs.create(PlanetMobs.champion(PLANETS[n]), l);
        boss.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 0, 0);
        boss.setPersistenceRequired();
        boss.mind.home = new Vec3(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
        boss.mind.step = step;
        boss.mind.wait = 30;
        l.addFreshEntity(boss);
        boss.setTarget(p);
    }

    /** A metro piece as it stands in nbt, its floor on y. */
    public static void piece(ServerPlayer p, String name, BlockPos at) {
        ServerLevel l = p.serverLevel();
        var t = l.getStructureManager().get(CtcCore.id(name)).orElseThrow();
        for (int cx = at.getX() >> 4; cx <= at.getX() + t.getSize().getX() >> 4; cx++) for (int cz = at.getZ() >> 4; cz <= at.getZ() + t.getSize().getZ() >> 4; cz++) l.getChunk(cx, cz);
        t.placeInWorld(l, at, at, new StructurePlaceSettings(), l.random, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** The bore's screen with a station chosen and a route behind it. */
    public static void screen(ServerPlayer p, BlockPos at) {
        ServerLevel l = p.serverLevel();
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return;
        be.piece(-2);
        be.then.clear();
        be.then(-1, 64);
        be.then(-1, 64);
        be.then(-4, 0);
        be.show = 128;
        be.picture(p);
    }

    /** A real bore builds station, tunnel, crossing and exit into rock, with exactly the material each slice needs. Returns what went wrong. */
    public static String line(ServerPlayer p, BlockPos at) {
        ServerLevel l = p.serverLevel();
        for (int cx = at.getX() - 24 >> 4; cx <= at.getX() + 24 >> 4; cx++) for (int cz = at.getZ() - 16 >> 4; cz <= at.getZ() + 180 >> 4; cz++) l.getChunk(cx, cz);
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-20, -2, 1), at.offset(20, 27, 160))) l.setBlock(b, Blocks.STONE.defaultBlockState(), 18);
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH), 3);
        l.setBlock(at.above(), Blocks.BARREL.defaultBlockState(), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be) || !(l.getBlockEntity(at.above()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity box)) return "no bore";
        be.voids.put(net.minecraft.world.item.Items.COBBLESTONE, false);
        be.piece(-2);
        be.then(-1, 64);
        be.then(-3, 0);
        be.then(-4, 0);
        String no = be.start();
        if (no != null) return no;
        for (int i = 0; i < 2000 && be.running; i++) {
            var c = BoreSchematic.built(be.piece);
            box.clearContent();
            java.util.List<net.minecraft.world.item.ItemStack> need = new java.util.ArrayList<>();
            for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) for (var x : c.cell(be.done, r, u).cost()) TunnelPlan.add(need, x, x.getCount());
            int slot = 0;
            for (var x : need) for (int n = x.getCount(); n > 0 && slot < 27; n -= x.getMaxStackSize()) box.setItem(slot++, x.copyWithCount(Math.min(n, x.getMaxStackSize())));
            String s = be.step(l, be.data(), c, 1);
            if (s != null) return be.piece + " at " + be.done + ": " + s;
        }
        // is all of it there?
        int wrong = 0, all = 0;
        String first = "";
        int[][] route = { { -2, 0 }, { -1, 35 }, { -3, 35 + 64 }, { -4, 35 + 64 + 31 } };
        for (int[] q : route) {
            var c = BoreSchematic.built(q[0]);
            for (int a = 0; a < (q[0] == -1 ? 64 : c.len); a++) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                var want = c.cell(a, r, u).state();
                if (want == TunnelPlan.KEEP) continue;
                BlockPos b = TunnelPlan.cell(at.offset(c.w / 2, -1, 1 + q[1]), net.minecraft.core.Direction.SOUTH, a, r, u);
                all++;
                if (!l.getBlockState(b).is(want.getBlock())) {
                    wrong++;
                    if (first.isEmpty()) first = q[0] + " " + a + " " + r + " " + u + ": " + l.getBlockState(b) + " instead of " + want;
                }
            }
        }
        return "running " + be.running + ", " + be.status + " wrong " + wrong + " of " + all + " " + first;
    }

    // ================= 3.5: the metro goes round corners =================

    private static final java.util.Map<String, TunnelPlan.Data> AT = new java.util.LinkedHashMap<>();

    /** A real bore builds the line into the air: down a switch, a ramp, glass in the sea, two tracks, a depot, and the side way. */
    public static String metro35(ServerPlayer p, BlockPos at) {
        Object[][] route = { { BoreSchematic.Piece.TUNNEL, 17 }, { BoreSchematic.Piece.SWITCH_LEFT, 0 }, { BoreSchematic.Piece.TURN_RIGHT, 0 }, { BoreSchematic.Piece.TUNNEL, 30 }, { BoreSchematic.Piece.TURN_LEFT, 0 }, { BoreSchematic.Piece.RAMP_DOWN, 0 }, { BoreSchematic.Piece.GLASS, 51 }, { BoreSchematic.Piece.SPLIT, 0 },
                { BoreSchematic.Piece.DOUBLE, 34 }, { BoreSchematic.Piece.DOUBLE_RIGHT, 0 }, { BoreSchematic.Piece.MERGE, 0 }, { BoreSchematic.Piece.DEPOT_6, 0 }, null, { BoreSchematic.Piece.CURVE_RIGHT, 0 }, { BoreSchematic.Piece.RAMP_UP, 0 }, { BoreSchematic.Piece.WORKSHOP, 0 } };
        return dig(p, at, route);
    }

    /** A station at a base, its switch, a small depot and the workshop. */
    public static String base35(ServerPlayer p, BlockPos at) {
        String s = dig(p, at, new Object[][] { { BoreSchematic.Piece.STATION, 0 }, { BoreSchematic.Piece.SWITCH_RIGHT, 0 }, { BoreSchematic.Piece.TUNNEL, 34 }, null, { BoreSchematic.Piece.DEPOT_3, 0 }, { BoreSchematic.Piece.WORKSHOP, 0 } });
        for (var q : new Object[][] { { "STATION", 7 }, { "SWITCH_RIGHT", 5 }, { "DEPOT_3", 7 }, { "WORKSHOP", 8 } }) if (AT.containsKey((String) q[0])) open(p, (String) q[0], (int) q[1]);
        return s;
    }

    private static String dig(ServerPlayer p, BlockPos at, Object[][] route) {
        ServerLevel l = p.serverLevel();
        l.getServer().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, l.getServer());
        chunks(l, at, 40);
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH), 3);
        l.setBlock(at.above(), Blocks.BARREL.defaultBlockState(), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be) || !(l.getBlockEntity(at.above()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity box)) return "no bore";
        be.voids.put(net.minecraft.world.item.Items.COBBLESTONE, false);
        be.voids.put(net.minecraft.world.item.Items.SAND, false);
        StringBuilder out = new StringBuilder();
        for (Object[] q : route) {
            if (q == null) {
                be.side();
                continue;
            }
            BoreSchematic.Piece k = (BoreSchematic.Piece) q[0];
            if (BoreSchematic.piece(be.piece).choice() != k) be.piece(k.id());
            if (BoreSchematic.piece(be.piece).choice() != k) return out + " cannot choose " + k + ": " + be.status;
            if ((int) q[1] > 0) be.limit = (int) q[1];
            var c = BoreSchematic.built(be.piece);
            var d = be.data();
            AT.put(BoreSchematic.piece(be.piece).name(), d);
            chunks(l, TunnelPlan.cell(d, c, be.limit / 2, c.w / 2, 0), Math.max(c.w, be.limit) / 2 + 24);
            if (k == BoreSchematic.Piece.GLASS) sea(l, d, be.limit);
            String no = be.start();
            if (no != null) return out + " " + k + ": " + no;
            for (int i = 0; i < 1000 && be.running; i++) {
                box.clearContent();
                java.util.List<net.minecraft.world.item.ItemStack> need = new java.util.ArrayList<>();
                for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) for (var x : c.cell(be.done, r, u).cost()) TunnelPlan.add(need, x, x.getCount());
                int slot = 0;
                for (var x : need) for (int n = x.getCount(); n > 0 && slot < 27; n -= x.getMaxStackSize()) box.setItem(slot++, x.copyWithCount(Math.min(n, x.getMaxStackSize())));
                String s = be.step(l, be.data(), c, 1);
                if (s != null) return out + " " + k + " at " + be.done + ": " + s;
            }
            int wrong = 0;
            for (int a = 0; a < be.done; a++) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) {
                var want = c.cell(a, r, u).state();
                BlockPos b = TunnelPlan.cell(d, c, a, r, u);
                if (want == TunnelPlan.KEEP) continue;
                var is = l.getBlockState(b);
                if (want.isAir() ? !is.getFluidState().isEmpty() || !is.isAir() && !net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(is.getBlock()).getPath().equals("fake_track") : !is.is(want.getBlock())) wrong++;
            }
            out.append(k).append(" ").append(c.rails.size()).append(" curves, wrong ").append(wrong).append("; ");
        }
        return out.toString();
    }

    private static void chunks(ServerLevel l, BlockPos c, int r) {
        for (int x = c.getX() - r >> 4; x <= c.getX() + r >> 4; x++) for (int z = c.getZ() - r >> 4; z <= c.getZ() + r >> 4; z++) l.getChunk(x, z);
    }

    private static void sea(ServerLevel l, TunnelPlan.Data d, int len) {
        var r = new java.util.Random(5);
        String[] corals = { "tube", "brain", "bubble", "fire", "horn" };
        for (int a = 0; a < len; a++) for (int x = -16; x < 29; x++) {
            boolean in = x >= 1 && x <= 11;
            double hill = 1.2 + Math.sin(a * 0.35 + x * 0.2) * 0.8 + Math.max(0, Math.abs(x - 6) - 9) * 0.25;
            for (int u = -3; u <= 16; u++) l.setBlock(TunnelPlan.cell(d.at(), d.facing(), a, x, u), (u <= hill && !(in && u > 0) ? Blocks.SAND : u == 16 ? Blocks.BARRIER : (a == 0 || a == len - 1 || x == -16 || x == 28) && !(in && u <= 9) ? Blocks.BARRIER : Blocks.WATER).defaultBlockState(), 18);
            if (in || a == 0 || a == len - 1) continue;
            int top = (int) Math.floor(hill) + 1;
            if (r.nextInt(5) == 0) {
                String k = corals[r.nextInt(5)];
                int h = 1 + r.nextInt(4);
                for (int i = 0; i < h; i++) l.setBlock(TunnelPlan.cell(d.at(), d.facing(), a, x, top + i), block(k + "_coral_block"), 18);
                l.setBlock(TunnelPlan.cell(d.at(), d.facing(), a, x, top + h), block(corals[r.nextInt(5)] + (r.nextBoolean() ? "_coral" : "_coral_fan")), 18);
            } else if (r.nextInt(7) == 0) l.setBlock(TunnelPlan.cell(d.at(), d.facing(), a, x, top), Blocks.SEA_PICKLE.defaultBlockState().setValue(net.minecraft.world.level.block.SeaPickleBlock.PICKLES, 4), 18);
            if (r.nextInt(26) == 0) {
                var f = (r.nextBoolean() ? net.minecraft.world.entity.EntityType.TROPICAL_FISH : net.minecraft.world.entity.EntityType.PUFFERFISH).create(l);
                BlockPos b = TunnelPlan.cell(d.at(), d.facing(), a, x, 5 + r.nextInt(7));
                f.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, r.nextInt(360), 0);
                f.setPersistenceRequired();
                if (f instanceof net.minecraft.world.entity.animal.TropicalFish t) t.setVariant(net.minecraft.world.entity.animal.TropicalFish.Pattern.values()[r.nextInt(12)]);
                l.addFreshEntity(f);
            }
        }
    }

    private static net.minecraft.world.level.block.state.BlockState block(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(id)).defaultBlockState();
    }

    /** What Create thinks of the tracks: one network for all of it, and how many wet cells are inside the glass by now. */
    public static String check35(ServerPlayer p) {
        for (String k : AT.keySet()) {   // the ticks that join tracks only run near a player
            var d0 = AT.get(k);
            var c0 = BoreSchematic.built(d0.plan());
            for (int a = 0; a < c0.len; a++) for (int r = 0; r < c0.w; r++) {
                BlockPos at = TunnelPlan.cell(d0, c0, a, r, BoreSchematic.piece(d0.plan()).u + 1 > c0.h ? 1 : 1);
                for (int u = 0; u < c0.h; u++) {
                    BlockPos q = TunnelPlan.cell(d0, c0, a, r, u);
                    var st = p.serverLevel().getBlockState(q);
                    if (st.getBlock() instanceof com.simibubi.create.content.trains.track.ITrackBlock) com.simibubi.create.content.trains.track.TrackPropagator.onRailAdded(p.serverLevel(), q, st);
                }
            }
        }
        StringBuilder b = new StringBuilder("networks " + com.simibubi.create.Create.RAILWAYS.trackNetworks.size());
        for (var g : com.simibubi.create.Create.RAILWAYS.trackNetworks.values()) b.append(" [").append(g.getNodes().size()).append(" nodes]");
        var d = AT.get("GLASS");
        var c = BoreSchematic.built(d.plan());
        int wet = 0;
        for (int a = 0; a < 51; a++) for (int u = 0; u < c.h; u++) for (int r = 0; r < c.w; r++) if (c.cell(a, r, u).state().isAir() && !p.serverLevel().getBlockState(TunnelPlan.cell(d.at(), d.facing(), a, r, u)).getFluidState().isEmpty()) wet++;
        return b + ", wet cells in the glass " + wet;
    }

    /** Eyes and target in the blocks of a piece: along, right, up. */
    public static void look(ServerPlayer p, String piece, double a, double r, double u, double ta, double tr, double tu) {
        var d = AT.get(piece);
        Vec3 o = Vec3.atCenterOf(d.at()), f = Vec3.atLowerCornerOf(d.facing().getNormal()), s = Vec3.atLowerCornerOf(d.facing().getClockWise().getNormal());
        Vec3 e = o.add(f.scale(a)).add(s.scale(r)).add(0, u, 0), t = o.add(f.scale(ta)).add(s.scale(tr)).add(0, tu, 0), v = t.subtract(e);
        p.teleportTo(p.serverLevel(), e.x, e.y - p.getEyeHeight(), e.z, (float) Math.toDegrees(Math.atan2(v.z, v.x)) - 90, (float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z))));
    }

    /** Takes the roof off. */
    public static void open(ServerPlayer p, String piece, int from) {
        var d = AT.get(piece);
        var c = BoreSchematic.built(d.plan());
        for (int a = 0; a < (c.shear != 0 ? 30 : c.len); a++) for (int r = 0; r < c.w; r++) for (int u = from; u < c.h; u++) if (c.cell(a, r, u).state() != TunnelPlan.KEEP)
            p.serverLevel().setBlock(TunnelPlan.cell(d, c, a, r, u), Blocks.AIR.defaultBlockState(), 18);
    }

    /** 3.5: the Endless Crown: 0 = from outside, 1 = the gate, 2 = a wave, 3 = a champion, 4 = the boons, 5 = the board. */
    public static void crown(ServerPlayer p, int step) {
        ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        p.server.overworld().setDayTime(5000);
        BlockPos c = EndlessArena.CENTRE;
        if (step == 0) {
            chunks(l, c, 60);
            dev.stentik.ctccore.sky.SkySites.ensure(l, "endless");
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            eye(p, l, c, 46, 26, 50, 0, 5, 0);
        } else if (step == 1) {
            dev.stentik.ctccore.sky.SkyHarbour.send(p, true);
            eye(p, l, new BlockPos(0, 186, 0), 3.5, 4.2, 5, 0, 4, 20);
        } else if (step == 2) {
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            var r = new EndlessArena.Run(l);
            r.test = java.util.List.of(p);
            r.party.add(p.getUUID());
            r.names.put(p.getUUID(), "KingStentik");
            EndlessArena.show(r, 7);
            eye(p, l, c, 14, 7, 17, -2, 1, -2);
        } else if (step == 3) {
            EndlessArena.show(EndlessArena.run, 10);
            eye(p, l, c, 10, 4.5, 12, 0, 2, 0);
        } else if (step == 4) {
            EndlessArena.show(EndlessArena.run, -1);
            eye(p, l, c, 0, 4, 1, 0, 2, -11);
        } else {
            EndlessArena.end(EndlessArena.run);
            EndlessArena.show(null, 0);
            eye(p, l, c, 0, 6, 6, 0, 9, -20);
        }
    }

    private static void eye(ServerPlayer p, ServerLevel l, BlockPos o, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        p.teleportTo(l, o.getX() + 0.5 + x, o.getY() + y - p.getEyeHeight(), o.getZ() + 0.5 + z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    /** Relic and gadgets on, for the panel. */
    public static void wear(ServerPlayer p) {
        var all = CreativeWorld.curios(p);
        if (all == null || !all.containsKey("relic/getStacks")) return;
        var s = new net.minecraft.world.item.ItemStack(PlanetRelics.ORRERY.get());
        s.set(CtcCore.WORN_OFF.get(), 8);
        all.get("relic/getStacks").setStackInSlot(0, s);
        all.get("gadget/getStacks").setStackInSlot(0, new net.minecraft.world.item.ItemStack(dev.stentik.ctccore.sky.SkyItems.CHRONO_KEY.get()));
    }

    /** The bore as a miner: a wall of deepslate, dug four deep, the head in front. */
    public static void mine35(ServerPlayer p, BlockPos at, boolean big) {
        ServerLevel l = p.serverLevel();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-12, -1, 1), at.offset(12, 18, 16))) l.setBlock(q, Blocks.DEEPSLATE.defaultBlockState(), 2);
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return;
        be.piece((big ? BoreSchematic.Piece.MINE_BIG : BoreSchematic.Piece.MINE).id());
        be.voids.put(net.minecraft.world.item.Items.COBBLED_DEEPSLATE, false);
        be.start();
        for (int i = 0; i < 5; i++) be.step(l, be.data(), BoreSchematic.built(be.piece), 1);
        be.picture(p);
    }

    public static void screen35(ServerPlayer p, BlockPos at) {
        ServerLevel l = p.serverLevel();
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return;
        be.piece(BoreSchematic.Piece.SWITCH_LEFT.id());
        for (var k : new BoreSchematic.Piece[] { BoreSchematic.Piece.TUNNEL, BoreSchematic.Piece.TURN_LEFT, BoreSchematic.Piece.GLASS }) be.then(k.id(), k == BoreSchematic.Piece.TUNNEL ? 200 : 100);
        be.show = 128;
        be.picture(p);
    }

    /** 3.5.2: the bore's own storage. how: 0 = a few things, 1 = locked, 2 = a lot of kinds, 3 = empty, 4 = another piece on the screen */
    public static void press35(ServerPlayer p, BlockPos at, int cut, int how) {
        ServerLevel l = p.serverLevel();
        l.setBlock(at, CreateMachines.BORE.get().defaultBlockState(), 3);
        if (!(l.getBlockEntity(at) instanceof TunnelBore.BE be)) return;
        be.piece((how == 4 ? BoreSchematic.Piece.TUNNEL : BoreSchematic.Piece.MINE_5).id());
        be.voids.put(net.minecraft.world.item.Items.GRAVEL, false);
        be.cut = cut;
        if (how != 3) {
            var k = net.minecraft.world.item.Items.COBBLED_DEEPSLATE;
            be.stock.press.put(k, true);
            be.stock.press.put(net.minecraft.world.item.Items.RAW_IRON, true);
            for (var i : new net.minecraft.world.item.Item[] { k, net.minecraft.world.item.Items.COBBLESTONE, net.minecraft.world.item.Items.RAW_IRON, net.minecraft.world.item.Items.TUFF, net.minecraft.world.item.Items.DIAMOND, net.minecraft.world.item.Items.REDSTONE, net.minecraft.world.item.Items.GRANITE })
                be.stock.add(new net.minecraft.world.item.ItemStack(i), i == k ? 254321 : i == net.minecraft.world.item.Items.COBBLESTONE ? 48213 : i == net.minecraft.world.item.Items.TUFF ? 9731 : 47);
            be.stock.squeeze(l);
        }
        if (how == 2) for (int n = 0; n < 40; n++) be.stock.add(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(60 + n)), 7 + n * n * 31L);
        be.show = how == 1 ? 0 : 128;
        be.picture(p);
    }

    private PlanetPictures() {
    }
}
