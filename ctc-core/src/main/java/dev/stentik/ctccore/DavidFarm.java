package dev.stentik.ctccore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrder;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Pictures only: the whole hall for one base, printed from the file and run with a copy of that base's network. */
public final class DavidFarm {
    static final int[] FREQ = { 1, 2, 3, 4 };
    static final String FILE = "hala-test.nbt";
    static ServerLevel l;
    static BlockPos o;

    static void set(int x, int y, int z, String s) { TreeFarm.o = o; TreeFarm.set(l, x, y, z, s); }
    static BlockEntity be(int x, int y, int z) { return l.getBlockEntity(o.offset(x, y, z)); }
    static void say(String s) { TreeFarm.say(s); }

    static void nbt(int x, int y, int z, java.util.function.Consumer<CompoundTag> c) {
        BlockEntity b = be(x, y, z);
        if (b == null) { say("no block entity at " + x + " " + y + " " + z + " " + l.getBlockState(o.offset(x, y, z))); return; }
        CompoundTag t = b.saveWithoutMetadata(l.registryAccess());
        c.accept(t);
        b.loadWithComponents(t, l.registryAccess());
        b.setChanged();
        l.sendBlockUpdated(b.getBlockPos(), b.getBlockState(), b.getBlockState(), 3);
    }

    static void port(int x, int y, int z, String address, int[] conveyor, int[] to, float at) {
        set(x, y, z, "create_vibrant_vaults:red_package_frogport");
        nbt(x, y, z, t -> {
            CompoundTag g = new CompoundTag();
            g.putString("type", "create:chain_conveyor");
            g.putFloat("chain_pos", at);
            g.putBoolean("flipped", true);
            g.put("relative_pos", new IntArrayTag(new int[] { conveyor[0] - x, conveyor[1] - y, conveyor[2] - z }));
            if (to != null) g.put("connection", new IntArrayTag(new int[] { to[0] - conveyor[0], to[1] - conveyor[1], to[2] - conveyor[2] }));
            t.put("Target", g);
            t.putString("AddressFilter", address);
            t.putBoolean("AcceptsPackages", true);
        });
    }

    static void link(int[] a, int[] b) {
        for (int k = 0; k < 2; k++) {
            int[] f = k == 0 ? a : b, g = k == 0 ? b : a;
            nbt(f[0], f[1], f[2], t -> {
                ListTag c = t.getList("Connections", 11);
                c.add(new IntArrayTag(new int[] { g[0] - f[0], g[1] - f[1], g[2] - f[2] }));
                t.put("Connections", c);
            });
        }
    }

