package dev.stentik.ctccore.drive;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** CI only (CTC_CI_SHIP): builds a small ship, jumps to the Moon and back and checks that nothing got lost or doubled. */
public final class ShipSelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/shiptest");
    private static int tick;
    private static ServerSubLevel ship;

    private ShipSelfTest() {
    }

    public static void start() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            try {
                step(e.getServer(), ++tick);
            } catch (Throwable t) {
                LOG.error("CTC SHIP FAILED at tick {}", tick, t);
                e.getServer().halt(false);
            }
        });
    }

    private static void step(MinecraftServer server, int t) {
        ServerLevel earth = server.overworld(), moon = server.getLevel(Destinations.MOON);
        if (moon == null) throw new IllegalStateException("no Moon");
        if (t == 1) {
            force(earth);
            force(moon);
            build(earth, new BlockPos(2, 200, 2));
            build(moon, new BlockPos(2, 200, 2));   // takes the first plot, so the test ship has to move to another one
        } else if (t == 60) {
            assemble(moon, new BlockPos(2, 200, 2));
            ship = assemble(earth, new BlockPos(2, 200, 2));
        } else if (t == 80) {
            check(ship, "assembled");
            ServerSubLevel old = ship;
            ship = Ships.transfer(ship, moon);
            if (ship == null) throw new IllegalStateException("transfer to the Moon refused");
            if (!old.isRemoved() && SubLevelContainer.getContainer(earth).getAllSubLevels().contains(old)) throw new IllegalStateException("old ship is still there");
            check(ship, "moon, same tick");
        } else if (t == 140) {
            check(ship, "moon, later");
            ship = Ships.transfer(ship, earth);
            if (ship == null) throw new IllegalStateException("transfer home refused");
        } else if (t == 200) {
            check(ship, "home");
            if (SubLevelContainer.getContainer(earth).getAllSubLevels().size() != 1) throw new IllegalStateException("ships on earth: " + SubLevelContainer.getContainer(earth).getAllSubLevels().size());
            if (Ships.backups(server).size() != 2) throw new IllegalStateException("backups: " + Ships.backups(server));
            if (!Ships.restore(earth, Ships.backups(server).get(0), new net.minecraft.world.phys.Vec3(600, 0, 0))) throw new IllegalStateException("restore failed");
            LOG.info("CTC SHIP OK");
            server.halt(false);
        }
    }

    private static void force(ServerLevel l) {
        for (int x = -3; x <= 14; x++) for (int z = -3; z <= 3; z++) l.setChunkForced(x, z, true);
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static void build(ServerLevel l, BlockPos o) {
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) l.setBlock(o.offset(x, 0, z), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        l.setBlock(o.offset(1, 1, 1), Blocks.CHEST.defaultBlockState(), 3);
        ((ChestBlockEntity) l.getBlockEntity(o.offset(1, 1, 1))).setItem(5, new ItemStack(Items.DIAMOND, 37));
        l.setBlock(o.offset(3, 1, 3), DriveBlock.DRIVE.get().defaultBlockState(), 3);
        for (int y = 1; y <= 3; y++) l.setBlock(o.offset(3, y, 1), block("create:fluid_tank").defaultBlockState(), 3);
        l.setBlock(o.offset(1, 1, 3), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        ItemFrame f = new ItemFrame(l, o.offset(1, 1, 4), Direction.SOUTH);
        f.setItem(new ItemStack(Items.CLOCK));
        l.addFreshEntity(f);
    }

    private static ServerSubLevel assemble(ServerLevel l, BlockPos o) {
        List<BlockPos> all = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(o, o.offset(4, 4, 4))) if (!l.getBlockState(p).isAir()) all.add(p.immutable());
        return SubLevelAssemblyHelper.assembleBlocks(l, o.offset(2, 0, 2), all, new BoundingBox3i(o, o.offset(4, 4, 4)));
    }

    private static void check(ServerSubLevel s, String when) {
        int blocks = 0, diamonds = 0, drives = 0, tanks = 0, frames = 0;
        BlockPos controller = null;
        for (PlotChunkHolder h : s.getPlot().getLoadedChunks()) {
            var c = h.getChunk();
            for (BlockPos p : BlockPos.betweenClosed(c.getPos().getMinBlockX(), c.getMinBuildHeight(), c.getPos().getMinBlockZ(),
                    c.getPos().getMaxBlockX(), c.getMaxBuildHeight() - 1, c.getPos().getMaxBlockZ()))
                if (!c.getBlockState(p).isAir()) blocks++;
            for (BlockEntity be : c.getBlockEntities().values()) {
                if (be instanceof ChestBlockEntity chest) diamonds += chest.countItem(Items.DIAMOND);
                if (be instanceof DriveBlock.BE) drives++;
                if (be instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank) {
                    tanks++;
                    BlockPos at = tank.getControllerBE() == null ? null : tank.getControllerBE().getBlockPos();
                    if (at == null || controller != null && !controller.equals(at)) throw new IllegalStateException(when + ": tank fell apart, " + controller + " / " + at);
                    controller = at;
                }
            }
        }
        for (Entity e : s.getLevel().getAllEntities()) if (e instanceof ItemFrame f && !f.isRemoved() && s.getPlot().contains(f.position()) && f.getItem().is(Items.CLOCK)) frames++;
        LOG.info("{}: {} blocks, {} diamonds, {} drives, {} tanks, {} frames, y {}", when, blocks, diamonds, drives, tanks, frames, s.logicalPose().position().y);
        if (blocks != 31 || diamonds != 37 || drives != 1 || tanks != 3 || frames != 1) throw new IllegalStateException(when + ": the ship is not complete");
    }
}
