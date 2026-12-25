package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * 3.4: the sealed sites. On the Moon, Mars, Venus and Mercury stands one in every {@link #GRID} x {@link #GRID} cell, placed by the
 * world seed and built when somebody comes near: the Fallen Array, the Buried Foundry, the Acid Works and the Sun Collector.
 * After landing your suit tells you where the nearest one is. The lodestone in the middle (sneak = Overclock) wakes two waves
 * and then its champion ({@link PlanetMobs}); the first win gives the relic of the planet ({@link PlanetRelics}).
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class PlanetSites extends SavedData {
    public static final int GRID = 1400, JITTER = 420, BUILD_AT = 150, SIGNAL = 36_000;
    /** The floor inside the structure, its half width, and how far out the fight goes. */
    static final int FLOOR = 10, HALF = 28, ARENA = 17;
    static final String TAG = "ctc_site_mob";
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    public static final class Site {
        public int gx, gz, x, z, y;   // y = the floor block
        public boolean built;

        public BlockPos centre() {
            return new BlockPos(x, y, z);
        }

        public Vec3 mid() {
            return new Vec3(x + 0.5, y + 1, z + 0.5);
        }
    }

    private final Map<Long, Site> built = new HashMap<>();
    /** How often a cell had to look for another place, because somebody already lives in the first one. */
    private final Map<Long, Integer> moved = new HashMap<>();
    private final Set<UUID> cleared = new HashSet<>(), overclocked = new HashSet<>();
    private long seed;

    private static final Factory<PlanetSites> FACTORY = new Factory<>(PlanetSites::new, PlanetSites::load, null);

    /** moon, mars, venus, mercury; null everywhere else. */
    public static String planet(Level l) {
        String p = Rifts.place(l);
        return p == null || p.equals("wilds") || p.equals("end") ? null : p;
    }

    public static PlanetSites get(ServerLevel l) {
        PlanetSites s = l.getDataStorage().computeIfAbsent(FACTORY, "ctccore_planet_sites");
        s.seed = l.getSeed() ^ l.dimension().location().hashCode() * 0x9E3779B97F4A7C15L;
        return s;
    }

    private static long key(int gx, int gz) {
        return (long) gx << 32 ^ gz & 0xffffffffL;
    }

    public Site at(int gx, int gz) {
        Site b = built.get(key(gx, gz));
        if (b != null) return b;
        RandomSource r = RandomSource.create(seed ^ key(gx, gz) * 0x5DEECE66DL);
        Site s = new Site();
        s.gx = gx;
        s.gz = gz;
        for (int i = moved.getOrDefault(key(gx, gz), 0); i >= 0; i--) {
            double a = r.nextDouble() * Math.PI * 2, d = 200 + r.nextInt(JITTER - 200);   // never right where you land
            s.x = gx * GRID + (int) Math.round(Math.cos(a) * d);
            s.z = gz * GRID + (int) Math.round(Math.sin(a) * d);
        }
        return s;
    }

    public Site nearest(double x, double z) {
        int cx = (int) Math.round(x / GRID), cz = (int) Math.round(z / GRID);
        Site best = null;
        for (int gx = cx - 1; gx <= cx + 1; gx++) for (int gz = cz - 1; gz <= cz + 1; gz++) {
            Site s = at(gx, gz);
            if (best == null || dist(s, x, z) < dist(best, x, z)) best = s;
        }
        return best;
    }

    static double dist(Site s, double x, double z) {
        return Math.hypot(s.x + 0.5 - x, s.z + 0.5 - z);
    }

    public boolean hasCleared(UUID player) {
        return cleared.contains(player);
    }

    private static PlanetSites load(CompoundTag tag, HolderLookup.Provider lookup) {
        PlanetSites s = new PlanetSites();
        for (Tag t : tag.getList("built", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Site x = new Site();
            x.gx = c.getInt("gx");
            x.gz = c.getInt("gz");
            x.x = c.getInt("x");
            x.y = c.getInt("y");
            x.z = c.getInt("z");
            x.built = true;
            s.built.put(key(x.gx, x.gz), x);
        }
        for (Tag t : tag.getList("moved", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            s.moved.put(key(c.getInt("gx"), c.getInt("gz")), c.getInt("n"));
        }
        for (Tag t : tag.getList("cleared", Tag.TAG_STRING)) s.cleared.add(UUID.fromString(t.getAsString()));
        for (Tag t : tag.getList("overclocked", Tag.TAG_STRING)) s.overclocked.add(UUID.fromString(t.getAsString()));
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag l = new ListTag(), a = new ListTag(), b = new ListTag(), m = new ListTag();
        moved.forEach((k, n) -> {
            CompoundTag c = new CompoundTag();
            c.putInt("gx", (int) (k >> 32));
            c.putInt("gz", k.intValue());
            c.putInt("n", n);
            m.add(c);
        });
        tag.put("moved", m);
        for (Site s : built.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("gx", s.gx);
            c.putInt("gz", s.gz);
            c.putInt("x", s.x);
            c.putInt("y", s.y);
            c.putInt("z", s.z);
            l.add(c);
        }
        for (UUID u : cleared) a.add(StringTag.valueOf(u.toString()));
        for (UUID u : overclocked) b.add(StringTag.valueOf(u.toString()));
        tag.put("built", l);
        tag.put("cleared", a);
        tag.put("overclocked", b);
        return tag;
    }

    // ------------------------------------------------------------------ finding and building

    private static final TicketType<ChunkPos> TICKET = TicketType.create("ctccore_planet_site", java.util.Comparator.comparingLong(ChunkPos::toLong), 400);
    private static final String[] WINDS = { "south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east" };

    static String wind(double dx, double dz) {
        return WINDS[(int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45) + 8 & 7];
    }

    /** What Create itself puts into the ground of the planets. */
    private static final Set<String> NATURAL = Set.of("asurine", "crimsite", "limestone", "ochrum", "scorchia", "scoria", "veridium");

    /** A site, built or still to come, less than {@code d} blocks from here. */
    static boolean close(ServerLevel l, double x, double z, double d) {
        return planet(l) != null && dist(get(l).nearest(x, z), x, z) < d;
    }

    /**
     * Why nothing may be built here, or null. Building levels the ground, so it stays away from bases, machines, parked rockets,
     * anomalies, Northstar's own ruins and people. All chunks have to be loaded.
     */
    static String taken(ServerLevel l, Site s, int tries) {
        for (Rifts.Rift r : Rifts.get(l).list) if (Math.hypot(r.x - s.x, r.z - s.z) < 90) return "an anomaly";
        for (ServerPlayer p : l.players()) if (dist(s, p.getX(), p.getZ()) < HALF + 20) return "somebody stands here";
        int out = HALF + 12, lava = 0;
        for (int cx = s.x - out >> 4; cx <= s.x + out >> 4; cx++) for (int cz = s.z - out >> 4; cz <= s.z + out >> 4; cz++) {
            var c = l.getChunk(cx, cz);
            if (c.getInhabitedTime() > 24_000) return "somebody lives here";
            for (BlockPos b : c.getBlockEntitiesPos()) if (dist(s, b.getX() + 0.5, b.getZ() + 0.5) < out && !BuiltInRegistries.BLOCK.getKey(l.getBlockState(b).getBlock()).getPath().endsWith("_plume")) return l.getBlockState(b) + " at " + b.toShortString();
            if (tries < 8) for (int i = 0; i < 256; i += 3) {
                BlockState top = l.getBlockState(new BlockPos(c.getPos().getBlockX(i & 15), c.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, i >> 4), c.getPos().getBlockZ(i >> 4)));
                if (!top.getFluidState().isEmpty() && ++lava > 40) return "a lake";
                String mod = BuiltInRegistries.BLOCK.getKey(top.getBlock()).getNamespace();
                if (mod.equals("create") && NATURAL.contains(BuiltInRegistries.BLOCK.getKey(top.getBlock()).getPath())) continue;
                if (!mod.equals("minecraft") && !mod.equals("northstar") && !mod.equals(CtcCore.MODID)) return "built of " + top;
            }
        }
        return null;
    }

    /** "The Fallen Array, 412 blocks to the north-east (120, -300)". */
    private static void signal(ServerPlayer p, ServerLevel l, String planet, PlanetSites data) {
        Site s = data.nearest(p.getX(), p.getZ());
        p.sendSystemMessage(Component.translatable("ctccore.site.signal", Component.translatable("ctccore.site." + planet).withStyle(ChatFormatting.GOLD),
                (int) dist(s, p.getX(), p.getZ()), wind(s.x - p.getX(), s.z - p.getZ()), s.x, s.z).withStyle(ChatFormatting.AQUA));
        l.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    @SubscribeEvent
    public static void near(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 11) return;
        ServerLevel l = p.serverLevel();
        String planet = planet(l);
        var pd = p.getPersistentData();
        if (planet == null) {
            pd.remove("ctcSiteSignal");
            return;
        }
        PlanetSites data = get(l);
        Site s = data.nearest(p.getX(), p.getZ());
        double d = dist(s, p.getX(), p.getZ());
        long now = l.getGameTime();
        if (!data.hasCleared(p.getUUID()) && d > 60 && (p.onGround() || p.isPassenger()) && now - pd.getLong("ctcSiteSignal") > SIGNAL) {
            pd.putLong("ctcSiteSignal", now);
            signal(p, l, planet, data);
        }
        if (s.built && d < 320 && d > 24 && !data.hasCleared(p.getUUID())) {   // a light over what you have not opened yet
            var light = dust(PlanetMobs.color(PlanetMobs.champion(planet)), 2.5f);
            for (int y = 40; y < 110; y += 3) l.sendParticles(p, light, true, s.x + 0.5, s.y + y, s.z + 0.5, 1, 0.05, 0.5, 0.05, 0);
        }
        if (s.built || d > BUILD_AT) return;
        for (int cx = s.x - HALF - 8 >> 4; cx <= s.x + HALF + 8 >> 4; cx++) for (int cz = s.z - HALF - 8 >> 4; cz <= s.z + HALF + 8 >> 4; cz++)
            if (l.getChunkSource().getChunkNow(cx, cz) == null) {
                l.getChunkSource().addRegionTicket(TICKET, new ChunkPos(s.x >> 4, s.z >> 4), 4, new ChunkPos(s.x >> 4, s.z >> 4));
                return;
            }
        String no = taken(l, s, data.moved.getOrDefault(key(s.gx, s.gz), 0));
        if (no != null) {   // the next place in the same cell, and the suit says where
            LOG.info("the site at {} {} on {} moves: {}", s.x, s.z, planet, no);
            data.moved.merge(key(s.gx, s.gz), 1, Integer::sum);
            data.setDirty();
            if (!data.hasCleared(p.getUUID())) signal(p, l, planet, data);
            return;
        }
        if (build(l, s, planet)) {
            data.built.put(key(s.gx, s.gz), s);
            data.setDirty();
        }
    }

    private static BlockState soil(String planet) {
        BlockState st = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("northstar", planet + "_stone")).defaultBlockState();
        return st.isAir() ? Blocks.STONE.defaultBlockState() : st;
    }

    /** Levels the ground a little, sets the piece into it and fills what hangs in the air. */
    static boolean build(ServerLevel l, Site s, String planet) {
        StructureTemplate t = l.getStructureManager().get(CtcCore.id("planet/" + planet)).orElse(null);
        if (t == null) return false;
        List<Integer> h = new ArrayList<>();
        for (int dx = -24; dx <= 24; dx += 4) for (int dz = -24; dz <= 24; dz += 4) if (dx * dx + dz * dz < 26 * 26) h.add(l.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + dx, s.z + dz) - 1);
        h.sort(null);
        s.y = Math.max(l.getMinBuildHeight() + 16, Math.min(l.getMaxBuildHeight() - 50, h.get(h.size() * 3 / 5)));
        BlockState soil = soil(planet), air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int dx = -HALF - 8; dx <= HALF + 8; dx++) for (int dz = -HALF - 8; dz <= HALF + 8; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > HALF + 8) continue;
            int x = s.x + dx, z = s.z + dz, top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            int cut = s.y + 1 + (d <= 26 ? 0 : (int) ((d - 26) * 1.3));   // a slope around it when it lies in a hill
            for (int y = top; y >= cut; y--) if (!l.getBlockState(p.set(x, y, z)).isAir()) l.setBlock(p, air, flags);
            int fill = s.y - 1 - (d <= 26 ? 0 : (int) ((d - 26) * 1.5));     // and a slope down when it lies over a hole
            for (int y = fill, n = 0; y > l.getMinBuildHeight() && n < 40; y--, n++) {
                BlockState there = l.getBlockState(p.set(x, y, z));
                if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) {
                    if (n > 2) break;
                    continue;
                }
                l.setBlock(p, soil, flags);
            }
        }
        BlockPos at = new BlockPos(s.x - HALF, s.y - FLOOR, s.z - HALF);
        t.placeInWorld(l, at, at, new StructurePlaceSettings(), l.random, Block.UPDATE_CLIENTS);
        for (BlockPos c : BlockPos.betweenClosed(at.offset(0, FLOOR, 0), at.offset(HALF * 2, FLOOR + 3, HALF * 2)))
            if (l.getBlockEntity(c) instanceof RandomizableContainerBlockEntity box)
                box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, CtcCore.id("chests/site_" + planet)), l.random.nextLong());
        s.built = true;
        if (GeoMobs.available()) for (int i = 0; i < 5; i++) {   // somebody lives there
            double a = l.random.nextDouble() * Math.PI * 2;
            guard(l, PlanetMobs.small(planet), new Vec3(s.x + 0.5 + Math.cos(a) * 12, s.y + 1, s.z + 0.5 + Math.sin(a) * 12), 1, 1);
        }
        return true;
    }

    private static CtcGeoMob guard(ServerLevel l, CtcGeoMob.Kind k, Vec3 at, double hp, double dmg) {
        CtcGeoMob m = GeoMobs.create(k, l);
        if (m == null) return null;
        m.moveTo(at.x, at.y, at.z, l.random.nextFloat() * 360, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.STRUCTURE, null);
        m.setPersistenceRequired();
        m.health(k.hp * hp);
        var a = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) a.setBaseValue(k.damage * dmg);
        l.addFreshEntity(m);
        l.sendParticles(ParticleTypes.POOF, at.x, at.y + 1, at.z, 12, 0.4, 0.7, 0.4, 0.02);
        return m;
    }

    // ------------------------------------------------------------------ the floor is not for sale

    static boolean protectedAt(Level level, BlockPos p) {
        if (!(level instanceof ServerLevel l) || planet(l) == null) return false;
        Site s = get(l).nearest(p.getX(), p.getZ());
        return s.built && dist(s, p.getX() + 0.5, p.getZ() + 0.5) <= ARENA + 1 && p.getY() >= s.y - 1 && p.getY() <= s.y + 14;
    }

    @SubscribeEvent
    public static void noBreak(BlockEvent.BreakEvent e) {
        if (!e.getPlayer().isCreative() && protectedAt((Level) e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof net.minecraft.world.entity.player.Player pl && pl.isCreative()) return;
        if (protectedAt((Level) e.getLevel(), e.getPos())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noBoom(ExplosionEvent.Detonate e) {
        if (planet(e.getLevel()) != null) e.getAffectedBlocks().removeIf(p -> protectedAt(e.getLevel(), p));
    }

    // ------------------------------------------------------------------ the fight

    static final class Fight {
        final ServerLevel level;
        final Site site;
        final String planet;
        final boolean overclock;
        final int color;
        int phase;            // 0 first wave, 1 second wave, 2 the champion
        int max = 1, lost;
        long seen, landing, since;   // since = when this wave came
        final List<UUID> mobs = new ArrayList<>();
        UUID boss;
        ServerBossEvent bar;

        Fight(ServerLevel level, Site site, String planet, boolean overclock) {
            this.level = level;
            this.site = site;
            this.planet = planet;
            this.overclock = overclock;
            this.color = PlanetMobs.color(PlanetMobs.champion(planet));
        }
    }

    static final List<Fight> FIGHTS = new ArrayList<>();

    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel l) || !(event.getEntity() instanceof ServerPlayer p) || !l.getBlockState(event.getPos()).is(Blocks.LODESTONE)) return;
        String planet = planet(l);
        if (planet == null || !GeoMobs.available()) return;
        Site s = get(l).nearest(event.getPos().getX(), event.getPos().getZ());
        if (!s.built || !s.centre().equals(event.getPos())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        for (Fight f : FIGHTS) if (f.site == s) {
            p.displayClientMessage(Component.translatable("ctccore.sky.arena.busy"), true);
            return;
        }
        start(l, s, planet, p.isShiftKeyDown());
    }

    static Fight start(ServerLevel l, Site s, String planet, boolean overclock) {
        Fight f = new Fight(l, s, planet, overclock);
        FIGHTS.add(f);
        f.seen = l.getGameTime();
        f.bar = new ServerBossEvent(Component.translatable("ctccore.site.wave", 1), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        sound(l, s.mid(), SoundEvents.BELL_RESONATE, 2f, 0.6f);
        Fx.at(l, Fx.Shape.RING, s.mid(), ARENA, f.color, 30);
        String boss = PlanetMobs.champion(planet).title();
        for (ServerPlayer p : players(f)) {
            Momentum.burst(p, null, "THE SEAL OPENS", f.color & 0xFFFFFF, 2);
            p.sendSystemMessage(Component.translatable(overclock ? "ctccore.site.start_oc" : "ctccore.site.start", boss).withStyle(overclock ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD));
        }
        wave(f);
        return f;
    }

    private static void wave(Fight f) {
        int players = Math.max(1, players(f).size()), n = 4 + f.phase * 2 + (players - 1) * 2 + (f.overclock ? 2 : 0);
        double hp = f.overclock ? 1.3 : 1, dmg = f.overclock ? 1.2 : 1;
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + f.level.random.nextDouble() * 0.5;
            boolean big = f.phase == 1 && i % 4 == 0;   // a Bulwark in the colours of the planet
            add(f, guard(f.level, big ? CtcGeoMob.Kind.RIFT_BULWARK : PlanetMobs.small(f.planet), f.site.mid().add(Math.cos(a) * 11, 0, Math.sin(a) * 11), hp * (big ? 1.4 : 1.5), dmg));
        }
        f.max = Math.max(1, f.mobs.size());
        f.since = f.level.getGameTime();
        f.bar.setName(Component.translatable("ctccore.site.wave", f.phase + 1));
        if (f.phase > 0) for (ServerPlayer p : players(f)) Momentum.burst(p, null, "SECOND WAVE", f.color & 0xFFFFFF, 1);
    }

    private static void add(Fight f, CtcGeoMob m) {
        if (m == null) return;
        m.addTag(TAG);
        f.mobs.add(m.getUUID());
        List<ServerPlayer> ps = players(f);
        if (!ps.isEmpty()) m.setTarget(ps.get(f.level.random.nextInt(ps.size())));
    }

    /** Light from the machine behind the arena, then the champion lands. */
    private static void champion(Fight f) {
        f.phase = 2;
        f.landing = f.level.getGameTime() + 60;
        Vec3 mid = f.site.mid();
        Fx.at(f.level, Fx.Shape.PILLAR, mid, 2.4f, f.color, 60);
        Fx.at(f.level, Fx.Shape.IMPLODE, mid.add(0, 0.2, 0), 15, f.color, 60);
        for (int i = 0; i < 6; i++) {
            int n = i;
            Omen.later(f.level, f, i * 9, () -> {
                double a = n * Math.PI / 3;
                Vec3 from = mid.add(Math.cos(a) * 16, 9, Math.sin(a) * 16);
                Fx.shot(f.level, Fx.Shape.BEAM, from, mid.add(0, 1, 0), 0.6f, f.color, 16);
                sound(f.level, mid, SoundEvents.NOTE_BLOCK_BELL.value(), 2f, 0.6f + n * 0.14f);
            });
        }
        sound(f.level, mid, SoundEvents.BEACON_ACTIVATE, 3f, 0.5f);
        f.bar.setName(Component.literal(PlanetMobs.champion(f.planet).title()));
        f.bar.setColor(f.overclock ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        f.bar.setProgress(1);
    }

    private static void land(Fight f) {
        f.landing = 0;
        Vec3 mid = f.site.mid();
        CtcGeoMob.Kind k = PlanetMobs.champion(f.planet);
        CtcGeoMob m = GeoMobs.create(k, f.level);
        if (m == null) return;
        m.moveTo(mid.x, mid.y, mid.z, 0, 0);
        m.setPersistenceRequired();
        int players = Math.max(1, players(f).size());
        m.health(k.hp * (f.overclock ? 1.25 : 1) * (1 + 0.45 * (players - 1)));
        var a = m.getAttribute(Attributes.ATTACK_DAMAGE);
        if (a != null) a.setBaseValue(k.damage * (f.overclock ? 1.2 : 1));
        m.mind.home = mid;
        m.mind.wait = 50;
        m.addTag(TAG);
        f.boss = m.getUUID();
        f.level.addFreshEntity(m);
        m.playSpecial(1);
        for (int i = 0; i < 3; i++) Fx.at(f.level, Fx.Shape.RING, mid.add(0, 0.1 + i * 0.7, 0), 17 - i * 4, f.color, 26 + i * 4);
        f.level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, mid.x, mid.y + 0.5, mid.z, 1, 0, 0, 0, 0);
        sound(f.level, mid, SoundEvents.WARDEN_ROAR, 3f, 1f);
        for (ServerPlayer p : players(f)) {
            Momentum.burst(p, null, k.title().toUpperCase(java.util.Locale.ROOT), f.color & 0xFFFFFF, 8);
            p.sendSystemMessage(Component.translatable("ctccore.site.hint." + f.planet).withStyle(ChatFormatting.AQUA));
            if (p.position().distanceTo(mid) < 6) {
                Vec3 d = p.position().subtract(mid).multiply(1, 0, 1).normalize();
                p.setDeltaMovement(d.x, 0.45, d.z);
                p.hurtMarked = true;
            }
            m.setTarget(p);
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Fight f : List.copyOf(FIGHTS)) {
            long now = f.level.getGameTime();
            List<ServerPlayer> ps = players(f);
            if (!ps.isEmpty()) f.seen = now;
            if (now - f.seen > 400) {
                end(f, false);
                continue;
            }
            for (ServerPlayer p : f.level.players()) if (ps.contains(p)) f.bar.addPlayer(p); else f.bar.removePlayer(p);
            if (f.phase < 2) {
                f.mobs.removeIf(id -> !(f.level.getEntity(id) instanceof CtcGeoMob m) || !m.isAlive());
                f.bar.setProgress(Math.min(1, f.mobs.size() / (float) f.max));
                if (now % 40 == 0) for (UUID id : f.mobs) if (f.level.getEntity(id) instanceof CtcGeoMob m) {
                    double out = m.position().subtract(f.site.mid()).horizontalDistance();
                    // nobody has to look for the last one: what leaves the floor comes back, and after 45 seconds it shows itself
                    if (out > ARENA + 1 || m.getY() < f.site.y - 3 || m.getY() > f.site.y + 6 || now - f.since > 900 && now % 200 == 0 && out > 8)
                        m.teleportTo(f.site.x + 0.5 + f.level.random.nextGaussian() * 3, f.site.y + 1, f.site.z + 0.5 + f.level.random.nextGaussian() * 3);
                    if (now - f.since > 900 && !m.hasGlowingTag()) m.setGlowingTag(true);
                    if (m.getTarget() == null && !ps.isEmpty()) m.setTarget(ps.get(f.level.random.nextInt(ps.size())));
                }
                if (!f.mobs.isEmpty()) continue;
                if (f.phase == 0) {
                    f.phase = 1;
                    wave(f);
                } else champion(f);
            } else if (f.landing > 0) {
                if (now >= f.landing) land(f);
            } else if (f.boss != null && f.level.getEntity(f.boss) instanceof CtcGeoMob m) {
                f.bar.setProgress(Math.max(0, m.getHealth() / m.getMaxHealth()));
                if (m.getTarget() == null && !ps.isEmpty() && now % 20 == 0) m.setTarget(ps.get(f.level.random.nextInt(ps.size())));
                f.lost = 0;
                if (now % 200 == 0 && ps.size() > 1) m.setTarget(ps.get(f.level.random.nextInt(ps.size())));   // everybody gets a turn
            } else if (!ps.isEmpty() && ++f.lost > 60) {   // gone without having died: it comes again
                f.lost = 0;
                champion(f);
            }
        }
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CtcGeoMob m) || !m.kind.planet() || !(m.level() instanceof ServerLevel l)) return;
        Omen.cancel(m);
        if (!m.kind.champion()) return;
        Vec3 at = m.position();
        int color = PlanetMobs.color(m.kind);
        Fx.at(l, Fx.Shape.SPHERE, at.add(0, 1, 0), 8, color, 26);
        Fx.at(l, Fx.Shape.PILLAR, at, 3, color, 40);
        l.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 1.2, at.z, 120, 0.4, 0.6, 0.4, 0.4);
        sound(l, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 2f, 1f);
        for (Fight f : List.copyOf(FIGHTS)) if (m.getUUID().equals(f.boss)) {
            for (ServerPlayer p : players(f)) {
                Momentum.burst(p, null, "VICTORY", 0xFFD27A, 2);
                p.sendSystemMessage(Component.translatable("ctccore.sky.arena.won", m.kind.title()).withStyle(ChatFormatting.GREEN));
                PlanetRelics.reward(l, p, f.planet, f.overclock, get(l).cleared.add(p.getUUID()), f.overclock && get(l).overclocked.add(p.getUUID()));
            }
            get(l).setDirty();
            end(f, true);
        }
    }

    static void end(Fight f, boolean won) {
        FIGHTS.remove(f);
        Omen.cancel(f);
        if (!won) for (ServerPlayer p : players(f)) p.sendSystemMessage(Component.translatable("ctccore.sky.arena.reset"));
        f.bar.removeAllPlayers();
        for (UUID id : f.mobs) if (f.level.getEntity(id) instanceof Entity e) e.discard();
        if (!won && f.boss != null && f.level.getEntity(f.boss) instanceof Entity b) {
            Omen.cancel(b);
            b.discard();
        }
    }

    /** After a restart nobody runs the fight any more: its mobs go. */
    @SubscribeEvent
    public static void stale(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (event.getLevel().isClientSide() || !e.getTags().contains(TAG)) return;
        for (Fight f : FIGHTS) if (e.getUUID().equals(f.boss) || f.mobs.contains(e.getUUID())) return;
        if (event.loadedFromDisk()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        FIGHTS.clear();
    }

    @SubscribeEvent
    public static void arrived(PlayerEvent.PlayerChangedDimensionEvent event) {
        event.getEntity().getPersistentData().putLong("ctcSiteSignal", event.getEntity().level().getGameTime() - SIGNAL + 100);   // the signal comes 5 seconds after landing
    }

    // ------------------------------------------------------------------ small things

    static List<ServerPlayer> players(Fight f) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : f.level.players()) if (p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(f.site.mid()) <= 34 * 34) out.add(p);
        return out;
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float volume, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch);
    }

    private static DustParticleOptions dust(int c, float size) {
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), size);
    }

    private PlanetSites() {
    }

    /** CI: puts all four pieces down side by side and looks at them. */
    static String selfTest(ServerLevel l) {
        if (!wind(0, -10).equals("north") || !wind(10, 0).equals("east") || !wind(-10, 10).equals("south-west")) return "winds: " + wind(0, -10) + " " + wind(10, 0) + " " + wind(-10, 10);
        int i = 0;
        for (String planet : Arrays.asList("moon", "mars", "venus", "mercury")) {
            Site s = new Site();
            s.x = 3000 + i++ * 96;
            s.z = 3000;
            for (int cx = s.x - 40 >> 4; cx <= s.x + 40 >> 4; cx++) for (int cz = s.z - 40 >> 4; cz <= s.z + 40 >> 4; cz++) l.getChunk(cx, cz);
            if (!build(l, s, planet)) return planet + ": no structure";
            if (!l.getBlockState(s.centre()).is(Blocks.LODESTONE)) return planet + ": no lodestone but " + l.getBlockState(s.centre());
            int chests = 0;
            for (BlockPos c : BlockPos.betweenClosed(s.centre().offset(-HALF, 0, -HALF), s.centre().offset(HALF, 3, HALF)))
                if (l.getBlockEntity(c) instanceof RandomizableContainerBlockEntity box && box.getLootTable() != null) chests++;
            if (chests != 3) return planet + ": " + chests + " chests with loot";
            for (int x = -ARENA; x <= ARENA; x++) for (int z = -ARENA; z <= ARENA; z++) {
                if (x * x + z * z > 16 * 16) continue;
                if (l.getBlockState(s.centre().offset(x, 0, z)).isAir()) return planet + ": hole at " + x + " " + z;
                for (int y = 1; y < 4; y++) if (x * x + z * z < 100 && !l.getBlockState(s.centre().offset(x, y, z)).isAir()) return planet + ": " + l.getBlockState(s.centre().offset(x, y, z)) + " in the way at " + x + " " + y + " " + z;
            }
            var table = l.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, CtcCore.id("chests/site_" + planet)));
            if (table == net.minecraft.world.level.storage.loot.LootTable.EMPTY) return planet + ": no loot";
        }
        return null;
    }

    /** CI: the sites where they will really stand, on the ground Northstar makes. */
    static String realTest(ServerLevel l) {
        String planet = planet(l);
        if (planet == null) return "not a planet";
        PlanetSites data = get(l);
        StringBuilder log = new StringBuilder();
        for (int n = 0; n < 3; n++) {
            Site s = data.at(n - 1, n);
            for (int cx = s.x - 40 >> 4; cx <= s.x + 40 >> 4; cx++) for (int cz = s.z - 40 >> 4; cz <= s.z + 40 >> 4; cz++) l.getChunk(cx, cz);
            String no = taken(l, s, 0);
            int lo = 999, hi = -999, wet = 0;
            Set<String> ground = new java.util.TreeSet<>();
            for (int dx = -HALF; dx <= HALF; dx += 2) for (int dz = -HALF; dz <= HALF; dz += 2) {
                int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + dx, s.z + dz) - 1;
                lo = Math.min(lo, y);
                hi = Math.max(hi, y);
                BlockState b = l.getBlockState(new BlockPos(s.x + dx, y, s.z + dz));
                if (!b.getFluidState().isEmpty()) wet++;
                ground.add(BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath());
            }
            long t = System.nanoTime();
            if (!build(l, s, planet)) return planet + ": not built";
            int ms = (int) ((System.nanoTime() - t) / 1_000_000), holes = 0, roof = 0, wall = 0;
            for (int x = -ARENA; x <= ARENA; x++) for (int z = -ARENA; z <= ARENA; z++) {
                if (x * x + z * z > 16 * 16) continue;
                if (l.getBlockState(s.centre().offset(x, 0, z)).isAir()) holes++;
                if (x * x + z * z < 100 && l.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + x, s.z + z) > s.y + 1) roof++;
            }
            for (int i = 0; i < 64; i++) {   // the ground around it must not drop off or stand like a wall
                int x = s.x + (int) Math.round(Math.cos(i * Math.PI / 32) * (HALF + 1)), z = s.z + (int) Math.round(Math.sin(i * Math.PI / 32) * (HALF + 1));
                if (Math.abs(l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1 - s.y) > 9) wall++;
            }
            log.append(String.format(" | %d %d y %d, ground %d to %d, wet %d, %s, taken: %s, %d ms, holes %d, under a roof %d, steep %d", s.x, s.z, s.y, lo, hi, wet, ground, no, ms, holes, roof, wall));
            if (holes > 0 || roof > 60) return planet + ": holes or a roof" + log;
        }
        // a chest where the next one would stand: it has to go somewhere else
        Site s = data.at(3, 3);
        for (int cx = s.x - 40 >> 4; cx <= s.x + 40 >> 4; cx++) for (int cz = s.z - 40 >> 4; cz <= s.z + 40 >> 4; cz++) l.getChunk(cx, cz);
        l.setBlock(new BlockPos(s.x + 5, l.getHeight(Heightmap.Types.WORLD_SURFACE, s.x + 5, s.z), s.z), Blocks.CHEST.defaultBlockState(), 2);
        if (taken(l, s, 0) == null) return planet + ": would build over a chest";
        data.moved.put(key(3, 3), 1);
        Site other = data.at(3, 3);
        PlanetSites again = load(data.save(new CompoundTag(), l.registryAccess()), l.registryAccess());
        again.seed = data.seed;
        if (other.x == s.x && other.z == s.z || again.at(3, 3).x != other.x) return planet + ": does not move";
        data.moved.clear();
        LOG.info("site on {}{}", planet, log);
        return null;
    }
}
