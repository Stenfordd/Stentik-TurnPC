package dev.stentik.ctccore.sky;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

/** 3.0 Sky T1 rewards, per player: a big first clear (and first Overclock clear), smaller repeats. */
public final class SkyRewards {
    private SkyRewards() {}

    public static ItemStack stack(String id, int count) {
        Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        return i == Items.AIR ? ItemStack.EMPTY : new ItemStack(i, count);
    }

    public static void give(ServerPlayer p, ItemStack s) {
        if (s.isEmpty()) return;
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private static ItemStack gadget(int arena) {
        return new ItemStack(switch (arena) {
            case 0 -> SkyItems.STEAM_PRESSURE_FLASK.get();
            case 1 -> SkyItems.SAIL_CHARM.get();
            default -> SkyItems.BRASS_CHRONOMETER.get();
        });
    }

    private static ItemStack chip(ServerPlayer p) {
        List<ChipType> pool = new ArrayList<>();
        for (ChipType t : ChipType.values()) if (t.basic() && !t.legacy() && t != ChipType.COPPER) pool.add(t);
        return new ItemStack(CtcCore.CHIP_ITEMS.get(pool.get(p.getRandom().nextInt(pool.size()))).get());
    }

    public static void reward(ServerLevel level, ServerPlayer p, int arena, boolean overclock) {
        Cleared c = cleared(level);
        UUID id = p.getUUID();
        boolean first = c.first.computeIfAbsent(arena, k -> new HashSet<>()).add(id);
        boolean firstOc = overclock && c.overclock.computeIfAbsent(arena, k -> new HashSet<>()).add(id);
        c.setDirty();
        if (first) {
            give(p, gadget(arena));
            give(p, new ItemStack(SkyItems.SKY_CORE_T1.get()));
            give(p, stack("ctccore:mastery_shard_cache", 3));
            give(p, new ItemStack(CtcCore.BRASS_AMP.get()));
            give(p, chip(p));
            give(p, stack("create:brass_ingot", 12));
            give(p, stack("create:precision_mechanism", 4));
            give(p, stack("create:electron_tube", 4));
            give(p, new ItemStack(Items.GUNPOWDER, 16));
            p.sendSystemMessage(Component.translatable("ctccore.sky.first_clear").withStyle(ChatFormatting.GOLD));
        } else {
            give(p, stack("ctccore:mastery_shard_cache", 1));
            give(p, stack("create:brass_ingot", 4));
            give(p, stack("create:precision_mechanism", 1));
            give(p, new ItemStack(Items.GUNPOWDER, 8));
        }
        if (overclock) {
            if (first || firstOc) give(p, new ItemStack(SkyItems.OVERCLOCKED_CACHE_T1.get()));
            else {
                give(p, stack("ctccore:mastery_shard_cache", 1));
                give(p, stack("create:electron_tube", 1));
            }
            if (firstOc) p.sendSystemMessage(Component.translatable("ctccore.sky.first_overclock").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    public static boolean hasCleared(ServerLevel level, UUID player, int arena) {
        Set<UUID> s = cleared(level).first.get(arena);
        return s != null && s.contains(player);
    }

    // ------------------------------------------------------------------ saved data

    static final class Cleared extends SavedData {
        final Map<Integer, Set<UUID>> first = new HashMap<>(), overclock = new HashMap<>();

        static Cleared load(CompoundTag tag, HolderLookup.Provider lookup) {
            Cleared c = new Cleared();
            read(tag.getCompound("first"), c.first);
            read(tag.getCompound("overclock"), c.overclock);
            return c;
        }

        private static void read(CompoundTag t, Map<Integer, Set<UUID>> into) {
            for (String k : t.getAllKeys()) {
                Set<UUID> s = new HashSet<>();
                ListTag l = t.getList(k, Tag.TAG_STRING);
                for (int i = 0; i < l.size(); i++) s.add(UUID.fromString(l.getString(i)));
                into.put(Integer.parseInt(k), s);
            }
        }

        private static CompoundTag write(Map<Integer, Set<UUID>> m) {
            CompoundTag t = new CompoundTag();
            for (var e : m.entrySet()) {
                ListTag l = new ListTag();
                for (UUID u : e.getValue()) l.add(StringTag.valueOf(u.toString()));
                t.put(String.valueOf(e.getKey()), l);
            }
            return t;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
            tag.put("first", write(first));
            tag.put("overclock", write(overclock));
            return tag;
        }
    }

    static Cleared cleared(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Cleared::new, Cleared::load, null), "ctccore_sky_cleared");
    }
}
