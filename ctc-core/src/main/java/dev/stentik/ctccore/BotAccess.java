package dev.stentik.ctccore;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** CI only (branch ctc-bot): what the bot needs from this package. */
public final class BotAccess {
    private static final java.util.Map<CtcGeoMob, Integer> WAIT = new java.util.WeakHashMap<>();

    public static CtcGeoMob spawn(CtcGeoMob.Kind k, ServerLevel l, Vec3 at, int tier, ServerPlayer p) {
        CtcGeoMob m = GeoMobs.create(k, l);
        m.moveTo(at.x, at.y, at.z, 0, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.EVENT, null);
        m.addTag(Seismic.RIFT_MOB);
        m.health(k.hp * (1 + 0.25 * (tier - 1) + 0.125));
        m.placeWait = 1_000_000;
        l.addFreshEntity(m);
        m.setTarget(p);
        WAIT.put(m, 160);
        return m;
    }

    public static int step(CtcGeoMob m) {
        return m.drillStep;
    }

    public static void place(CtcGeoMob m, ServerLevel l, ServerPlayer p, String place) {
        if (m.tickCount % 20 == 0 && m.getTarget() == null) m.setTarget(p);
        int w = WAIT.getOrDefault(m, 220) - 1;
        if (w <= 0 && m.drillDash <= 0 && m.distanceTo(p) < 26) {
            w = 220;
            m.drillWait = Math.max(m.drillWait, 45);
            DrillMobs.ofPlace(m, l, p, place);
        }
        WAIT.put(m, w);
    }

    public static void cleave(ServerPlayer p) {
        CombatMastery.cleave(p);
    }

    // ---------- the sealed sites, on the flat test world ----------
    private static final java.util.Map<String, PlanetSites.Site> SITES = new java.util.HashMap<>();

    static PlanetSites.Site site(ServerLevel l, String planet) {
        return SITES.computeIfAbsent(planet, k -> {
            PlanetSites.Site s = new PlanetSites.Site();
            s.x = 8000 + java.util.List.of("moon", "mars", "venus", "mercury").indexOf(k) * 128;
            s.z = 0;
            for (int cx = s.x - 48 >> 4; cx <= s.x + 48 >> 4; cx++) for (int cz = s.z - 48 >> 4; cz <= s.z + 48 >> 4; cz++) {
                l.getChunk(cx, cz);
                l.setChunkForced(cx, cz, true);
            }
            PlanetSites.build(l, s, k);
            return s;
        });
    }

    public static Vec3 siteMid(ServerLevel l, String planet) {
        return site(l, planet).mid();
    }

    public static Object siteStart(ServerLevel l, String planet, boolean oc) {
        return PlanetSites.start(l, site(l, planet), planet, oc);
    }

    public static CtcGeoMob siteBoss(Object f) {
        PlanetSites.Fight x = (PlanetSites.Fight) f;
        return x != null && x.boss != null && x.level.getEntity(x.boss) instanceof CtcGeoMob m && m.isAlive() ? m : null;
    }

    public static boolean siteOver(Object f) {
        return !PlanetSites.FIGHTS.contains(f);
    }

    public static void siteEnd(Object f) {
        PlanetSites.end((PlanetSites.Fight) f, false);
    }

    public static int siteStep(Object f) {
        CtcGeoMob m = siteBoss(f);
        return m == null ? -1 : m.mind.step;
    }

    public static boolean away(net.minecraft.world.entity.LivingEntity e) {
        return e instanceof CtcGeoMob m && m.kind.planet() && m.mind.away > 0;
    }

    public static CtcGeoMob flaring(net.minecraft.world.entity.LivingEntity e) {
        return e instanceof CtcGeoMob m && m.mind.flare > 0 && m.mind.flare < 88 ? m : null;
    }

