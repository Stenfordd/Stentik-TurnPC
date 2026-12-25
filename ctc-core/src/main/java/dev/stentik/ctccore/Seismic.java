package dev.stentik.ctccore;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
    public static final String RIFT_MOB = "ctc_rift", BREAKER = "ctc_rift_breaker", CHAMPION = "ctc_rift_champion", MINI = "ctc_rift_mini";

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
                public Component getName(ItemStack s) {
                    return "throne".equals(s.get(RiftTrophy.PLACE.get())) ? Component.literal("Mask of the Void Herald") : super.getName(s);
                }

                @Override
                public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                    String place = s.get(RiftTrophy.PLACE.get());
                    if ("throne".equals(place)) {
                        lines.add(Component.literal("From the Last Throne: the Void Herald, Awakened is beaten.").withStyle(ChatFormatting.LIGHT_PURPLE));
                        lines.add(Component.literal("Place it on your trophy shelf.").withStyle(ChatFormatting.DARK_GRAY));
                        return;
                    }
                    lines.add(Component.literal("A trophy from a won Seismic Drill run" + (place == null ? "." : " (" + place.substring(0, 1).toUpperCase()
                            + place.substring(1) + ").")).withStyle(ChatFormatting.GRAY));
                    lines.add(Component.literal("Place it on your trophy shelf.").withStyle(ChatFormatting.DARK_GRAY));
                }
            }));
    public static final Supplier<BlockEntityType<RiftTrophy.BE>> TROPHY_BE = CtcCore.BLOCK_ENTITIES.register("rift_trophy",
            () -> BlockEntityType.Builder.of(RiftTrophy.BE::new, TROPHY_BLOCK.get()).build(null));
    public static final DeferredItem<Item> RESONANT_CORE = info("resonant_core", Rarity.EPIC, 16,
            "From a Seismic Drill in the Wilds. Part of the Wall Breacher and of the Astral Key, which opens the End.");
    /** 3.2: the key's body from the Mechanical Crafter; Deployers then set the parts one by one (each one shows on the item). */
    public static final DeferredItem<Item> UNFORGED_KEY = info("unforged_key", Rarity.RARE, 16,
            "Deployers fill it: Resonant Core, Raw Thorium, Selenite, Rubrium, Sulfurite, Solarite.");
    /** 3.2: opens the End for the whole server. */
    public static final DeferredItem<EndRitual.Key> KEY = listed(CtcCore.ITEMS.register("astral_key",
            () -> new EndRitual.Key(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant())));
    public static final DeferredItem<Item> NAV_MARS = listed(CtcCore.ITEMS.register("nav_data_mars",
            () -> new Routes.RouteData(new Item.Properties().rarity(Rarity.RARE).stacksTo(16), false, "From a drill on the Moon. Charts the route to Mars.")));
    public static final DeferredItem<Item> NAV_INNER = listed(CtcCore.ITEMS.register("nav_data_inner",
            () -> new Routes.RouteData(new Item.Properties().rarity(Rarity.RARE).stacksTo(16), true, "From a drill on Mars. Charts the routes to Venus and Mercury.")));
    public static final DeferredItem<Item> IRRADIATED_CORE = info("irradiated_core", Rarity.RARE, 64,
            "Made in an Irradiation Chamber next to a running reactor. Fuel for Seismic Drills on Mars, Venus, Mercury and in the End.");
    public static final DeferredItem<Item> SKY_PART = info("sky_beacon_part", Rarity.EPIC, 16, "From Venus and Mercury. The heart of the Zenith Lens for the Sky Beacon.");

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
        DrillModule.init();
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
        boolean mini = event.getEntity().getTags().contains(MINI);
        if (!mini && !event.getEntity().getTags().contains(CHAMPION)) return;
        if (!(event.getSource().getEntity() instanceof Player)) event.setAmount(event.getAmount() * (mini ? 0.5f : 0.25f));
    }

    // ---------- items ----------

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
