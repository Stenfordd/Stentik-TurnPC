package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Pictures only (branch metro-shots): the Grand Cog. */
public final class CogPictures {
    public static final BlockPos AT = new BlockPos(8200, -60, 0);

    public static void skin(ServerPlayer p, int i) {
        ((CogBE) p.serverLevel().getBlockEntity(AT.offset(0, 0, 7))).skin(i);
    }

    public static void go(ServerPlayer p, float power, float charge, float gauge, boolean build) {
        ServerLevel l = p.serverLevel();
        BlockPos core = AT.offset(0, 0, 7);
        if (build) {
            for (BlockPos q : BlockPos.betweenClosed(AT.offset(-30, -1, -30), AT.offset(30, -1, 20))) l.setBlock(q, (Math.floorMod(q.getX(), 6) == 0 || Math.floorMod(q.getZ(), 6) == 0 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.POLISHED_ANDESITE).defaultBlockState(), 2);
            l.setBlock(core, GrandCog.CORE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
            CogBE be = (CogBE) l.getBlockEntity(core);
            for (var s : GrandCog.SHAPE.spots()) l.setBlock(be.at(s.x(), s.y(), s.z()), s.block().defaultBlockState(), 3);
            var shaft = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:shaft")).defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
            for (int x = 8; x < 14; x++) l.setBlock(be.at(-x, 2, 0), shaft, 3);
            for (int x = 8; x < 14; x += 5) for (int y = 0; y < 2; y++) l.setBlock(be.at(-x, y, 0), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
            var v = EntityType.VILLAGER.create(l);
            v.setNoAi(true); v.setPersistenceRequired(); v.moveTo(AT.getX() + .5, AT.getY() + 1, AT.getZ() + 1.0, 0, 0); v.yBodyRot = v.yHeadRot = 0; l.addFreshEntity(v);
        }
        CogBE be = (CogBE) l.getBlockEntity(core);
        be.recheck = true;
        be.look(power, charge, gauge);
    }

    private static net.minecraft.world.level.block.Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static void log(CogBE be, String what) {
        var l = (ServerLevel) be.getLevel();
        CogShaft d = (CogShaft) l.getBlockEntity(be.at(-7, 2, 0)), u = l.getBlockEntity(be.at(-11, 2, 1)) instanceof CogShaft c ? c : null;
        org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info(String.format(java.util.Locale.US, "clienttest COG %s: formed %s rpm %.0f made %.0f others %.0f takes %.0f making %.0f over %s live %s matter %d charge %.0f/%.0f status '%s' orders %d covered %d base rpm %s", what, be.formed, d == null ? -1f : d.rpm(), be.made, be.others, be.takes, be.making, d != null && d.over(),
                java.util.Arrays.toString(be.live), be.matter, be.charge, be.chargeMax, be.status, be.orders.size(), be.covered, u == null ? "-" : "" + u.rpm()));
    }

    /** The real thing on a real shaft: what it takes, how it makes room, its screens. */
    public static void real(ServerPlayer p, int n) {
        ServerLevel l = p.serverLevel();
        BlockPos core = AT.offset(0, 0, 7);
        if (n == 0) {
            go(p, 0, 0, 0, true);
            CogBE be = (CogBE) l.getBlockEntity(core);
            for (var s : GrandCog.SHAPE.spots()) l.setBlock(be.at(s.x(), s.y(), s.z()), be.put(s), 3);
            be.charge = be.chargeMax = 0;
            l.setBlock(be.at(-14, 2, 0), block("create:creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST), 3);
            l.setBlock(be.at(-13, 2, 0), block("create:shaft").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
            l.setBlock(be.at(-11, 2, 0), block("create:gearbox").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y), 3);
            l.setBlock(be.at(-11, 2, 1), GrandCog.drive().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), 3);
            l.setBlock(be.at(2, 1, -8), Blocks.CHEST.defaultBlockState(), 3);
            l.setBlock(be.at(2, 0, -8), Blocks.STONE.defaultBlockState(), 3);
            l.setBlock(be.at(-2, 0, -8), Blocks.STONE.defaultBlockState(), 3);
            l.setBlock(be.at(-2, 1, -8), Blocks.CHEST.defaultBlockState(), 3);
            var c = (net.minecraft.world.level.block.entity.ChestBlockEntity) l.getBlockEntity(be.at(-2, 1, -8));
            for (int i = 0; i < 27; i++) c.setItem(i, new net.minecraft.world.item.ItemStack(i % 3 == 0 ? net.minecraft.world.item.Items.DIRT : net.minecraft.world.item.Items.COBBLESTONE, 64));
            return;
        }
        CogBE be = (CogBE) l.getBlockEntity(core);
        CogShaft base = (CogShaft) l.getBlockEntity(be.at(-11, 2, 1));
        log(be, "before " + n);
        switch (n) {
            case 1 -> { be.act(p, CogMenu.SHARE, 50, 0); }
            case 2 -> { for (CogGoods.Good g : CogGoods.all()) if (!g.id().contains("casing") && !g.id().contains("emerald")) be.learned.put(g.id(), 64); be.matter = 412_345; be.stones[0] = 300; be.stones[3] = 12;
                for (int i = 0; i < CogGoods.all().size(); i++) if (CogGoods.all().get(i).id().matches(".*(cogwheel|diamond)")) be.act(p, CogMenu.ORDER, i, 16); }
            case 3 -> { be.act(p, CogMenu.BONUS, 0, 0); be.act(p, CogMenu.BONUS, 1, 0); be.act(p, CogMenu.BONUS, 2, 0); be.act(p, CogMenu.BONUS, 6, 0); }
            case 4 -> base.take(150_000);
            case 5 -> base.take(0);
            case 6 -> be.act(p, CogMenu.LIMIT, 90_000, 0);
            case 7 -> { be.act(p, CogMenu.LIMIT, 0, 0); be.energy.receiveEnergy(5_000_000, false); be.owned[0] = true; be.running[0] = be.running[1] = true; { var t = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ctccore:titanium_pickaxe"))); t.setDamageValue(t.getMaxDamage() / 2); var w = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD); w.setDamageValue(200); p.getInventory().clearContent(); p.getInventory().add(t); p.getInventory().add(w); p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 40)); } for (int i = 0; i < CogGoods.all().size(); i += 5) be.act(p, CogMenu.ORDER, i, 64); p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); p.teleportTo(AT.getX() + .5, AT.getY() + 1.1, AT.getZ() + .5); be.owned[1] = true; p.openMenu(be, core); }
            case 11 -> { be.tier = 2; }
            case 12 -> { var i = p.getInventory(); String g = ""; for (int k = 0; k < 9; k++) { var t = i.getItem(k); var e = t.getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM); g += t + " damage " + t.getDamageValue() + " FE " + (e == null ? "-" : e.getEnergyStored() + "/" + e.getMaxEnergyStored()) + "; "; }
                org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("clienttest COG gear {} effects {}", g, p.getActiveEffects()); p.openMenu(be, core); }
            case 13 -> { be.energy.receiveEnergy(8_000_000, false); be.act(p, CogMenu.BONUS, 3, 0); be.act(p, CogMenu.BONUS, 5, 0); be.act(p, CogMenu.BONUS, 4, 0); for (int x = 16; x < 24; x++) for (int z = -4; z < 4; z++) { l.setBlock(AT.offset(x, -1, z), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7), 2); l.setBlock(AT.offset(x, 0, z), Blocks.WHEAT.defaultBlockState(), 2); }
                for (int x = 16; x < 24; x++) l.setBlock(AT.offset(x, -1, 4), Blocks.WATER.defaultBlockState(), 2); }
            case 14 -> { be.energy.receiveEnergy(8_000_000, false); org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("clienttest COG reach {} swim {}", p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE), p.getAttributeValue(net.neoforged.neoforge.common.NeoForgeMod.SWIM_SPEED)); l.setWeatherParameters(0, 6000, true, false); }
            case 15 -> { int age = 0; for (int x = 16; x < 24; x++) for (int z = -4; z < 4; z++) { var w = l.getBlockState(AT.offset(x, 0, z)); if (w.is(Blocks.WHEAT)) age += w.getValue(net.minecraft.world.level.block.CropBlock.AGE); }
                org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("clienttest COG wheat grew {} in all, rain at the Cog {}, 100 away {}", age, l.isRainingAt(AT.above(20)), l.isRainingAt(AT.offset(100, 20, 0))); }
            default -> { }
        }
    }

    /** What the sky and the service look like. */
    public static void sky(ServerPlayer p, int n) {
        CogBE be = (CogBE) p.serverLevel().getBlockEntity(AT.offset(0, 0, 7));
        CogBE.held = n < 8;
        org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("clienttest COG sky {} formed {} state {} missing {} ticking {} removed {} dist {}", n, be.formed, be.getBlockState(), Machines.missing(be), p.serverLevel().isPositionEntityTicking(be.getBlockPos()), be.isRemoved(), Math.sqrt(p.distanceToSqr(be.getBlockPos().getCenter())));
        float[] su = { .6f, .8f, 1, 1, 1, .9f, 1, 1, 1 };
        p.serverLevel().setWeatherParameters(6000, 0, false, false);
        be.owned[0] = be.running[0] = true;
        be.serving = n == 7;
        if (n == 8) be.bursts++;
        be.look(su[n], .6f, .8f);
    }
}
