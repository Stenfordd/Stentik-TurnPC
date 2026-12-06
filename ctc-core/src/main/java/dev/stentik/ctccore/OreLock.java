package dev.stentik.ctccore;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 2.8: uranium, thorium and the planet ores only come from Seismic Drills. Their generation is switched off by data
 * (biome modifiers); this turns the ore that is already in the world into the stone around it, once per chunk, and
 * takes raw uranium / thorium (and their ore blocks) out of player inventories, ender chests and plain chests / barrels
 * once. Item Vaults, Sophisticated Storage and AE2 are not touched.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class OreLock {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CtcCore.MODID);
    /** Set on a chunk once its old ore was turned into stone. */
    public static final Supplier<AttachmentType<Boolean>> CLEANED = ATTACHMENTS.register("ore_lock_28",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build());
    private static final String PLAYER_FLAG = "ctc28OrePurge";

    /** ore -> { stone it becomes, deep stone it becomes when deep stone is next to it }. */
    private static final String[][] ORES = {
            { "createnuclear:uranium_ore", "minecraft:stone" },
            { "createnuclear:deepslate_uranium_ore", "minecraft:deepslate" },
            { "createnuclear:thorium_ore", "minecraft:stone" },
            { "createnuclear:deepslate_thorium_ore", "minecraft:deepslate" },
            { "northstar:mercury_tungsten_ore", "northstar:mercury_stone" },
            { "northstar:mercury_deep_tungsten_ore", "northstar:mercury_deep_stone" },
            { "ctccore:selenite_ore", "northstar:moon_stone", "northstar:moon_deep_stone" },
            { "ctccore:rubrium_ore", "northstar:mars_stone", "northstar:mars_deep_stone" },
            { "ctccore:sulfurite_ore", "northstar:venus_stone", "northstar:venus_deep_stone" },
            { "ctccore:solarite_ore", "northstar:mercury_stone", "northstar:mercury_deep_stone" },
            { "northstar:budding_lunar_sapphire_block", "northstar:moon_stone" },
            { "northstar:small_lunar_sapphire_bud", "minecraft:air" },
            { "northstar:medium_lunar_sapphire_bud", "minecraft:air" },
            { "northstar:large_lunar_sapphire_bud", "minecraft:air" },
            { "northstar:lunar_sapphire_cluster", "minecraft:air" },
            { "ctc:voidsteel_ore", "minecraft:end_stone" },
    };
    /** Items taken away once (uranium and thorium only; the planet ores stay where they are). */
    private static final String[] PURGE = { "createnuclear:raw_uranium", "createnuclear:raw_thorium", "createnuclear:raw_uranium_block",
            "createnuclear:raw_thorium_block", "createnuclear:uranium_ore", "createnuclear:deepslate_uranium_ore",
            "createnuclear:thorium_ore", "createnuclear:deepslate_thorium_ore" };

    private static Map<Block, Block[]> map;
    private static Set<Item> purge;
    private static final Deque<Object[]> queue = new ArrayDeque<>();

    private OreLock() {
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
    }

    private static Map<Block, Block[]> map() {
        if (map == null) {
            Map<Block, Block[]> m = new HashMap<>();
            for (String[] row : ORES) {
                Block ore = block(row[0]);
                if (ore == null || ore == Blocks.AIR) continue;   // that mod is not in the pack
                Block[] to = new Block[row.length - 1];
                boolean ok = true;
                for (int i = 1; i < row.length; i++) if ((to[i - 1] = block(row[i])) == null) ok = false;
                if (ok) m.put(ore, to);
            }
            map = m;
        }
        return map;
    }

    private static Set<Item> purge() {
        if (purge == null) {
            Set<Item> s = new java.util.HashSet<>();
            for (String id : PURGE) BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(i -> { if (i != net.minecraft.world.item.Items.AIR) s.add(i); });
            purge = s;
        }
        return purge;
    }

    @SubscribeEvent
    public static void chunk(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        if (Boolean.TRUE.equals(chunk.getData(CLEANED))) return;
        synchronized (queue) {
            queue.add(new Object[] { level, chunk.getPos() });
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (int n = 0; n < 8; n++) {
            Object[] job;
            synchronized (queue) {
                job = queue.poll();
            }
            if (job == null) return;
            ServerLevel level = (ServerLevel) job[0];
            ChunkPos cp = (ChunkPos) job[1];
            if (!(level.getChunkSource().getChunkNow(cp.x, cp.z) instanceof LevelChunk chunk) || Boolean.TRUE.equals(chunk.getData(CLEANED))) continue;
            clean(level, chunk);
            chunk.setData(CLEANED, true);
            chunk.setUnsaved(true);
        }
    }

    private static void clean(ServerLevel level, LevelChunk chunk) {
        Map<Block, Block[]> m = map();
        if (!m.isEmpty()) {
            LevelChunkSection[] sections = chunk.getSections();
            int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
            for (int i = 0; i < sections.length; i++) {
                LevelChunkSection sec = sections[i];
                if (sec == null || sec.hasOnlyAir() || !sec.maybeHas(st -> m.containsKey(st.getBlock()))) continue;
                int y0 = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    Block[] to = m.get(sec.getBlockState(x, y, z).getBlock());
                    if (to == null) continue;
                    BlockPos pos = new BlockPos(x0 + x, y0 + y, z0 + z);
                    Block pick = to[0];
                    if (to.length > 1) for (Direction d : Direction.values()) if (level.getBlockState(pos.relative(d)).is(to[1])) { pick = to[1]; break; }
                    level.setBlock(pos, pick.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
        for (BlockEntity be : new ArrayList<>(chunk.getBlockEntities().values()))
            if ((be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity) && purge((Container) be) > 0) be.setChanged();
    }

    private static int purge(Container c) {
        Set<Item> items = purge();
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (!s.isEmpty() && items.contains(s.getItem())) {
                n += s.getCount();
                c.setItem(i, ItemStack.EMPTY);
            }
        }
        return n;
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getPersistentData().getBoolean(PLAYER_FLAG)) return;
        int n = purge(p.getInventory()) + purge(p.getEnderChestInventory());
        p.getPersistentData().putBoolean(PLAYER_FLAG, true);
        if (n > 0) p.sendSystemMessage(Component.literal("Raw uranium and thorium now only come from Seismic Drills beyond the Wall. "
                + n + " were taken from your inventory.").withStyle(net.minecraft.ChatFormatting.GRAY));
    }
}
