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
public static final String[] ROWS = { "minecraft:oak_sapling", "minecraft:spruce_sapling", "", "biomeswevegone:white_sakura_sapling", "",
            "biomeswevegone:zelkova_sapling", "minecraft:dark_oak_sapling", "minecraft:dark_oak_sapling" };
    static final String[] OWN = { "minecraft:oak_sapling", "minecraft:spruce_sapling", "biomeswevegone:white_sakura_sapling", "biomeswevegone:zelkova_sapling", "minecraft:dark_oak_sapling" };
    static final String CRIMSON = "minecraft:crimson_fungus", WARPED = "minecraft:warped_fungus";
    static final String BONE = "minecraft:bone_meal";
    static final Map<String, Integer>[] TAKEN = new Map[] { new TreeMap<>(), new TreeMap<>() };
    static int gap = 4, me;
    static final BlockPos[] AT = new BlockPos[2];

    /** Farm k of the two: 0 = a tree every 4 blocks, 1 = every 5. */
    public static void use(int k) {
        o = AT[k];
        me = k;
        A = k == 0 ? -7 : -5;
        B = k == 0 ? 26 : 21;
    }

    static final StringBuilder OUT = new StringBuilder();
    static int A = -7, B = 26;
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

    /** Where a tree stands: farm 0 the trees of the Overworld, farm 1 the two of the Nether. */
    public static boolean dirt(int x, int z) {
        if (me == 1) return (x == 3 || x == 7) && z >= 2 && z <= 14 && z % 4 == 2;
        if (z < 1 || z > 20) return false;
        return switch (x) {
            case 1, 4 -> z % 5 == 2;
            case 2 -> z % 5 == 4;
            case 6 -> z % 5 == 0;
            case 7, 8 -> z % 5 == 2 || z % 5 == 3;
            default -> false;
        };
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
        for (String q : me == 0 ? OWN : new String[] { CRIMSON, WARPED, BONE }) l.add(item(q, 1));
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
        if (me == 1) {
            // beside each bed living nylium under glass: from it the bed grows back when a trunk has turned it into netherrack
            if (dirt(x, z)) return x == 3 ? "crimson_nylium" : "warped_nylium";
            if (x == 2 && dirt(3, z)) return "crimson_nylium";
            if (x == 8 && dirt(7, z)) return "warped_nylium";
            return "polished_blackstone";
        }
        if (in && dirt(x, z)) return "dirt";
        return in && (x + z / 2) % 3 == 0 ? "ochre_froglight" : in ? "smooth_stone" : "polished_deepslate";
    }

    static void box(ServerLevel l, int c, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++)
            if (l.getBlockState(o.offset(x, y, c + z)).isAir()) throw new IllegalStateException("a gap in the glue at " + x + " " + y + " " + z);
        l.addFreshEntity(new SuperGlueEntity(l, new AABB(o.getX() + x0, o.getY() + y0, o.getZ() + c + z0, o.getX() + x1 + 1, o.getY() + y1 + 1, o.getZ() + c + z1 + 1)));
    }

    /** Everything that leads is a drill (warts are nothing for a saw); two saws look sideways at the trunks that pass beside them. */
    static void nether(ServerLevel l, int c) {
        String cas = "create:andesite_casing";
        for (int x = 1; x <= 8; x += 7) for (int z = 2; z <= 14; z += 4) set(l, x == 1 ? 2 : 8, 1, z, "glass");
        for (int z = -3; z <= 3; z++) for (int x = 4; x <= 6; x++) set(l, x, 1, c + z, cas);
        for (int z = -2; z <= 2; z++) for (int y = 2; y <= 3; y++) set(l, 5, y, c + z, cas);
        set(l, 9, 1, c, cas);
        for (int x = 4; x <= 8; x += 2) set(l, x, 3, c, cas);
        for (int q = -1; q <= 1; q += 2) {
            String d = "create:mechanical_drill[facing=" + (q > 0 ? "south" : "north") + "]";
            set(l, 5, 1, c + 4 * q, cas);
            set(l, 4, 1, c + 4 * q, "create:mechanical_saw[facing=west]");
            set(l, 6, 1, c + 4 * q, "create:mechanical_saw[facing=east]");
            for (int x = 4; x <= 6; x++) set(l, x, 1, c + 5 * q, d);
            for (int x = 3; x <= 7; x += 2) for (int y = 2; y <= 3; y++) set(l, x, y, c + 3 * q, d);
            for (int[] p : new int[][] { { 9, 1 }, { 10, 1 }, { 9, 2 }, { 4, 3 }, { 6, 3 }, { 8, 3 }, { 9, 3 }, { 10, 3 } }) set(l, p[0], p[1], c + q, d);
            for (int x = 3; x <= 7; x += 4) {
                deployer(l, x, 2, c + q, BONE);
                set(l, x, 2, c + 2 * q, cas);
                deployer(l, x, 3, c + q, BONE);
                deployer(l, x, 3, c + 2 * q, BONE);
            }
        }
        for (int x = 3; x <= 7; x += 4) {
            set(l, x, 2, c, cas);
            deployer(l, x, 3, c, x == 3 ? CRIMSON : WARPED);
        }
    }

    static void overworld(ServerLevel l, int c) {
        for (int x = 1; x <= 9; x++) for (int z = -1; z <= 1; z++) set(l, x, 1, c + z, "create:andesite_casing");
        for (int q = -1; q <= 1; q += 2) {
            String saw = "create:mechanical_saw[facing=" + (q > 0 ? "south" : "north") + "]";
            for (int x = 1; x <= 9; x++) set(l, x, 1, c + 2 * q, saw);
            for (int x = 1; x <= 10; x++) set(l, x, 3, c + q, saw);
            set(l, 10, 1, c + q, saw);
            set(l, 9, 2, c + q, saw);
        }
        for (int x = 1; x <= 8; x++) if (ROWS[x - 1].isEmpty()) set(l, x, 3, c, "create:andesite_casing"); else deployer(l, x, 3, c, ROWS[x - 1]);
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
        if (k == 0) overworld(l, c);
        else nether(l, c);
        set(l, 9, 2, c, "barrel[facing=up]");
        set(l, 9, 3, c, "create:brown_toolbox[facing=east]");
        var box = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, o.offset(9, 3, c), null);
