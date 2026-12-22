package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** CI only (CTC_CI_SHIP): a Sky Beacon on an assembled airship has to know its real height. */
public final class ShipSelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/shiptest");
    private static int tick;

    private ShipSelfTest() {
    }

    public static void start() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            ServerLevel l = e.getServer().overworld();
            BlockPos o = new BlockPos(2, 300, 2);
            try {
                if (++tick == 1) {
                    for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setChunkForced(x, z, true);
                    for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) l.setBlock(o.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    l.setBlock(o.offset(1, 1, 1), SkyItems.SKY_BEACON.get().defaultBlockState(), 3);
                } else if (tick == 40) {
                    List<BlockPos> all = new ArrayList<>();
                    for (BlockPos p : BlockPos.betweenClosed(o, o.offset(2, 1, 2))) if (!l.getBlockState(p).isAir()) all.add(p.immutable());
                    ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(l, o, all, new BoundingBox3i(o, o.offset(2, 1, 2)));
                    BlockPos inside = null;
                    for (var h : ship.getPlot().getLoadedChunks())
                        for (BlockPos p : BlockPos.betweenClosed(h.getChunk().getPos().getMinBlockX(), l.getMinBuildHeight(), h.getChunk().getPos().getMinBlockZ(),
                                h.getChunk().getPos().getMaxBlockX(), l.getMaxBuildHeight() - 1, h.getChunk().getPos().getMaxBlockZ()))
                            if (h.getChunk().getBlockState(p).is(SkyItems.SKY_BEACON.get())) inside = p.immutable();
                    Vec3 real = SkyBeaconBlock.world(l, Vec3.atCenterOf(inside));
                    LOG.info("beacon block at {}, really at {}", inside, real);
                    if (real.distanceTo(Vec3.atCenterOf(o.offset(1, 1, 1))) > 3) throw new IllegalStateException("wrong place: " + real);
                    LOG.info("beacon ok (block Y {} is really Y {})", inside.getY(), (int) real.y);
                    dev.stentik.ctccore.SelfTest31.start(l);
                } else if (tick > 40 && dev.stentik.ctccore.SelfTest31.tick(l, tick - 40)) {
                    LOG.info("CTC SHIP OK");
                    e.getServer().halt(false);
                }
            } catch (Throwable t) {
                LOG.error("CTC SHIP FAILED", t);
                e.getServer().halt(false);
            }
        });
    }
}
