package dev.stentik.ctccore;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import dev.stentik.ctccore.mixin.StatsAccessor;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 3.8: the friendly contest under the player list (TAB): who dug how much of each layer of the world ({@link Layers}), and two things
 * each player is best at. All of it comes from the statistics Minecraft keeps anyway, so it knows the past and the players who are away.
 */
public final class StatBoard {
    /** The client holds TAB and asks for fresh numbers. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(CtcCore.id("stat_board_ask3"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One of the titles of a player: a {@link Best}, its value and the place the player holds in it. */
    public record Title(int best, long value, int place) {
    }

    /** dug: one number for each of {@link Layers}. far: the metres travelled in any way. played: minutes. alive: minutes of play since the last death, only for the one who has lived the longest, 0 for the others. */
    public record Row(UUID id, String name, boolean online, int[] dug, int far, int played, int alive, List<Title> titles) {
        int total() {
            int n = 0;
            for (int d : dug) n += d;
            return n;
        }
    }

    /** beyond: somebody has been on another planet, so the last column is no secret any more. */
    public record Board(boolean beyond, List<Row> rows) implements CustomPacketPayload {
        public static final Type<Board> TYPE = new Type<>(CtcCore.id("stat_board3"));
        private static final StreamCodec<FriendlyByteBuf, Row> ROW = StreamCodec.of((b, r) -> {
            b.writeUUID(r.id);
            b.writeUtf(r.name, 40);
            b.writeBoolean(r.online);
            b.writeVarIntArray(r.dug);
            b.writeVarInt(r.far);
            b.writeVarInt(r.played);
            b.writeVarInt(r.alive);
            b.writeVarInt(r.titles.size());
            for (Title t : r.titles) b.writeVarInt(t.best).writeVarLong(t.value).writeVarInt(t.place);
        }, b -> new Row(b.readUUID(), b.readUtf(40), b.readBoolean(), b.readVarIntArray(Layers.COUNT), b.readVarInt(), b.readVarInt(), b.readVarInt(), titles(b)));
        public static final StreamCodec<FriendlyByteBuf, Board> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Board::beyond, ROW.apply(ByteBufCodecs.list(64)), Board::rows, Board::new);