String[] kinds = k == 0 ? new String[] { OWN[0], OWN[1], OWN[2], OWN[3], OWN[4], OWN[4], OWN[2], OWN[0] } : new String[] { CRIMSON, WARPED, BONE, BONE, BONE, BONE, BONE, BONE };
        for (int i = 0; i < 8; i++) { box.insertItem(i * 4, item(kinds[i], 1), false); box.extractItem(i * 4, 1, false); }
        set(l, 10, 3, c, "create:portable_storage_interface[facing=east]");
        set(l, 10, 1, c, "create:gantry_carriage[facing=west,axis_along_first=true]");
        int[] st = { -2, -4 };
        for (int q = 0; q < 2 - k; q++) {
            set(l, 12, 3, st[q], "create:portable_storage_interface[facing=west]");
            set(l, 12, 2, st[q], "create:smart_chute");
            set(l, 12, 1, st[q], "barrel[facing=up]");
            filter(l, 12, 2, st[q], list(q == 0), 64, q == 0);
        }
        // boxes with no gap in them: a leaf that grows into a gap would be glued on and stop the machine
        int[][] glue = k == 0 ? new int[][] { { 1, 1, -2, 9, 1, 2 }, { 9, 1, -1, 10, 1, 1 }, { 9, 1, -1, 9, 3, 1 }, { 1, 3, -1, 10, 3, 1 } }
                : new int[][] { { 4, 1, -5, 6, 1, 5 }, { 5, 1, -2, 5, 3, 2 }, { 3, 2, -3, 3, 3, 3 }, { 5, 2, -3, 5, 3, 3 }, { 7, 2, -3, 7, 3, 3 }, { 3, 3, -1, 10, 3, 1 }, { 9, 1, -1, 9, 3, 1 }, { 9, 1, -1, 10, 1, 1 } };
        for (int[] g : glue) box(l, c, g[0], g[1], g[2], g[3], g[4], g[5]);
        set(l, 11, 2, A - 1, "lever[face=floor,facing=north,powered=false]");
        // saved the way it is handed over: a plain shaft instead of the creative motor, the barrels empty
        BlockPos mp = o.offset(11, 1, A - 2);
        CompoundTag motor = l.getBlockEntity(mp).saveWithoutMetadata(l.registryAccess());
        set(l, 11, 1, A - 2, "create:shaft[axis=z]");
        write(l, dir, k == 0 ? "treefarm" : "netherfarm");
        set(l, 11, 1, A - 2, "create:creative_motor[facing=south]");
        l.getBlockEntity(mp).loadWithComponents(motor, l.registryAccess());
