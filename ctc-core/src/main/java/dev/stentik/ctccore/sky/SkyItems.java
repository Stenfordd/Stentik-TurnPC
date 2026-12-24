package dev.stentik.ctccore.sky;

import java.util.List;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Materials;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 3.0 Sky items: the Sky Beacon, Sky Core, the Overclocked Cache and the three arena gadgets. */
public final class SkyItems {
    private SkyItems() {}

    public static final DeferredBlock<SkyBeaconBlock> SKY_BEACON = CtcCore.BLOCKS.register("sky_beacon",
            () -> new SkyBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(3.5f).sound(SoundType.COPPER).lightLevel(s -> 11).noOcclusion().randomTicks()));
    public static final java.util.function.Supplier<net.minecraft.world.level.block.entity.BlockEntityType<SkyBeaconBlock.BE>> SKY_BEACON_BE = CtcCore.BLOCK_ENTITIES.register("sky_beacon",
            () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(SkyBeaconBlock.BE::new, SKY_BEACON.get()).build(null));
    public static final DeferredItem<BlockItem> SKY_BEACON_ITEM = CtcCore.ITEMS.register("sky_beacon",
            () -> new BlockItem(SKY_BEACON.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SKY_CORE_T1 = CtcCore.ITEMS.register("sky_core_t1", () -> new Lore(new Item.Properties().rarity(Rarity.RARE), "sky_core_t1"));
    public static final DeferredItem<Item> OVERCLOCKED_CACHE_T1 = CtcCore.ITEMS.register("overclocked_cache_t1", () -> new Cache(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> STEAM_PRESSURE_FLASK = CtcCore.ITEMS.register("steam_pressure_flask", () -> new Gadget(Gadget.FLASK));
    public static final DeferredItem<Item> SAIL_CHARM = CtcCore.ITEMS.register("sail_charm", () -> new Gadget(Gadget.CHARM));
    public static final DeferredItem<Item> BRASS_CHRONOMETER = CtcCore.ITEMS.register("brass_chronometer", () -> new Gadget(Gadget.CHRONO));

    // ---------- 3.3: the upper Sky ----------
    public static final DeferredItem<Item> SKY_CORE_T2 = CtcCore.ITEMS.register("sky_core_t2", () -> new Lore(new Item.Properties().rarity(Rarity.RARE), "sky_core_t2"));
    public static final DeferredItem<Item> SKY_CORE_T3 = CtcCore.ITEMS.register("sky_core_t3", () -> new Lore(new Item.Properties().rarity(Rarity.EPIC), "sky_core_t3"));
    public static final DeferredItem<Item> STORM_LENS = CtcCore.ITEMS.register("storm_lens", () -> new Lore(new Item.Properties().rarity(Rarity.RARE).stacksTo(16), "storm_lens"));
    public static final DeferredItem<Item> ZENITH_LENS = CtcCore.ITEMS.register("zenith_lens", () -> new Lore(new Item.Properties().rarity(Rarity.EPIC).stacksTo(16), "zenith_lens"));
    public static final DeferredItem<Item> STAR_ASTROLABE = CtcCore.ITEMS.register("star_astrolabe", () -> new HighGadget("star_astrolabe", 35));
    public static final DeferredItem<Item> TIDE_CONCH = CtcCore.ITEMS.register("tide_conch", () -> new HighGadget("tide_conch", 50));
    public static final DeferredItem<Item> ECLIPSE_LOCKET = CtcCore.ITEMS.register("eclipse_locket", () -> new HighGadget("eclipse_locket", 75));
    public static final DeferredItem<Item> STORM_CAPACITOR = CtcCore.ITEMS.register("storm_capacitor", () -> new HighGadget("storm_capacitor", 45));
    public static final DeferredItem<Item> CHRONO_KEY = CtcCore.ITEMS.register("chrono_key", () -> new HighGadget("chrono_key", 90));

    static Item gadget(SkyBoss.Trial t) {
        return switch (t) {
            case OBSERVATORY -> STAR_ASTROLABE.get();
            case BASTION -> TIDE_CONCH.get();
            case ORRERY -> ECLIPSE_LOCKET.get();
            case SPIRE -> STORM_CAPACITOR.get();
            case CATHEDRAL -> CHRONO_KEY.get();
        };
    }

    public static void init() {
        for (var i : java.util.List.of(SKY_CORE_T2, SKY_CORE_T3, STORM_LENS, ZENITH_LENS, STAR_ASTROLABE, TIDE_CONCH, ECLIPSE_LOCKET, STORM_CAPACITOR, CHRONO_KEY)) Materials.ALL.add(i);
        Materials.ALL.add(SKY_BEACON_ITEM);
        Materials.ALL.add(SKY_CORE_T1);
        Materials.ALL.add(OVERCLOCKED_CACHE_T1);
        Materials.ALL.add(STEAM_PRESSURE_FLASK);
        Materials.ALL.add(SAIL_CHARM);
        Materials.ALL.add(BRASS_CHRONOMETER);
    }

    /** Item with a grey description line. */
    static class Lore extends Item {
        private final String key;

        Lore(Properties p, String key) {
            super(p);
            this.key = key;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.ctccore." + key + ".desc").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Overclock reward: 2 Mastery Shard Caches, 4 Precision Mechanisms and a Sky Core. */
    static class Cache extends Lore {
        Cache(Properties p) {
            super(p, "overclocked_cache_t1");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            stack.shrink(1);
            SkyRewards.give((ServerPlayer) player, SkyRewards.stack("ctccore:mastery_shard_cache", 2));
            SkyRewards.give((ServerPlayer) player, SkyRewards.stack("create:precision_mechanism", 4));
            SkyRewards.give((ServerPlayer) player, new ItemStack(SKY_CORE_T1.get()));
            level.playSound(null, player.blockPosition(), SoundEvents.CHEST_OPEN, SoundSource.PLAYERS, 1f, 1.2f);
            return InteractionResultHolder.consume(stack);
        }
    }

    /** The arena gadgets: right-click for a short boost, then a cooldown. */
    static class Gadget extends Item {
        static final int FLASK = 0, CHARM = 1, CHRONO = 2;
        private static final String[] KEY = {"steam_pressure_flask", "sail_charm", "brass_chronometer"};
        private static final int[] COOLDOWN = {60 * 20, 30 * 20, 90 * 20};
        private final int kind;

        Gadget(int kind) {
            super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
            this.kind = kind;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
            ItemStack stack = p.getItemInHand(hand);
            if (level.isClientSide) return InteractionResultHolder.success(stack);
            switch (kind) {
                case FLASK -> {   // steam pressure: hit harder and take less for a moment
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 8 * 20, 0));
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 8 * 20, 0));
                    level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8f, 0.7f);
                }
                case CHARM -> {   // a gust: up and gliding
                    p.setDeltaMovement(p.getDeltaMovement().x, 1.25, p.getDeltaMovement().z);
                    p.hurtMarked = true;
                    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 6 * 20, 0));
                    level.playSound(null, p.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, 1f, 1f);
                }
                default -> {      // clockwork: everything a little faster
                    p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 20 * 20, 1));
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 20, 0));
                    level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1f, 1.4f);
                }
            }
            p.getCooldowns().addCooldown(this, COOLDOWN[kind]);
            return InteractionResultHolder.consume(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable("item.ctccore." + KEY[kind] + ".desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
