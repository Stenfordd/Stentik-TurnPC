package dev.stentik.ctccore;

import java.util.function.Supplier;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 2.8: the weapon effect particles (Gemini sprites, 4 frames each); the motion comes from where they are spawned. */
public final class Vfx {
    public static final DeferredRegister<ParticleType<?>> TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, CtcCore.MODID);

    private static Supplier<SimpleParticleType> reg(String n) {
        return TYPES.register(n, () -> new SimpleParticleType(true));
    }

    public static final Supplier<SimpleParticleType> AXE_RECALL = reg("vfx_axe_recall_burst"), AXE_TRAIL = reg("vfx_axe_throw_trail"),
            CLEAVER = reg("vfx_cleaver_shockwave"), GLAIVE = reg("vfx_glaive_whirlwind"), RED_LIGHTNING = reg("vfx_hammer_red_lightning"),
            SLAM = reg("vfx_hammer_slam"), PARRY = reg("vfx_saber_parry_ring"), RIPOSTE = reg("vfx_saber_riposte_arc"),
            TI_ARC = reg("vfx_titanium_arc"), OVERCLOCK = reg("vfx_titanium_overclock"), CRESCENT = reg("vfx_void_crescent"),
            VOID_MARK = reg("vfx_void_mark");

    private Vfx() {
    }

    /** One particle with a velocity (the client particle uses it as its drift). */
    public static void one(ServerLevel l, Supplier<SimpleParticleType> t, double x, double y, double z, double vx, double vy, double vz) {
        l.sendParticles(t.get(), x, y, z, 0, vx, vy, vz, 1);
    }

    /** A ring of particles flying outwards on the ground (shockwaves). */
    public static void ring(ServerLevel l, Supplier<SimpleParticleType> t, Vec3 c, double r, int n, double speed) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, cx = Math.cos(a), cz = Math.sin(a);
            one(l, t, c.x + cx * r, c.y, c.z + cz * r, cx * speed, 0, cz * speed);
        }
    }

    /** A swirl around a point (whirlwinds): particles placed on a circle, flying along it. */
    public static void swirl(ServerLevel l, Supplier<SimpleParticleType> t, Vec3 c, double r, int n, double h) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n, cx = Math.cos(a), cz = Math.sin(a);
            one(l, t, c.x + cx * r, c.y + (i % 3) * h / 3, c.z + cz * r, -cz * 0.25, 0.02, cx * 0.25);
        }
    }

    /** A column from the sky down to a point (lightning). */
    public static void column(ServerLevel l, Supplier<SimpleParticleType> t, Vec3 at, double height, int n) {
        for (int i = 0; i < n; i++) one(l, t, at.x, at.y + height * i / n, at.z, 0, -0.3, 0);
    }

    /** An arc in front of the player (slashes). */
    public static void arc(ServerLevel l, Supplier<SimpleParticleType> t, Vec3 eye, Vec3 look, double r, int n) {
        Vec3 f = look.multiply(1, 0, 1).normalize(), side = new Vec3(-f.z, 0, f.x);
        for (int i = 0; i < n; i++) {
            double a = -0.9 + 1.8 * i / (n - 1);
            Vec3 q = eye.add(f.scale(Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)).add(0, -0.4, 0);
            one(l, t, q.x, q.y, q.z, f.x * 0.05, 0, f.z * 0.05);
        }
    }
}
