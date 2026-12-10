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
    /** The drill and the gate winch are Create machines: without Create (the CI boot test) they are not registered. */
    static final boolean CREATE = net.neoforged.fml.ModList.get().isLoaded("create");
    public static final String RIFT_MOB = "ctc_rift", BREAKER = "ctc_rift_breaker", CHAMPION = "ctc_rift_champion";

    public static final DeferredBlock<AnomalyCore> CORE = CtcCore.BLOCKS.register("anomaly_core",
            () -> new AnomalyCore(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.AMETHYST).lightLevel(st -> st.getValue(AnomalyCore.ACTIVE) ? 12 : 2)));
    public static final DeferredBlock<SupplyCrate> CRATE = CtcCore.BLOCKS.register("supply_crate",
            () -> new SupplyCrate(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1.0f, 3600000.0f)
                    .noLootTable().sound(SoundType.WOOD)));

    /** Phase 3B: the invisible body of the 3 x 3 x 4 drill model. */
    public static final DeferredBlock<DrillCasing> CASING = CtcCore.BLOCKS.register("drill_casing",
            () -> new DrillCasing(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(-1.0f, 3600000.0f).noLootTable()
                    .noOcclusion().sound(SoundType.METAL).isViewBlocking((st, l, p) -> false).isSuffocating((st, l, p) -> false)));

    /** Whether a block is the Seismic Drill (by id, so this works without Create). */
    static boolean isDrill(net.minecraft.world.level.block.state.BlockState s) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString().equals("ctccore:seismic_drill");
    }

    public static final DeferredItem<Item> SCANNER = CtcCore.ITEMS.register("seismic_scanner",
            () -> new Scanner(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SHARD_CACHE = CtcCore.ITEMS.register("mastery_shard_cache",
            () -> new ShardCache(new Item.Properties().rarity(Rarity.RARE)));
    // Phase 3B: the trophy is a block for the shelf now (same item id), coloured by the place of the run
    public static final DeferredBlock<RiftTrophy> TROPHY_BLOCK = CtcCore.BLOCKS.register("rift_trophy",
            () -> new RiftTrophy(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.0f, 6.0f).noOcclusion()
                    .sound(SoundType.AMETHYST).lightLevel(st -> 7)));
    public static final DeferredItem<BlockItem> TROPHY = listed(CtcCore.ITEMS.register("rift_trophy",
            () -> new BlockItem(TROPHY_BLOCK.get(), new Item.Properties().rarity(Rarity.EPIC).stacksTo(16)) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    String place = s.get(RiftTrophy.PLACE.get());
                    lines.add(Component.literal("A trophy from a won Seismic Drill run" + (place == null ? "." : " (" + place.substring(0, 1).toUpperCase()
                            + place.substring(1) + ").")).withStyle(ChatFormatting.GRAY));
                    lines.add(Component.literal("Place it on your trophy shelf.").withStyle(ChatFormatting.DARK_GRAY));
                }
            }));
    public static final Supplier<BlockEntityType<RiftTrophy.BE>> TROPHY_BE = CtcCore.BLOCK_ENTITIES.register("rift_trophy",
            () -> BlockEntityType.Builder.of(RiftTrophy.BE::new, TROPHY_BLOCK.get()).build(null));
    public static final DeferredItem<Item> RESONANT_CORE = listed(CtcCore.ITEMS.register("resonant_core",
            () -> new Routes.ResonantCore(new Item.Properties().rarity(Rarity.EPIC).stacksTo(16))));
    public static final DeferredItem<Item> NAV_MARS = listed(CtcCore.ITEMS.register("nav_data_mars",
            () -> new Routes.RouteData(new Item.Properties().rarity(Rarity.RARE).stacksTo(16), false, "From a drill on the Moon. Charts the route to Mars.")));
    public static final DeferredItem<Item> NAV_INNER = listed(CtcCore.ITEMS.register("nav_data_inner",
            () -> new Routes.RouteData(new Item.Properties().rarity(Rarity.RARE).stacksTo(16), true, "From a drill on Mars. Charts the routes to Venus and Mercury.")));
    public static final DeferredItem<Item> IRRADIATED_CORE = info("irradiated_core", Rarity.RARE, 64,
            "Made in an Irradiation Chamber next to a running reactor. Fuel for Seismic Drills on Mars, Venus, Mercury and in the End.");
    public static final DeferredItem<Item> SKY_PART = info("sky_beacon_part", Rarity.EPIC, 16, "From Venus and Mercury. A part of the Sky Beacon (coming in 2.9).");

    public static final DeferredBlock<IrradiationChamber> CHAMBER = CtcCore.BLOCKS.register("irradiation_chamber",
            () -> new IrradiationChamber(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(4.0f, 8.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(st -> 6)));
    public static final DeferredItem<BlockItem> CHAMBER_ITEM = CtcCore.ITEMS.register("irradiation_chamber",
            () -> new BlockItem(CHAMBER.get(), new Item.Properties()) {
                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    lines.add(Component.literal("Within 6 blocks of a running reactor: Lead Block -> Irradiated Core (60 s)").withStyle(ChatFormatting.GRAY));
                }
            });
    public static final Supplier<BlockEntityType<IrradiationChamber.BE>> CHAMBER_BE = CtcCore.BLOCK_ENTITIES.register("irradiation_chamber",
            () -> BlockEntityType.Builder.of(IrradiationChamber.BE::new, CHAMBER.get()).build(null));
    public static final Supplier<BlockEntityType<AnomalyCore.BE>> CORE_BE = CtcCore.BLOCK_ENTITIES.register("anomaly_core",
            () -> BlockEntityType.Builder.of(AnomalyCore.BE::new, CORE.get()).build(null));
    public static final Supplier<BlockEntityType<SupplyCrate.CrateBE>> CRATE_BE = CtcCore.BLOCK_ENTITIES.register("supply_crate",
            () -> BlockEntityType.Builder.of(SupplyCrate.CrateBE::new, CRATE.get()).build(null));

    static {
        Materials.ALL.add(SCANNER);
        Materials.ALL.add(SHARD_CACHE);
        Materials.ALL.add(CHAMBER_ITEM);
    }

    private Seismic() {
    }

    static void init() {
    }

    private static <T extends Item> DeferredItem<T> listed(DeferredItem<T> item) {
        Materials.ALL.add(item);
        return item;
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