if (k == 0) for (int i = 0; i < 5; i++) box.insertItem(i * 4, item(OWN[i], i == 4 ? 48 : 32), false);
        else {
            for (int i = 0; i < 8; i++) for (int n = 0; n < 4; n++) box.insertItem(i * 4 + n, item(kinds[i], 64), false);
        }
        fwd = false;
        for (int x = 0; x <= 13; x++) for (int z = -11; z <= 27; z++) for (int y = 0; y <= 4; y++) {
            BlockPos p = o.offset(x, y, z);
            l.sendBlockUpdated(p, l.getBlockState(p), l.getBlockState(p), 3);
            l.updateNeighborsAt(p, l.getBlockState(p).getBlock());
        }
        say("built");
    }

    static final BlockPos[] ORIGIN = { new BlockPos(1, 0, -10), new BlockPos(2, 0, -10) };
    static final String[] FILE = { "farma-na-drevo.nbt", "farma-nether.nbt" };
    static final Boolean[] PARKED = new Boolean[2];
    static final long[] LEFT = new long[2];

    /** The files as they are handed over, printed by Create's own schematic printer; then only what the player does by hand. */
    public static void place(ServerLevel l, BlockPos[] at) throws Exception {
        for (int k = 0; k < 2; k++) {
            AT[k] = at[k];
            use(k);
            for (int x = -5; x <= 17; x++) for (int z = -14; z <= 30; z++) for (int y = 0; y < 26; y++) l.setBlock(o.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
        }
        for (int k = 0; k < 2; k++) {
            use(k);
            for (int x = k + 1; x <= 12; x++) for (int z = -10; z <= 26; z++) set(l, x, 0, z, k == 0 ? "polished_deepslate" : "polished_blackstone");
            Path dir = com.simibubi.create.foundation.utility.CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("ctc");
            Files.createDirectories(dir);
            try (var in = TreeFarm.class.getResourceAsStream("/ctc_test/" + FILE[k])) { Files.write(dir.resolve(FILE[k]), in.readAllBytes()); }
            ItemStack bp = com.simibubi.create.content.schematics.SchematicItem.create(l, FILE[k], "ctc");
            bp.set(AllDataComponents.SCHEMATIC_ANCHOR, o.offset(ORIGIN[k]));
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
                    did[0] = true;
                    n[0]++;
                    com.simibubi.create.foundation.utility.BlockHelper.placeSchematicBlock(l, st, p, ItemStack.EMPTY, com.simibubi.create.foundation.utility.BlockHelper.prepareBlockEntityData(l, st, be));
                }, (p, e) -> { did[0] = true; n[1]++; l.addFreshEntity(e); });
                if (did[0]) for (var q : req.getRequiredItems()) need.merge(q.usage + " " + BuiltInRegistries.ITEM.getKey(q.stack.getItem()).getPath(), q.stack.getCount(), Integer::sum);
            }
            say((k == 0 ? "A" : "B") + " printed: loaded " + pr.isLoaded() + " error " + pr.isErrored() + ", blocks " + n[0] + " entities " + n[1] + " invalid " + n[2] + " skipped " + n[3] + "\n    needs " + need);
        }
    }

    /** By hand: the drive, the list filters, the supplies. Tells what the schematic brought along. */
    public static void ready(ServerLevel l) {
        String me2 = me == 0 ? "A" : "B";
        StringBuilder sb = new StringBuilder();
        for (int x = 1; x <= 9; x++) for (int y = 1; y <= 3; y++) for (int z = A - 6; z <= A + 6; z++) {
            BlockPos p = o.offset(x, y, z);
            if (l.getBlockEntity(p) instanceof com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity d) sb.append(' ').append(BuiltInRegistries.ITEM.getKey(BlockEntityBehaviour.get(d, FilteringBehaviour.TYPE).getFilter().getItem()).getPath());
        }
        say(me2 + " deployer filters:" + sb);
        BlockPos timer = o.offset(12, 1, A - 3);
        CompoundTag t = l.getBlockEntity(timer).saveWithoutMetadata(l.registryAccess());
        say(me2 + " timer " + l.getBlockState(timer) + " value " + t.getInt("ScrollValue") + "; latch " + l.getBlockState(o.offset(12, 1, A - 2)) + "; gearshift " + l.getBlockState(o.offset(11, 1, A - 1)) + "; glue " + l.getEntitiesOfClass(SuperGlueEntity.class, new AABB(o.offset(6, 2, A)).inflate(7, 4, 6)).size());
        t.putInt("ScrollValue", me == 0 ? 2600 : 2900);
        t.putInt("State", 2);
        l.getBlockEntity(timer).loadWithComponents(t, l.registryAccess());
        int[] st = { -2, -4 };
        for (int q = 0; q < 2 - me; q++) {
            FilteringBehaviour b = BlockEntityBehaviour.get(l, o.offset(12, 2, st[q]), FilteringBehaviour.TYPE);
            say(me2 + " chute z " + st[q] + " " + l.getBlockState(o.offset(12, 2, st[q])) + " count " + b.count + " upTo " + b.upTo);
            filter(l, 12, 2, st[q], list(q == 0), 64, q == 0);
        }
        var box = l.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, o.offset(9, 3, A), null);
        String[] kinds = me == 0 ? new String[] { OWN[0], OWN[1], OWN[2], OWN[3], OWN[4], OWN[4], OWN[2], OWN[0] } : new String[] { CRIMSON, WARPED, BONE, BONE, BONE, BONE, BONE, BONE };
        for (int i = 0; i < 8; i++) for (int n = 0; n < (me == 0 ? 1 : 4); n++) if (!box.insertItem(i * 4 + n, item(kinds[i], me == 0 ? 32 : 64), false).isEmpty()) say(me2 + " toolbox refused " + kinds[i] + " in " + i);
        set(l, 11, 1, A - 2, "create:creative_motor[facing=south]");
        CompoundTag m = l.getBlockEntity(o.offset(11, 1, A - 2)).saveWithoutMetadata(l.registryAccess());
        m.putInt("ScrollValue", 64);
        l.getBlockEntity(o.offset(11, 1, A - 2)).loadWithComponents(m, l.registryAccess());
        if (me == 0) net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> {
            for (int k = 0; k < 2; k++) {
                int a = k == 0 ? -7 : -5, b = k == 0 ? 26 : 21;
                int z = l.getBlockState(AT[k].offset(10, 1, a)).toString().contains("gantry_carriage") ? a : l.getBlockState(AT[k].offset(10, 1, b)).toString().contains("gantry_carriage") ? b : 99;
                boolean now = z != 99;
                if (PARKED[k] != null && PARKED[k] == now) continue;
                PARKED[k] = now;
                if (!now) LEFT[k] = l.getGameTime();
                say((k == 0 ? "A" : "B") + (now ? " parked at z " + z + " after " + (l.getGameTime() - LEFT[k]) + " ticks" : " sets off at " + l.getGameTime()));
            }
        });
    }

    /** Reverses the drive, as a lever on the gearshift does. */
    public static void go(ServerLevel l) {
        BlockPos p = o.offset(11, 2, A - 1);
        l.setBlock(p, l.getBlockState(p).cycle(net.minecraft.world.level.block.LeverBlock.POWERED), 3);
        l.updateNeighborsAt(p.below(), l.getBlockState(p.below()).getBlock());
        say("lever " + l.getBlockState(p).getValue(net.minecraft.world.level.block.LeverBlock.POWERED));
    }

    public static void grow(ServerLevel l) {
        if (me == 1) return;
        int n = 0, bad = 0;
        for (int x = 1; x <= 8; x++) for (int z = 1; z <= 20; z++) {
            BlockPos p = o.offset(x, 1, z);
            for (int i = 0; i < 200 && l.getBlockState(p).is(BlockTags.SAPLINGS); i++)
                if (l.getBlockState(p).getBlock() instanceof BonemealableBlock b) b.performBonemeal(l, l.random, p, l.getBlockState(p));
            if (l.getBlockState(p).is(BlockTags.LOGS)) n++;
            else if (dirt(x, z)) bad++;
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
        for (int x = 2; x <= 8; x++) for (int z = 1; z <= 20; z++) { BlockState g = l.getBlockState(o.offset(x, 0, z)); if (g.is(BlockTags.NYLIUM) || g.is(net.minecraft.world.level.block.Blocks.NETHERRACK)) planted.merge("~ground x" + x + " " + BuiltInRegistries.BLOCK.getKey(g.getBlock()).getPath(), 1, Integer::sum); }
        if (me == 1) for (int x = 3; x <= 7; x += 4) for (int z = 1; z <= 20; z++) if (l.getBlockState(o.offset(x, 1, z)).is(BlockTags.LOGS)) planted.merge("~nether trunks", 1, Integer::sum);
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

    public static void say(String s) {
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
        t.fillFromWorld(l, o.offset(0, 0, -11), new net.minecraft.core.Vec3i(14, 5, 42), true, net.minecraft.world.level.block.Blocks.AIR);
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
