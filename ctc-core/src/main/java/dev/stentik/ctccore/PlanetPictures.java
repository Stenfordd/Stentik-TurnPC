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

    private PlanetPictures() {
    }
}
