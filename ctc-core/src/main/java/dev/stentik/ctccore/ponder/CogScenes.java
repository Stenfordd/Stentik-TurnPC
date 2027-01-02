package dev.stentik.ctccore.ponder;

import java.util.function.Consumer;

import dev.stentik.ctccore.CogBE;
import dev.stentik.ctccore.Machines;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/** 3.8: the Grand Cog. grand_cog.nbt (17 x 13 x 17): the core at 8,1,1 looks north, the middle of the floor is 8,1,8. Texts: tools/machines/gen_cog_ponder.py. */
public final class CogScenes {
    private static final BlockPos CORE = new BlockPos(8, 1, 1), BEACON = new BlockPos(8, 1, 8), BEARING = new BlockPos(15, 3, 8);

    private CogScenes() {
    }

    private static void start(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 17);
        scene.scaleSceneView(0.52f);
        scene.setSceneOffsetY(-4f);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void set(SceneBuilder scene, SceneBuildingUtil util, Consumer<CompoundTag> f) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), CogBE.class, f);
    }

    /** How it looks: power 0..1, and whether it works on an order. */
    private static void run(SceneBuilder scene, SceneBuildingUtil util, float power, double charge, String order) {
        set(scene, util, t -> {
            CompoundTag n = new CompoundTag(), c = t.getCompound("cog");
            n.putFloat("power", power);
            n.putFloat("gauge", .2f + .6f * power);
            t.put("now", n);
            c.putDouble("charge", charge);
            c.putDouble("chargeMax", 1);
            c.putLong("matter", 400_000);
            t.put("cog", c);
            ListTag l = new ListTag();
            if (order != null) {
                CompoundTag o = new CompoundTag();
                o.putString("id", order);
                o.putInt("n", 64);
                l.add(o);
            }
            t.put("orders", l);
        });
    }

    private static void stand(SceneBuilder scene, SceneBuildingUtil util) {
        scene.world().setBlocks(util.select().fromTo(1, 1, 1, 15, 12, 15).substract(util.select().position(CORE)).substract(util.select().position(BEACON)), Blocks.AIR.defaultBlockState(), false);
        scene.world().modifyBlock(CORE, s -> s.setValue(Machines.FORMED, true), false);
        set(scene, util, t -> {
            CompoundTag m = t.getCompound("machine");
            m.putBoolean("formed", true);
            t.put("machine", m);
        });
    }

    public static void building(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "grand_cog", "Building a Grand Cog");
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("The Grand Cog stands on the ground, with its front to you, a free floor of 15x15 behind it and 12 blocks of air above")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(120)
                .text("Right-click it: it builds the rest out of your inventory. 265 Grand Casing, 8 Grand Glass, 24 Grand Ring, a Grand Bearing and a Beacon")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget();
        scene.idle(30);
        for (int y = 1; y <= 12; y++) {
            Selection row = util.select().fromTo(1, y, 1, 15, y, 15);
            scene.world().showSection(y == 1 ? row.substract(util.select().position(CORE)) : row, Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(60);
        scene.overlay().showText(90)
                .text("The shaft goes into the Grand Bearing on the left side, two blocks above the ground")
                .pointAt(util.vector().blockSurface(BEARING, Direction.EAST)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        stand(scene, util);
        scene.idle(20);
        run(scene, util, .4f, 0, null);
        scene.overlay().showText(100)
                .colored(PonderPalette.GREEN)
                .text("Any SU your base does not need make it run. FE on any of its blocks count as SU too")
                .pointAt(util.vector().centerOf(8, 8, 8)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void goods(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "grand_cog_goods", "Stone into goods");
        stand(scene, util);
        scene.world().showSection(util.select().position(CORE).add(util.select().position(BEACON)), Direction.DOWN);
        run(scene, util, .4f, 0, null);
        scene.idle(20);
        scene.rotateCameraY(150);
        scene.idle(30);
        scene.overlay().showControls(util.vector().topOf(10, 2, 15), Pointing.DOWN, 60).withItem(new ItemStack(Items.COBBLESTONE));
        scene.overlay().showText(110)
                .text("Stone goes in at the left port: from a belt or a chest behind it, or with a funnel on any block. A cobblestone is 1 Matter")
                .pointAt(util.vector().topOf(10, 2, 15)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("Show it 64 pieces of a raw material once, or one Create part, and it can make that out of Matter")
                .pointAt(util.vector().centerOf(8, 8, 8)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        run(scene, util, .7f, 0, "minecraft:diamond");
        scene.overlay().showText(110)
                .text("What you order leaves at the right port. The more SU, the faster it goes, and diamonds or netherite need a lot of them")
                .pointAt(util.vector().topOf(6, 2, 15)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        run(scene, util, .5f, .7, null);
        scene.rotateCameraY(-150);
        scene.idle(30);
        scene.overlay().showText(120)
                .colored(PonderPalette.BLUE)
                .text("Overdrive puts free SU aside while nothing is ordered, the pillars show how much. The next order is then done at once")
                .pointAt(util.vector().centerOf(12, 7, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(130);
        scene.markAsFinished();
    }

    public static void base(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "grand_cog_base", "Good for the base");
        stand(scene, util);
        scene.world().showSection(util.select().position(CORE).add(util.select().position(BEACON)), Direction.DOWN);
        run(scene, util, 1, 1, null);
        scene.idle(20);
        scene.overlay().showText(120)
                .text("It helps the whole base: light without monsters, a shield against explosions and fire, no rain, faster plants and Beacon effects")
                .pointAt(util.vector().centerOf(8, 12, 8)).placeNearTarget().attachKeyFrame();
        scene.idle(130);
        scene.overlay().showText(110)
                .text("All claimed chunks of your team that touch each other are covered. Every bonus costs SU all the time")
                .pointAt(util.vector().centerOf(8, 8, 8)).placeNearTarget();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("If the base needs more SU, goods slow down first, then bonuses wait and come back by themselves")
                .pointAt(util.vector().centerOf(5, 3, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Step on the glass: once unlocked, it charges your gear with FE and repairs it with Matter")
                .pointAt(util.vector().topOf(BEACON)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
