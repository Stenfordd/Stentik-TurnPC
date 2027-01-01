package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

/** Pictures only. */
public final class FloodTest {
    static BlockPos at;

    public static void place(ServerLevel l, BlockPos p) {
        at = p;
        l.setBlock(p, CtcCore.FLOODLIGHT.get().defaultBlockState(), 3);
        // a hall under the ground and a roof, to see that floors below get light too
        for (int x = 20; x < 50; x++) for (int z = 20; z < 50; z++) { for (int y = 8; y < 12; y++) l.setBlock(p.offset(x, y, z), (y == 11 || x == 20 || z == 20 || x == 49 || z == 49 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2); }
        fill(l);
    }

    public static void fill(ServerLevel l) {
        if (l.getBlockEntity(at) instanceof Floodlight.BE b) for (int i = 0; i < 60; i++) b.energy.receiveEnergy(3000, false);
    }

    public static void report(ServerLevel l, String what) {
        int dark = 0, n = 0, left = 0;
        var b = l.getBlockEntity(at) instanceof Floodlight.BE q ? q : null;
        int[] ring = new int[6], of = new int[6];
        for (int x = -96; x <= 96; x += 3) for (int z = -96; z <= 96; z += 3) {
            double d = Math.hypot(x, z);
            if (d > 95 || !l.isLoaded(at.offset(x, 0, z))) continue;
            BlockPos p = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(x, 0, z));
            n++; of[(int) d / 16]++;
            if (l.getBrightness(LightLayer.BLOCK, p) < 1) { dark++; ring[(int) d / 16]++; }
        }
        int room = l.getBrightness(LightLayer.BLOCK, at.offset(35, 8, 35));
        for (int x = -100; x <= 100; x++) for (int z = -100; z <= 100; z++) if (l.isLoaded(at.offset(x, 0, z))) for (int y = -2; y < 20; y++) if (l.getBlockState(at.offset(x, y, z)).is(Blocks.LIGHT)) left++;
        TreeFarm.say("flood " + what + ": lights " + (b == null ? -1 : b.lights.size()) + " in the world " + left + " reach " + (b == null ? 0 : b.reach) + " size " + (b == null ? 0 : b.size) + " energy " + (b == null ? 0 : b.energy.getEnergyStored())
                + ", dark ground " + dark + " of " + n + " by distance " + java.util.Arrays.toString(ring) + "/" + java.util.Arrays.toString(of) + ", roofed room " + room + ", tick " + l.getServer().getAverageTickTimeNanos() / 1e6 + " ms");
    }

    public static void size(ServerLevel l, net.minecraft.server.level.ServerPlayer p) {
        l.getBlockState(at).useWithoutItem(l, p, new net.minecraft.world.phys.BlockHitResult(at.getCenter(), net.minecraft.core.Direction.UP, at, false));
    }

    public static void off(ServerLevel l) {
        if (l.getBlockEntity(at) instanceof Floodlight.BE b) b.energy.take(10_000_000);
    }

    public static void remove(ServerLevel l) { l.removeBlock(at, false); }
}
