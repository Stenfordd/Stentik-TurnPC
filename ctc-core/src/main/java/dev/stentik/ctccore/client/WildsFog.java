package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Wall;
import dev.stentik.ctccore.WildsAtmosphere;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * 2.8 Phase 3B: beyond the Wall the fog turns darker and colder (#2E2A38, about a fifth of the way) and a little ash
 * drifts around the player. Fades in over the first 64 blocks past the Wall. Client only, no cost for the server.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class WildsFog {
    private static float amount;   // 0 inside, up to 1 deep in the Wilds (smoothed)

    private WildsFog() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        float want = 0;
        if (mc.player != null && mc.level != null && WildsAtmosphere.wallActive && mc.level.dimension() == Level.OVERWORLD
                && !Wall.inside(mc.player.getX(), mc.player.getZ()))
            want = (float) Math.min(1, Wall.distance(mc.player.getX(), mc.player.getZ()) / 64.0);
        amount += (want - amount) * 0.05f;
        if (amount > 0.3f && mc.level != null && mc.player != null && !mc.isPaused() && mc.level.random.nextFloat() < 0.5f * amount) {
            var r = mc.level.random;
            mc.level.addParticle(ParticleTypes.ASH, mc.player.getX() + (r.nextDouble() - 0.5) * 16, mc.player.getY() + r.nextDouble() * 6,
                    mc.player.getZ() + (r.nextDouble() - 0.5) * 16, 0, 0, 0);
        }
        // 2.8: the Wilds sound dangerous - a distant rumble, wind through the ash, now and then something far away
        if (amount > 0.4f && mc.level != null && mc.player != null && !mc.isPaused() && mc.level.random.nextInt(600) == 0) {
            var r = mc.level.random;
            var sounds = new net.minecraft.sounds.SoundEvent[] { net.minecraft.sounds.SoundEvents.AMBIENT_BASALT_DELTAS_MOOD.value(),
                    net.minecraft.sounds.SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value(), net.minecraft.sounds.SoundEvents.WARDEN_NEARBY_CLOSE,
                    net.minecraft.sounds.SoundEvents.AMBIENT_CAVE.value() };
            double a = r.nextDouble() * Math.PI * 2;
            mc.level.playLocalSound(mc.player.getX() + Math.cos(a) * 24, mc.player.getY() + 4, mc.player.getZ() + Math.sin(a) * 24,
                    sounds[r.nextInt(sounds.length)], net.minecraft.sounds.SoundSource.AMBIENT, 0.5f * amount, 0.6f + r.nextFloat() * 0.3f, false);
        }
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (amount < 0.01f) return;
        float k = 0.18f * amount;
        event.setRed(event.getRed() + (0x2E / 255f - event.getRed()) * k);
        event.setGreen(event.getGreen() + (0x2A / 255f - event.getGreen()) * k);
        event.setBlue(event.getBlue() + (0x38 / 255f - event.getBlue()) * k);
    }
}
