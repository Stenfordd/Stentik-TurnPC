package dev.stentik.ctccore.ponder;

import dev.stentik.ctccore.Foundry;
import dev.stentik.ctccore.FoundryBE;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 3.6: the Foundry. foundry.nbt (9 x 6 x 9): the Core at 4,1,3 looks north, walls 2..6 / 1..5 / 3..7, table 2..6 / 1 / 1..2, shaft and motor at 1 and 0 / 2 / 5. */
public final class FoundryScenes {
    private static final BlockPos CORE = new BlockPos(4, 1, 3);

    private FoundryScenes() {
    }

    private static void set(SceneBuilder scene, SceneBuildingUtil util, java.util.function.Consumer<CompoundTag> change) {
        scene.world().modifyBlockEntityNBT(util.select().position(CORE), FoundryBE.class, t -> {
            CompoundTag f = t.getCompound("foundry");
            change.accept(f);
            f.putFloat("speed", 1);
            t.put("foundry", f);
        });
    }

    private static void place(CompoundTag f, int i, String recipe, int metal, int progress, int time, net.minecraft.world.item.ItemStack making) {
        ListTag l = f.getList("places", 10);
        CompoundTag q = l.getCompound(i);
        q.putInt("metal", metal);
        q.putInt("progress", progress);
        q.putInt("time", time);
        CompoundTag item = new CompoundTag();
        item.putString("id", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(making.getItem()).toString());
        item.putInt("count", 1);
        q.put("making", item);
    }

