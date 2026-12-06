package dev.stentik.ctccore;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 2.8 Seismic content: registrations, the Seismic Scanner, the Mastery Shard Cache and the unlock items. */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Seismic {
    public static final String RIFT_MOB = "ctc_rift", BREAKER = "ctc_rift_breaker", CHAMPION = "ctc_rift_champion";

    public static final DeferredBlock<AnomalyCore> CORE = CtcCore.BLOCKS.register("anomaly_core",
            () -> new AnomalyCore(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.AMETHYST).lightLevel(st -> st.getValue(AnomalyCore.ACTIVE) ? 12 : 2)));
    public static final DeferredBlock<SeismicDrill> DRILL = CtcCore.BLOCKS.register("seismic_drill",
            () -> new SeismicDrill(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f, 1200.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<SupplyCrate> CRATE = CtcCore.BLOCKS.register("supply_crate",
            () -> new SupplyCrate(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.WOOD)));

    public static final DeferredItem<BlockItem> DRILL_ITEM = CtcCore.ITEMS.register("seismic_drill",
            () -> new BlockItem(DRILL.get(), new Item.Properties().rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.literal("Place on an Anomaly Core. Fuel: coal, coal blocks or diesel; Blaze Cake = overcharged run").withStyle(ChatFormatting.GRAY));
                    lines.add(Component.literal("Right-click to start, defend it for 6 waves. Side shafts give rotation while it runs").withStyle(ChatFormatting.GRAY));
                }
            });
    public static final DeferredItem<Item> SCANNER = CtcCore.ITEMS.register("seismic_scanner",
            () -> new Scanner(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SHARD_CACHE = CtcCore.ITEMS.register("mastery_shard_cache",
            () -> new ShardCache(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> TROPHY = info("rift_trophy", Rarity.EPIC, 16, "A trophy from a won Seismic Drill run.");
    public static final DeferredItem<Item> RESONANT_CORE = info("resonant_core", Rarity.EPIC, 16,
            "From the Wilds. Right-click an End portal frame to stabilize the portal for the whole server.");
    public static final DeferredItem<Item> NAV_MARS = info("nav_data_mars", Rarity.RARE, 16, "From the Moon. Charts the route to Mars.");
    public static final DeferredItem<Item> NAV_INNER = info("nav_data_inner", Rarity.RARE, 16, "From Mars. Charts the routes to Venus and Mercury.");
    public static final DeferredItem<Item> SKY_PART = info("sky_beacon_part", Rarity.EPIC, 16, "From Venus and Mercury. A part of the Sky Beacon (coming in 2.9).");

    public static final Supplier<BlockEntityType<AnomalyCore.BE>> CORE_BE = CtcCore.BLOCK_ENTITIES.register("anomaly_core",
            () -> BlockEntityType.Builder.of(AnomalyCore.BE::new, CORE.get()).build(null));
    public static final Supplier<BlockEntityType<SeismicDrill.DrillBE>> DRILL_BE = CtcCore.BLOCK_ENTITIES.register("seismic_drill",
            () -> BlockEntityType.Builder.of((pos, state) -> new SeismicDrill.DrillBE(Seismic.DRILL_BE.get(), pos, state), DRILL.get()).build(null));
    public static final Supplier<BlockEntityType<SupplyCrate.CrateBE>> CRATE_BE = CtcCore.BLOCK_ENTITIES.register("supply_crate",
            () -> BlockEntityType.Builder.of(SupplyCrate.CrateBE::new, CRATE.get()).build(null));

    static {
        Materials.ALL.add(SCANNER);
        Materials.ALL.add(DRILL_ITEM);
        Materials.ALL.add(SHARD_CACHE);
    }

    private Seismic() {
    }

    static void init() {
    }

    private static DeferredItem<Item> info(String name, Rarity rarity, int stack, String text) {
        DeferredItem<Item> item = CtcCore.ITEMS.register(name, () -> new Item(new Item.Properties().rarity(rarity).stacksTo(stack)) {
            @Override
            public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
            }
        });
        Materials.ALL.add(item);
        return item;
    }

    /** Create: the drill gives 64 SU per RPM at 32 RPM while running. Called from common setup. */
    static void stress() {
        com.simibubi.create.api.stress.BlockStressValues.CAPACITIES.register(DRILL.get(), () -> SeismicDrill.CAPACITY);
        com.simibubi.create.api.stress.BlockStressValues.RPM.register(DRILL.get(),
                new com.simibubi.create.api.stress.BlockStressValues.GeneratedRpm(SeismicDrill.RPM, false));
    }

    /** Grants one of our own advancements (criterion "done"). */
    public static void advancement(ServerPlayer p, String path) {
        var holder = p.server.getAdvancements().get(CtcCore.id(path));
        if (holder != null) p.getAdvancements().award(holder, "done");
    }

    /** Rift Champions shrug off most damage that does not come from a player (turrets wear down the swarm, not them). */
    @SubscribeEvent
    public static void championDamage(LivingIncomingDamageEvent event) {
        if (!event.getEntity().getTags().contains(CHAMPION)) return;
        if (!(event.getSource().getEntity() instanceof Player)) event.setAmount(event.getAmount() * 0.25f);
    }

    // ---------- items ----------

    /** Points to the nearest Seismic anomaly in this dimension (makes a new one 350-800 blocks away when none is left). */
    public static class Scanner extends Item {
        public Scanner(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
            player.getCooldowns().addCooldown(this, 40);
            if (Rifts.place(sl) == null) {
                sp.displayClientMessage(Component.literal("No seismic activity in this dimension.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.success(stack);
            }
            if (Rifts.place(sl).equals("wilds") && Wall.inside(sp.getX(), sp.getZ())) {
                sp.displayClientMessage(Component.literal("The ground here is quiet. The anomalies are out in the Wilds, beyond the Wall.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.success(stack);
            }
            Rifts.Rift r = Rifts.nearest(sl, sp.blockPosition());
            if (r == null) {
                sp.displayClientMessage(Component.literal("No anomaly found.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.success(stack);
            }
            double d = Math.hypot(r.x - sp.getX(), r.z - sp.getZ());
            String runs = r.runs + (r.runs == 1 ? " run" : " runs") + " left";
            sp.displayClientMessage(Component.literal(d < 12 ? "You are at the anomaly (" + runs + ")."
                    : "Seismic anomaly: " + Rifts.direction(sp.blockPosition(), r.x, r.z) + " (" + runs + ")").withStyle(ChatFormatting.GOLD), true);
            level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6f, d < 100 ? 1.8f : d < 300 ? 1.3f : 0.8f);
            if (d >= 12) {
                Vec3 dir = new Vec3(r.x - sp.getX(), 0, r.z - sp.getZ()).normalize();
                for (int i = 2; i <= 12; i++)
                    sl.sendParticles(sp, ParticleTypes.END_ROD, true, sp.getX() + dir.x * i, sp.getY() + 1.2, sp.getZ() + dir.z * i, 1, 0, 0, 0, 0);
            }
            return InteractionResultHolder.success(stack);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Right-click: direction and distance to the nearest Seismic anomaly").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Wilds (beyond the Wall), Moon, Mars, Venus, Mercury, the outer End").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Right-click with a tool in the other hand: +250 Mastery Shards for its Overflow. */
    public static class ShardCache extends Item {
        public static final int SHARDS = 250;

        public ShardCache(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            ItemStack tool = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (!Mastery.tool(tool)) {
                if (!level.isClientSide) player.displayClientMessage(Component.literal("Hold a tool in your other hand.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
            if (!level.isClientSide) {
                Mastery.addShards(tool, SHARDS);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                player.displayClientMessage(Component.literal("+" + SHARDS + " Mastery Shards").withStyle(ChatFormatting.AQUA), true);
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.2f);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Right-click with a tool in the other hand: +" + SHARDS + " Mastery Shards (Overflow)").withStyle(ChatFormatting.GRAY));
        }
    }
}
