package dev.stentik.ctccore;

import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPOutputStream;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.filter.AttributeFilterWhitelistMode;
import com.simibubi.create.content.logistics.item.filter.attribute.ItemAttribute;
import com.simibubi.create.content.logistics.item.filter.attribute.attributes.InTagAttribute;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

/** Pictures only: a tree farm of Create parts, run for real. */
public final class TreeFarm {
/** What stands in column x = 1..8. */
    public static final String[] ROWS = { "minecraft:spruce_sapling", "biomeswevegone:white_sakura_sapling", "biomeswevegone:zelkova_sapling", "minecraft:oak_sapling",
            "minecraft:crimson_fungus", "minecraft:warped_fungus", "minecraft:dark_oak_sapling", "minecraft:dark_oak_sapling" };
    static final String BONE = "minecraft:bone_meal";
    static final Map<String, Integer>[] TAKEN = new Map[] { new TreeMap<>(), new TreeMap<>() };
    static int gap = 4, me;
    static final BlockPos[] AT = new BlockPos[2];

    /** Farm k of the two: 0 = a tree every 4 blocks, 1 = every 5. */
    public static void use(int k) {
        o = AT[k];
        gap = 5;
        me = k;
    }

    static final StringBuilder OUT = new StringBuilder();
    static final int A = -7, B = 25;
    static BlockPos o;
    static boolean fwd;

