package dev.stentik.ctccore;

import net.minecraft.core.registries.BuiltInRegistries;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CtcCore.MODID)
public class CtcCore {
    public static final String MODID = "ctccore";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MODID);
    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final Supplier<net.minecraft.world.entity.EntityType<VoidHerald>> VOID_HERALD = ENTITY_TYPES.register("void_herald",
            () -> net.minecraft.world.entity.EntityType.Builder.<VoidHerald>of(VoidHerald::new, net.minecraft.world.entity.MobCategory.MONSTER)
                    .sized(1.75f, 6.7f).fireImmune().clientTrackingRange(12).build("void_herald"));
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    public static final Supplier<ChipSmithingRecipe.Serializer> CHIP_SMITHING = SERIALIZERS.register("chip_smithing", ChipSmithingRecipe.Serializer::new);
    public static final Supplier<Voidforge.Serializer> VOIDFORGE = SERIALIZERS.register("voidforge", Voidforge.Serializer::new);

    public static final DeferredBlock<ResearchStationBlock> STATION = BLOCKS.register("research_station",
            () -> new ResearchStationBlock(Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.METAL).strength(3.5f, 9.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()
                    .lightLevel(state -> state.getValue(ResearchStationBlock.FORMED) ? 10 : 0)));
    public static final DeferredItem<?> STATION_ITEM = ITEMS.registerSimpleBlockItem(STATION);
    /** The frame of the Research Station multiblock. */
    public static final DeferredBlock<ResearchCasingBlock> CASING = BLOCKS.register("research_casing",
            () -> new ResearchCasingBlock(Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.METAL).strength(3.0f, 9.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ResearchCasingBlock.FORMED) ? 7 : 0)));
    public static final DeferredItem<?> CASING_ITEM = ITEMS.registerSimpleBlockItem(CASING);
    /** 3.7: the windows of the Research Station. */
    public static final DeferredBlock<Machines.Glass> RESEARCH_GLASS = BLOCKS.register("research_glass",
            () -> new Machines.Glass(Machines.open(BlockBehaviour.Properties.of()).mapColor(MapColor.NONE).strength(1.0f, 9.0f).sound(SoundType.GLASS)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> RESEARCH_GLASS_ITEM = ITEMS.registerSimpleBlockItem(RESEARCH_GLASS);
    /** 2.3: moves whole stacks while powered. */
    public static final DeferredBlock<ElectricHopper> ELECTRIC_HOPPER = BLOCKS.register("electric_hopper",
            () -> new ElectricHopper(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0f, 4.8f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<?> ELECTRIC_HOPPER_ITEM = ITEMS.registerSimpleBlockItem(ELECTRIC_HOPPER);
    public static final DeferredBlock<Floodlight> FLOODLIGHT = BLOCKS.register("floodlight",
            () -> new Floodlight(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0f, 6.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(st -> st.getValue(Floodlight.LIT) ? 15 : 0)));
    public static final DeferredItem<?> FLOODLIGHT_ITEM = ITEMS.registerSimpleBlockItem(FLOODLIGHT);
    /** Stops creeper explosions from breaking blocks and items in the 16 x 16 chunks around it. */
    public static final DeferredBlock<CreeperTotem> CREEPER_TOTEM = BLOCKS.register("creeper_totem",
            () -> new CreeperTotem(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(3.0f, 1200.0f)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).noOcclusion().lightLevel(state -> 6)));
    public static final DeferredItem<?> CREEPER_TOTEM_ITEM = ITEMS.registerSimpleBlockItem(CREEPER_TOTEM);

    public static final Supplier<BlockEntityType<Floodlight.BE>> FLOODLIGHT_BE = BLOCK_ENTITIES.register("floodlight",
            () -> BlockEntityType.Builder.of(Floodlight.BE::new, FLOODLIGHT.get()).build(null));
    public static final Supplier<BlockEntityType<ResearchStationBlockEntity>> STATION_BE = BLOCK_ENTITIES.register("research_station",
            () -> BlockEntityType.Builder.of(ResearchStationBlockEntity::new, STATION.get()).build(null));

    public static final Supplier<MenuType<StationMenu>> STATION_MENU = MENUS.register("research_station",
            () -> IMenuTypeExtension.create(StationMenu::new));
    /** 2.5: Chip menu of the tool in hand (Void filter, Maledictus Silk Touch). */
    public static final Supplier<MenuType<ChipToolMenu>> CHIP_TOOL_MENU = MENUS.register("chip_tool",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ChipToolMenu(id, inv)));

    /** Chips implanted into a piece of gear, oldest first (ids of {@link ChipType}). */
    public static final Supplier<DataComponentType<List<String>>> CHIPS = COMPONENTS.register("chips",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

    /** 3.0: Amplifiers installed into the gear, one "chip:tier" entry each (see {@link Chips}). */
    public static final Supplier<DataComponentType<List<String>>> AMPS = COMPONENTS.register("amps",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

    /** Amplifiers: tier 1 Brass, 2 Titanium, 3 Voidsteel. */
    public static final DeferredItem<AmplifierItem> BRASS_AMP = ITEMS.register("brass_amplifier", () -> new AmplifierItem(1, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<AmplifierItem> TITANIUM_AMP = ITEMS.register("titanium_amplifier", () -> new AmplifierItem(2, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<AmplifierItem> VOIDSTEEL_AMP = ITEMS.register("voidsteel_amplifier",
            () -> new AmplifierItem(3, new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final DeferredItem<Item> BLANK_CHIP = ITEMS.registerSimpleItem("blank_chip");
    /** 2.3: turns a Furnace, Smoker or Blast Furnace into an electric one (PoweredFurnace). */
    public static final DeferredItem<Item> POWER_CHIP = ITEMS.registerSimpleItem("power_chip", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> CHIP_SCRAP = ITEMS.registerSimpleItem("chip_scrap");
    public static final Map<ChipType, DeferredItem<ChipItem>> CHIP_ITEMS = new EnumMap<>(ChipType.class);

    static {
        for (ChipType type : ChipType.values()) {
            CHIP_ITEMS.put(type, ITEMS.register(type.id + "_chip", () -> new ChipItem(type, new Item.Properties().stacksTo(16))));
        }
    }

    /** Extra chip slots a piece of gear got from a Chip Socket (0 or 1). */
    public static final Supplier<DataComponentType<Integer>> SOCKETS = COMPONENTS.register("sockets",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** Gathering chips (Lumber, Vein, Quarry, Harvest) of this tool switched off: right-click it in the inventory. */
    /** 2.3: Forge Energy stored in gear (titanium built-in battery, Energy Chip). */
    /** 2.8 Phase 3B: where a Rift Trophy was won (its colour). */
    public static final Supplier<DataComponentType<String>> TROPHY_PLACE = COMPONENTS.register("trophy_place",
            () -> DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
    /** 2.8 Phase 3B: nuggets a tool's Prospector perk has found (it grows through 9 tiers). */
    public static final Supplier<DataComponentType<Integer>> PROSPECTOR_NUGGETS = COMPONENTS.register("prospector_nuggets",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** 3.1 Seismic Scanner: what it looks for and what it found last ({@link Scanner.Found}). */
    public static final Supplier<DataComponentType<String>> SCAN = COMPONENTS.register("scan",
            () -> DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
    public static final Supplier<DataComponentType<Integer>> ENERGY = COMPONENTS.register("energy",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final Supplier<DataComponentType<Boolean>> CHIPS_OFF = COMPONENTS.register("chips_off",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    /** 3.5: which effects of a worn relic are switched off (bits, PlanetRelics.EFFECTS); a gadget only knows 1 = off. */
    public static final Supplier<DataComponentType<Integer>> WORN_OFF = COMPONENTS.register("worn_off",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** 2.9.1: the Steel / Tungsten wide digging (1x2, 3 deep) switched off on its own in the Chip panel. */
    public static final Supplier<DataComponentType<Boolean>> WIDE_OFF = COMPONENTS.register("wide_off",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** VoidSteel pickaxe: which built-in gathering mode is on (0 = Vein + Quarry, 1 = Vein, 2 = Quarry). */
    public static final Supplier<DataComponentType<Integer>> TOOL_MODE = COMPONENTS.register("tool_mode",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** 2.6: chips of this piece switched off in the Chip panel (ids). */
    public static final Supplier<DataComponentType<List<String>>> CHIPS_DISABLED = COMPONENTS.register("chips_disabled",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());
    /** 2.6: Quarry size picked in the Chip panel (1 = 3x3, 2 = 5x5, 3 = 7x7), never above the chip's level. */
    public static final Supplier<DataComponentType<Integer>> QUARRY_SIZE = COMPONENTS.register("quarry_size",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** 2.5: Void Chip tool: items it deletes instead of keeping (item ids, up to 9). */
    public static final Supplier<DataComponentType<List<String>>> VOID_FILTER = COMPONENTS.register("void_filter",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());
    /** 2.5: Maledictus Chip tool: Silk Touch switched on. */
    public static final Supplier<DataComponentType<Boolean>> SILK_MODE = COMPONENTS.register("silk_mode",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** 2.5: Harbinger Chip tool: Overclock (+100 % mining) and the Overheated pause after it. */
    public static final DeferredRegister<net.minecraft.world.effect.MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MODID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.effect.MobEffect, BossChips.Fx> OVERCLOCK =
            EFFECTS.register("overclock", () -> new BossChips.Fx(net.minecraft.world.effect.MobEffectCategory.BENEFICIAL, 0xFF8A2A));
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.effect.MobEffect, BossChips.Fx> OVERHEATED =
            EFFECTS.register("overheated", () -> new BossChips.Fx(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xC8352A));

    /** 2.8 Relic chips (only from Seismic Drill crates): on a chip item, and on gear the list of chips that went in as Relics (+1 level, up to V). */
    /** 2.9.2: armor lined with lead at the Research Station (25% radiation resistance). */
    /** 3.2: what a Spout Flask holds. */
    public static final java.util.function.Supplier<DataComponentType<net.neoforged.neoforge.fluids.SimpleFluidContent>> FLASK_FLUID = COMPONENTS.register("flask_fluid",
            () -> DataComponentType.<net.neoforged.neoforge.fluids.SimpleFluidContent>builder().persistent(net.neoforged.neoforge.fluids.SimpleFluidContent.CODEC)
                    .networkSynchronized(net.neoforged.neoforge.fluids.SimpleFluidContent.STREAM_CODEC).build());
    public static final Supplier<DataComponentType<Boolean>> LEAD_LINED = COMPONENTS.register("lead_lined",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final Supplier<DataComponentType<Boolean>> RELIC = COMPONENTS.register("relic",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());
    public static final Supplier<DataComponentType<List<String>>> RELIC_CHIPS = COMPONENTS.register("relic_chips",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());

    /** Cataclysm armor upgraded with Voidsteel at a Smithing Table. */
    public static final Supplier<DataComponentType<Boolean>> VOIDFORGED = COMPONENTS.register("voidforged",
            () -> DataComponentType.<Boolean>builder().persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL).build());

    /** 2.7 Tool Mastery: XP mined in the Overworld and the Nether (counts up to level 5), XP mined off-world (levels 6 to 10). */
    public static final Supplier<DataComponentType<Integer>> MASTERY_HOME = COMPONENTS.register("mastery_home",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final Supplier<DataComponentType<Integer>> MASTERY_FAR = COMPONENTS.register("mastery_far",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** 2.7.2: Mastery Shards (XP mined after level 5) for the endless Overflow tree. */
    public static final Supplier<DataComponentType<Integer>> MASTERY_SHARDS = COMPONENTS.register("mastery_shards",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** 2.8 Weapon / Armor Mastery: drill XP from the Wilds (levels 1-3), from planets (level 4+), and "#awake" / "#trial:z:s:sp". */
    public static final Supplier<DataComponentType<Integer>> COMBAT_HOME = COMPONENTS.register("combat_home",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final Supplier<DataComponentType<Integer>> COMBAT_FAR = COMPONENTS.register("combat_far",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    /** 3.3: XP from won Sky arenas (levels 5-10). */
    public static final Supplier<DataComponentType<Integer>> COMBAT_SKY = COMPONENTS.register("combat_sky",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    public static final Supplier<DataComponentType<List<String>>> COMBAT = COMPONENTS.register("combat",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());
    /** 2.7: bought perks ("efficient:2") and settings ("!heat_off", "!quarry_all", "@focus:terra"). */
    public static final Supplier<DataComponentType<List<String>>> MASTERY = COMPONENTS.register("mastery",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());
    /** 2.7: the Excavator ability's clone that tunnels for 10 s. */
    /** 2.8 Phase 3: the thrown Voidsteel Battle Axe. */
    public static final Supplier<net.minecraft.world.entity.EntityType<ThrownAxe>> THROWN_AXE = ENTITY_TYPES.register("thrown_axe",
            () -> net.minecraft.world.entity.EntityType.Builder.<ThrownAxe>of(ThrownAxe::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.6f, 0.6f).clientTrackingRange(6).updateInterval(1).build("thrown_axe"));
    public static final Supplier<net.minecraft.world.entity.EntityType<MiningClone>> MINING_CLONE = ENTITY_TYPES.register("mining_clone",
            () -> net.minecraft.world.entity.EntityType.Builder.<MiningClone>of(MiningClone::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.6f, 1.8f).fireImmune().noSummon().clientTrackingRange(8).updateInterval(2).build("mining_clone"));

    static {
        Materials.init();
        Armors.init();
        Tools.init();
        Ranged.init();
        Seismic.init();
        WallWorks.init();
        WallBreach.init();
        Foundry.init();   // 3.6
        Bay.init();   // 3.7
        GrandCog.init();   // 3.8
        if (Seismic.CREATE) CreateMachines.init();
    }

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ctccore"))
            .icon(() -> new ItemStack(STATION_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(STATION_ITEM.get());
                out.accept(CASING_ITEM.get());
                out.accept(RESEARCH_GLASS_ITEM.get());
                out.accept(CREEPER_TOTEM_ITEM.get());
                out.accept(BLANK_CHIP.get());
                out.accept(ELECTRIC_HOPPER_ITEM.get());
                out.accept(POWER_CHIP.get());
                out.accept(FLOODLIGHT_ITEM.get());
                out.accept(CHIP_SCRAP.get());
                out.accept(BRASS_AMP.get());
                out.accept(TITANIUM_AMP.get());
                out.accept(VOIDSTEEL_AMP.get());
                for (ChipType type : ChipType.values()) out.accept(CHIP_ITEMS.get(type).get());
                for (var item : Materials.ALL) out.accept(item.get());
                for (var item : Armors.ALL) out.accept(item.get());
                for (var item : Tools.ALL) out.accept(item.get());
            }).build());

    public CtcCore(IEventBus modBus) {
        net.neoforged.fml.ModLoadingContext.get().getActiveContainer().registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, CogConfig.SPEC, "ctccore-grandcog.toml");   // 3.8
        ServerExit.watch();
        BLOCKS.register(modBus);
        GeoMobs.init(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        EFFECTS.register(modBus);
        StatBoard.register(modBus);
        COMPONENTS.register(modBus);
        TABS.register(modBus);
        SERIALIZERS.register(modBus);
        FoundryRecipes.TYPES.register(modBus);
        ENTITY_TYPES.register(modBus);
        NoTemplateLoot.SERIALIZERS.register(modBus);
        DashFx.init();
        Vfx.TYPES.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(VOID_HERALD.get(), VoidHerald.attributes().build()));
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) ->
                e.put(MINING_CLONE.get(), net.minecraft.world.entity.LivingEntity.createLivingAttributes().build()));
        Armors.MATERIALS.register(modBus);
        OreLock.ATTACHMENTS.register(modBus);
        WildsScar.FEATURES.register(modBus);
        dev.stentik.ctccore.sky.SkyWorld.init(modBus);   // 3.0 Sky dimension
        dev.stentik.ctccore.sky.SkyItems.init();
        PlanetRelics.init();   // 3.4
        if (System.getenv("CTC_CI_SHIP") != null) dev.stentik.ctccore.sky.ShipSelfTest.start();
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() -> { if (Seismic.CREATE) { CreateMachines.stress(); GateWinch.stress(); TunnelBore.stress(); FoundryDrive.stress(); SchematicNbt.register(); } }));
        modBus.addListener(CtcCore::registerPayloads);
        modBus.addListener(CtcCore::registerCapabilities);
        if (net.neoforged.fml.ModList.get().isLoaded("bluemap") && net.neoforged.fml.loading.FMLEnvironment.dist.isDedicatedServer())
            { BlueMapChains.hook(); BlueMapPlaces.hook(); }   // chains, bases and the Wall on the web map
        modBus.addListener((net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent e) ->
                e.modify(net.minecraft.world.level.block.entity.BlockEntityType.HOPPER, ELECTRIC_HOPPER.get()));
        modBus.addListener(CtcCore::unbreakableVoidsteel);
        if (System.getenv("CTC_CI_BOOT") != null && System.getenv("CTC_CI_SHIP") == null) {
            // CI only: the server came up with the mod, recipes and mixins loaded -> say so and shut down
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) -> {
                try {
                    Class.forName("net.minecraft.world.inventory.AnvilMenu");
                    Class.forName("net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity");   // FurnaceMixin applies here
                    var recipes = e.getServer().getRecipeManager();
                    long ours = recipes.getRecipes().stream().filter(r -> r.id().getNamespace().equals(MODID)).count();
                    // repairs: an item with another mod's tier takes its own metal too, in the anvil and by a click
                    for (var gear : java.util.List.of(net.minecraft.world.item.Items.IRON_SWORD, Ranged.TITANIUM_BOW.get())) {
                        var stick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
                        String key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gear).toString(), was = Repairs.METAL.get(key);
                        boolean before = gear.isValidRepairItem(gear.getDefaultInstance(), stick);
                        Repairs.METAL.put(key, "minecraft:stick");
                        boolean after = gear.isValidRepairItem(gear.getDefaultInstance(), stick);
                        if (was == null) Repairs.METAL.remove(key); else Repairs.METAL.put(key, was);
                        if (before || !after) throw new IllegalStateException("repair of " + key + ": " + before + " " + after);
                    }
                    if (!net.minecraft.world.item.Items.IRON_SWORD.isValidRepairItem(net.minecraft.world.item.Items.IRON_SWORD.getDefaultInstance(), net.minecraft.world.item.Items.IRON_INGOT.getDefaultInstance())) throw new IllegalStateException("iron no longer repairs iron");
                    if (e.getServer().getLevel(CreativeWorld.DIM) == null) throw new IllegalStateException("creative dimension missing");
                    org.slf4j.LoggerFactory.getLogger(MODID).info("CTC BOOT OK: {} ctccore recipes, creative world loaded", ours);
                } catch (Throwable t) {
                    org.slf4j.LoggerFactory.getLogger(MODID).error("CTC BOOT FAILED", t);
                }
                e.getServer().halt(false);
            });
        }
    }

    /** 2.0: all VoidSteel gear (CtC Core and the KubeJS weapons) never breaks and shows no durability bar. */
    private static void unbreakableVoidsteel(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        for (var item : BuiltInRegistries.ITEM) {
            var key = BuiltInRegistries.ITEM.getKey(item);
            if ((key.getNamespace().equals(MODID) || key.getNamespace().equals("ctc")) && key.getPath().startsWith("voidsteel_")
                    && item.components().has(net.minecraft.core.component.DataComponents.MAX_DAMAGE)) {
                event.modify(item, b -> b.set(net.minecraft.core.component.DataComponents.UNBREAKABLE,
                        new net.minecraft.world.item.component.Unbreakable(false)));
            }
        }
    }

    private static void registerPayloads(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        if (Seismic.CREATE) TunnelBore.payloads(r);
        StatBoard.payloads(r);
        r.playToServer(CogMenu.Act.TYPE, CogMenu.Act.CODEC, CogMenu::handle);
        r.playToClient(CogZone.Dry.TYPE, CogZone.Dry.CODEC, CogZone::handle);
        r.playToServer(DashPayload.TYPE, DashPayload.CODEC, DashPayload::handle);
        r.playToServer(Jetpack.Thrust.TYPE, Jetpack.Thrust.CODEC, Jetpack::handle);
        r.playToServer(ThrownAxe.Recall.TYPE, ThrownAxe.Recall.CODEC, ThrownAxe::handle);
        r.playToClient(WildsAtmosphere.State.TYPE, WildsAtmosphere.State.CODEC, WildsAtmosphere::handle);
        r.playToClient(Sanctums.Trail.TYPE, Sanctums.Trail.CODEC, Sanctums::handle);
        r.playToServer(ItemFinder.Find.TYPE, ItemFinder.Find.CODEC, ItemFinder::handleFind);
        r.playToClient(ItemFinder.Found.TYPE, ItemFinder.Found.CODEC, ItemFinder::handleFound);
        r.playToServer(ChipToolMenu.Open.TYPE, ChipToolMenu.Open.CODEC, ChipToolMenu::handleOpen);
        r.playToServer(ChipPanel.Action.TYPE, ChipPanel.Action.CODEC, ChipPanel::handleAction);
        r.playToClient(ChipPanel.Counter.TYPE, ChipPanel.Counter.CODEC, ChipPanel::handleCounter);
        r.playToClient(Fx.Shot.TYPE, Fx.Shot.CODEC, Fx::handleShot);
        r.playToClient(Omen.Mark.TYPE, Omen.Mark.CODEC, (m, c) -> Omen.handle(m, c));
        r.playToClient(Omen.Play.TYPE, Omen.Play.CODEC, (m, c) -> Omen.handle(m, c));
        r.playToClient(PlayerMoves.Go.TYPE, PlayerMoves.Go.CODEC, PlayerMoves::handle);
        r.playToClient(DrillInfo.TYPE, DrillInfo.CODEC, DrillInfo::handle);
        r.playToClient(Fx.Hud.TYPE, Fx.Hud.CODEC, Fx::handleHud);
        r.playToClient(ChipPanel.OreScan.TYPE, ChipPanel.OreScan.CODEC, ChipPanel::handleOreScan);
        r.playToServer(Mastery.Ability.TYPE, Mastery.Ability.CODEC, Mastery::handleAbility);
        r.playToClient(PowerLook.Look.TYPE, PowerLook.Look.CODEC, PowerLook::handle);
        r.playToClient(Guide.Lines.TYPE, Guide.Lines.CODEC, Guide::handle);
        r.playToClient(FurnaceInfo.Data.TYPE, FurnaceInfo.Data.CODEC, FurnaceInfo::handle);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, STATION_BE.get(), (be, side) -> be.formed ? be.energy : null);
        Energy.registerItems(event);
        SpoutFlask.capabilities(event);
        Foundry.capabilities(event);
        if (Seismic.CREATE) DeepDrill.capabilities(event);
        if (Seismic.CREATE) event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CreateMachines.BORE_BE.get(), (be, side) -> be.stock);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, FLOODLIGHT_BE.get(), (be, side) -> be.energy);
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> be == null ? null : ElectricHopper.storage(be), ELECTRIC_HOPPER.get());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> PoweredFurnace.level(be) > 0 ? ElectricHopper.storage(be) : null,
                net.minecraft.world.level.block.Blocks.FURNACE, net.minecraft.world.level.block.Blocks.SMOKER, net.minecraft.world.level.block.Blocks.BLAST_FURNACE);
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) ->
                be instanceof net.minecraft.world.level.block.entity.HopperBlockEntity h ? new net.neoforged.neoforge.items.wrapper.InvWrapper(h) : null, ELECTRIC_HOPPER.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STATION_BE.get(), (be, side) -> be.formed ? be.automation : null);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Seismic.CHAMBER_BE.get(), (be, side) -> be.handler);
        // every block of the station is a port
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> Machines.at(level, pos) instanceof ResearchStationBlockEntity core ? core.energy : null, CASING.get(), RESEARCH_GLASS.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> Machines.at(level, pos) instanceof ResearchStationBlockEntity core ? core.automation : null, CASING.get(), RESEARCH_GLASS.get());
        Bay.capabilities(event);
        GrandCog.capabilities(event);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
