package dev.stentik.ctccore;

import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Lumber Chip fells the whole tree, Vein Chip mines the whole ore vein. Sneaking turns both off. Harvest Chip = farming fortune. */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public class GatherEvents {
    public static final int MAX_LOGS = 2048, MAX_ORES = 64, LOGS_PER_TICK = 16, TREE_REACH = 16;
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static boolean busy;

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isShiftKeyDown() || player.isCreative()) return;
        ItemStack tool = player.getMainHandItem();
        if (off(tool)) return;
        BlockState state = event.getState();
        BlockPos origin = event.getPos();
        if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state) && VoidsteelGear.active(tool, ChipType.HARVEST)) {
            event.setCanceled(true);
            HarvestRows.harvest(player, origin, tool);
            return;
        }
        List<BlockPos> extra;
        if (state.is(BlockTags.LOGS) && VoidsteelGear.active(tool, ChipType.LUMBER)) {
            extra = tree(player, origin);
        } else if (state.is(ORES) && VoidsteelGear.active(tool, ChipType.VEIN)) {
            extra = vein(player, origin, state.getBlock());
        } else if (VoidsteelGear.active(tool, ChipType.QUARRY) && tool.isCorrectToolForDrops(state)) {
            extra = quarry(player, origin, state, tool);
        } else {
            return;
        }
        if (extra.isEmpty()) return;
        if (state.is(BlockTags.LOGS)) {   // trees fall over a few ticks, so even a giant tree doesn't freeze the server
            JOBS.add(new Job(player, tool, new ArrayDeque<>(extra)));
            return;
        }
        breakAll(player, tool, extra);
    }

    private record Job(ServerPlayer player, ItemStack tool, ArrayDeque<BlockPos> todo) {
    }

    private static final List<Job> JOBS = new ArrayList<>();

    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (JOBS.isEmpty()) return;
        for (var it = JOBS.iterator(); it.hasNext();) {
            Job j = it.next();
            // stop when the player left, switched tools or the tree is done
            if (j.player.isRemoved() || j.player.getMainHandItem() != j.tool || j.todo.isEmpty()) { it.remove(); continue; }
            List<BlockPos> now = new ArrayList<>();
            for (int i = 0; i < LOGS_PER_TICK && !j.todo.isEmpty(); i++) {
                BlockPos p = j.todo.poll();
                if (j.player.level().getBlockState(p).is(BlockTags.LOGS)) now.add(p);
            }
            if (!breakAll(j.player, j.tool, now)) it.remove();
        }
    }

    /** Breaks the blocks with the player's tool; false when it had to stop (tool almost broken, no food). */
    private static boolean breakAll(ServerPlayer player, ItemStack tool, List<BlockPos> extra) {
        int terra = Chips.level(tool, ChipType.TERRA);
        float save = terra > 1 ? 0.25f * (terra - 1) : 0;   // Terra levels: less wear on the tool
        // 2.7 Energy Chip: the extra blocks take FE from its battery instead of durability
        boolean battery = ChipType.has(tool, ChipType.ENERGY);
        // 2.7 Terra + Kinetic: a vein mined on full momentum costs no durability (and the momentum drops by half after it)
        boolean free = Combos.freeVein(player, tool);
        boolean wasBusy = busy;
        busy = true;
        try {
            for (BlockPos pos : extra) {
                int before = tool.getDamageValue();
                if (tool.isEmpty() || tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1) return false;   // never break the tool
                if (player.getFoodData().getFoodLevel() <= 0) return false;
                if (player.gameMode.destroyBlock(pos)) player.causeFoodExhaustion(0.025f);
                if (tool.getDamageValue() > before) {
                    if (free || battery && Energy.use(tool, Energy.TOOL_BLOCK)) tool.setDamageValue(before);
                    else if (save > 0 && player.getRandom().nextFloat() < save) tool.setDamageValue(before);
                }
            }
        } finally {
            busy = wasBusy;
        }
        if (free) Combos.afterFreeVein(player);
        return true;
    }

    /** Runs code that breaks blocks without starting veins, quarries or wide digging. */
    public static <T> T quietly(java.util.function.Supplier<T> r) {
        boolean was = busy;
        busy = true;
        try {
            return r.get();
        } finally {
            busy = was;
        }
    }

    /** Who gets the drops of the blocks that are being broken right now straight into the inventory. */
    private static ServerPlayer collector;
    private static boolean collected;

    /**
     * 2.7: Mastery abilities and Ore Rip break their blocks the same way (chips, drops, claims), without starting veins or quarries.
     * What they drop goes straight into the inventory: the blocks are inside the rock, where nobody can pick anything up.
     */
    public static boolean breakAs(ServerPlayer player, ItemStack tool, List<BlockPos> blocks) {
        ServerPlayer was = collector;
        collector = player;
        collected = false;
        try {
            return breakAll(player, tool, blocks);
        } finally {
            collector = was;
            if (collected) player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.25f, 1.6f);
        }
    }

    /** After every chip and filter had its say about the drops: a normal pickup, so backpacks with a pickup upgrade get theirs too. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void collect(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        ServerPlayer p = collector;
        if (p == null || event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity item) || item.level() != p.level()) return;
        item.setPos(p.getX(), p.getY() + 0.2, p.getZ());   // no room left: it lies at your feet
        item.setNoPickUpDelay();
        int before = item.getItem().getCount();
        item.playerTouch(p);
        if (item.isRemoved() || item.getItem().isEmpty()) event.setCanceled(true);
        if (item.isRemoved() || item.getItem().getCount() < before) collected = true;
    }

    /** True while lumber/vein/quarry break their extra blocks (2.6: Steel wide digging stays out of it). */
    public static boolean busy() {
        return busy;
    }

    public static boolean off(ItemStack tool) {
        return Boolean.TRUE.equals(tool.get(CtcCore.CHIPS_OFF.get()));
    }

    /** 2.6: Quarry I/II/III dig 3x3 / 5x5 / 7x7; the Chip panel can pick a smaller size. VoidSteel's own quarry is 3x3. */
    public static int quarryRadius(ItemStack tool) {
        int lvl = Math.max(1, Chips.level(tool, ChipType.QUARRY));
        Integer pick = tool.get(CtcCore.QUARRY_SIZE.get());
        return pick == null ? lvl : Math.max(1, Math.min(lvl, pick));
    }

    /** 3x3 (up to 7x7) around the broken block, across the face the player looks at; only blocks this tool mines properly and not much harder. */
    private static List<BlockPos> quarry(ServerPlayer player, BlockPos origin, BlockState center, ItemStack tool) {
        var level = player.level();
        var hit = player.pick(6.0, 1.0f, false);
        net.minecraft.core.Direction face = hit instanceof net.minecraft.world.phys.BlockHitResult bhr ? bhr.getDirection()
                : net.minecraft.core.Direction.orderedByNearest(player)[0];
        float hardness = center.getDestroySpeed(level, origin);
        int r = quarryRadius(tool);
        List<BlockPos> found = new ArrayList<>();
        for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
            if (a == 0 && b == 0) continue;
            BlockPos p = switch (face.getAxis()) {
                case X -> origin.offset(0, a, b);
                case Y -> origin.offset(a, 0, b);
                default -> origin.offset(a, b, 0);
            };
            BlockState s = level.getBlockState(p);
            float h = s.getDestroySpeed(level, p);
            if (s.isAir() || h < 0 || h > hardness * 2 + 0.5f || !tool.isCorrectToolForDrops(s) || level.getBlockEntity(p) != null) continue;
            // 2.7: only natural ground unless the Chip panel says "everything" (building with a Quarry tool is safe now)
            if (!Mastery.flag(tool, "quarry_all") && !natural(s)) continue;
            found.add(p);
        }
        return found;
    }

    /** Right-click a tool in the inventory (empty cursor): its gathering chips go off / on. */
    @SubscribeEvent
    public static void toggle(net.neoforged.neoforge.event.ItemStackedOnOtherEvent event) {
        // empty cursor, right-click on the tool in its slot
        if (event.getClickAction() != net.minecraft.world.inventory.ClickAction.SECONDARY || !event.getCarriedItem().isEmpty()) return;
        ItemStack tool = event.getStackedOnItem();
        boolean any = VoidsteelGear.hasBuiltins(tool) || Chips22.digToggle(tool);
        for (ChipType t : ChipType.of(tool)) if (t.switchable(Gear.of(tool))) any = true;
        if (!any) return;
        if (VoidsteelGear.hasBuiltins(tool)) {
            VoidsteelGear.notify(event.getPlayer(), VoidsteelGear.cycle(tool));
        } else {
            if (off(tool)) tool.remove(CtcCore.CHIPS_OFF.get());
            else tool.set(CtcCore.CHIPS_OFF.get(), true);
            event.getPlayer().displayClientMessage(Component.translatable(off(tool) ? "ctccore.chips.off" : "ctccore.chips.on.msg")
                    .withStyle(off(tool) ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GREEN), true);
        }
        event.getPlayer().playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, off(tool) ? 0.7f : 1.3f);
        event.setCanceled(true);
    }

    /** 2.7: ground the world made: stone of every dimension, dirt, sand, gravel, ores, snow, ice, clay. */
    public static boolean natural(BlockState s) {
        return s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(net.neoforged.neoforge.common.Tags.Blocks.STONES)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.NETHERRACKS) || s.is(net.neoforged.neoforge.common.Tags.Blocks.END_STONES)
                || s.is(BlockTags.DIRT) || s.is(net.neoforged.neoforge.common.Tags.Blocks.GRAVELS) || s.is(BlockTags.SAND)
                || s.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE)
                || s.is(net.minecraft.world.level.block.Blocks.CLAY) || s.is(BlockTags.NYLIUM)
                || Mastery.soft(s) || planetRock(s);
    }

    /** Planet stone that the mods do not tag as stone (Northstar, Ad Astra style names). */
    private static boolean planetRock(BlockState s) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (id.getNamespace().equals("minecraft")) return false;
        String p = id.getPath();
        if (p.contains("brick") || p.contains("polished") || p.contains("smooth") || p.contains("chiseled") || p.contains("tile")
                || p.contains("slab") || p.contains("stairs") || p.contains("wall") || p.contains("pillar") || p.contains("cut_")) return false;
        return p.endsWith("stone") || p.endsWith("rock") || p.contains("regolith") || p.endsWith("_dirt") || p.endsWith("deepslate")
                || p.contains("permafrost") || p.endsWith("_ice") || p.endsWith("basalt") || p.endsWith("cobblestone");
    }

    /** "minecraft:stripped_dark_oak_wood" -> "minecraft:dark_oak": logs of one tree share it. */
    private static String wood(BlockState s) {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
        String p = id.getPath().replace("stripped_", "");
        // cut at the first wood word, so variants share it too ("brimwood_log_magma" -> "brimwood")
        for (String end : new String[] { "_log", "_wood", "_stem", "_hyphae" }) {
            int i = p.indexOf(end);
            if (i > 0) { p = p.substring(0, i); break; }
        }
        return id.getNamespace() + ":" + p;
    }

    /**
     * The tree above the cut: logs of the same wood that touch (also diagonally, for branches), never below the cut and
     * at most 16 blocks to the side. It only counts as a tree with enough natural leaves on it, so log cabins, log
     * walls and other builds are never felled.
     */
    private static List<BlockPos> tree(ServerPlayer player, BlockPos origin) {
        var level = player.level();
        String wood = wood(level.getBlockState(origin));
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Set<BlockPos> leaves = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(origin);
        seen.add(origin);
        while (!todo.isEmpty() && found.size() < MAX_LOGS) {
            BlockPos p = todo.poll();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos n = p.offset(dx, dy, dz);
                if (n.getY() < origin.getY() || Math.abs(n.getX() - origin.getX()) > TREE_REACH || Math.abs(n.getZ() - origin.getZ()) > TREE_REACH) continue;
                if (!seen.add(n)) continue;
                BlockState s = level.getBlockState(n);
                if (s.is(BlockTags.LOGS) && wood(s).equals(wood)) {
                    found.add(n);
                    todo.add(n);
                } else if (leafy(s)) {
                    leaves.add(n);
                }
            }
        }
        // a real tree has leaves all over it: at least 4, and one for every 5 logs (a few modded trees grow without any)
        if (LEAFLESS.contains(wood)) return found;
        return leaves.size() >= Math.max(4, (found.size() + 1) / 5) ? found : List.of();
    }

    /** Trees that grow without leaves: Regions Unexplored cobalt shrubs (Nether), Northstar calorian vine trees. */
    private static final Set<String> LEAFLESS = Set.of("regions_unexplored:cobalt", "northstar:calorian");

    /** Leaves that grew on a tree; Nether fungi have wart blocks and shroomlights instead of leaves. */
    private static boolean leafy(BlockState s) {
        if (s.getBlock() instanceof LeavesBlock || s.is(BlockTags.LEAVES))
            return !s.hasProperty(LeavesBlock.PERSISTENT) || !s.getValue(LeavesBlock.PERSISTENT);
        return s.is(BlockTags.WART_BLOCKS) || s.is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT);
    }

    /** The same ore block, touching, up to MAX_ORES. */
    private static List<BlockPos> vein(ServerPlayer player, BlockPos origin, Block ore) {
        var level = player.level();
        List<BlockPos> found = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> todo = new ArrayDeque<>();
        todo.add(origin);
        seen.add(origin);
        while (!todo.isEmpty() && found.size() < MAX_ORES) {
            BlockPos p = todo.poll();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos n = p.offset(dx, dy, dz);
                if (!seen.add(n)) continue;
                if (level.getBlockState(n).is(ore)) {
                    found.add(n);
                    todo.add(n);
                }
            }
        }
        return found;
    }

    /** Harvest Chip: ripe crops cut with the hoe drop more (each stack +1 with 60% chance, seeds excluded). */
    @SubscribeEvent
    public static void onDrops(BlockDropsEvent event) {
        ItemStack tool = event.getTool();
        if (!VoidsteelGear.active(tool, ChipType.HARVEST) || off(tool)) return;
        if (!(event.getState().getBlock() instanceof CropBlock crop) || !crop.isMaxAge(event.getState())) return;
        var random = event.getLevel().getRandom();
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.is(net.neoforged.neoforge.common.Tags.Items.SEEDS)) continue;
            if (random.nextFloat() < 0.6f) stack.grow(1);
            if (random.nextFloat() < 0.2f) stack.grow(1);
        }
    }
}