        private static List<Title> titles(FriendlyByteBuf b) {
            List<Title> l = new ArrayList<>();
            for (int i = Math.min(b.readVarInt(), TITLES); i > 0; i--) l.add(new Title(b.readVarInt(), b.readVarLong(), b.readVarInt()));
            return l;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What a player can be best at: the title, what is counted, how it is written and from how much it counts. */
    public enum Best {
        // the first five are the layers, in their order
        SURFACE("Surface Scraper", "blocks", 300), STONE("Stone Crusher", "blocks", 300), DEEPSLATE("Deep Digger", "blocks", 300), NETHER("Hell Digger", "blocks", 300), BEYOND("Astronaut", "blocks", 100),
        ORES("Ore Hunter", "ores", 50), DIAMOND("Diamond Hands", "diamond ores", 30), SCRAP("Scrap Hunter", "Ancient Debris", 4), IRON("Iron Man", "iron ores", 100),
        LOGS("Lumberjack", "logs", 100), SAND("Sand Shoveler", "sand and gravel", 100), CROPS("Farmer", "crops", 100), GARDEN("Gardener", "bone meal", 100), BOOKS("Book Hunter", "lecterns placed", 10),
        PLACED("Builder", "blocks placed", 300), MACHINES("Machinist", "Create parts", 200), TRACKS("Railroader", "tracks", 30), GLASS("Glazier", "glass placed", 60), TORCHES("Torchbearer", "torches", 100),
        WRENCH("Wrench Wielder", "wrench turns", 100), HELM("Captain", "times at the helm", 50), CRAFTED("Crafter", "items crafted", 300),
        KILLS("Monster Slayer", "kills", 50), BOSSES("Boss Slayer", "bosses", 1), ELITES("Elite Hunter", "elites", 5), ENDERMEN("Ender Hunter", "Endermen", 15), SKELETONS("Bone Collector", "skeletons", 30),
        DEATHS("Best at Dying", "deaths", 5), CREEPERS("Creeper Hugger", "hugs", 3), ZOMBIES("Zombie Snack", "times eaten", 3), ARROWS("Skeleton Target", "times shot dead", 3), BROKEN("Tool Breaker", "tools broken", 10), FALLEN("Gravity Tester", "m fallen", 200_000),
        WALKED("Runner", "km", 500_000), FLOWN("Pilot", "km", 300_000), SWUM("Swimmer", "km", 50_000), SAILED("Sailor", "km by boat", 200_000), CARTS("Cart Rider", "km by minecart", 50_000), JUMPS("Bunny", "jumps", 1000),
        FISH("Fisher", "fish", 10), BRED("Breeder", "animals bred", 10), TRADES("Trader", "trades", 20), SLEPT("Sleepyhead", "nights slept", 5), HURT("Human Shield", "hearts lost", 2000),
        CHESTS("Chest Checker", "chests opened", 100), LOOT("Loot Goblin", "chests looted", 10), DROPPED("Butterfingers", "items dropped", 3000), FOOD("Big Eater", "meals", 50),
        SNEAKED("Sneaky", "h sneaking", 36_000), TIME("Always Online", "h played", 72_000);

        public final String title, unit;
        final int min;

        Best(String title, String unit, int min) {
            this.title = title;
            this.unit = unit;
            this.min = min;
        }

        /** "12,345 logs", "82 km", "14 h played" */
        public String write(long v) {
            double d = switch (this) {
                case WALKED, FLOWN, SWUM, SAILED, CARTS -> v / 100_000.0;
                case FALLEN -> v / 100.0;
                case SNEAKED, TIME -> v / 72_000.0;
                case HURT -> v / 20.0;
                default -> v;
            };
            return String.format(java.util.Locale.US, d < 10 && d != Math.rint(d) ? "%,.1f" : "%,.0f", d) + " " + unit;
        }
    }

    public static final int TITLES = 2;
    /** Statistics the game does not keep by itself. */
    private static final DeferredRegister<ResourceLocation> OWN = DeferredRegister.create(Registries.CUSTOM_STAT, CtcCore.MODID);
    public static final DeferredHolder<ResourceLocation, ResourceLocation> ELITES_KILLED = OWN.register("elites_killed", () -> CtcCore.id("elites_killed"));
    private static final Set<String> PLANETS = Set.of("moon", "mars", "venus", "mercury");

    private record Away(long changed, long[] best) {
    }

    /** Remembers that somebody has landed on another planet. */
    static final class Been extends SavedData {
        boolean there;

        static Been of(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Been::new, (t, r) -> {
                Been b = new Been();
                b.there = t.getBoolean("there");
                return b;
            }, null), "ctc_planets_been");
        }

