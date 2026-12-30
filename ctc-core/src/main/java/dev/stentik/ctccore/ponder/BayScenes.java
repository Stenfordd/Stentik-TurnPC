package dev.stentik.ctccore.ponder;

import java.util.function.Consumer;

import dev.stentik.ctccore.BayBE;
import dev.stentik.ctccore.Machines;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;

/** 3.7: the Assembly Bay. assembly_bay.nbt (11 x 10 x 11): the core at 5,1,1 looks north, the floor 1..9 / 1 / 1..9, posts in its corners, the frame at 9. Texts: tools/machines/gen_machines.py. */
public final class BayScenes {
    private static final BlockPos CORE = new BlockPos(5, 1, 1);

    private BayScenes() {
    }

    private static void start(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.5f);
        scene.setSceneOffsetY(-3f);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void set(SceneBuilder scene, SceneBuildingUtil util, Consumer<CompoundTag> f) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), BayBE.class, f);
    }

    private static void stand(SceneBuilder scene, SceneBuildingUtil util) {
        scene.world().setBlocks(util.select().fromTo(1, 1, 1, 9, 9, 9).substract(util.select().position(CORE)), Blocks.AIR.defaultBlockState(), false);
        scene.world().modifyBlock(CORE, s -> s.setValue(Machines.FORMED, true), false);
        set(scene, util, t -> {
            CompoundTag m = t.getCompound("machine");
            m.putBoolean("formed", true);
            t.put("machine", m);
        });
    }

    public static void building(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "assembly_bay", "Building an Assembly Bay");
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("The Assembly Bay stands on the ground, with its front to you and a free floor of 9x9 behind it")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(120)
                .text("Right-click it: it builds the rest out of your inventory. 80 Bay Plates, 59 Bay Girders, 4 Assembly Arms and a Bay Crane")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget();
        scene.idle(30);
        for (int y = 1; y <= 9; y++) {
            Selection row = util.select().fromTo(1, y, 1, 9, y, 9);
            scene.world().showSection(y == 1 ? row.substract(util.select().position(CORE)) : row, Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(70);
        scene.overlay().showText(80)
                .text("You can also place them by hand. What is still missing lights up")
                .pointAt(util.vector().topOf(5, 9, 1)).placeNearTarget();
        scene.idle(90);
        stand(scene, util);
        scene.idle(10);
        scene.overlay().showText(80)
                .colored(PonderPalette.GREEN)
                .text("When everything is there, it turns into one machine. It needs FE, on any of its blocks")
                .pointAt(util.vector().centerOf(5, 2, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    public static void using(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "assembly_bay_use", "Building big machines");
        stand(scene, util);
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(20);
        set(scene, util, t -> t.putString("recipe", "ctccore:bay/seismic_drill"));
        scene.overlay().showText(110)
                .text("Choose a machine: Sky Beacon, Seismic Drill or Tunnel Bore. Its shape shows up on the plate")
                .pointAt(util.vector().centerOf(5, 3, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("Put its parts in, by hand or with hoppers and funnels on any block. Green numbers are complete, then press Build")
                .pointAt(util.vector().topOf(CORE)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        set(scene, util, t -> { t.putString("building", "ctccore:bay/seismic_drill"); t.putInt("progress", 1); });
        scene.overlay().showText(120)
                .text("The arms and the crane put it together piece by piece. Without FE they stop and go on later")
                .pointAt(util.vector().centerOf(5, 3, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(320);
        set(scene, util, t -> t.putInt("progress", 420));
        scene.idle(170);
        set(scene, util, t -> {
            t.remove("building");
            CompoundTag items = t.getCompound("items"), q = new CompoundTag();
            ListTag l = new ListTag();
            q.putInt("Slot", BayBE.OUT);
            q.putString("id", "ctccore:seismic_drill");
            q.putInt("count", 1);
            l.add(q);
            items.put("Items", l);
            items.putInt("Size", BayBE.IN + 1);
            t.put("items", items);
        });
        scene.overlay().showText(110)
                .colored(PonderPalette.GREEN)
                .text("Finished: take it with a click on the plate, or let a hopper or funnel pull it out")
                .pointAt(util.vector().centerOf(5, 3, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
