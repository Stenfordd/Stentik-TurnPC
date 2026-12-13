package dev.stentik.ctccore.client;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Vfx;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** 2.8: a bright, short-lived animated sprite that drifts by its spawn velocity and grows a little. */
public class VfxParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final float grow;

    VfxParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, float size, int life, float grow) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.quadSize = size;
        this.lifetime = life;
        this.grow = grow;
        this.hasPhysics = false;
        this.gravity = 0;
        this.friction = 0.92f;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
        quadSize *= grow;
        alpha = 1f - Math.max(0, (age - lifetime * 0.6f) / (lifetime * 0.4f));
    }

    @Override
    protected int getLightColor(float partial) {
        return 0xF000F0;   // full bright
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    record Provider(SpriteSet sprites, float size, int life, float grow) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType t, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
            return new VfxParticle(level, x, y, z, vx, vy, vz, sprites, size, life, grow);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {
        }

        @SubscribeEvent
        public static void providers(RegisterParticleProvidersEvent e) {
            e.registerSpriteSet(Vfx.AXE_RECALL.get(), s -> new Provider(s, 0.5f, 10, 1.08f));
            e.registerSpriteSet(Vfx.AXE_TRAIL.get(), s -> new Provider(s, 0.25f, 8, 0.95f));
            e.registerSpriteSet(Vfx.CLEAVER.get(), s -> new Provider(s, 0.45f, 12, 1.05f));
            e.registerSpriteSet(Vfx.GLAIVE.get(), s -> new Provider(s, 0.45f, 12, 1.03f));
            e.registerSpriteSet(Vfx.RED_LIGHTNING.get(), s -> new Provider(s, 0.4f, 8, 1f));
            e.registerSpriteSet(Vfx.SLAM.get(), s -> new Provider(s, 0.6f, 12, 1.06f));
            e.registerSpriteSet(Vfx.PARRY.get(), s -> new Provider(s, 0.9f, 10, 1.05f));
            e.registerSpriteSet(Vfx.RIPOSTE.get(), s -> new Provider(s, 0.5f, 8, 1.03f));
            e.registerSpriteSet(Vfx.TI_ARC.get(), s -> new Provider(s, 0.3f, 8, 1f));
            e.registerSpriteSet(Vfx.OVERCLOCK.get(), s -> new Provider(s, 0.7f, 14, 1.04f));
            e.registerSpriteSet(Vfx.CRESCENT.get(), s -> new Provider(s, 0.5f, 10, 1.03f));
            e.registerSpriteSet(Vfx.VOID_MARK.get(), s -> new Provider(s, 0.6f, 20, 1f));
        }
    }
}
