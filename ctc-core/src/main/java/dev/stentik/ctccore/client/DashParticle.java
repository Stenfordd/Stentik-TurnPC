package dev.stentik.ctccore.client;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.DashFx;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/**
 * 3.6.1 the Kinetic dash: a ring that stands across the flight and opens up, and gusts lying along it. Both take their
 * direction from the spawn velocity and their colour from the option; the sprites are white.
 */
public final class DashParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final boolean ring;
    private final Vector3f dir;
    private final float size;

    private DashParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, boolean ring, ColorParticleOption c) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.ring = ring;
        Vec3 v = new Vec3(vx, vy, vz);
        double len = v.length();
        Vec3 n = len < 1.0e-4 ? new Vec3(0, 0, 1) : v.scale(1 / len);
        dir = n.toVector3f();
        size = ring ? (float) Mth.clamp(len, 0.3, 3) : 0.75f + random.nextFloat() * 0.35f;   // the length of the velocity is the ring's size
        double back = ring ? -0.03 : -0.05;
        xd = n.x * back;
        yd = n.y * back;
        zd = n.z * back;
        lifetime = ring ? 9 : 8 + random.nextInt(4);
        hasPhysics = false;
        gravity = 0;
        friction = 0.9f;
        setColor(c.getRed(), c.getGreen(), c.getBlue());
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
    }

    @Override
    protected int getLightColor(float partial) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partial) {
        Vec3 cam = camera.getPosition();
        float x = (float) (Mth.lerp(partial, xo, this.x) - cam.x), y = (float) (Mth.lerp(partial, yo, this.y) - cam.y), z = (float) (Mth.lerp(partial, zo, this.z) - cam.z);
        float t = Math.min(1, (age + partial) / lifetime);
        Vector3f a, b;   // the half sides of the quad
        if (ring) {
            float open = size * (0.35f + 0.65f * (1 - (1 - t) * (1 - t)));
            a = new Vector3f(0, 1, 0).cross(dir);
            if (a.lengthSquared() < 1.0e-4f) a.set(1, 0, 0);
            a.normalize();
            b = new Vector3f(dir).cross(a).normalize().mul(open);
            a.mul(open);
        } else {
            a = new Vector3f(dir).mul(size);
            b = new Vector3f(dir).cross(x, y, z);   // turned to the eye around its own length
            if (b.lengthSquared() < 1.0e-6f) return;
            b.normalize().mul(size * 0.4f);
        }
        float fade = alpha * (t < 0.5f ? 1 : 2 - 2 * t);
        if (!ring && x * x + y * y + z * z < 1.2f) return;   // never right in front of the player's own eye
        int light = getLightColor(partial);
        float u0 = getU0(), u1 = getU1(), v0 = getV0(), v1 = getV1();
        for (int side = 0; side < 2; side++)   // seen from both sides
            for (int i = 0; i < 4; i++) {
                int k = side == 0 ? i : 3 - i;
                float p = k == 0 || k == 3 ? -1 : 1, q = k < 2 ? -1 : 1;
                buffer.addVertex(x + a.x * p + b.x * q, y + a.y * p + b.y * q, z + a.z * p + b.z * q).setUv(p < 0 ? u0 : u1, q < 0 ? v1 : v0).setColor(rCol, gCol, bCol, fade).setLight(light);
            }
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(float partial) {
        return getBoundingBox().inflate(size);
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {
        }

        private static ParticleProvider<ColorParticleOption> of(SpriteSet s, boolean ring) {
            return (o, level, x, y, z, vx, vy, vz) -> new DashParticle(level, x, y, z, vx, vy, vz, s, ring, o);
        }

        @SubscribeEvent
        public static void providers(RegisterParticleProvidersEvent e) {
            e.registerSpriteSet(DashFx.RING.get(), s -> of(s, true));
            e.registerSpriteSet(DashFx.GUST.get(), s -> of(s, false));
        }
    }
}