        void now() {
            if (there) return;
            there = true;
            setDirty();
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
            t.putBoolean("there", there);
            return t;
        }
    }

    static boolean planet(ResourceLocation dim) {
        return dim.getNamespace().equals("northstar") && PLANETS.contains(dim.getPath());
    }

    static void register(IEventBus mod) {
        OWN.register(mod);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && planet(e.getTo().location())) {
                Been.of(p.server).now();
                made = 0;
            }
        });
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent e) -> {
            if (e.getSource().getEntity() instanceof ServerPlayer p && Elites.is(e.getEntity())) p.awardStat(ELITES_KILLED.get());
        });
    }

    private static final Map<UUID, Away> AWAY = new HashMap<>();
    private static Board last = new Board(false, List.of());
    private static MinecraftServer of;
    private static long made;

    private StatBoard() {
    }

    static void payloads(net.neoforged.neoforge.network.registration.PayloadRegistrar r) {
        var o = r.optional();   // a launcher that is one version behind still gets in
        o.playToServer(Ask.TYPE, Ask.CODEC, StatBoard::asked);
        o.playToClient(Board.TYPE, Board.CODEC, (b, c) -> c.enqueueWork(() -> dev.stentik.ctccore.client.TabBoard.show(b)));
    }

    private static void asked(Ask a, IPayloadContext c) {
        c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer p && p.connection.hasChannel(Board.TYPE)) PacketDistributor.sendToPlayer(p, board(p.server));
        });
    }

    /** At most every three seconds for everybody together. */
    public static Board board(MinecraftServer s) {
        long now = System.currentTimeMillis();
        if (of != s) {
            AWAY.clear();
            of = s;
        } else if (now - made < 3000) return last;
        made = now;
        try {
            last = make(s);
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("ctccore/stats").warn("The board could not be made", e);
        }
        return last;
    }

    private record Who(UUID id, String name, boolean online, long[] best) {
    }

    private static Board make(MinecraftServer s) {
        List<Who> who = new ArrayList<>();
        Been been = Been.of(s);
        Set<UUID> here = new HashSet<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            here.add(p.getUUID());
            if (planet(p.level().dimension().location())) been.now();
            who.add(new Who(p.getUUID(), p.getGameProfile().getName(), true, read(p.getStats(), been)));
        }
        File[] files = s.getWorldPath(LevelResource.PLAYER_STATS_DIR).toFile().listFiles((d, n) -> n.endsWith(".json") && n.length() == 41);
        if (files != null) for (File f : files) {
            UUID id;
            try {
                id = UUID.fromString(f.getName().substring(0, 36));
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (here.contains(id)) continue;
            var profile = s.getProfileCache() == null ? null : s.getProfileCache().get(id).orElse(null);
            if (profile == null) continue;
            Away a = AWAY.get(id);
            if (a == null || a.changed != f.lastModified()) {
                a = new Away(f.lastModified(), read(new ServerStatsCounter(s, f), been));
                AWAY.put(id, a);
            }
            if (a.best[Best.TIME.ordinal()] >= 20 * 60 * 10) who.add(new Who(id, profile.getName(), false, a.best));
        }
        return new Board(been.there, rank(who, been.there));
    }

    /** Two titles for each player, none twice: whoever is the furthest ahead of the others in something picks first, and everybody has one before anybody gets the second. */
    static List<Row> rank(List<Who> who, boolean beyond) {
        record Lead(int who, Best b, double by) {
        }
        List<Lead> leads = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) for (Best b : Best.values()) {
            long v = who.get(i).best[b.ordinal()], other = 0;
            if (v < b.min || b == Best.BEYOND && !beyond) continue;
            for (int k = 0; k < who.size(); k++) if (k != i) other = Math.max(other, who.get(k).best[b.ordinal()]);
            leads.add(new Lead(i, b, (v + b.min) / (double) (other + b.min)));
        }
        leads.sort(Comparator.comparingDouble(Lead::by).reversed());
        List<List<Title>> got = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) got.add(new ArrayList<>());
        Set<Best> taken = new HashSet<>();
        for (int round = 0; round < TITLES; round++) for (Lead l : leads) {
            if (got.get(l.who).size() != round || !taken.add(l.b)) continue;
            long v = who.get(l.who).best[l.b.ordinal()];
            int place = 1;
            for (Who o : who) if (o.best[l.b.ordinal()] > v) place++;
            got.get(l.who).add(new Title(l.b.ordinal(), v, place));
        }
        int old = -1;   // who has lived the longest: an hour at least, so nobody gets it for having just died
        for (int i = 0; i < who.size(); i++) if (who.get(i).best[ALIVE] >= 72_000 && (old < 0 || who.get(i).best[ALIVE] > who.get(old).best[ALIVE])) old = i;
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) {
            Who w = who.get(i);
            int[] dug = new int[Layers.COUNT];
            for (int k = 0; k < dug.length; k++) dug[k] = k == Layers.BEYOND && !beyond ? 0 : (int) Math.min(Integer.MAX_VALUE / 8, w.best[k]);
            rows.add(new Row(w.id, w.name, w.online, dug, (int) Math.min(Integer.MAX_VALUE, w.best[FAR] / 100), (int) (w.best[Best.TIME.ordinal()] / 1200), i == old ? (int) (w.best[ALIVE] / 1200) : 0, got.get(i)));
        }
        rows.sort(Comparator.comparingInt(Row::total).reversed());
        return rows.size() > 16 ? new ArrayList<>(rows.subList(0, 16)) : rows;
    }

    /** The places after the titles: the way travelled in centimetres, and the ticks since the last death. */
    private static final int FAR = Best.values().length, ALIVE = FAR + 1;

    private static long[] read(StatsCounter c, Been been) {
        long[] n = new long[ALIVE + 1];
        for (var e : ((StatsAccessor) c).ctc$stats().object2IntEntrySet()) {
            Stat<?> s = e.getKey();
            int v = e.getIntValue();
            if (v > 0) add(n, s, v, been);
        }
        return n;
    }

    private static void add(long[] n, Stat<?> s, int v, Been been) {
        var type = s.getType();
        if (type == Stats.BLOCK_MINED && s.getValue() instanceof Block b) {
            int layer = Layers.of(b);
            if (layer >= 0) n[layer] += v;
            if (layer == Layers.BEYOND && !been.there && !b.builtInRegistryHolder().key().location().getNamespace().equals("minecraft")) been.now();
            var st = b.defaultBlockState();
            if (st.is(Tags.Blocks.ORES)) {
                n[Best.ORES.ordinal()] += v;
                if (st.is(BlockTags.DIAMOND_ORES)) n[Best.DIAMOND.ordinal()] += v;
                else if (b == Blocks.ANCIENT_DEBRIS) n[Best.SCRAP.ordinal()] += v;
                else if (st.is(BlockTags.IRON_ORES)) n[Best.IRON.ordinal()] += v;
            } else if (layer >= 0 && st.is(BlockTags.LOGS)) n[Best.LOGS.ordinal()] += v;
            else if (st.is(BlockTags.SAND) || st.is(Tags.Blocks.GRAVELS)) n[Best.SAND.ordinal()] += v;
            else if (b instanceof CropBlock || b == Blocks.NETHER_WART || b == Blocks.MELON || b == Blocks.PUMPKIN || b == Blocks.SUGAR_CANE) n[Best.CROPS.ordinal()] += v;
        } else if (type == Stats.ITEM_USED && s.getValue() instanceof Item i) {
            var id = i.builtInRegistryHolder().key().location();
            String name = id.getPath();
            if (i == Items.BONE_MEAL) n[Best.GARDEN.ordinal()] += v;
            else if (i == Items.LECTERN) n[Best.BOOKS.ordinal()] += v;   // put down and broken again until the librarian sells the right book
            if (i instanceof BlockItem) {
                n[Best.PLACED.ordinal()] += v;
                if (name.contains("track") && !name.contains("station") && !name.contains("signal") && !name.contains("observer")) n[Best.TRACKS.ordinal()] += v;
                else if (MACHINES.contains(id.getNamespace()) && !Layers.decoration(name) && Layers.of(((BlockItem) i).getBlock()) < 0) n[Best.MACHINES.ordinal()] += v;
                else if (name.contains("glass")) n[Best.GLASS.ordinal()] += v;
                else if (name.endsWith("torch")) n[Best.TORCHES.ordinal()] += v;
            } else if (name.equals("wrench")) n[Best.WRENCH.ordinal()] += v;
            else if (name.equals("belt_connector")) n[Best.MACHINES.ordinal()] += v;
            else if (i.components().has(net.minecraft.core.component.DataComponents.FOOD)) n[Best.FOOD.ordinal()] += v;
        } else if (type == Stats.ITEM_CRAFTED) n[Best.CRAFTED.ordinal()] += v;
        else if (type == Stats.ITEM_BROKEN) n[Best.BROKEN.ordinal()] += v;
        else if (type == Stats.ITEM_DROPPED) n[Best.DROPPED.ordinal()] += v;
        else if (type == Stats.ENTITY_KILLED && s.getValue() instanceof EntityType<?> t) {
            if (boss(t)) n[Best.BOSSES.ordinal()] += v;
            else if (t == EntityType.ENDERMAN) n[Best.ENDERMEN.ordinal()] += v;
            else if (t.is(EntityTypeTags.SKELETONS)) n[Best.SKELETONS.ordinal()] += v;
        } else if (type == Stats.ENTITY_KILLED_BY && s.getValue() instanceof EntityType<?> t) {
            if (t == EntityType.CREEPER) n[Best.CREEPERS.ordinal()] += v;
            else if (t.is(EntityTypeTags.ZOMBIES)) n[Best.ZOMBIES.ordinal()] += v;
            else if (t.is(EntityTypeTags.SKELETONS)) n[Best.ARROWS.ordinal()] += v;
        } else if (type == Stats.CUSTOM && s.getValue() instanceof ResourceLocation r) {
            Best k = custom(r);
            if (k != null) n[k.ordinal()] += v;
            if (r.equals(Stats.TIME_SINCE_DEATH)) n[ALIVE] = v;
            if (r.getPath().endsWith("_one_cm") && !r.getPath().equals("fall_one_cm")) n[FAR] += v;
        }
    }

    private static final Set<String> MACHINES = Set.of("create", "createaddition", "createdieselgenerators", "create_connected", "createpropulsion", "railways", "bits_n_bobs", "simulated", "aeronautics");

    private static boolean boss(EntityType<?> t) {
        if (t.is(Tags.EntityTypes.BOSSES)) return true;
        if (t.getCategory() == MobCategory.MISC || !DefaultAttributes.hasSupplier(t)) return false;
        @SuppressWarnings("unchecked") var a = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) t);
        return a.hasAttribute(Attributes.MAX_HEALTH) && a.getBaseValue(Attributes.MAX_HEALTH) >= 150;
    }

    private static Best custom(ResourceLocation r) {
        if (!r.getNamespace().equals("minecraft")) return switch (r.getPath()) {
            case "interact_with_steering_wheel" -> Best.HELM;
            case "looted_stat" -> Best.LOOT;
            case "elites_killed" -> Best.ELITES;
            default -> null;
        };
        return switch (r.getPath()) {
            case "walk_one_cm", "sprint_one_cm" -> Best.WALKED;
            case "aviate_one_cm", "fly_one_cm" -> Best.FLOWN;
            case "swim_one_cm", "walk_under_water_one_cm", "walk_on_water_one_cm" -> Best.SWUM;
            case "boat_one_cm" -> Best.SAILED;
            case "minecart_one_cm" -> Best.CARTS;
            case "fall_one_cm" -> Best.FALLEN;
            case "mob_kills" -> Best.KILLS;
            case "deaths" -> Best.DEATHS;
            case "jump" -> Best.JUMPS;
            case "fish_caught" -> Best.FISH;
            case "animals_bred" -> Best.BRED;
            case "traded_with_villager" -> Best.TRADES;
            case "sleep_in_bed" -> Best.SLEPT;
            case "damage_taken" -> Best.HURT;
            case "open_chest", "open_barrel", "open_enderchest" -> Best.CHESTS;
            case "sneak_time" -> Best.SNEAKED;
            case "play_time" -> Best.TIME;
            default -> null;
        };
    }

    /** What belongs where, and that two players share the titles fairly. */
    static String selfTest() {
        Object[][] want = { { "minecraft:grass_block", 0 }, { "minecraft:oak_log", 0 }, { "minecraft:stripped_oak_log", -1 }, { "minecraft:oak_planks", -1 }, { "minecraft:sand", 0 }, { "minecraft:clay", 0 }, { "minecraft:packed_ice", 0 },
                { "minecraft:stone", 1 }, { "minecraft:andesite", 1 }, { "minecraft:polished_andesite", -1 }, { "minecraft:iron_ore", 1 }, { "create:zinc_ore", 1 }, { "create:asurine", 1 }, { "create:cut_asurine", -1 }, { "create:shaft", -1 },
                { "minecraft:deepslate", 2 }, { "minecraft:tuff", 2 }, { "minecraft:deepslate_diamond_ore", 2 }, { "minecraft:deepslate_bricks", -1 }, { "minecraft:netherrack", 3 }, { "minecraft:crimson_stem", 3 }, { "minecraft:nether_quartz_ore", 3 },
                { "minecraft:ancient_debris", 3 }, { "minecraft:basalt", 3 }, { "minecraft:end_stone", 4 }, { "northstar:moon_stone", 4 }, { "northstar:mars_deep_iron_ore", 4 }, { "northstar:moon_stone_bricks", -1 }, { "ctccore:selenite_ore", 4 }, { "ctccore:rubrium_ore", 4 } };
        for (Object[] w : want) {
            var id = ResourceLocation.parse((String) w[0]);
            if (!net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id)) {
                if (id.getNamespace().equals("minecraft") || id.getNamespace().equals(CtcCore.MODID)) return "no block " + id;
                continue;
            }
            int got = Layers.of(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id));
            if (got != (int) w[1]) return id + " is in layer " + got + ", not " + w[1];
        }
        Been been = new Been();
        long[] a = new long[ALIVE + 1], b = new long[ALIVE + 1];
        add(a, Stats.BLOCK_MINED.get(Blocks.STONE), 5000, been);
        add(a, Stats.BLOCK_MINED.get(Blocks.END_STONE), 9000, been);
        add(a, Stats.ENTITY_KILLED.get(EntityType.WARDEN), 2, been);
        add(a, Stats.ENTITY_KILLED.get(EntityType.COW), 2, been);
        add(b, Stats.CUSTOM.get(Stats.BOAT_ONE_CM), 900_000, been);
        add(b, Stats.ENTITY_KILLED_BY.get(EntityType.CREEPER), 7, been);
        add(b, Stats.BLOCK_MINED.get(Blocks.DIAMOND_ORE), 400, been);
        add(a, Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH), 90_000, been);
        add(b, Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH), 100_000, been);
        if (been.there) return "the End counts as a planet";
        if (a[Best.BOSSES.ordinal()] != 2) return "bosses: " + a[Best.BOSSES.ordinal()];
        List<Who> who = List.of(new Who(new UUID(1, 1), "a", true, a), new Who(new UUID(1, 2), "b", true, b));
        for (boolean beyond : new boolean[] { false, true }) {
            List<Row> rows = rank(who, beyond);
            if (rows.get(0).alive != 0 || rows.get(1).alive != 83) return "alive: " + rows;
            b[ALIVE] = 200;   // dies: it goes to the other one
            if (rank(who, beyond).get(0).alive != 75 || rank(who, beyond).get(1).alive != 0) return "alive after a death: " + rank(who, beyond);
            b[ALIVE] = 100_000;
            Set<Integer> seen = new HashSet<>();
            for (Row r : rows) {
                if (r.titles.size() != TITLES) return r.name + " has " + r.titles;
                for (Title t : r.titles) if (!seen.add(t.best)) return "the same title twice: " + t;
            }
            if (seen.contains(Best.BEYOND.ordinal()) != beyond || rows.get(0).dug[Layers.BEYOND] != (beyond ? 9000 : 0)) return "beyond " + beyond + ": " + rows;
            var buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            Board.CODEC.encode(buf, new Board(beyond, rows));
            Board back = Board.CODEC.decode(buf);
            if (back.beyond != beyond || back.rows.get(1).alive != 83 || !back.rows.get(1).titles.equals(rows.get(1).titles) || buf.isReadable()) return "the board changes on its way";
        }
        return planet(ResourceLocation.parse("northstar:moon")) && !planet(ResourceLocation.parse("northstar:moon_orbit")) && !planet(ResourceLocation.parse("minecraft:the_end")) ? null : "planets";
    }
}
