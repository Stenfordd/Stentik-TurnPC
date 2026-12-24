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
        var hp = m.getAttribute(Attributes.MAX_HEALTH);
        hp.setBaseValue(hp.getBaseValue() * (1 + 0.25 * (tier - 1) + 0.125));
        m.setHealth(m.getMaxHealth());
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

    private BotAccess() {}
}
