package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Sanctums;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 2.8 Phase 3B: the way to a Void Herald Sanctum. Within 2 500 blocks rift dust drifts around the player, thicker the
 * closer the sanctum is, in slow bands that circle it (like a planet's rings), and leaning towards it. Client only.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class SanctumTrail {
    private SanctumTrail() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused() || !Sanctums.trailShow || mc.level.dimension() != Level.END) return;
        double dx = Sanctums.trailX - mc.player.getX(), dz = Sanctums.trailZ - mc.player.getZ(), d = Math.hypot(dx, dz);
        if (d > 2500 || d < 20) return;
        // in a ring band? bands every 150 blocks out, so the dust comes and goes in circles around the sanctum
        double band = Math.abs(((d % 150) / 150.0) - 0.5) * 2;   // 1 on a ring, 0 between
        double strength = (1 - d / 2500) * (0.35 + 0.65 * band);
        int n = (int) (strength * 6 + mc.level.random.nextFloat());
        var r = mc.level.random;
        double tx = dx / d, tz = dz / d;
        for (int i = 0; i < n; i++) {
            double x = mc.player.getX() + (r.nextDouble() - 0.5) * 24, y = mc.player.getY() + (r.nextDouble() - 0.3) * 10, z = mc.player.getZ() + (r.nextDouble() - 0.5) * 24;
            // the dust drifts around the sanctum (tangent) and a little towards it
            double vx = -tz * 0.04 + tx * 0.02, vz = tx * 0.04 + tz * 0.02;
            mc.level.addParticle(r.nextInt(4) == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.PORTAL, x, y, z, vx, 0, vz);
            if (r.nextInt(10) == 0) mc.level.addParticle(ParticleTypes.END_ROD, x, y, z, vx * 0.5, 0.005, vz * 0.5);
        }
    }
}