    static void give(int x, int y, int z, String id, int n) {
        var h = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(x, y, z), null);
        ItemStack s = TreeFarm.item(id, n);
        for (int i = 0; i < h.getSlots() && !s.isEmpty(); i++) s = h.insertItem(i, s, false);
        if (!s.isEmpty()) say("did not fit: " + s + " at " + x + " " + y + " " + z);
    }

    public static void place(ServerLevel level, BlockPos at) throws Exception {
        l = level;
        o = at;
        for (int cx = -2; cx <= 4; cx++) for (int cz = -4; cz <= 6; cz++) { l.setChunkForced((o.getX() >> 4) + cx, (o.getZ() >> 4) + cz, true); l.getChunk((o.getX() >> 4) + cx, (o.getZ() >> 4) + cz); }
        var rock = net.minecraft.world.level.block.Blocks.ANDESITE.defaultBlockState();
        var air = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        for (int x = -10; x <= 36; x++) for (int z = -36; z <= 50; z++) for (int y = 6; y <= 16; y++) l.setBlock(o.offset(x, y, z), rock, 2 | 16);
        for (int x = -3; x <= 28; x++) for (int z = -27; z <= 22; z++) for (int y = 10; y <= 40; y++) if (z <= 2 || x <= 26) l.setBlock(o.offset(x, y, z), air, 2 | 16);
        // a stand-in for the corridor the hall is joined to
        for (int z = 23; z <= 34; z++) for (int x = 11; x <= 13; x++) {
            for (int y = 11; y <= 13; y++) l.setBlock(o.offset(x, y, z), air, 2 | 16);
            for (int y = 10; y <= 14; y += 4) if (z > 23) set(x, y, z, x == 12 ? "biomeswevegone:stripped_zelkova_log[axis=z]" : "biomeswevegone:zelkova_log[axis=z]");
        }
        for (int x = 2; x <= 12; x++) for (int z = 40; z <= 50; z++) for (int y = 9; y <= 14; y++) l.setBlock(o.offset(x, y, z), air, 2 | 16);
        java.util.List<BlockPos[]> belts = new java.util.ArrayList<>();
        java.util.List<Runnable> late = new java.util.ArrayList<>();
        Path dir = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("ctc");
        Files.createDirectories(dir);
        try (var in = DavidFarm.class.getResourceAsStream("/ctc_test/" + FILE)) { Files.write(dir.resolve(FILE), in.readAllBytes()); }
        ItemStack bp = com.simibubi.create.content.schematics.SchematicItem.create(l, FILE, "ctc");
        bp.set(AllDataComponents.SCHEMATIC_ANCHOR, o.offset(-5, 8, -29));
        bp.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
        var pr = new com.simibubi.create.content.schematics.SchematicPrinter();
        pr.loadSchematic(bp, l, true);
        int[] n = new int[4];
        Map<String, Integer> need = new TreeMap<>();
        while (pr.advanceCurrentPos()) {
            var req = pr.getCurrentRequirement();
            if (req.isInvalid()) { n[2]++; pr.handleCurrentTarget((p, st, be) -> { if (!st.isAir()) say("cannon cannot place " + st); }, (p, e) -> say("cannon cannot place " + e)); continue; }
            if (!pr.shouldPlaceCurrent(l)) { n[3]++; continue; }
            boolean[] did = { false };
            pr.handleCurrentTarget((p, st, be) -> {
                if (st.isAir()) return;
                if (st.getBlock() instanceof com.simibubi.create.content.kinetics.belt.BeltBlock) {
                    // as the cannon does it: shafts first, the belt over them at the end
                    n[0]++;
                    var part = st.getValue(com.simibubi.create.content.kinetics.belt.BeltBlock.PART);
                    if (part != com.simibubi.create.content.kinetics.belt.BeltPart.MIDDLE) l.setBlock(p, BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("create:shaft")).defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X), 3);
                    if (part == com.simibubi.create.content.kinetics.belt.BeltPart.START) belts.add(new BlockPos[] { p.immutable(), null });
                    if (part == com.simibubi.create.content.kinetics.belt.BeltPart.END) for (var q : belts) if (q[0].getX() == p.getX()) q[1] = p.immutable();
                    return;
                }
                if (st.getBlock() instanceof com.simibubi.create.content.logistics.funnel.BeltFunnelBlock) {
                    BlockPos fp = p.immutable();
                    CompoundTag ft = com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(l, st, be);
                    late.add(() -> com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(l, st, fp, ItemStack.EMPTY, ft));
                    return;
                }
                did[0] = true;
                n[0]++;
                com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(l, st, p, ItemStack.EMPTY, com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(l, st, be));
            }, (p, e) -> { did[0] = true; n[1]++; l.addFreshEntity(e); });
            if (did[0]) for (var q : req.getRequiredItems()) need.merge(q.usage + " " + BuiltInRegistries.ITEM.getKey(q.stack.getItem()).getPath(), q.stack.getCount(), Integer::sum);
        }
        for (var q : belts) com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem.createBelts(l, q[0], q[1]);
        late.forEach(Runnable::run);
        say("hall printed: loaded " + pr.isLoaded() + " error " + pr.isErrored() + ", blocks " + n[0] + " entities " + n[1] + " invalid " + n[2] + " skipped " + n[3] + "\n    needs " + need);
    }

    static final Map<String, Integer> NEED = new TreeMap<>();
    static final Map<BlockPos, BlockState> STYLE = new java.util.HashMap<>();

    /** Every wall, floor and ceiling of both schematics is remembered once it stands, and looked at again later. */
    public static void remember() {
        STYLE.clear();
        for (int x = -6; x <= 31; x++) for (int z = -30; z <= 25; z++) for (int y = 8; y <= 43; y++) {
            BlockState s = l.getBlockState(o.offset(x, y, z));
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            boolean in = x >= 15 && x <= 28 && z >= -24 && z <= 3 && y >= 10 && y <= 40 && !(x == 15 || x == 28) || x >= -3 && x <= 9 && y >= 10;
            if (!in && (id.contains("zelkova") || id.contains("sakura") || id.contains("copycat") || id.contains("deepslate") || id.contains("glass") || id.contains("lamp"))) STYLE.put(o.offset(x, y, z), s);
        }
        int cc = 0;
        for (var e : STYLE.entrySet()) if (BuiltInRegistries.BLOCK.getKey(e.getValue().getBlock()).getPath().contains("copycat")) { cc++; if (cc == 1) say("a copycat: " + l.getBlockEntity(e.getKey()).saveWithFullMetadata(l.registryAccess())); }
        say("style: remembered " + STYLE.size() + ", copycats " + cc);
    }

    public static void compare(String when) {
        int gone = 0, leaves = 0;
        String first = "";
        for (var e : STYLE.entrySet()) if (l.getBlockState(e.getKey()).getBlock() != e.getValue().getBlock()) { gone++; if (gone < 6) first += " " + e.getValue().getBlock() + " at " + e.getKey().subtract(o) + " now " + l.getBlockState(e.getKey()).getBlock(); }
        for (int x = 14; x <= 29; x++) for (int z = -28; z <= 23; z++) for (int y = 10; y <= 41; y++) if (l.getBlockState(o.offset(x, y, z)).is(BlockTags.LEAVES)) leaves++;
        say("style " + when + ": missing " + gone + first + ", leaves hanging " + leaves);
    }

    /** The room for the trees: rock around it, then the second schematic printed over that, as the cannon does it. */
    public static void deko() {
        try {
            var rock = net.minecraft.world.level.block.Blocks.ANDESITE.defaultBlockState();
            for (int x = 8; x <= 34; x++) for (int z = -31; z <= 28; z++) for (int y = 17; y <= 44; y++)
                if (!(x >= 16 && x <= 27 && z >= -24 && z <= 3 && y <= 40)) l.setBlock(o.offset(x, y, z), rock, 2 | 16);
            Path dir = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("ctc");
            Files.createDirectories(dir);
            try (var in = DavidFarm.class.getResourceAsStream("/ctc_test/strop-test.nbt")) { Files.write(dir.resolve("strop-test.nbt"), in.readAllBytes()); }
            ItemStack bp = com.simibubi.create.content.schematics.SchematicItem.create(l, "strop-test.nbt", "ctc");
            bp.set(AllDataComponents.SCHEMATIC_ANCHOR, o.offset(13, 17, -27));
            bp.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
            var pr = new com.simibubi.create.content.schematics.SchematicPrinter();
            pr.loadSchematic(bp, l, true);
            int[] n = new int[3];
            while (pr.advanceCurrentPos()) {
                if (pr.getCurrentRequirement().isInvalid()) { n[1]++; continue; }
                pr.handleCurrentTarget((p, st, be) -> { if (st.isAir()) return; n[0]++; if (!l.getBlockState(p).isAir() && !l.getBlockState(p).is(rock.getBlock())) { n[2]++; say("over " + l.getBlockState(p) + " at " + p.subtract(o)); } com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(l, st, p, ItemStack.EMPTY, com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(l, st, be)); for (var q : pr.getCurrentRequirement().getRequiredItems()) NEED.merge(BuiltInRegistries.ITEM.getKey(q.stack.getItem()).getPath(), q.stack.getCount(), Integer::sum); }, (p, e) -> {});
            }
            say("roof needs " + NEED); say("roof printed: blocks " + n[0] + " invalid " + n[1] + " over something " + n[2]);
        } catch (Exception e) { say("roof failed " + e); }
    }

    static final int[] H = { 7, 12, 45 }, A = { 7, 16, 17 }, B = { 7, 16, 4 }, C = { 23, 16, 17 };

    /** What stands in the base already, then what the player does by hand. */
    public static void ready() {
        set(H[0], H[1], H[2], "create:chain_conveyor");
        set(7, 11, 45, "create:creative_motor[facing=up]");
        nbt(7, 11, 45, t -> t.putInt("ScrollValue", -256));
        set(9, 9, 48, "chest");
        set(9, 10, 48, "create:packager[facing=up,linked=true]");
        set(8, 10, 48, "create:stock_link[face=wall,facing=west]");
        nbt(8, 10, 48, t -> t.putIntArray("Freq", FREQ));
        for (int i = 0; i < 20; i++) give(9, 9, 48, TreeFarm.BONE, 64);
        give(9, 9, 48, TreeFarm.CRIMSON, 64);
        give(9, 9, 48, TreeFarm.WARPED, 64);
        port(9, 11, 48, "Bonemeal", H, null, 90);
        port(5, 11, 45, "Vault", H, null, 200);
        // by hand
        link(H, A);
        port(6, 15, 8, "Nether Farm", A, B, 9);
        port(9, 15, 18, "", A, null, 0);
        port(15, 15, 18, "", A, C, 8);
        port(18, 12, 17, "", A, C, 10);
        port(21, 12, 17, "Fungus Farm", A, C, 13);
        port(18, 15, 18, "Compost", A, C, 11);
        
        give(24, 13, 20, "minecraft:water_bucket", 1);
        TreeFarm.me = 0;
        TreeFarm.filter(l, 15, 11, 5, TreeFarm.list(true), 64, true);
        FilteringBehaviour s = BlockEntityBehaviour.get(l, o.offset(15, 11, 7), FilteringBehaviour.TYPE);
        say("sapling chute count " + s.count + " upTo " + s.upTo);
        TreeFarm.filter(l, 15, 11, 7, TreeFarm.list(false), 64, false);
        TreeFarm.me = 1;
        TreeFarm.filter(l, 9, 11, 5, TreeFarm.list(true), 64, true);
        var w = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(18, 12, 10), null);
        String[] own = TreeFarm.OWN;
        String[] kinds = { own[0], own[1], own[2], own[3], own[4], own[4], own[2], own[0] };
        for (int i = 0; i < 8; i++) if (!w.insertItem(i * 4, TreeFarm.item(kinds[i], 32), false).isEmpty()) say("wood toolbox refused " + kinds[i]);
        var h = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(6, 12, 8), null);
        String[] nk = { TreeFarm.CRIMSON, TreeFarm.WARPED, TreeFarm.BONE, TreeFarm.BONE, TreeFarm.BONE, TreeFarm.BONE, TreeFarm.BONE, TreeFarm.BONE };
        for (int i = 0; i < 8; i++) if (!h.insertItem(i * 4, TreeFarm.item(nk[i], i < 2 ? 16 : 64), false).isEmpty()) say("nether toolbox refused " + nk[i]);
        nbt(18, 10, 13, t -> t.putInt("ScrollValue", 2600));
        nbt(6, 10, 11, t -> t.putInt("ScrollValue", 2900));
        for (int x = -3; x <= 28; x++) for (int z = -29; z <= 23; z++) for (int y = 8; y <= 16; y++) {
            BlockPos p = o.offset(x, y, z);
            if (!l.getBlockState(p).isAir()) l.updateNeighborsAt(p, l.getBlockState(p).getBlock());
        }
        speeds();
    }

    static float sp(int x, int y, int z) { return be(x, y, z) instanceof KineticBlockEntity k ? k.getSpeed() : Float.NaN; }

    public static void speeds() {
        say("speeds: base " + sp(7, 12, 45) + " A " + sp(7, 16, 17) + " B " + sp(7, 16, 4) + " C " + sp(23, 16, 17) + " cogs " + sp(7, 10, 19) + " " + sp(17, 10, 16) + " belts " + sp(9, 10, 16) + " " + sp(15, 10, 14)
                + " nether shaft " + sp(8, 10, 0) + " wood shaft " + sp(16, 10, 0) + " deployers " + sp(19, 10, 20) + " " + sp(22, 10, 20));
    }

    static String inv(int x, int y, int z) {
        var h = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(x, y, z), null);
        if (h == null) return "none(" + l.getBlockState(o.offset(x, y, z)).getBlock() + ")";
        Map<String, Integer> m = new TreeMap<>();
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (com.simibubi.create.content.logistics.box.PackageItem.isPackage(s)) {
                var c = com.simibubi.create.content.logistics.box.PackageItem.getContents(s);
                for (int k = 0; k < c.getSlots(); k++) TreeFarm.count(m, c.getStackInSlot(k));
                m.merge("~packages to '" + com.simibubi.create.content.logistics.box.PackageItem.getAddress(s) + "'", 1, Integer::sum);
            } else TreeFarm.count(m, s);
        }
        return m.toString();
    }

    public static void order(String... ids) {
        for (String id : ids) {
            ItemStack s = TreeFarm.item(id, 1);
            UUID f = UUIDUtil.uuidFromIntArray(FREQ);
            int have = LogisticsManager.getStockOf(f, s, null);
            boolean ok = have > 0 && LogisticsManager.broadcastPackageRequest(f, LogisticallyLinkedBehaviour.RequestType.PLAYER,
                    PackageOrderWithCrafts.simple(java.util.List.of(new BigItemStack(s, Math.min(have, 100)))), null, "Vault");
            say("order " + id + ": in the network " + have + ", sent " + ok);
        }
    }

    public static void grow() {
        int n = 0;
        for (int x = 16; x <= 27; x++) for (int z = -24; z <= 3; z++) {
            BlockPos p = o.offset(x, 10, z);
            if (!l.getBlockState(p).is(BlockTags.SAPLINGS)) continue;
            for (int i = 0; i < 200 && l.getBlockState(p).is(BlockTags.SAPLINGS); i++)
                if (l.getBlockState(p).getBlock() instanceof BonemealableBlock b) b.performBonemeal(l, l.random, p, l.getBlockState(p));
            if (l.getBlockState(p).is(BlockTags.LOGS)) n++;
        }
        say("grown by hand: " + n);
    }

    public static void report(String what) {
        Map<String, Integer> wood = new TreeMap<>(), nether = new TreeMap<>(), pad = new TreeMap<>(), ground = new TreeMap<>();
        String where = "";
        for (int x = -3; x <= 28; x++) for (int z = -27; z <= 22; z++) for (int y = 9; y < 40; y++) {
            BlockState s = l.getBlockState(o.offset(x, y, z));
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
            if (id.equals("gantry_carriage")) where += (x < 12 ? " nether" : " wood") + " machine parked at z " + z + ";";
            if (z >= 18 && x >= 17 && x <= 24) { if (y >= 13 && !s.isAir() && !id.contains("glass") && !id.contains("sakura")) pad.merge(id, 1, Integer::sum); continue; }
            if (s.is(BlockTags.LOGS) || s.is(BlockTags.SAPLINGS) || s.getBlock() instanceof net.minecraft.world.level.block.FungusBlock) (x < 12 ? nether : wood).merge(id, 1, Integer::sum);
        }
        for (Entity e : l.getEntities((Entity) null, new AABB(o.offset(-6, 5, -34).getCenter(), o.offset(34, 45, 52).getCenter()), q -> true)) {
            if (e instanceof ItemEntity i) TreeFarm.count(ground, i.getItem());
            if (e instanceof com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity g) where += (g.getX() - o.getX() < 12 ? " nether" : " wood") + " machine under way at z " + (int) (g.getZ() - o.getZ()) + (g.isStalled() ? " stalled" : "") + ";";
        }
        say("== " + what + " t " + l.getGameTime() + ":" + where + "\n    nether side " + nether + "\n    wood side " + wood + "\n    pad " + pad
                + "\n    nether toolbox " + inv(6, 12, 8) + " hopper " + inv(6, 13, 8) + " belt " + inv(9, 10, 12)
                + "\n    wood toolbox " + inv(18, 12, 10)
                + "\n    vaults: wood " + inv(15, 11, 18) + " belt " + inv(15, 10, 10) + " nether " + inv(9, 11, 18) + "\n    fungus " + inv(18, 11, 19) + " bone meal " + inv(21, 11, 18) + " compost barrel " + inv(19, 14, 18)
                + " deployers " + inv(19, 10, 20) + inv(22, 10, 20) + "\n    base chest " + inv(9, 9, 48) + "; delivered to the base " + inv(5, 11, 45) + "\n    on the ground " + ground);
    }

    static void sw(String n, int x, int y, int z, int tx, int ty, int tz) {
        if (be(x, y, z) instanceof com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity b)
            say("switch " + n + " " + b.getStockLevel() + "/" + b.onWhenAbove + "-" + b.offWhenBelow + " on " + b.isPowered() + "; timer " + l.getBlockState(o.offset(tx, ty, tz)));
        else say("no switch " + n + " " + l.getBlockState(o.offset(x, y, z)));
    }

    static void empty(int x, int y, int z) {
        var h = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(x, y, z), null);
        for (int i = 0; i < h.getSlots(); i++) h.extractItem(i, 64, false);
    }

    /** The base makes bone meal; from the round n on somebody has emptied the full stores. */
    public static void base(int n) {
        sw("wood", 16, 12, 18, 18, 10, 13);
        sw("nether", 8, 12, 18, 6, 10, 11);
        sw("fungus", 17, 11, 20, 24, 14, 19);
        StringBuilder t = new StringBuilder("nylium ");
        for (int z = 19; z <= 21; z++) for (int x = 19; x <= 23; x++) t.append(BuiltInRegistries.BLOCK.getKey(l.getBlockState(o.offset(x, 12, z)).getBlock()).getPath().charAt(0));
        say(t.toString());
        int core = 0, floor = 0;
        for (int z = -30; z <= 34; z++) for (int x = -5; x <= 30; x++) for (int y = 9; y <= 15; y++) { BlockState s = l.getBlockState(o.offset(x, y, z)); if (x >= 11 && x <= 13 && s.is(BlockTags.LOGS)) core++; if (s.toString().contains("planks")) floor++; if (s.is(net.minecraft.world.level.block.Blocks.FIRE)) say("FIRE at " + x + " " + y + " " + z); }
        say("corridor logs " + core + ", planks " + floor);
        if (be(5, 11, 45) instanceof com.simibubi.create.content.logistics.packagePort.PackagePortBlockEntity q) for (int i = 0; i < q.inventory.getSlots(); i++) q.inventory.setStackInSlot(i, ItemStack.EMPTY);
        var c = l.getCapability(Capabilities.ItemHandler.BLOCK, o.offset(9, 9, 48), null);
        int had = 0;
        for (int i = 0; i < c.getSlots(); i++) if (c.getStackInSlot(i).is(net.minecraft.world.item.Items.BONE_MEAL)) had += c.getStackInSlot(i).getCount();
        used += 1280 - had;
        give2(1280 - had);
        say("bone meal used so far " + used);
        if (n == 15) { empty(15, 11, 18); empty(9, 11, 18); empty(18, 11, 19); say("stores emptied"); }
    }

    static int used;

    static void give2(int n) { while (n > 0) { give(9, 9, 48, TreeFarm.BONE, Math.min(64, n)); n -= 64; } }

    public static void clear() {
        for (Entity e : l.getEntities((Entity) null, new AABB(o.offset(-6, 5, -34).getCenter(), o.offset(34, 45, 52).getCenter()), q -> q instanceof ItemEntity)) e.discard();
    }
}