    static void set(ServerLevel l, int x, int y, int z, String s) {
        try {
            l.setBlock(o.offset(x, y, z), BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), s, false).blockState(), 2 | 16);
        } catch (Exception e) {
            throw new RuntimeException(s, e);
        }
    }

    static ItemStack item(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), n);
    }

    public static boolean dirt(int x, int z) {
        if (x >= 7) return z % 5 == 2 || z % 5 == 3;
        return z >= 1 && z <= 20 && z % gap == (x % 2 == 1 ? 2 : gap == 4 ? 0 : 4);
    }

    static void filter(ServerLevel l, int x, int y, int z, ItemStack f, int count, boolean upTo) {
        FilteringBehaviour b = BlockEntityBehaviour.get(l, o.offset(x, y, z), FilteringBehaviour.TYPE);
        b.setFilter(f);
        b.count = count;
        b.upTo = upTo;
        b.blockEntity.setChanged();
    }

    /** A list filter: everything but the machine's own supplies, or only the saplings. */
    static ItemStack list(boolean deny) {
        ItemStack f = item("create:filter", 1);
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < 7; i++) if (deny || i != 4 && i != 5) l.add(item(ROWS[i], 1));
        if (deny) l.add(item(BONE, 1));
        f.set(AllDataComponents.FILTER_ITEMS, net.minecraft.world.item.component.ItemContainerContents.fromItems(l));
        f.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, deny);
        f.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, false);
        return f;
    }

    static void deployer(ServerLevel l, int x, int y, int z, String what) {
        set(l, x, y, z, "create:deployer[facing=down]");
        filter(l, x, y, z, item(what, 1), 64, true);
    }

    static String bed(int x, int z) {
        boolean in = x >= 1 && x <= 8 && z >= 1 && z <= 20;
        if (in && dirt(x, z)) return x == 5 ? "crimson_nylium" : x == 6 ? "warped_nylium" : "dirt";
        // living nylium beside each nether bed: from it the bed grows back when a trunk has turned it into netherrack
        if (in && x == 4 && (dirt(5, z) || dirt(5, z - 1) && !dirt(4, z))) return "crimson_nylium";
        if (in && x == 7 && (dirt(6, z) || dirt(6, z - 1) && !dirt(7, z))) return "warped_nylium";
        return in && (x + z / 2) % 3 == 0 ? "ochre_froglight" : in ? "smooth_stone" : "polished_deepslate";
    }

    public static void build(ServerLevel l, BlockPos at, int k, Path dir) throws Exception {
        AT[k] = at;
        use(k);
        for (int x = -5; x <= 17; x++) for (int z = -14; z <= 30; z++) for (int y = 0; y < 26; y++) l.setBlock(o.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        for (int x = 0; x <= 13; x++) for (int z = -11; z <= 27; z++) {
            set(l, x, 0, z, bed(x, z));
        }
        for (int z = A; z <= B; z++) set(l, 11, 1, z, "create:gantry_shaft[facing=south,part=" + (z == A ? "start" : z == B ? "end" : "middle") + "]");
        set(l, 11, 1, A - 1, "create:gearshift[axis=z]");
        set(l, 11, 1, A - 2, "create:creative_motor[facing=south]");
        CompoundTag m = l.getBlockEntity(o.offset(11, 1, A - 2)).saveWithoutMetadata(l.registryAccess());
        m.putInt("ScrollValue", 64);
        l.getBlockEntity(o.offset(11, 1, A - 2)).loadWithComponents(m, l.registryAccess());
        int c = A;
        for (int x = 1; x <= 9; x++) for (int z = -1; z <= 1; z++) set(l, x, 1, c + z, "create:andesite_casing");
        for (int q = -1; q <= 1; q += 2) {
            String saw = "create:mechanical_saw[facing=" + (q > 0 ? "south" : "north") + "]";
            for (int x = 1; x <= 9; x++) if (x != 5 && x != 6) set(l, x, 1, c + 2 * q, saw);
            for (int x = 1; x <= 10; x++) if (x != 5 && x != 6) set(l, x, 3, c + q, saw);
            set(l, 10, 1, c + q, saw);
            set(l, 9, 2, c + q, saw);
            for (int x = 5; x <= 6; x++) {   // the nether rows: one longer, with bone meal
                set(l, x, 1, c + 2 * q, "create:andesite_casing");
                set(l, x, 1, c + 3 * q, saw);
                set(l, x, 2, c + 2 * q, saw);
                set(l, x, 3, c + 2 * q, saw);
                deployer(l, x, 2, c + q, BONE);
                deployer(l, x, 3, c + q, BONE);
            }
        }
        for (int x = 5; x <= 6; x++) set(l, x, 2, c, "create:andesite_casing");
        set(l, 9, 2, c, "barrel[facing=up]");
        set(l, 9, 3, c, "create:brown_toolbox[facing=east]");
        var box = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, o.offset(9, 3, c), null);
        String[] kinds = { ROWS[0], ROWS[1], ROWS[2], ROWS[3], ROWS[4], ROWS[5], ROWS[6], BONE };
        for (int i = 0; i < 8; i++) { box.insertItem(i * 4, item(kinds[i], 1), false); box.extractItem(i * 4, 1, false); }
        for (int x = 1; x <= 8; x++) deployer(l, x, 3, c, ROWS[x - 1]);
        set(l, 10, 3, c, "create:portable_storage_interface[facing=east]");
        set(l, 10, 1, c, "create:gantry_carriage[facing=west,axis_along_first=true]");
        int[] st = { -2, -4 };
        for (int q = 0; q < 2; q++) {
            set(l, 12, 3, st[q], "create:portable_storage_interface[facing=west]");
            set(l, 12, 2, st[q], "create:smart_chute");
            set(l, 12, 1, st[q], "barrel[facing=up]");
            filter(l, 12, 2, st[q], list(q == 0), 64, q == 0);
        }
        // boxes with no gap in them: a leaf that grows into a gap would be glued on and stop the machine
        int[][] glue = { { 1, 1, -1, 9, 1, 1 }, { 1, 1, -2, 9, 1, 2 }, { 5, 1, -3, 6, 1, 3 }, { 9, 1, -1, 10, 1, 1 }, { 9, 1, -1, 9, 3, 1 }, { 1, 3, -1, 10, 3, 1 }, { 5, 2, -2, 6, 3, 2 }, { 5, 1, -2, 6, 3, 2 } };
        for (int[] g : glue) l.addFreshEntity(new SuperGlueEntity(l, new AABB(o.getX() + g[0], o.getY() + g[1], o.getZ() + c + g[2], o.getX() + g[3] + 1, o.getY() + g[4] + 1, o.getZ() + c + g[5] + 1)));
        set(l, 11, 2, A - 1, "lever[face=floor,facing=north,powered=false]");
        // saved the way it is handed over: a plain shaft instead of the creative motor, the barrels empty
        BlockPos mp = o.offset(11, 1, A - 2);
        CompoundTag motor = l.getBlockEntity(mp).saveWithoutMetadata(l.registryAccess());
        set(l, 11, 1, A - 2, "create:shaft[axis=z]");
        if (k == 0) write(l, dir, "treefarm");
        set(l, 11, 1, A - 2, "create:creative_motor[facing=south]");
        l.getBlockEntity(mp).loadWithComponents(motor, l.registryAccess());
for (int i = 0; i < 7; i++) box.insertItem(i * 4, item(ROWS[i], i == 6 ? 48 : i == 4 || i == 5 ? 64 : 32), false);
        for (int k2 = 0; k2 < 4; k2++) box.insertItem(28 + k2, item(BONE, 64), false);
        fwd = false;
        for (int x = 0; x <= 13; x++) for (int z = -11; z <= 27; z++) for (int y = 0; y <= 4; y++) {
            BlockPos p = o.offset(x, y, z);
            l.sendBlockUpdated(p, l.getBlockState(p), l.getBlockState(p), 3);
            l.updateNeighborsAt(p, l.getBlockState(p).getBlock());
        }
        say("built");
    }

    /** Reverses the drive, as a lever on the gearshift does. */
    public static void go(ServerLevel l) {
        BlockPos p = o.offset(11, 2, A - 1);
        l.setBlock(p, l.getBlockState(p).cycle(net.minecraft.world.level.block.LeverBlock.POWERED), 3);
        l.updateNeighborsAt(p.below(), l.getBlockState(p.below()).getBlock());
        say("lever " + l.getBlockState(p).getValue(net.minecraft.world.level.block.LeverBlock.POWERED));
    }

    public static void grow(ServerLevel l) {
        int n = 0, bad = 0;
        for (int x = 1; x <= 8; x++) for (int z = 1; z <= 20; z++) {
            BlockPos p = o.offset(x, 1, z);
            for (int i = 0; i < 200 && l.getBlockState(p).is(BlockTags.SAPLINGS); i++)
                if (l.getBlockState(p).getBlock() instanceof BonemealableBlock b) b.performBonemeal(l, l.random, p, l.getBlockState(p));
            if (l.getBlockState(p).is(BlockTags.LOGS)) n++;
            else if (dirt(x, z) && x != 5 && x != 6) bad++;
        }
        say((me == 0 ? "A" : "B") + " grown: " + n + " trunks, " + bad + " beds without a trunk");
    }

    static void count(Map<String, Integer> m, ItemStack s) {
        if (!s.isEmpty()) m.merge(BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(), s.getCount(), Integer::sum);
    }

    public static void report(ServerLevel l, String what) {
        Map<String, Integer> planted = new TreeMap<>(), board = new TreeMap<>(), wood = new TreeMap<>(), sap = new TreeMap<>(), ground = new TreeMap<>();
        int logs = 0, leaves = 0;
        for (int x = -5; x <= 17; x++) for (int z = -12; z <= 30; z++) for (int y = 1; y < 30; y++) {
            BlockState s = l.getBlockState(o.offset(x, y, z));
            if (s.is(BlockTags.LOGS)) logs++;
            else if (s.is(BlockTags.LEAVES)) leaves++;
            else if (s.is(BlockTags.SAPLINGS) || s.getBlock() instanceof net.minecraft.world.level.block.FungusBlock) planted.merge(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(), 1, Integer::sum);
        }
        for (int x = 4; x <= 7; x++) for (int z = 1; z <= 20; z++) { BlockState g = l.getBlockState(o.offset(x, 0, z)); if (g.is(BlockTags.NYLIUM) || g.is(net.minecraft.world.level.block.Blocks.NETHERRACK)) planted.merge("~ground x" + x + " " + BuiltInRegistries.BLOCK.getKey(g.getBlock()).getPath(), 1, Integer::sum); }
        for (int x = 5; x <= 6; x++) for (int z = 1; z <= 20; z++) if (l.getBlockState(o.offset(x, 1, z)).is(BlockTags.LOGS)) planted.merge("~nether trunks", 1, Integer::sum);
        String where = "?";
        for (int z = A; z <= B; z++) if (l.getBlockState(o.offset(10, 1, z)).toString().contains("gantry_carriage")) {
            where = "stands at z " + z;
            for (int y = 2; y <= 3; y++) { var h = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, o.offset(9, y, z), null); if (h != null) for (int i = 0; i < h.getSlots(); i++) count(board, h.getStackInSlot(i)); }
        }
        for (Entity e : l.getEntities((Entity) null, new AABB(o).inflate(60), q -> true)) {
            if (e instanceof ItemEntity i) count(ground, i.getItem());
            if (e instanceof com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity g) {
                where = "moving at z " + (g.getZ() - o.getZ()) + (g.isStalled() ? " stalled" : "");
                var h = g.getContraption().getStorage().getAllItems();
                for (int i = 0; i < h.getSlots(); i++) count(board, h.getStackInSlot(i));
            }
        }
        for (int k = 0; k < 2; k++) if (l.getBlockEntity(o.offset(12, 1, k == 0 ? -2 : -4)) instanceof Container c) for (int i = 0; i < c.getContainerSize(); i++) count(k == 0 ? wood : sap, c.getItem(i));
        say((me == 0 ? "A " : "B ") + what + ": " + where + " | planted " + planted + " | standing logs " + logs + " leaves " + leaves + "\n    on board " + board + "\n    taken so far " + TAKEN[me] + "\n    wood barrel " + wood + "\n    sapling barrel " + sap + "\n    on the ground " + ground);
    }

    /** Somebody takes the wood away from farm 0; at farm 1 nobody does. */
    public static void take(ServerLevel l) {
        if (l.getBlockEntity(o.offset(12, 1, -2)) instanceof Container c) { for (int i = 0; i < c.getContainerSize(); i++) count(TAKEN[me], c.getItem(i)); c.clearContent(); }
        for (Entity e : l.getEntities((Entity) null, new AABB(o).inflate(12, 30, 40), q -> q instanceof ItemEntity)) e.discard();
    }

    static void say(String s) {
        OUT.append(s).append('\n');
        org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("treefarm {}", s.replace("\n", " "));
    }

    /** Which saplings grow alone and which only as 2 x 2. */
    public static void species(ServerLevel l, BlockPos at) {
        int n = 0;
        List<String> one = new ArrayList<>(), four = new ArrayList<>(), none = new ArrayList<>();
        for (var h : BuiltInRegistries.BLOCK.getTagOrEmpty(BlockTags.SAPLINGS)) {
            BlockPos p = at.offset(n % 8 * 40, 0, n / 8 * 40);
            n++;
            String id = BuiltInRegistries.BLOCK.getKey(h.value()).toString();
            boolean done = false;
            for (int size = 1; size <= 2 && !done; size++) {
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) l.setBlock(p.offset(x, -1, z), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int x = 0; x < size; x++) for (int z = 0; z < size; z++) l.setBlock(p.offset(x, 0, z), h.value().defaultBlockState(), 2);
                try {
                    for (int i = 0; i < 120 && l.getBlockState(p).is(h.value()); i++) if (h.value() instanceof BonemealableBlock b) b.performBonemeal(l, l.random, p, l.getBlockState(p));
                } catch (Throwable t) {
                    say(id + " threw " + t);
                }
                if (!l.getBlockState(p).is(h.value())) {
                    done = true;
                    (size == 1 ? one : four).add(id);
                }
            }
            if (!done) none.add(id);
        }
        say("alone: " + one + "\n2x2: " + four + "\nneither: " + none);
    }

    public static void write(ServerLevel l, Path dir, String name) throws Exception {
        Files.createDirectories(dir);
        StructureTemplate t = new StructureTemplate();
        t.fillFromWorld(l, o.offset(0, 0, -11), new net.minecraft.core.Vec3i(14, 5, 39), true, net.minecraft.world.level.block.Blocks.AIR);
        NbtIo.writeCompressed(t.save(new CompoundTag()), dir.resolve(name + ".nbt.gz"));
    }

    public static void exists(String... ids) {
        for (String id : ids) say((BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(id)) ? "there: " : "MISSING: ") + id);
    }

    public static void writeLog(Path dir) throws Exception {
        Files.createDirectories(dir);
        try (var w = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(dir.resolve("treefarm.txt.gz"))), StandardCharsets.UTF_8)) {
            w.write(OUT.toString());
        }
    }
}
