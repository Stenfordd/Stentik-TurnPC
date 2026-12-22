package dev.stentik.ctccore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** CI only (part of the ship test): a Deep Drill has to dig and give out ore, a Wall Breacher has to leave a clear passage. */
public final class SelfTest31 {
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/shiptest");
    private static final BlockPos CORE = new BlockPos(3000, 100, 3000);
    private static WallBreach.Breach breach;

    private SelfTest31() {
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    public static void start(ServerLevel l) {
        for (String id : new String[] { "createpropulsion:platinum_ingot", "createpropulsion:raw_platinum", "createpropulsion:platinum_sheet", "createpropulsion:copycat_wing",
                "createpropulsion:thruster", "createpropulsion:solid_fuel_thruster", "createpropulsion:liquid_vector_thruster", "createpropulsion:ion_thruster",
                "createpropulsion:vector_thruster", "createpropulsion:vector_core", "createpropulsion:rcs_thruster", "createpropulsion:single_rcs_thruster",
                "simulated:gimbal_sensor", "simulated:redstone_magnet", "simulated:gyroscopic_mechanism", "create:portable_fluid_interface", "create:redstone_link", "sim_copycats:light_copycat" })
            check(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR) != Items.AIR, "missing item " + id);
        for (String id : new String[] { "createpropulsion:crushing/scorchia", "create:splashing/crushed_raw_gold", "createpropulsion:stonecutting/copycat_wing_from_zinc" })
            check(l.getServer().getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent(), "missing recipe " + id);
        // an anomaly with all runs won, over gold
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setChunkForced((CORE.getX() >> 4) + x, (CORE.getZ() >> 4) + z, true);
        Rifts data = Rifts.get(l);
        Rifts.Rift r = new Rifts.Rift();
        r.x = CORE.getX();
        r.y = CORE.getY();
        r.z = CORE.getZ();
        r.runs = 1;
        r.built = true;
        r.ore = Deposit.GOLD;
        data.list.add(r);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(CORE.offset(x, 0, z), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(CORE, Seismic.CORE.get().defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(CORE.above(), CreateMachines.DRILL.get().defaultBlockState(), Block.UPDATE_ALL);
        // a passage through the west side of the Wall, 20 blocks over the flat ground, with a hill in the way
        WallWorks w = WallWorks.get(l.getServer());
        w.built = true;
        WallWorks.Frame f = WallWorks.frame(0);
        int o = 250;
        BlockPos from = new BlockPos(f.lineX(o) + f.nx() * 15, -40, f.lineZ(o) + f.nz() * 15);
        for (int t = -64; t <= 32; t += 8) for (int a = -16; a <= 16; a += 8) {
            BlockPos p = new BlockPos(f.lineX(o + a) + f.nx() * t, 0, f.lineZ(o + a) + f.nz() * t);
            l.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        }
        Object plan = WallBreach.plan(l, w, from);
        check(plan instanceof WallBreach.Breach, "no plan: " + plan);
        breach = (WallBreach.Breach) plan;
        check(breach.floor == -41 && !breach.fromWilds, "wrong plan");
        for (int t = -29; t <= -14; t++) for (int mx = 0; mx < 15; mx++) for (int y = -46; y <= -20; y++) l.setBlock(breach.at(mx, y, t), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(WallBreach.plan(l, w, from.offset(f.nx() * 30, 0, f.nz() * 30)) instanceof String, "planned from too far away");
        w.breaches.add(breach);
    }

    /** True when everything has been checked. */
    public static boolean tick(ServerLevel l, int t) {
        BlockPos drill = CORE.above(), side = drill.offset(0, 1, 2);
        if (t == 30) {
            check(l.getBlockEntity(drill) instanceof SeismicDrill.DrillBE d && d.stage == 3, "the drill did not grow to stage 3");
            check(l.getCapability(Capabilities.ItemHandler.BLOCK, drill, Direction.UP) == null, "a drill before its third win gives out items");
            Rifts.used(l, Rifts.at(l, CORE));
        }
        if (t == 80) {
            check(l.getBlockEntity(drill) instanceof SeismicDrill.DrillBE d && d.stage == DeepDrill.STAGE, "no Deep Drill");
            check(l.getBlockState(side).is(Seismic.CASING.get()), "no body at " + side + ": " + l.getBlockState(side));
            var tank = l.getCapability(Capabilities.FluidHandler.BLOCK, side, Direction.NORTH);
            check(tank != null, "no tank on the body");
            FluidStack fuel = null;
            for (var fl : BuiltInRegistries.FLUID) if (BuiltInRegistries.FLUID.getKey(fl).toString().equals("createdieselgenerators:diesel")) fuel = new FluidStack(fl, 5000);
            check(fuel != null && tank.fill(fuel, FluidAction.EXECUTE) == 5000, "it does not take diesel");
            check(tank.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), FluidAction.SIMULATE) == 0, "it takes water");
        }
        if (t < 700) return false;
        var items = l.getCapability(Capabilities.ItemHandler.BLOCK, side, Direction.SOUTH);
        check(items != null, "no store on the body");
        int gold = 0;
        for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).is(Items.RAW_GOLD)) gold += items.extractItem(i, 64, false).getCount();
        LOG.info("deep drill: {} raw gold in {} ticks", gold, t - 80);
        check(gold >= 6 && gold <= 9, "wrong amount of ore: " + gold);
        check(Rifts.at(l, CORE).pumping, "it does not ask for its chunk");
        // the passage
        WallWorks w = WallWorks.get(l.getServer());
        LOG.info("passage: {} of {} slices, kinds {}", breach.done, WallBreach.LENGTH, java.util.Arrays.toString(breach.kinds));
        check(breach.finished(), "the passage is not finished");
        check(breach.kinds[0] == WallBreach.BRIDGE && breach.kinds[2] == WallBreach.TUNNEL && breach.kinds[3] == WallBreach.TUNNEL && breach.kinds[5] == WallBreach.BRIDGE, "wrong kinds");
        for (int d = -WallBreach.WILDS; d <= WallBreach.BASE; d++)
            for (int mx = 2; mx <= 12; mx++) {
                for (int y = 1; y <= WallBreach.HEIGHT; y++) {
                    BlockPos p = breach.at(mx, breach.floor + y, d);
                    check(l.getBlockState(p).isAir(), "blocked at " + p + ": " + l.getBlockState(p));
                    check(!WallWorks.protectedSpot(l, p) && !WallWorks.unbreakable(l, p) && WallWorks.passage(l, p), "no building allowed at " + p);
                }
                BlockPos p = breach.at(mx, breach.floor, d);
                BlockState s = l.getBlockState(p);
                check(s.is(WallBreach.ASPHALT.get()) || s.is(WallBreach.ASPHALT_LINE.get()) || s.is(WallBreach.ASPHALT_EDGE.get()), "no asphalt at " + p + ": " + s);
                check(WallWorks.unbreakable(l, p), "asphalt can be dug at " + p);
            }
        BlockState left = l.getBlockState(breach.at(2, breach.floor, 0)), right = l.getBlockState(breach.at(12, breach.floor, 0));
        check(left.is(WallBreach.ASPHALT_EDGE.get()) && left.getValue(WallBreach.Marked.FLIP) != right.getValue(WallBreach.Marked.FLIP), "edge lines not mirrored");
        LOG.info("edge lines {} {}", left, right);
        check(WallWorks.protectedSpot(l, breach.at(30, breach.floor, -20)), "building allowed next to the passage");
        return true;
    }
}
