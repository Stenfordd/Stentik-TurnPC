package dev.stentik.ctccore;

import java.util.function.Supplier;

import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * 3.6.1 how the Kinetic dash looks: an air ring where it starts, gusts and smaller rings along the whole flight, a second
 * dash stronger than the first, and each combo with its own colour (Ember fire, Copper sparks, Void purple, Acid green).
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class DashFx {
    public static final Supplier<ParticleType<ColorParticleOption>> RING = reg("vfx_dash_ring"), GUST = reg("vfx_dash_gust");
    public static final int WIND = 0x8FD4FF, EMBER = 0xFF8A3C, SHOCK = 0xBFF6FF, VOID = 0xB070FF, ACID = 0x9BE84A;
    static final int TRAIL = 8;

    private DashFx() {
    }

    static void init() {   // loads the class so that both types are registered
    }

    private static Supplier<ParticleType<ColorParticleOption>> reg(String n) {
        return Vfx.TYPES.register(n, () -> new ParticleType<ColorParticleOption>(true) {
            @Override
            public com.mojang.serialization.MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        });
    }

    private static ParticleOptions of(Supplier<ParticleType<ColorParticleOption>> t, int rgb) {
        return ColorParticleOption.create(t.get(), 0xFF000000 | rgb);
    }

    /** The colour of this dash: what its combo does. */
    static int color(Player p) {
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        if (now - d.getLong("ctcEmberDash") <= TRAIL + 4 && d.getLong("ctcEmberDash") > 0) return EMBER;
        if (now - d.getLong("ctcDashShock") <= TRAIL + 4 && d.getLong("ctcDashShock") > 0) return SHOCK;
        if (Combos.armor(p, ChipType.KINETIC, ChipType.VOID)) return VOID;
        if (Combos.armor(p, ChipType.KINETIC, ChipType.ACID)) return ACID;
        return WIND;
    }

    private static void ring(ServerLevel l, Vec3 at, Vec3 dir, double size, int color) {
        l.sendParticles(of(RING, color), at.x, at.y, at.z, 0, dir.x * size, dir.y * size, dir.z * size, 1);
    }

    /** The start: the air cracks open behind the player. */
    public static void burst(ServerLevel l, Vec3 feet, Vec3 dir, int color, boolean second) {
        Vec3 c = feet.add(0, 0.9, 0).subtract(dir.scale(0.4));
        ring(l, c, dir, second ? 2.0 : 1.5, color);
        if (second) ring(l, c.subtract(dir.scale(0.5)), dir, 1.2, 0xFFFFFF);
        l.sendParticles(ParticleTypes.CLOUD, feet.x, feet.y + 0.2, feet.z, second ? 14 : 8, 0.25, 0.1, 0.25, 0.03);
    }

    /** One tick of the flight; n counts them from 0. */
    public static void trail(ServerLevel l, Vec3 feet, Vec3 dir, int color, boolean second, int n) {
        RandomSource r = l.random;
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        int gusts = second ? 4 : 3;
        for (int i = 0; i < gusts; i++) {   // around the body, never through its middle
            double a = (i + r.nextDouble() * 0.7) * Math.PI * 2 / gusts + n * 0.7, rad = 0.55 + r.nextDouble() * 0.3;
            Vec3 at = feet.add(0, 0.95 + Math.sin(a) * rad, 0).add(side.scale(Math.cos(a) * rad)).subtract(dir.scale(0.7 + r.nextDouble() * 0.6));
            l.sendParticles(of(GUST, i == 0 ? 0xFFFFFF : color), at.x, at.y, at.z, 0, dir.x, dir.y, dir.z, 1);
        }
        if (n % 3 == 2) ring(l, feet.add(0, 0.9, 0).subtract(dir.scale(0.6)), dir, (second ? 1.2 : 0.9) * (1 - n * 0.05), color);
        ParticleOptions extra = color == EMBER ? ParticleTypes.FLAME : color == SHOCK ? ParticleTypes.ELECTRIC_SPARK : color == VOID ? ParticleTypes.REVERSE_PORTAL : null;
        if (extra != null) l.sendParticles(extra, feet.x, feet.y + 0.8, feet.z, 4, 0.25, 0.4, 0.25, 0.02);
    }

    static void start(ServerPlayer p, Vec3 dir, boolean second) {
        var d = p.getPersistentData();
        d.putDouble("ctcDashX", dir.x);
        d.putDouble("ctcDashZ", dir.z);
        burst(p.serverLevel(), p.position(), dir, color(p), second);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.6f, second ? 2f : 1.7f);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BREEZE_JUMP, SoundSource.PLAYERS, second ? 0.7f : 0.45f, second ? 1.5f : 1.25f);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var d = p.getPersistentData();
        if (d.getLong("ctcDash") <= 0) return;
        long n = p.level().getGameTime() - d.getLong("ctcDash") - 1;
        if (n < 0 || n >= TRAIL || p.onGround() || !d.contains("ctcDashX")) return;
        trail(p.serverLevel(), p.position(), new Vec3(d.getDouble("ctcDashX"), 0, d.getDouble("ctcDashZ")), color(p), d.getInt("ctcDashN") == 2, (int) n);
    }
}
