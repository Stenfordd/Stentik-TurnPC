package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 2.8 Supply Crate from a won drill run. Every player who defended the drill opens it once and gets their own loot:
 * ore of that place, factory materials, Mastery Shard Caches, sometimes a Rift Trophy, and on the first win in a dimension
 * what that place unlocks. It disappears when everyone took their share (or after a Minecraft day).
 */
public class SupplyCrate extends BaseEntityBlock {
    public static final MapCodec<SupplyCrate> CODEC = simpleCodec(SupplyCrate::new);

    public SupplyCrate(Properties p) {
        super(p);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrateBE(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Seismic.CRATE_BE.get(), (l, p, s, be) -> be.tick());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof CrateBE be && player instanceof ServerPlayer sp) be.open(sp);
        return InteractionResult.SUCCESS;
    }

    /** What each place unlocks with its first won run. */
    static String unlockItem(String place) {
        return switch (place) {
            case "wilds" -> "ctccore:resonant_core";
            case "moon" -> "ctccore:nav_data_mars";
            case "mars" -> "ctccore:nav_data_inner";
            case "venus", "mercury" -> "ctccore:sky_beacon_part";
            default -> null;
        };
    }

    public static class CrateBE extends BlockEntity {
        final Set<UUID> fighters = new LinkedHashSet<>(), claimed = new LinkedHashSet<>();
        String place = "wilds";
        int tier = 1, age;
        boolean overcharged, jackpot, first;
        public boolean locked;
        /** 3.3: the kind of anomaly, how well the drill was defended (0 B, 1 A, 2 S), the miniboss and the Core Splitter. */
        RiftKind kind = RiftKind.RIFT;
        int rating;
        boolean mini, splitter;
        Deposit ore;

        public CrateBE(BlockPos pos, BlockState state) {
            super(Seismic.CRATE_BE.get(), pos, state);
        }

        void setup(Set<UUID> who, String place, int tier, boolean overcharged, boolean first) {
            fighters.addAll(who);
            this.place = place == null ? "wilds" : place;
            this.tier = Math.max(1, tier);
            this.overcharged = overcharged;
            this.first = first;
            setChanged();
        }

        void extra(RiftKind kind, Deposit ore, int rating, boolean mini, boolean splitter) {
            this.kind = kind;
            this.ore = ore;
            this.rating = rating;
            this.mini = mini;
            this.splitter = splitter;
            setChanged();
        }

        void unlock(boolean jackpot) {
            locked = false;
            this.jackpot |= jackpot;
            setChanged();
        }

        void tick() {
            if (++age < 24000 && (claimed.isEmpty() || !claimed.containsAll(fighters))) {
                if (age % 200 == 0) setChanged();
                if (!locked && age % 50 == 10)   // 3.3: a light in the colour of the rating, until everybody took their share
                    Fx.at((ServerLevel) level, Fx.Shape.PILLAR, net.minecraft.world.phys.Vec3.atBottomCenterOf(worldPosition), 0.5f + 0.2f * rating, new int[] { 0xFFD8D8E0, 0xFFFFC860, 0xFFC070FF }[Math.max(0, Math.min(2, rating))], 44);
                return;
            }
            ServerLevel l = (ServerLevel) level;
            l.sendParticles(ParticleTypes.POOF, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.02);
            l.removeBlock(worldPosition, false);
        }

        void open(ServerPlayer p) {
            if (locked) {
                p.displayClientMessage(Component.literal("Locked until the last wave is over.").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (!fighters.contains(p.getUUID())) {
                p.displayClientMessage(Component.literal("This crate is for the drill's defenders.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (claimed.contains(p.getUUID())) {
                p.displayClientMessage(Component.literal("You already took your share.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            claimed.add(p.getUUID());
            List<ItemStack> loot = loot(p.getRandom());
            String text = describe(loot);   // before the stacks go into the inventory (that empties them)
            for (ItemStack s : loot) if (!p.getInventory().add(s)) p.drop(s, false);
            level.playSound(null, worldPosition, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 1f, 1f);
            level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            p.sendSystemMessage(Component.literal(jackpot ? "Supply Crate (jackpot!): " : "Supply Crate (rating " + "BAS".charAt(Math.max(0, Math.min(2, rating))) + "): ").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(text).withStyle(ChatFormatting.YELLOW)));
            setChanged();
        }

        private static String describe(List<ItemStack> loot) {
            List<String> parts = new ArrayList<>();
            for (ItemStack s : loot) parts.add(s.getCount() + "x " + s.getHoverName().getString());
            return String.join(", ", parts);
        }

        private static void add(List<ItemStack> out, String id, int count) {
            if (count <= 0) return;
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            if (item == null || item == net.minecraft.world.item.Items.AIR) return;
            while (count > 0) {
                int n = Math.min(count, item.getDefaultMaxStackSize());
                out.add(new ItemStack(item, n));
                count -= n;
            }
        }

        private static int roll(RandomSource r, int min, int max) {
            return min + r.nextInt(max - min + 1);
        }

        List<ItemStack> loot(RandomSource r) {
            List<ItemStack> out = new ArrayList<>();
            double m = (overcharged ? 1.5 : 1) * (jackpot ? 2 : 1) * (1 + 0.2 * rating) * (splitter ? 1.25 : 1) * (kind == RiftKind.GEODE ? 1.3 : 1);
            // the place's own ore
            switch (place) {
                case "moon" -> {
                    add(out, "northstar:lunar_sapphire_shard", (int) (roll(r, 6, 12) * m));
                    add(out, "ctccore:selenite", (int) (roll(r, 6, 12) * m));
                }
                case "mars" -> add(out, "ctccore:raw_rubrium", (int) (roll(r, 8, 16) * m));
                case "venus" -> add(out, "ctccore:sulfurite", (int) (roll(r, 8, 16) * m));
                case "mercury" -> {
                    add(out, "northstar:raw_tungsten_ore", (int) (roll(r, 8, 14) * m));
                    add(out, "ctccore:solarite", (int) (roll(r, 6, 12) * m));
                }
                case "end" -> add(out, "ctc:voidsteel_ore", (int) (roll(r, 4, 8) * m));
                default -> {
                    add(out, "createnuclear:raw_uranium", (int) (roll(r, 8, 14) * m));
                    add(out, "createnuclear:raw_thorium", (int) (roll(r, 8, 14) * m));
                    add(out, "createpropulsion:raw_platinum", (int) (roll(r, 4, 8) * m));   // 3.1: the only source of platinum
                    add(out, "northstar:raw_titanium_ore", (int) (roll(r, 4, 8) * m));   // 3.2: a start for the first rocket
                }
            }
            // 3.3: a first load of the deposit's own ore
            if (ore != null) add(out, ore.item, (int) Math.ceil(roll(r, 20, 32) * ore.perMinute("wilds", false) / 16 * m * (kind == RiftKind.RIFT ? 1.6 : 1)));
            switch (kind) {
                case GEODE -> add(out, "minecraft:amethyst_shard", roll(r, 12, 24));
                case NEST -> add(out, "minecraft:experience_bottle", roll(r, 10, 20));
                default -> { }
            }
            if (mini) add(out, "ctccore:seismic_core", rating >= 2 ? 2 : 1);
            // factory materials: two of these (four from the Old Works)
            String[][] factory = { { "minecraft:iron_ingot", "12", "24" }, { "minecraft:copper_ingot", "12", "24" }, { "create:zinc_ingot", "8", "16" },
                    { "create:brass_ingot", "6", "12" }, { "create:andesite_alloy", "12", "24" }, { "createnuclear:steel_ingot", "4", "8" },
                    { "create:precision_mechanism", "1", "2" } };
            for (int i = 0; i < (kind == RiftKind.WORKS ? 4 : 2); i++) {
                String[] f = factory[r.nextInt(factory.length)];
                add(out, f[0], roll(r, Integer.parseInt(f[1]), Integer.parseInt(f[2])));
            }
            add(out, "ctccore:mastery_shard_cache", tier + (overcharged ? 1 : 0) + (jackpot ? 2 : 0) + rating + (kind == RiftKind.STORM ? 2 : 0));
            if (jackpot || r.nextFloat() < (overcharged ? 0.2f : 0.1f) + 0.05f * rating) {
                ItemStack trophy = new ItemStack(Seismic.TROPHY.get());
                trophy.set(RiftTrophy.PLACE.get(), place);
                out.add(trophy);
            }
            // Relic chips: a stronger copy of a chip of this place (+1 level in the gear), never craftable
            if (r.nextFloat() < (jackpot ? 0.5f : overcharged ? 0.12f : 0.05f) + 0.03f * rating + (kind == RiftKind.NEST ? 0.12f : 0)) out.add(ChipItem.relicOf(relicPool()[r.nextInt(relicPool().length)]));
            String unlock = unlockItem(place);
            if (unlock != null && (first || r.nextFloat() < 0.2f)) add(out, unlock, 1);
            return out;
        }

        private ChipType[] relicPool() {
            return switch (place) {
                case "moon" -> new ChipType[] { ChipType.LUNAR, ChipType.GRAVITY };
                case "mars" -> new ChipType[] { ChipType.MARTIAN, ChipType.DUST };
                case "mercury" -> new ChipType[] { ChipType.MERCURY, ChipType.FLARE };
                case "venus" -> new ChipType[] { ChipType.ACID, ChipType.EMBER };
                case "end" -> new ChipType[] { ChipType.VOID };
                default -> new ChipType[] { ChipType.COPPER, ChipType.IRON, ChipType.EMBER, ChipType.TERRA, ChipType.KINETIC };
            };
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            ListTag f = new ListTag(), c = new ListTag();
            for (UUID u : fighters) f.add(NbtUtils.createUUID(u));
            for (UUID u : claimed) c.add(NbtUtils.createUUID(u));
            tag.put("fighters", f);
            tag.put("claimed", c);
            tag.putString("place", place);
            tag.putInt("tier", tier);
            tag.putInt("age", age);
            tag.putBoolean("overcharged", overcharged);
            tag.putBoolean("jackpot", jackpot);
            tag.putBoolean("first", first);
            tag.putBoolean("locked", locked);
            tag.putString("kind", kind.name());
            tag.putInt("rating", rating);
            tag.putBoolean("mini", mini);
            tag.putBoolean("splitter", splitter);
            if (ore != null) tag.putString("ore", ore.name());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            fighters.clear();
            claimed.clear();
            for (Tag x : tag.getList("fighters", Tag.TAG_INT_ARRAY)) fighters.add(NbtUtils.loadUUID(x));
            for (Tag x : tag.getList("claimed", Tag.TAG_INT_ARRAY)) claimed.add(NbtUtils.loadUUID(x));
            place = tag.getString("place");
            tier = tag.getInt("tier");
            age = tag.getInt("age");
            overcharged = tag.getBoolean("overcharged");
            jackpot = tag.getBoolean("jackpot");
            first = tag.getBoolean("first");
            locked = tag.getBoolean("locked");
            kind = RiftKind.byName(tag.getString("kind"));
            rating = tag.getInt("rating");
            mini = tag.getBoolean("mini");
            splitter = tag.getBoolean("splitter");
            ore = Deposit.byName(tag.getString("ore"));
        }
    }
}