    private static void start(SceneBuilder scene, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.52f);
        scene.setSceneOffsetY(-3.5f);
        scene.showBasePlate();
        scene.idle(10);
    }

    private static void stand(SceneBuilder scene, SceneBuildingUtil util, int floors) {
        Selection all = util.select().fromTo(2, 1, 1, 6, 5, 7).substract(util.select().position(CORE));
        scene.world().setBlocks(all, Blocks.AIR.defaultBlockState(), false);
        scene.world().modifyBlock(CORE, s -> s.setValue(Foundry.FORMED, true), false);
        set(scene, util, f -> f.putInt("floors", floors));
    }

    public static void building(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new com.simibubi.create.foundation.ponder.CreateSceneBuilder(builder);
        start(scene, "foundry_building", "Building a Foundry");
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90)
                .text("The Foundry Core stands on the ground, with its front to you")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(110)
                .text("Right-click it: it builds the walls out of your inventory. 64 Foundry Casing, 24 Foundry Glass and a Casting Table")
                .pointAt(util.vector().blockSurface(CORE, Direction.NORTH)).placeNearTarget();
        scene.idle(30);
        for (int y = 1; y <= 5; y++) {
            Selection row = util.select().fromTo(2, y, 3, 6, y, 7);
            scene.world().showSection(y == 1 ? row.substract(util.select().position(CORE)) : row, Direction.DOWN);
            scene.idle(8);
        }
        scene.world().showSection(util.select().fromTo(2, 1, 1, 6, 1, 2), Direction.SOUTH);
        scene.idle(60);
        scene.overlay().showText(80)
                .text("You can also place them by hand. What is still missing lights up")
                .pointAt(util.vector().topOf(4, 5, 5)).placeNearTarget();
        scene.idle(90);
        stand(scene, util, 1);
        scene.idle(10);
        scene.overlay().showText(80)
                .colored(PonderPalette.GREEN)
                .text("When everything is there, it turns into one machine")
                .pointAt(util.vector().centerOf(4, 3, 3)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.world().showSection(util.select().fromTo(0, 1, 5, 1, 2, 5), Direction.EAST);
        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 5, 1, 2, 5), 64);
        scene.idle(10);
        scene.overlay().showText(100)
                .text("It needs rotation: a shaft into the middle of its left or right side, one block above the ground. 64 RPM is normal speed, 256 is the fastest")
                .pointAt(util.vector().centerOf(1, 2, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(110)
                .text("Titanium Casing, glass and an Arc Core build the second floor: click the Foundry with one of them. It melts Tungsten and needs FE")
                .pointAt(util.vector().topOf(4, 5, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(20);
        set(scene, util, f -> f.putInt("floors", 2));
        scene.idle(100);
        scene.overlay().showText(100)
                .text("Void Casing, four Void Claws and a Rift Core make the third floor. It melts VoidSteel")
                .pointAt(util.vector().topOf(4, 8, 5)).placeNearTarget().attachKeyFrame();
        scene.idle(20);
        set(scene, util, f -> f.putInt("floors", 3));
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void casting(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new com.simibubi.create.foundation.ponder.CreateSceneBuilder(builder);
        start(scene, "foundry_casting", "Casting in the Foundry");
        stand(scene, util, 1);
        scene.world().showSection(util.select().position(CORE), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(0, 1, 5, 1, 2, 5), Direction.EAST);
        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 5, 1, 2, 5), 64);
        scene.idle(20);
        scene.overlay().showText(110)
                .text("Raw metal, ingots, fuel and parts: throw them in from above, or use hoppers, funnels and chutes on any wall")
                .pointAt(util.vector().topOf(4, 5, 5)).placeNearTarget().attachKeyFrame();
        for (int i = 0; i < 4; i++) {
            scene.world().createItemEntity(util.vector().of(4.2 + i * 0.2, 9, 5.4), new Vec3(0, -0.1, 0), VoidsteelScenes.stack("northstar:raw_titanium_ore"));
            scene.idle(12);
        }
        scene.world().modifyEntities(net.minecraft.world.entity.item.ItemEntity.class, net.minecraft.world.entity.Entity::discard);
        set(scene, util, f -> { f.putInt("status", 1); f.putIntArray("tanks", new int[] { 1600, 0, 0, 0, 0 }); });
        scene.idle(70);
        scene.overlay().showText(80)
                .colored(PonderPalette.GREEN)
                .text("One raw piece gives two ingots of metal")
                .pointAt(util.vector().centerOf(4, 3, 3)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(110)
                .text("Molds: cut a Blank Mold in a Stonecutter and put it into the rack in the Foundry. One of a kind is enough for all three places")
                .pointAt(util.vector().topOf(4, 1, 1)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.overlay().showText(110)
                .text("For each place you choose what it casts. The other parts of the recipe go into the parts slots: here a Precision Mechanism")
                .pointAt(util.vector().topOf(4, 1, 1)).placeNearTarget().attachKeyFrame();
        set(scene, util, f -> {
            place(f, 0, "", 0, 1, 160, VoidsteelScenes.stack("ctccore:titanium_helmet"));
            place(f, 1, "", 0, 1, 160, VoidsteelScenes.stack("ctccore:titanium_pickaxe"));
            place(f, 2, "", 0, 1, 160, VoidsteelScenes.stack("ctccore:titanium_boots"));
        });
        scene.idle(150);
        scene.overlay().showText(90)
                .text("Take the finished piece with a click on the table, or let a hopper or funnel pull it out")
                .pointAt(util.vector().topOf(4, 1, 1)).placeNearTarget();
        scene.idle(100);
        scene.overlay().showText(90)
                .colored(PonderPalette.MEDIUM)
                .text("With Auto on, a place casts again and again as long as there is metal")
                .pointAt(util.vector().topOf(4, 1, 1)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        set(scene, util, f -> { f.putInt("floors", 3); f.putInt("shown", 4); f.putIntArray("tanks", new int[] { 0, 0, 0, 0, 2400 }); });
        scene.idle(30);
        scene.overlay().showText(110)
                .text("On the third floor VoidSteel melts. Pipes on any wall take Molten VoidSteel out for your Spouts, 100 mB are one ingot")
                .pointAt(util.vector().centerOf(4, 3, 3)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }
}
