package dev.stentik.ctccore.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import dev.stentik.ctccore.BoreHead;
import dev.stentik.ctccore.CreateMachines;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** 3.3: the Tunnel Bore: how it is made, how it is set up, what it can build. Schematics and lang lines: tools/gen_bore_ponder.py. */
public class BoreScenes {
    private static final String[] PARTS = { "cutter_head", "void_chamber", "placer_array", "plan_reader", "drive_unit" };

    /** tunnel_bore_parts.nbt (9 x 7 x 9): crafters 2..6, 1..5, 6; depot 4,1,2 and deployer 4,3,2. */
    public static void making(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("tunnel_bore_parts", "Making a Tunnel Bore");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.idle(10);
        Selection crafters = util.select().fromTo(2, 1, 6, 6, 5, 6);
        scene.world().showSection(crafters, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("The Tunnel Bore has five parts and a frame. Each of them is made in Mechanical Crafters, up to 5 x 5")
                .pointAt(util.vector().centerOf(4, 3, 6)).placeNearTarget().attachKeyFrame();
        scene.world().setKineticSpeed(crafters, 64);
        scene.idle(90);
        for (int i = 0; i < 5; i++) {
            VoidsteelScenes.drop(scene, util, 2 + i, 2, 4, "ctccore:" + PARTS[i]);
            scene.idle(6);
        }
        scene.overlay().showText(100)
                .text("Cutter Head, Void Chamber, Placer Array, Plan Reader and Drive Unit. Look them up in JEI. The buckets of the lava come back")
                .pointAt(util.vector().topOf(4, 0, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.world().hideSection(crafters, Direction.UP);
        scene.idle(20);
        scene.world().showSection(util.select().position(4, 1, 2), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(4, 3, 2), Direction.DOWN);
        scene.idle(10);
        VoidsteelScenes.drop(scene, util, 4, 2, 2, "ctccore:bore_frame");
        scene.overlay().showText(90)
                .text("The Bore Frame goes under Deployers, on a Depot or on a belt. They set the parts in, in this order")
                .pointAt(util.vector().centerOf(4, 3, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        for (String part : PARTS) {
            scene.overlay().showControls(util.vector().centerOf(4, 3, 2), Pointing.RIGHT, 22).withItem(VoidsteelScenes.stack("ctccore:" + part));
            scene.world().moveDeployer(util.grid().at(4, 3, 2), 1, 10);
            scene.idle(14);
            scene.world().moveDeployer(util.grid().at(4, 3, 2), -1, 10);
            scene.idle(14);
        }
        scene.effects().indicateSuccess(util.grid().at(4, 1, 2));
        scene.overlay().showText(80)
                .colored(PonderPalette.GREEN)
                .text("The last part turns the frame into a Tunnel Bore")
                .pointAt(util.vector().topOf(4, 1, 2)).placeNearTarget().attachKeyFrame();
        VoidsteelScenes.drop(scene, util, 4, 2, 2, "ctccore:tunnel_bore");
        scene.idle(90);
        scene.markAsFinished();
    }

    private static final int Z = 3, W = 5, H = 4;

    /** What stands in a cell of the tunnel (r across, u up); the side towards the viewer and the roof stay open. */
    private static BlockState cell(int x, int r, int u) {
        if (u == 0) return (r == 2 ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS).defaultBlockState();
        if (u == 1 && r == 2) return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:track")).getStateDefinition().getPossibleStates().stream()
                .filter(s -> s.toString().contains("shape=xo") && s.toString().contains("turn=false") && s.toString().contains("waterlogged=false")).findFirst().orElse(Blocks.RAIL.defaultBlockState());
        if (r == 0 && u < H) return (x % 3 == 0 ? Blocks.STONE_BRICKS : Blocks.DEEPSLATE_TILES).defaultBlockState();
        if (r == 1 && u == 3 && x % 3 == 0) return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
        return Blocks.AIR.defaultBlockState();
    }

    private static void build(CreateSceneBuilder scene, SceneBuildingUtil util, int x) {
        for (int r = 0; r < W; r++) for (int u = 0; u < H; u++) {
            BlockState s = cell(x, r, u);
            if (s.is(Blocks.LANTERN)) s = Blocks.AIR.defaultBlockState();
            scene.world().setBlock(util.grid().at(x, 1 + u, Z + W - 1 - r), s, false);
        }
    }

    /** tunnel_bore_use.nbt (13 x 6 x 13): bore 2,1,1 facing east, shaft and motor behind it, barrel on top; rock 5..11, 1..4, 3..7; finished piece 1..4. */
    public static void using(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("tunnel_bore_use", "Digging with the Tunnel Bore");
        scene.configureBasePlate(0, 0, 13);
        scene.scaleSceneView(0.6f);
        scene.showBasePlate();
        scene.idle(5);
        Selection rock = util.select().fromTo(5, 1, Z, 11, H, Z + W - 1), piece = util.select().fromTo(1, 1, Z, 4, H, Z + W - 1);
        for (int x = 1; x <= 4; x++) build(scene, util, x);
        scene.world().showSection(rock, Direction.DOWN);
        scene.world().showSection(piece, Direction.DOWN);
        scene.idle(20);

        BlockPos bore = util.grid().at(2, 1, 1);
        scene.world().showSection(util.select().position(bore), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("The Tunnel Bore stands near the start of the tunnel and never moves. Only its cutting head does")
                .pointAt(util.vector().centerOf(bore)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().fromTo(0, 1, 1, 1, 1, 1), Direction.EAST);
        scene.world().setKineticSpeed(util.select().fromTo(0, 1, 1, 2, 1, 1), 64);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Rotation comes in from behind. The faster it turns, the faster the tunnel grows")
                .pointAt(util.vector().centerOf(1, 1, 1)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().position(2, 2, 1), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80)
                .text("Storage with the building material goes on any other side: barrels, chests, vaults")
                .pointAt(util.vector().centerOf(2, 2, 1)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(80)
                .text("Without a plan it builds the CtC metro, right in front of it. For any other tunnel it needs a Tunnel Plan")
                .pointAt(util.vector().centerOf(bore)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showControls(util.vector().centerOf(1, 1, Z), Pointing.DOWN, 40).rightClick().withItem(VoidsteelScenes.stack("ctccore:tunnel_plan"));
        scene.idle(45);
        scene.overlay().showControls(util.vector().centerOf(4, 4, Z + W - 1), Pointing.DOWN, 60).rightClick().withItem(VoidsteelScenes.stack("ctccore:tunnel_plan"));
        scene.overlay().showOutline(PonderPalette.GREEN, "piece", piece, 100);
        scene.overlay().showText(100)
                .text("Copy a finished piece with a Tunnel Plan: right-click two opposite corners, the second one while you look the way the tunnel goes on")
                .pointAt(util.vector().centerOf(3, 2, Z + W - 1)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.overlay().showControls(util.vector().topOf(2, 1, 1), Pointing.DOWN, 50).rightClick().withItem(VoidsteelScenes.stack("ctccore:tunnel_plan"));
        scene.overlay().showText(80)
                .text("Put the plan into the bore, then right-click it with an empty hand: set the length, look at the preview, press Start")
                .pointAt(util.vector().centerOf(bore)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        var head = scene.world().createEntity(level -> {
            BoreHead h = new BoreHead(CreateMachines.BORE_HEAD.get(), level);
            h.setup(bore, W, H, Direction.EAST);
            h.moveTo(5.0, 1, Z + W / 2.0, Direction.EAST.toYRot(), 0);
            h.turning(64);
            return h;
        });
        scene.overlay().showText(110)
                .text("The head drives into the rock. Right behind it the bore builds the next piece, and the next one, up to 2048 blocks")
                .pointAt(util.vector().centerOf(7, 4, Z)).placeNearTarget().attachKeyFrame();
        for (int x = 5; x <= 10; x++) {
            int at = x;
            scene.world().modifyEntity(head, e -> {
                ((BoreHead) e).line(at - 1);
                e.lerpTo(at + 1, 1, Z + W / 2.0, Direction.EAST.toYRot(), 0, 20);
            });
            scene.idle(6);
            scene.world().setBlocks(util.select().fromTo(x, 1, Z, x, H, Z + W - 1), Blocks.AIR.defaultBlockState(), true);
            scene.idle(12);
            build(scene, util, x);
            scene.idle(4);
        }
        scene.idle(20);
        scene.overlay().showText(90)
                .text("What it digs goes into the storage. Put cobblestone and the like on the void list in its screen to get rid of it")
                .pointAt(util.vector().centerOf(2, 2, 1)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(90)
                .text("If something is missing it stops, tells you what, and goes on by itself as soon as it is there")
                .pointAt(util.vector().centerOf(bore)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(2, 1, 1), Pointing.DOWN, 80).rightClick().whileSneaking().withItem(VoidsteelScenes.stack("create:schematic"));
        scene.overlay().showText(110)
                .colored(PonderPalette.BLUE)
                .text("It can also build any Create schematic: place it like for the Schematicannon, then sneak + right-click the bore with it. It is built once, as a whole")
                .pointAt(util.vector().centerOf(bore)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
