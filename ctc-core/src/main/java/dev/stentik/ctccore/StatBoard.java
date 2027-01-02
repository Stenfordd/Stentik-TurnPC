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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.8: the friendly contest under the player list (TAB): who dug how much stone, deepslate, netherrack and dirt, and one thing
 * each player is best at. All of it comes from the statistics Minecraft keeps anyway, so it knows the past and the players who are away.
 */
public final class StatBoard {
    /** The client holds TAB and asks for fresh numbers. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(CtcCore.id("stat_board_ask2"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** dug: stone, deepslate, netherrack, dirt, and the metres travelled in any way. best: a {@link Best} or -1, its value and the place the player holds in it. played: minutes. */
    public record Row(UUID id, String name, boolean online, int[] dug, int played, int best, long value, int place) {
        int total() {
            return dug[0] + dug[1] + dug[2] + dug[3];
        }
    }

    public record Board(List<Row> rows) implements CustomPacketPayload {
        public static final Type<Board> TYPE = new Type<>(CtcCore.id("stat_board2"));
        private static final StreamCodec<FriendlyByteBuf, Row> ROW = StreamCodec.of((b, r) -> {
            b.writeUUID(r.id);
            b.writeUtf(r.name, 40);
            b.writeBoolean(r.online);
            b.writeVarIntArray(r.dug);
            b.writeVarInt(r.played);
            b.writeVarInt(r.best + 1);
            b.writeVarLong(r.value);
            b.writeVarInt(r.place);
        }, b -> new Row(b.readUUID(), b.readUtf(40), b.readBoolean(), b.readVarIntArray(5), b.readVarInt(), b.readVarInt() - 1, b.readVarLong(), b.readVarInt()));
        public static final StreamCodec<FriendlyByteBuf, Board> CODEC = ROW.apply(ByteBufCodecs.list(64)).map(Board::new, Board::rows);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** What a player can be best at: the title, what is counted, how it is written and from how much it counts. */
    public enum Best {
        STONE("Stone Crusher", "stone", 300), DEEPSLATE("Deep Digger", "deepslate", 300), NETHERRACK("Nether Miner", "netherrack", 300), DIRT("Dirt Mover", "dirt", 300),
        ORES("Ore Hunter", "ores", 50), LOGS("Lumberjack", "logs", 100), SAND("Sand Shoveler", "sand and gravel", 100), CROPS("Farmer", "crops", 100),
        PLACED("Builder", "blocks placed", 300), CRAFTED("Crafter", "items crafted", 300), KILLS("Monster Slayer", "kills", 50), DEATHS("Best at Dying", "deaths", 5),
        WALKED("Runner", "km", 500_000), FLOWN("Pilot", "km", 300_000), SWUM("Swimmer", "km", 50_000), JUMPS("Bunny", "jumps", 1000), FISH("Fisher", "fish", 10), BRED("Breeder", "animals bred", 10),
        TRADES("Trader", "trades", 20), SLEPT("Sleepyhead", "nights slept", 5), HURT("Human Shield", "hearts lost", 2000), CHESTS("Chest Checker", "chests opened", 100), FOOD("Big Eater", "meals", 50),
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
                case WALKED, FLOWN, SWUM -> v / 100_000.0;
                case SNEAKED, TIME -> v / 72_000.0;
                case HURT -> v / 20.0;
                default -> v;
            };
            return String.format(java.util.Locale.US, d < 10 && d != Math.rint(d) ? "%,.1f" : "%,.0f", d) + " " + unit;
        }
    }

    private record Away(long changed, long[] best, int[] dug) {
    }

    private static final Map<UUID, Away> AWAY = new HashMap<>();
    private static Board last = new Board(List.of());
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

    private record Who(UUID id, String name, boolean online, int[] dug, long[] best) {
    }

    private static Board make(MinecraftServer s) {
        List<Who> who = new ArrayList<>();
        Set<UUID> here = new HashSet<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            int[] dug = new int[5];
            here.add(p.getUUID());
            who.add(new Who(p.getUUID(), p.getGameProfile().getName(), true, dug, read(p.getStats(), dug)));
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
                int[] dug = new int[5];
                a = new Away(f.lastModified(), read(new ServerStatsCounter(s, f), dug), dug);
                AWAY.put(id, a);
            }
            if (a.best[Best.TIME.ordinal()] >= 20 * 60 * 10) who.add(new Who(id, profile.getName(), false, a.dug, a.best));
        }
        return new Board(rank(who));
    }

    /** One title for each player, none twice: whoever is the furthest ahead of the others in something picks first. */
    private static List<Row> rank(List<Who> who) {
        record Lead(int who, Best b, double by) {
        }
        List<Lead> leads = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) for (Best b : Best.values()) {
            long v = who.get(i).best[b.ordinal()], other = 0;
            if (v < b.min) continue;
            for (int k = 0; k < who.size(); k++) if (k != i) other = Math.max(other, who.get(k).best[b.ordinal()]);
            leads.add(new Lead(i, b, (v + b.min) / (double) (other + b.min)));
        }
        leads.sort(Comparator.comparingDouble(Lead::by).reversed());
        Best[] got = new Best[who.size()];
        Set<Best> taken = new HashSet<>();
        for (Lead l : leads) if (got[l.who] == null && taken.add(l.b)) got[l.who] = l.b;
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < who.size(); i++) {
            Who w = who.get(i);
            long v = got[i] == null ? 0 : w.best[got[i].ordinal()];
            int place = 1;
            if (got[i] != null) for (Who o : who) if (o.best[got[i].ordinal()] > v) place++;
            rows.add(new Row(w.id, w.name, w.online, w.dug, (int) (w.best[Best.TIME.ordinal()] / 1200), got[i] == null ? -1 : got[i].ordinal(), v, place));
        }
        rows.sort(Comparator.comparingInt(Row::total).reversed());
        return rows.size() > 16 ? new ArrayList<>(rows.subList(0, 16)) : rows;
    }

    private static long[] read(StatsCounter c, int[] dug) {
        long[] n = new long[Best.values().length];
        long far = 0;
        for (var e : ((StatsAccessor) c).ctc$stats().object2IntEntrySet()) {
            Stat<?> s = e.getKey();
            int v = e.getIntValue();
            if (v <= 0) continue;
            if (s.getType() == Stats.BLOCK_MINED && s.getValue() instanceof Block b) {
                var st = b.defaultBlockState();
                Best k = b == Blocks.STONE ? Best.STONE : b == Blocks.DEEPSLATE ? Best.DEEPSLATE : b == Blocks.NETHERRACK ? Best.NETHERRACK
                        : b == Blocks.DIRT || b == Blocks.GRASS_BLOCK ? Best.DIRT : st.is(Tags.Blocks.ORES) ? Best.ORES : st.is(BlockTags.LOGS) ? Best.LOGS
                        : st.is(BlockTags.SAND) || st.is(Tags.Blocks.GRAVELS) ? Best.SAND : b instanceof CropBlock || b == Blocks.NETHER_WART || b == Blocks.MELON || b == Blocks.PUMPKIN || b == Blocks.SUGAR_CANE ? Best.CROPS : null;
                if (k != null) n[k.ordinal()] += v;
            } else if (s.getType() == Stats.ITEM_USED && s.getValue() instanceof Item i) {
                if (i instanceof BlockItem) n[Best.PLACED.ordinal()] += v;
                else if (i.components().has(net.minecraft.core.component.DataComponents.FOOD)) n[Best.FOOD.ordinal()] += v;
            } else if (s.getType() == Stats.ITEM_CRAFTED) n[Best.CRAFTED.ordinal()] += v;
            else if (s.getType() == Stats.CUSTOM && s.getValue() instanceof ResourceLocation r) {
                Best k = custom(r);
                if (k != null) n[k.ordinal()] += v;
                if (r.getPath().endsWith("_one_cm") && !r.getPath().equals("fall_one_cm")) far += v;
            }
        }
        dug[4] = (int) Math.min(Integer.MAX_VALUE, far / 100);
        for (int i = 0; i < 4; i++) dug[i] = (int) Math.min(Integer.MAX_VALUE, n[i]);
        return n;
    }

    private static Best custom(ResourceLocation r) {
        if (!r.getNamespace().equals("minecraft")) return null;
        return switch (r.getPath()) {
            case "walk_one_cm", "sprint_one_cm" -> Best.WALKED;
            case "aviate_one_cm", "fly_one_cm" -> Best.FLOWN;
            case "swim_one_cm", "walk_under_water_one_cm", "walk_on_water_one_cm" -> Best.SWUM;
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
}
