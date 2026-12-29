package dev.stentik.ctccore;

import java.util.HashMap;
import java.util.Map;

import dev.stentik.ctccore.FoundryRecipes.Metal;
import dev.stentik.ctccore.FoundryRecipes.Mold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** CI only: builds a Foundry floor by floor with exactly the blocks the quests and tooltips name, melts, casts, and takes it down again. */
final class FoundryTest {
    private static final java.util.List<ItemStack> DROPS = new java.util.ArrayList<>();

    private FoundryTest() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static void give(FakePlayer p, Block b, int n) {
        for (; n > 0; n -= 64) p.getInventory().add(new ItemStack(b, Math.min(64, n)));
    }

    private static void run(FoundryBE be, int ticks) {
        for (int i = 0; i < ticks; i++) be.tick();
    }

    private static int cast(FoundryBE be, String id) {
        var all = FoundryRecipes.castings(be.getLevel());
        for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(CtcCore.id("foundry/" + id))) return i;
        return -1;
    }

    static String run(ServerLevel l, BlockPos at) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
        // the chunks do not hand out entities yet: write down what is dropped as it appears
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> ear = e -> {
            if (e.getEntity() instanceof ItemEntity i) { DROPS.add(i.getItem().copy()); e.setCanceled(true); }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, ear);
        try {
            for (Direction front : Direction.Plane.HORIZONTAL) {
                String no = one(l, at, front, front == Direction.WEST);
                if (no != null) return front + ": " + no;
            }
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ear);
        }
        return null;
    }

    private static String one(ServerLevel l, BlockPos at, Direction front, boolean stay) {
        FakePlayer p = FakePlayerFactory.getMinecraft(l);
        p.getInventory().clearContent();
        p.setPos(at.getX() + 20, at.getY(), at.getZ());
        l.setBlock(at, Foundry.CORE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front), 3);
        if (!(l.getBlockEntity(at) instanceof FoundryBE be)) return "no block entity";
        run(be, 2);
        if (be.floors != 0) return "stands without walls";
        give(p, Foundry.CASING.get(), 64); give(p, Foundry.GLASS.get(), 24); give(p, Foundry.TABLE.get(), 1);
        Foundry.build(l, at, front, 1, p);
        if (!Foundry.missing(l, at, front, 1).isEmpty()) return "floor 1 is missing " + Foundry.missing(l, at, front, 1);
        if (!p.getInventory().isEmpty()) return "floor 1 left something over";
        be.recheck = true;
        be.turned = 1;
        run(be, 1);
        if (be.floors != 1) return "floor 1 does not stand";
        Map<String, Integer> seen = new HashMap<>();
        for (int f = 1; f <= 3; f++) for (var s : Foundry.spots(f)) if (Foundry.at(l, s.in(at, front)) == be) seen.merge("" + f, 1, Integer::sum);
        if (!seen.equals(Map.of("1", 98))) return "blocks that belong to it: " + seen;
        // hoppers on any wall
        BlockPos wall = be.at(-2, 4, -2);
        var in = l.getCapability(Capabilities.ItemHandler.BLOCK, wall, Direction.UP);
        if (in == null) return "no slots on the wall";
        if (l.getCapability(Capabilities.EnergyStorage.BLOCK, wall, Direction.UP) != null) return "takes FE without its second floor";
        ItemStack raw = new ItemStack(item("northstar:raw_titanium_ore"), 5), coal = new ItemStack(Items.COAL, 8), mech = new ItemStack(item("create:precision_mechanism"), 2);
        for (ItemStack s : new ItemStack[] { raw, coal, mech, new ItemStack(Items.DIRT) }) {
            ItemStack left = s.copy();
            for (int i = 0; i < in.getSlots() && !left.isEmpty(); i++) left = in.insertItem(i, left, false);
            if (left.isEmpty() == s.is(Items.DIRT)) return "in the slots: " + s + " left " + left;
        }
        if (be.items.getStackInSlot(FoundryBE.FUEL).getCount() != 8 || be.items.getStackInSlot(FoundryBE.MELT).getCount() != 5 || be.items.getStackInSlot(FoundryBE.PARTS).getCount() != 2) return "things lie in the wrong slots";
        run(be, 5 * 80 + 20);
        if (be.tanks[0] != 1000) return "5 raw titanium gave " + be.tanks[0] + " mB, status " + be.status;
        if (!l.getBlockState(at).getValue(Foundry.LIT)) return "it does not glow";
        // a helmet: only with the mold
        int helmet = cast(be, "titanium_helmet"), ingot = cast(be, "titanium_ingot"), tungsten = cast(be, "tungsten_ingot");
        if (helmet < 0 || ingot < 0 || tungsten < 0) return "castings " + helmet + " " + ingot + " " + tungsten;
        if (be.button(helmet)) return "casts without a mold";
        for (Mold m : new Mold[] { Mold.HELMET, Mold.INGOT }) be.molds.setStackInSlot(m.ordinal(), new ItemStack(Foundry.MOLDS.get(m.ordinal()).get()));
        if (be.molds.isItemValid(0, new ItemStack(Foundry.MOLDS.get(1).get()))) return "a mold fits into the wrong place";
        be.button(helmet);
        be.button(1000 + ingot);
        be.button(2000 + ingot);
        for (int i = 0; i < 3; i++) if (be.cannot(i) != null) return "place " + i + ": " + be.cannot(i);
        be.button(5000);
        be.button(5011);   // Auto
        be.button(5002);
        run(be, 400);
        if (!be.items.getStackInSlot(FoundryBE.OUT).is(item("ctccore:titanium_helmet"))) return "no helmet: " + be.items.getStackInSlot(FoundryBE.OUT) + " " + be.places[0].progress;
        if (be.items.getStackInSlot(FoundryBE.PARTS).getCount() != 1) return "the mechanism was not used up";
        int one = be.items.getStackInSlot(FoundryBE.OUT + 1).getCount(), two = be.items.getStackInSlot(FoundryBE.OUT + 2).getCount();
        if (one != 2 || two != 1 || be.tanks[0] != 0) return "ingots " + one + " and " + two + ", left " + be.tanks[0];
        if (!in.extractItem(FoundryBE.PARTS, 1, true).isEmpty() || in.extractItem(FoundryBE.OUT, 1, true).isEmpty()) return "wrong things come out";
        // saved and read again
        var tag = be.saveWithoutMetadata(l.registryAccess());
        be.loadWithComponents(tag, l.registryAccess());
        if (be.floors != 1 || !be.items.getStackInSlot(FoundryBE.OUT).is(item("ctccore:titanium_helmet")) || be.places[0].recipe == null || !be.places[1].auto) return "not saved";
        be.button(5011);
        // tungsten wants the second floor and FE
        be.items.setStackInSlot(FoundryBE.MELT, new ItemStack(item("northstar:raw_tungsten_ore"), 2));
        run(be, 10);
        if (be.status != FoundryBE.LOW) return "tungsten on the first floor: " + be.status;
        give(p, Foundry.TITANIUM.get(), 39); give(p, Foundry.GLASS.get(), 24); give(p, Foundry.ARC.get(), 1);
        Foundry.build(l, at, front, 2, p);
        be.recheck = true;
        run(be, 10);
        if (be.floors != 2 || !p.getInventory().isEmpty()) return "floor 2: " + be.floors + " " + Foundry.missing(l, at, front, 2);
        if (be.status != FoundryBE.NO_POWER) return "tungsten without FE: " + be.status;
        var fe = l.getCapability(Capabilities.EnergyStorage.BLOCK, be.at(2, 6, 0), Direction.UP);
        if (fe == null || fe.receiveEnergy(1_000_000, false) != FoundryBE.POWER) return "does not take FE";
        run(be, 400);
        if (be.tanks[Metal.TUNGSTEN.ordinal()] != 400) return "tungsten " + be.tanks[Metal.TUNGSTEN.ordinal()] + ", status " + be.status + ", fuel " + be.burn;
        give(p, Foundry.VOID.get(), 16); give(p, Foundry.CLAW.get(), 4); give(p, Foundry.RIFT.get(), 1);
        Foundry.build(l, at, front, 3, p);
        be.recheck = true;
        run(be, 2);
        if (be.floors != 3 || !p.getInventory().isEmpty()) return "floor 3: " + be.floors + " " + Foundry.missing(l, at, front, 3);
        be.button(1000 + tungsten);
        be.button(5001);
        run(be, 300);
        if (be.items.getStackInSlot(FoundryBE.OUT + 1).getCount() != 2) return "tungsten on top of titanium";
        if (stay) return null;
        // one block of the second floor: only the first one is left
        l.destroyBlock(be.at(2, 6, 0), false);
        run(be, 1);
        if (be.floors != 1 || l.getBlockState(be.at(2, 5, 2)).getValue(Foundry.FORMED) || !l.getBlockState(be.at(2, 4, 2)).getValue(Foundry.FORMED)) return "after a hole in floor 2: " + be.floors;
        if (Foundry.at(l, be.at(2, 5, 2)) != null) return "floor 2 still belongs to it";
        l.destroyBlock(be.at(2, 1, 0), true);
        run(be, 1);
        if (be.floors != 0) return "stands with a hole";
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-6, 0, -6), at.offset(6, 14, 6))) if (l.getBlockState(q).is(CreateMachines.FOUNDRY_DRIVE.get())) return "a shaft block is left";
        DROPS.clear();
        l.destroyBlock(at, true);
        int molds = 0, drops = 0;
        for (ItemStack s : DROPS) {
            drops += s.getCount();
            if (s.getItem() instanceof Foundry.MoldItem) molds++;
        }
        DROPS.clear();
        if (molds != 2 || drops < 10) return "what was in it is gone: " + molds + " molds, " + drops + " items";
        l.destroyBlock(at.relative(front), true);   // the table goes as one
        int tables = 0;
        for (ItemStack s : DROPS) if (s.is(Foundry.TABLE.get().asItem())) tables += s.getCount();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-8, 0, -8), at.offset(8, 14, 8))) {
            if (l.getBlockState(q).is(Foundry.TABLE.get())) return "a piece of the table is left";
            l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        }
        return tables == 1 ? null : tables + " tables";
    }

    /** The one that stayed gets a motor at its right side; a while later it has to turn. */
    @SuppressWarnings("unchecked")
    static String turns(ServerLevel l, BlockPos at) {
        if (!(l.getBlockEntity(at) instanceof FoundryBE be)) return "gone";
        be.turned = 0;
        Block motor = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:creative_motor"));
        BlockPos m = be.at(3, 1, 0);
        if (l.getBlockState(m).isAir()) {
            BlockState s = motor.defaultBlockState();
            var facing = (net.minecraft.world.level.block.state.properties.Property<Direction>) motor.getStateDefinition().getProperty("facing");
            l.setBlock(m, s.setValue(facing, be.front().getClockWise()), 3);
            // something thrown in from above
            var v = be.point(0.5, 8, 0.5);
            l.addFreshEntity(new ItemEntity(l, v.x, v.y, v.z, new ItemStack(item("northstar:titanium_ingot"), 3)));
            be.tanks[0] = 0;
            return null;
        }
        int in = be.tanks[0];
        for (int i = FoundryBE.MELT; i < FoundryBE.PARTS; i++) if (be.items.getStackInSlot(i).is(item("northstar:titanium_ingot"))) in += 100 * be.items.getStackInSlot(i).getCount();
        if (in != 300) return "thrown in from above: " + in;
        return be.speed > 0 ? null : "speed " + be.speed + " with " + l.getBlockState(m) + " next to " + l.getBlockState(be.at(2, 1, 0));
    }
}