    public static String site(String name) {
        StringBuilder sb = new StringBuilder();
        for (PlanetSites.Fight f : PlanetSites.FIGHTS) if (name.contains(f.planet)) sb.append("phase ").append(f.phase).append(" landing ").append(f.landing).append(" boss ").append(f.boss).append(" mobs ").append(f.mobs.size()).append(" since ").append(f.level.getGameTime() - f.since);
        return sb.toString();
    }

    // ---------- the Endless Crown ----------
    public static Object crown(ServerLevel l, ServerPlayer p) {
        dev.stentik.ctccore.sky.SkySites.ensure(l, "endless");
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) l.setChunkForced((EndlessArena.CENTRE.getX() >> 4) + x, (EndlessArena.CENTRE.getZ() >> 4) + z, true);
        return EndlessArena.bot(l, p);
    }

    public static CtcGeoMob crownBoss(Object r) {
        for (java.util.UUID id : ((EndlessArena.Run) r).mobs) if (((EndlessArena.Run) r).level.getEntity(id) instanceof CtcGeoMob m && m.isAlive() && (m.kind.champion() || m.kind.mini)) return m;
        return null;
    }

    public static boolean crownOver(Object r) {
        return EndlessArena.run != r;
    }

    public static String crownWave(Object r) {
        EndlessArena.Run x = (EndlessArena.Run) r;
        return "w" + x.wave + " " + x.twist + " " + x.boons;
    }

    /** Picks a boon like most would; true when it did. */
    public static boolean crownPick(Object r, ServerPlayer p) {
        EndlessArena.Run x = (EndlessArena.Run) r;
        if (x.phase != EndlessArena.Phase.CHOOSE) return false;
        for (EndlessArena.Boon b : new EndlessArena.Boon[] { EndlessArena.Boon.WARD, EndlessArena.Boon.LEECH, EndlessArena.Boon.VIGOR, EndlessArena.Boon.MIGHT, EndlessArena.Boon.CALM, EndlessArena.Boon.SWIFT }) if (x.offer.contains(b)) {
            EndlessArena.choose(x, b, p);
            return true;
        }
        return false;
    }

    public static void crownEnd(Object r) {
        if (EndlessArena.run == r) EndlessArena.end((EndlessArena.Run) r);
    }

    // ---------- the Last Throne ----------
    public static net.minecraft.world.phys.Vec3 throneMid() { Routes.get(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer()).endStable = true; LastFight.build(net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer().getLevel(net.minecraft.world.level.Level.END)); return LastFight.mid(); }
    public static Object throne(ServerLevel l) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) l.setChunkForced((LastFight.CENTRE.getX() >> 4) + x, (LastFight.CENTRE.getZ() >> 4) + z, true);
        return LastFight.begin(l);
    }
    public static net.minecraft.world.entity.LivingEntity throneBoss(Object f) {
        LastFight.Run r = (LastFight.Run) f;
        if (r.titan != null && r.titan.open) return r.titan;
        if (r.titan != null) return null;
        return r.duel != null && r.duel.open ? r.duel : null;
    }
    public static boolean throneOver(Object f) { return LastFight.run != f; }
    public static boolean throneHole(Object f, net.minecraft.world.phys.Vec3 q) { return f != null && Math.hypot(q.x - LastFight.mid().x, q.z - LastFight.mid().z) < 27 && !LastFight.floor((LastFight.Run) f, q); }
    public static String throneStep(Object f) { return ((LastFight.Run) f).stage + "" + ((LastFight.Run) f).last; }
    public static String throneStage(Object f) {
        LastFight.Run r = (LastFight.Run) f;
        return r.stage + " herald " + (r.duel == null ? 0 : (int) r.duel.getHealth()) + " giant " + (r.titan == null ? 0 : (int) r.titan.getHealth()) + " copies " + r.echoes.size();
    }
    public static void throneEnd(Object f) { if (LastFight.run == f && f != null) LastFight.end((LastFight.Run) f); }

    private BotAccess() {}
}
