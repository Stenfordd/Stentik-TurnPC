package dev.stentik.ctccore.ponder;

import java.util.function.Consumer;

import dev.stentik.ctccore.Machines;
import dev.stentik.ctccore.ResearchStationBlockEntity;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;

/** 3.7: the Research Station of 5 x 5. research_station.nbt (9 x 6 x 9): the core at 4,1,2 looks north, the walls 2..6 / 1..5 / 2..6. Texts: tools/machines/gen_machines.py. */
public final class ResearchStationScenes {
    private static final BlockPos CORE = new BlockPos(4, 1, 2);

    private ResearchStationScenes() {
    }

    private static void start(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.72f);
        scene.setSceneOffsetY(-1.5f);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void set(SceneBuilder scene, SceneBuildingUtil util, Consumer<CompoundTag> f) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), ResearchStationBlockEntity.class, f);
    }

    private static void stand(SceneBuilder scene, SceneBuildingUtil util) {
        scene.world().setBlocks(util.select().fromTo(2, 1, 2, 6, 5, 6).substract(util.select().position(CORE)), Blocks.AIR.defaultBlockState(), false);
        scene.world().modifyBlock(CORE, s -> s.setValue(Machines.FORMED, true), false);
        set(scene, util, t -> {
            CompoundTag m = t.getCompound("machine");
            m.putBoolean("formed", true);
            t.put("machine", m);
            t.putInt("energy", 200000);
        });
    }

    private static void slot(CompoundTag t, int slot, String id) {
        CompoundTag items = t.getCompound("items"), q = new CompoundTag();
        ListTag l = items.getList("Items", 10);
        l.removeIf(e -> ((CompoundTag) e).getInt("Slot") == slot);
        if (id != null) {
            q.putInt("Slot", slot);
            q.putString("id", id);
            q.putInt("count", 1);
            l.add(q);
        }
        items.put("Items", l);
        items.putInt("Size", 5);
        t.put("items", items);
    }

    public static void building(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "research_station", "Building the Research Station");
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("The Research Station stands on the ground, with its front to you and a free room of 5x5x5 behind it")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("Right-click it: it builds the walls out of your inventory. 52 Research Casing and 45 Research Glass")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget();
        scene.idle(30);
        for (int y = 1; y <= 5; y++) {
            Selection row = util.select().fromTo(2, y, 2, 6, y, 6);
            scene.world().showSection(y == 1 ? row.substract(util.select().position(CORE)) : row, Direction.DOWN);
            scene.idle(8);
        }
        scene.idle(60);
        scene.overlay().showText(80)
                .text("You can also place them by hand. What is still missing lights up")
                .pointAt(util.vector().topOf(4, 5, 4)).placeNearTarget();
        scene.idle(90);
        stand(scene, util);
        scene.idle(10);
        scene.overlay().showText(80)
                .colored(PonderPalette.GREEN)
                .text("When everything is there, it turns into one machine. Click it anywhere to open it")
                .pointAt(util.vector().centerOf(4, 3, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(90)
                .text("Cables, hoppers and pipes connect anywhere on it")
                .pointAt(util.vector().centerOf(6, 2, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(100)
                .colored(PonderPalette.RED)
                .text("The old station of 3x3 does not work any more. Take it down: the casings go into the new one")
                .pointAt(util.vector().topOf(4, 5, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void using(SceneBuilder scene, SceneBuildingUtil util) {
        start(scene, "research_station_use", "Implanting chips");
        stand(scene, util);
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(20);
        set(scene, util, t -> { slot(t, 0, "minecraft:diamond_chestplate"); slot(t, 1, "ctccore:copper_chip"); });
        scene.overlay().showText(100)
                .text("Open the station and put in a weapon, armor or a tool and a chip (boss chips and Amplifiers also take a Uranium Rod)")
                .pointAt(util.vector().centerOf(4, 3, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        set(scene, util, t -> { t.putBoolean("running", true); t.putInt("progress", 1); });
        scene.overlay().showText(90)
                .text("Every implant also needs 60,000 FE. The panel in the middle shows what the chip will do")
                .pointAt(util.vector().centerOf(4, 3, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(190);
        set(scene, util, t -> { t.putBoolean("running", false); t.putInt("progress", 0); slot(t, 0, null); slot(t, 1, null); slot(t, 3, "minecraft:diamond_chestplate"); });
        scene.overlay().showText(110)
                .text("Iron and weaker gear holds 1 chip, diamond and better 2, a Chip Socket adds one more. Each chip once per piece: Amplifiers in the upgrade slots raise its level")
                .pointAt(util.vector().centerOf(4, 3, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(90)
                .colored(PonderPalette.GREEN)
                .text("A redstone signal on any side makes it automatic: it starts as soon as everything is inside")
                .pointAt(util.vector().centerOf(6, 1, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("Skins: the button in its screen gives it another look. 64 blocks open a skin for everybody and for every big machine")
                .pointAt(util.vector().topOf(4, 5, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(20);
        for (int i : new int[] { 1, 4, 5 }) {
            set(scene, util, t -> t.getCompound("machine").putInt("skin", i));
            scene.idle(30);
        }
        scene.markAsFinished();
    }
}
