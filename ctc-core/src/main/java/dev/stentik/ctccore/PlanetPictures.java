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
        be.then(-1);
        be.then(-1);
        be.then(-4);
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
        be.then(-1);
        be.then(-3);
        be.then(-4);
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

    private PlanetPictures() {
    }
}
