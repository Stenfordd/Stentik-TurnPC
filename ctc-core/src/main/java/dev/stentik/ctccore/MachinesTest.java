package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** CI only, 3.7: builds the Research Station and the Assembly Bay with exactly the blocks the texts name, works with them, opens a skin, takes them down; and an old 3 x 3 station goes dark. */
final class MachinesTest {
    private static final List<ItemStack> DROPS = new ArrayList<>();

    private MachinesTest() {
    }

    private static void give(FakePlayer p, Block b, int n) {
        for (; n > 0; n -= 64) p.getInventory().add(new ItemStack(b, Math.min(64, n)));
    }

    private static int dropped(net.minecraft.world.level.ItemLike i) {
        return DROPS.stream().filter(s -> s.is(i.asItem())).mapToInt(ItemStack::getCount).sum();
    }

    static String run(ServerLevel l, BlockPos at) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> ear = e -> {
            if (e.getEntity() instanceof ItemEntity i) { DROPS.add(i.getItem().copy()); e.setCanceled(true); }
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, ear);
        try {
            FakePlayer p = FakePlayerFactory.getMinecraft(l);
            p.setPos(at.getX() + 30, at.getY(), at.getZ());
            for (Direction front : Direction.Plane.HORIZONTAL) {
                String no = station(l, at, front, p);
                if (no != null) return "station " + front + ": " + no;
                no = bay(l, at, front, p);
                if (no != null) return "bay " + front + ": " + no;
            }
            for (Direction front : new Direction[] { Direction.SOUTH, Direction.EAST }) {
                String no = cog(l, at, front, p);
                if (no != null) return "cog " + front + ": " + no;
            }
            return old(l, at);
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(ear);
        }
    }

    private static String clear(ServerLevel l, BlockPos at) {
        String left = null;
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-10, -1, -10), at.offset(10, 10, 10))) {
            BlockState s = l.getBlockState(q);
            if (s.hasProperty(Machines.FORMED) && s.getValue(Machines.FORMED)) left = "still invisible: " + s;
            if (Machines.at(l, q) != null) left = "still belongs to it: " + s;
            l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        }
        DROPS.clear();
        return left;
    }

    /** Places the core and lets the player build. */
    private static Machines.Big build(ServerLevel l, BlockPos at, Block core, Direction front, FakePlayer p) {
        l.setBlock(at, core.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front), 3);
        Machines.Big be = (Machines.Big) l.getBlockEntity(at);
        Machines.build(be, p);
        return be;
    }

    private static String station(ServerLevel l, BlockPos at, Direction front, FakePlayer p) {
        p.getInventory().clearContent();
        give(p, CtcCore.CASING.get(), 52);
        give(p, CtcCore.RESEARCH_GLASS.get(), 45);
        var be = (ResearchStationBlockEntity) build(l, at, CtcCore.STATION.get(), front, p);
        if (!Machines.missing(be).isEmpty() || !p.getInventory().isEmpty()) return "wrong number of blocks: " + Machines.missing(be) + " left " + p.getInventory().items.stream().filter(s -> !s.isEmpty()).toList();
        tick(l, be, 1);
        if (!be.formed || !l.getBlockState(be.at(2, 4, -2)).getValue(Machines.FORMED)) return "does not stand";
        BlockPos back = be.at(1, 2, -2);
        var fe = l.getCapability(Capabilities.EnergyStorage.BLOCK, back, front);
        var in = l.getCapability(Capabilities.ItemHandler.BLOCK, be.at(0, 4, 0), Direction.UP);
        if (fe == null || in == null) return "no ports";
        for (int i = 0; i < 20; i++) fe.receiveEnergy(10_000, false);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD), chip = new ItemStack(CtcCore.CHIP_ITEMS.get(ChipType.COPPER).get());
        if (!in.insertItem(ResearchStationBlockEntity.SLOT_GEAR, sword, false).isEmpty() || !in.insertItem(ResearchStationBlockEntity.SLOT_CHIP, chip, false).isEmpty()) return "does not take gear and chip";
        be.start();
        if (!be.running) return "does not start: " + be.status();
        tick(l, be, 100);
        // saved and loaded in the middle of the work, like after a restart
        CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
        be.loadWithComponents(t, l.registryAccess());
        if (!be.running || be.progress != 100 || !be.formed) return "not saved: " + be.progress;
        tick(l, be, ResearchStationBlockEntity.DURATION);
        ItemStack out = be.items.getStackInSlot(ResearchStationBlockEntity.SLOT_OUT);
        if (ChipType.of(out).size() != 1) return "no chip in " + out;
        // a skin: 40 blocks are not enough, 24 more are; then it is open for everybody
        int i = MachineSkins.Skin.CALCITE.ordinal();
        if (front == Direction.NORTH) {
            MachineSkins.Store.of(l.getServer()).paid[i] = 0;
            p.getInventory().add(new ItemStack(Items.CALCITE, 40));
            MachineSkins.button(p, be, MachineSkins.BUTTON + i);
            if (be.skin() != 0 || MachineSkins.Store.of(l.getServer()).paid[i] != 40 || !p.getInventory().isEmpty()) return "40 calcite: skin " + be.skin();
            if (MachineSkins.button(p, be, MachineSkins.BUTTON + i)) return "a skin for nothing";
            p.getInventory().add(new ItemStack(Items.CALCITE, 30));
        }
        MachineSkins.button(p, be, MachineSkins.BUTTON + i);
        if (be.skin() != i || front == Direction.NORTH && p.getInventory().countItem(Items.CALCITE) != 6) return "skin " + be.skin() + ", " + p.getInventory().countItem(Items.CALCITE) + " calcite left";
        l.destroyBlock(be.at(-2, 3, 2), true);
        tick(l, be, 1);
        if (be.formed || l.getBlockState(back).getValue(Machines.FORMED) || l.getCapability(Capabilities.EnergyStorage.BLOCK, back, front) != null) return "stands with a hole";
        DROPS.clear();
        l.destroyBlock(at, true);
        if (dropped(Items.DIAMOND_SWORD) != 1 || dropped(CtcCore.STATION.get()) != 1) return "lost: " + DROPS;
        return clear(l, at);
    }

    private static String bay(ServerLevel l, BlockPos at, Direction front, FakePlayer p) {
        p.getInventory().clearContent();
        give(p, Bay.PLATE.get(), 80);
        give(p, Bay.GIRDER.get(), 59);
        give(p, Bay.ARM.get(), 4);
        give(p, Bay.CRANE.get(), 1);
        BayBE be = (BayBE) build(l, at, Bay.CORE.get(), front, p);
        if (!Machines.missing(be).isEmpty() || !p.getInventory().isEmpty()) return "wrong number of blocks: " + Machines.missing(be);
        tick(l, be, 1);
        if (!be.formed) return "does not stand";
        int n = -1;
        var all = BayRecipe.all(l);
        for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(CtcCore.id("bay/tunnel_bore"))) n = i;
        if (n < 0) return "no recipe for the Tunnel Bore, only " + all.stream().map(r -> r.id().toString()).toList();
        BayRecipe r = all.get(n).value();
        if (!be.button(n) || !"ctccore.bay.parts".equals(be.cannot())) return "without parts: " + be.cannot();
        var in = l.getCapability(Capabilities.ItemHandler.BLOCK, be.at(4, 8, -4), Direction.UP);
        var fe = l.getCapability(Capabilities.EnergyStorage.BLOCK, be.at(-4, 0, -4), Direction.DOWN);
        if (in == null || fe == null) return "no ports";
        for (var part : r.parts()) {
            ItemStack s = part.ingredient().getItems()[0].copyWithCount(part.count());
            for (int i = 0; i < in.getSlots() && !s.isEmpty(); i++) s = in.insertItem(i, s, false);
            if (!s.isEmpty()) return "does not take " + s;
        }
        if (!in.insertItem(0, new ItemStack(Items.DIRT), true).is(Items.DIRT)) return "takes dirt";
        fe.receiveEnergy(100_000, false);
        if (!be.button(100)) return "does not start: " + be.cannot();
        tick(l, be, r.time());
        if (!be.hungry || be.building == null) return "should wait for FE at " + be.progress;
        if (front == Direction.SOUTH) {   // broken in the middle of it: every part comes back
            DROPS.clear();
            l.destroyBlock(at, true);
            for (var part : r.parts()) if (DROPS.stream().filter(part.ingredient()).mapToInt(ItemStack::getCount).sum() != part.count()) return "a part is lost: " + DROPS;
            return clear(l, at);
        }
        CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
        be.loadWithComponents(t, l.registryAccess());
        for (int i = 0; i < 4 && be.building != null; i++) {
            fe.receiveEnergy(1_000_000, false);
            tick(l, be, 300);
        }
        if (!in.getStackInSlot(BayBE.OUT).is(r.result().getItem())) return "no Tunnel Bore, " + be.progress + " of " + r.time();
        p.getInventory().clearContent();
        if (!be.take(p, be.at(0, 0, 1)) || !p.getInventory().contains(r.result())) return "cannot be taken";
        l.destroyBlock(be.at(0, 8, -4), true);
        tick(l, be, 1);
        if (be.formed) return "stands without its crane";
        return clear(l, at);
    }

    /** 3.8: built with what the texts say, fed with stone and FE, orders, learning, the Overdrive, bonuses, the platform, and taken down with everything kept. */
    private static String cog(ServerLevel l, BlockPos at, Direction front, FakePlayer p) {
        p.getInventory().clearContent();
        give(p, GrandCog.CASING.get(), 265 + (GrandCog.drive() == GrandCog.CASING.get() ? 1 : 0));
        give(p, GrandCog.GLASS.get(), 8);
        give(p, GrandCog.RING.get(), 24);
        give(p, Blocks.BEACON, 1);
        if (GrandCog.drive() != GrandCog.CASING.get()) give(p, GrandCog.drive(), 1);
        CogBE be = (CogBE) build(l, at, GrandCog.CORE.get(), front, p);
        if (!Machines.missing(be).isEmpty() || !p.getInventory().isEmpty()) return "wrong number of blocks: " + Machines.missing(be) + " left " + p.getInventory().items.stream().filter(s -> !s.isEmpty()).toList();
        tick(l, be, 2);
        if (!be.formed || !l.getBlockState(be.at(4, 9, -4)).getValue(Machines.FORMED)) return "does not stand";
        if (be.covered != 25 || be.second) return "covers " + be.covered;
        var in = l.getCapability(Capabilities.ItemHandler.BLOCK, be.at(-2, 1, -7), front.getOpposite());
        var fe = l.getCapability(Capabilities.EnergyStorage.BLOCK, be.at(7, 1, 0), Direction.UP);
        if (in == null || fe == null) return "no ports";
        if (!in.insertItem(0, new ItemStack(Items.DIRT), true).is(Items.DIRT)) return "takes dirt";
        in.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        if (be.matter != 64) return "64 cobblestone are " + be.matter;
        int gravel = -1, diamond = -1;
        for (int i = 0; i < CogGoods.all().size(); i++) { if (CogGoods.all().get(i).item() == Items.GRAVEL) gravel = i; if (CogGoods.all().get(i).item() == Items.DIAMOND) diamond = i; }
        be.act(p, CogMenu.ORDER, gravel, 5);
        if (!be.orders.isEmpty()) return "makes what it does not know";
        p.getInventory().add(new ItemStack(Items.GRAVEL, 40));
        be.act(p, CogMenu.LEARN, gravel, 0);
        p.getInventory().add(new ItemStack(Items.GRAVEL, 30));
        be.act(p, CogMenu.LEARN, gravel, 0);
        if (!be.knows(CogGoods.all().get(gravel)) || p.getInventory().countItem(Items.GRAVEL) != 6) return "learning: " + be.learned + ", left " + p.getInventory().countItem(Items.GRAVEL);
        // the Overdrive fills while nothing is ordered, out of FE only
        be.act(p, CogMenu.SHARE, 50, 0);
        for (int i = 0; i < 60; i++) { fe.receiveEnergy(8_000_000, false); tick(l, be, 20); }
        if (be.takes < 100_000 || be.charge < 200) return "Overdrive: takes " + be.takes + ", has " + be.charge + " of " + be.chargeMax;
        double had = be.charge;
        be.act(p, CogMenu.ORDER, gravel, 5);
        tick(l, be, 1);
        int got = 0;
        for (int i = 0; i < CogBE.OUT; i++) if (be.out.getStackInSlot(i).is(Items.GRAVEL)) got += be.out.getStackInSlot(i).getCount();
        if (got != 5 || be.matter != 24 || Math.abs(had - be.charge - 40) > 1 || !be.orders.isEmpty()) return "5 gravel out of the Overdrive: " + got + ", Matter " + be.matter + ", " + had + " -> " + be.charge;
        // without it the SU do the work: 4096 Matter at about 680 000 SU take a good half minute
        be.act(p, CogMenu.SHARE, 0, 0);
        be.learned.put("minecraft:diamond", 64);
        for (int i = 0; i < 80; i++) in.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        long before = be.matter;
        be.act(p, CogMenu.ORDER, diamond, 1);
        int ticks = 0;
        for (; ticks < 4000 && !be.orders.isEmpty(); ticks += 10) { fe.receiveEnergy(8_000_000, false); tick(l, be, 10); }
        if (!be.orders.isEmpty() || before - be.matter != 4096 || ticks < 200 || ticks > 2500) return "a diamond: " + ticks + " ticks, Matter " + before + " -> " + be.matter + ", " + be.status + ", takes " + be.takes;
        // with too few SU a diamond waits and lets the others go first
        be.act(p, CogMenu.LIMIT, 100_000, 0);
        for (int i = 0; i < 70; i++) in.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false);
        be.act(p, CogMenu.ORDER, diamond, 1);
        be.act(p, CogMenu.ORDER, gravel, 1);
        for (int i = 0; i < 20; i++) { fe.receiveEnergy(8_000_000, false); tick(l, be, 10); }
        if (be.orders.size() != 1 || be.orders.get(0).good.item() != Items.DIAMOND || !be.status.endsWith("no_su")) return "a diamond with 100 000 SU: " + be.orders.size() + " " + be.status + " could " + be.could;
        be.act(p, CogMenu.CANCEL, 0, 0);
        be.act(p, CogMenu.LIMIT, 0, 0);
        // bonuses
        be.act(p, CogMenu.BONUS, CogZone.Bonus.SHIELD.ordinal(), 0);
        be.act(p, CogMenu.BONUS, CogZone.Bonus.SPEED.ordinal(), 0);
        be.act(p, CogMenu.BONUS, CogZone.Bonus.HASTE.ordinal(), 0);
        be.act(p, CogMenu.BONUS, CogZone.Bonus.JUMP.ordinal(), 0);
        if (be.want[CogZone.Bonus.JUMP.ordinal()] != 0) return "three effects on tier I";
        fe.receiveEnergy(8_000_000, false);
        tick(l, be, 5);
        BlockPos near = be.at(20, 0, 0), far = be.at(120, 0, 0);
        if (CogZone.at(l, near, CogZone.Bonus.SHIELD) != 1 || CogZone.at(l, near, CogZone.Bonus.SPEED) != 1 || CogZone.at(l, far, CogZone.Bonus.SHIELD) != 0) return "no shield: " + be.takes + " " + java.util.Arrays.toString(be.live);
        BlockPos wool = be.at(12, 1, 0);
        l.setBlock(wool, Blocks.WHITE_WOOL.defaultBlockState(), 2);
        l.explode(null, wool.getX() + 2, wool.getY(), wool.getZ(), 4, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        if (!l.getBlockState(wool).is(Blocks.WHITE_WOOL)) return "the shield lets an explosion through";
        l.setBlock(wool.above(), Blocks.FIRE.defaultBlockState(), 2);
        l.getBlockState(wool.above()).tick(l, wool.above(), l.random);
        if (!l.getBlockState(wool.above()).isAir()) return "fire burns under the shield";
        l.setBlock(wool, Blocks.AIR.defaultBlockState(), 2);
        // plants: only the Cog ticks here, the world stands still
        int wheat = 0;
        be.act(p, CogMenu.BONUS, CogZone.Bonus.GROWTH.ordinal(), 0);
        for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) {
            l.setBlock(be.at(12 + x, 1, z), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 2);
            l.setBlock(be.at(12 + x, 2, z), Blocks.WHEAT.defaultBlockState(), 2);
        }
        for (int i = 0; i < 300; i++) { fe.receiveEnergy(8_000_000, false); tick(l, be, 10); }
        for (int x = 0; x < 6; x++) for (int z = 0; z < 6; z++) {
            BlockState w = l.getBlockState(be.at(12 + x, 2, z));
            if (w.is(Blocks.WHEAT)) wheat += w.getValue(net.minecraft.world.level.block.CropBlock.AGE);
            l.setBlock(be.at(12 + x, 2, z), Blocks.AIR.defaultBlockState(), 2);
            l.setBlock(be.at(12 + x, 1, z), Blocks.AIR.defaultBlockState(), 2);
        }
        if (wheat < 3) return "wheat does not grow faster: " + wheat;
        be.energy.set(0);
        tick(l, be, 2);
        if (CogZone.at(l, near, CogZone.Bonus.SHIELD) != 0) return "bonuses without power";
        // the platform
        p.getInventory().clearContent();
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        pick.setDamageValue(200);
        be.act(p, CogMenu.PLATFORM, CogBE.REPAIR, 0);
        if (be.owned[CogBE.REPAIR]) return "unlocks for nothing";
        // taken down and put up again: everything is still there
        long matter = be.matter;
        CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
        be.loadWithComponents(t, l.registryAccess());
        if (be.matter != matter || !be.knows(CogGoods.all().get(gravel))) return "not saved";
        DROPS.clear();
        l.destroyBlock(at, true);
        if (dropped(Items.DIAMOND) != 1 || dropped(Items.GRAVEL) != 6) return "the goods are lost: " + DROPS;
        ItemStack core = DROPS.stream().filter(s -> s.is(GrandCog.CORE.get().asItem())).findFirst().orElse(ItemStack.EMPTY);
        if (core.isEmpty() || dropped(GrandCog.CORE.get()) != 1) return "the core is lost or doubled: " + DROPS;
        l.setBlock(at, GrandCog.CORE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front), 3);
        net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(l, null, at, core);
        if (!(l.getBlockEntity(at) instanceof CogBE again) || again.matter != matter || !again.knows(CogGoods.all().get(gravel))) return "the core forgets its Matter";
        tick(l, (CogBE) l.getBlockEntity(at), 2);
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-16, -1, -16), at.offset(16, 13, 16))) l.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
        DROPS.clear();
        return null;
    }

    /** A station as version 3.6 saved it. */
    private static String old(ServerLevel l, BlockPos at) {
        BlockPos c = at.above();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = -1; y <= 1; y++) if (y != 0 || x != 0 && z != 0)
            l.setBlock(c.offset(x, y, z), y == 1 && x == 0 && z == 0 ? Blocks.GLASS.defaultBlockState() : CtcCore.CASING.get().defaultBlockState().setValue(Machines.FORMED, true), 2);
        l.setBlock(c, CtcCore.STATION.get().defaultBlockState().setValue(Machines.FORMED, true), 2);
        var be = (ResearchStationBlockEntity) l.getBlockEntity(c);
        be.items.setStackInSlot(0, new ItemStack(Items.DIAMOND_AXE));
        CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
        t.remove("machine");
        be.loadWithComponents(t, l.registryAccess());
        tick(l, be, 2);
        if (be.formed || l.getBlockState(c).getValue(Machines.FORMED) || l.getBlockState(c.offset(1, 1, 1)).getValue(Machines.FORMED)) return "an old station still stands";
        DROPS.clear();
        l.destroyBlock(c, true);
        if (dropped(Items.DIAMOND_AXE) != 1) return "an old station loses what is in it";
        return clear(l, at);
    }

    private static void tick(ServerLevel l, Machines.Big be, int n) {
        for (int i = 0; i < n; i++) {
            if (be instanceof BayBE b) b.tick();
            else if (be instanceof CogBE c) c.tick();
            else ResearchStationBlockEntity.serverTick(l, be.getBlockPos(), be.getBlockState(), (ResearchStationBlockEntity) be);
        }
    }
}
