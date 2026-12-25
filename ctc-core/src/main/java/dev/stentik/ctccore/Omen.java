package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.3: attacks that are painted on the ground before they land. The client (client/OmenRenderer) draws the exact shape
 * and fills it up; when it is full, whoever still stands in it is hit. What you see is what is checked: one
 * {@link #inside} for both. Shapes: CIRCLE (a = radius), DONUT (a = safe hole, b = outer radius), CONE (a = radius,
 * b = half angle in degrees, 90 = half the arena), LINE (a = length, b = width, from the point along yaw),
 * WAVE (a = how far; a low wall that runs outwards during b ticks after the warning: jump over it).
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Omen {
    public enum Shape { CIRCLE, DONUT, CONE, LINE, WAVE }

    public static final int DANGER = 0xFFFF8A2C, SAFE = 0xFF58D8FF;

    private Omen() {
    }

    /** yaw in degrees like an entity's (0 = south); follow = entity id the mark moves with, or -1. */
    public record Mark(int shape, float x, float y, float z, float a, float b, float yaw, int color, int warn, int follow) implements CustomPacketPayload {
        public static final Type<Mark> TYPE = new Type<>(CtcCore.id("omen"));
        public static final StreamCodec<ByteBuf, Mark> CODEC = new StreamCodec<>() {
            @Override
            public Mark decode(ByteBuf b) {
                return new Mark(b.readByte(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readInt(), b.readShort(), b.readInt());
            }

            @Override
            public void encode(ByteBuf b, Mark m) {
                b.writeByte(m.shape).writeFloat(m.x).writeFloat(m.y).writeFloat(m.z).writeFloat(m.a).writeFloat(m.b).writeFloat(m.yaw).writeInt(m.color).writeShort(m.warn).writeInt(m.follow);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public Shape kind() {
            return Shape.values()[Math.max(0, Math.min(Shape.values().length - 1, shape))];
        }

        /** How long it is on screen. */
        public int life() {
            return kind() == Shape.WAVE ? warn + (int) b : warn;
        }

        /** The radius of a WAVE t ticks after its warning. */
        public float front(float t) {
            return a * Math.max(0, t) / Math.max(1, b);
        }
    }

    /** A body or an attack of a mob that its model plays (client/MobMoves): see {@link Move}. */
    public enum Move { SLAM, SWEEP, CAST, SPIN, POINT, ROAR, STAGGER, LEAP }

    public record Play(int entity, int move, int ticks) implements CustomPacketPayload {
        public static final Type<Play> TYPE = new Type<>(CtcCore.id("mob_move"));
        public static final StreamCodec<ByteBuf, Play> CODEC = new StreamCodec<>() {
            @Override
            public Play decode(ByteBuf b) {
                return new Play(b.readInt(), b.readByte(), b.readShort());
            }

            @Override
            public void encode(ByteBuf b, Play p) {
                b.writeInt(p.entity).writeByte(p.move).writeShort(p.ticks);
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(Mark m, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.OmenRenderer.add(m));
    }

    public static void handle(Play p, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.MobMoves.play(p));
    }

    public static void play(Entity e, Move move, int ticks) {
        if (e.level() instanceof ServerLevel) PacketDistributor.sendToPlayersTrackingEntity(e, new Play(e.getId(), move.ordinal(), ticks));
    }

    // ------------------------------------------------------------------ on the server

    private static final class Live {
        final ServerLevel level;
        final Mark mark;
        final Entity owner;
        final Consumer<ServerPlayer> hit;
        final Runnable then;
        final List<ServerPlayer> done = new ArrayList<>();
        final Object group;
        int t;

        Live(ServerLevel level, Mark mark, Entity owner, Object group, Consumer<ServerPlayer> hit, Runnable then) {
            this.level = level;
            this.mark = mark;
            this.owner = owner;
            this.group = group;
            this.hit = hit;
            this.then = then;
        }
    }

    /**
     * 3.4: the test players hardly felt a painted attack: tungsten or voidsteel armor with Protection leaves 1-2 of 13 damage.
     * Such a hit now always does at least this part of its full damage (Ward and Aegis still make it smaller).
     */
    private static float pierce;

    private static float piercing(Entity owner) {
        if (owner == null) return 0;
        if (owner instanceof HeraldForm) return 0.46f;
        if (owner instanceof HeraldEcho) return 0.4f;
        for (String tag : owner.getTags()) if (tag.equals("ctc_sky_boss")) return 0.38f;
        else if (tag.equals("ctc_high_boss")) return owner.getPersistentData().getInt("ctcTier") >= 3 ? 0.52f : 0.46f;
        if (owner instanceof CtcGeoMob m) return m.kind.champion() ? m.kind == CtcGeoMob.Kind.CAUSTIC_BREWER || m.kind == CtcGeoMob.Kind.HELIOS_ENGINE ? 0.44f : 0.4f
                : m.kind.mini ? 0.3f + 0.04f * Rifts.tier(m.level()) : m.kind.planet() || m.kind.boss ? 0.34f : 0.25f;
        return 0.25f;
    }

    /** A hit by a champion outside of a painted shape (a flare, the wrong half of the floor ...) that goes through armor like one. */
    public static void strike(Entity owner, ServerPlayer p, float amount) {
        pierce = piercing(owner);
        try {
            p.hurt(owner.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity) owner), amount);
        } finally {
            pierce = 0;
        }
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH)
    public static void through(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        if (pierce > 0 && event.getEntity() instanceof ServerPlayer) event.setNewDamage(Math.max(event.getNewDamage(), event.getOriginalDamage() * pierce));
    }

    private static final List<Live> LIVE = new ArrayList<>();
    private static final List<Object[]> LATER = new ArrayList<>();   // {level, time, group, Runnable}

    /** Paint it now, hit when it is full. {@code group} lets a fight take back everything it has painted. */
    public static void cast(ServerLevel l, Object group, Entity owner, Shape s, Vec3 at, double a, double b, double yaw, int color, int warn, Entity follow,
            Consumer<ServerPlayer> hit, Runnable then) {
        Mark m = new Mark(s.ordinal(), (float) at.x, (float) at.y, (float) at.z, (float) a, (float) b, (float) yaw, color, warn, follow == null ? -1 : follow.getId());
        LIVE.add(new Live(l, m, owner, group, hit, then));
        PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 80, m);
    }

    /** Something a fight wants to do in a few ticks; forgotten together with its marks. */
    public static void later(ServerLevel l, Object group, int ticks, Runnable what) {
        LATER.add(new Object[] { l, l.getGameTime() + ticks, group, what });
    }

    /** CI bot: what is painted right now. */
    public record Seen(Object key, Mark mark, int age, double x, double z) {}

    public static List<Seen> seen(ServerLevel l) {
        List<Seen> out = new ArrayList<>();
        for (Live x : LIVE) if (x.level == l) {
            Entity f = x.mark.follow < 0 ? null : l.getEntity(x.mark.follow);
            out.add(new Seen(x, x.mark, x.t, f == null ? x.mark.x : f.getX(), f == null ? x.mark.z : f.getZ()));
        }
        return out;
    }

    public static void cancel(Object group) {
        LIVE.removeIf(x -> x.group == group);
        LATER.removeIf(x -> x[2] == group);
    }

    /** Painted marks and everything still to come. */
    public static int planned(Object group) {
        int n = running(group);
        for (Object[] x : LATER) if (x[2] == group) n++;
        return n;
    }

    public static int running(Object group) {
        int n = 0;
        for (Live x : LIVE) if (x.group == group) n++;
        return n;
    }

    /** Is this point in the shape? front = the radius of a running WAVE. */
    public static boolean inside(Mark m, double ox, double oz, double x, double z, float front) {
        double dx = x - ox, dz = z - oz, d = Math.hypot(dx, dz);
        double yaw = Math.toRadians(m.yaw), fx = -Math.sin(yaw), fz = Math.cos(yaw);
        return switch (m.kind()) {
            case CIRCLE -> d <= m.a;
            case DONUT -> d >= m.a && d <= m.b;
            case CONE -> d <= m.a && (d < 0.4 || Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, (dx * fx + dz * fz) / d)))) <= m.b);
            case LINE -> {
                double along = dx * fx + dz * fz, side = Math.abs(dx * fz - dz * fx);
                yield along >= 0 && along <= m.a && side <= m.b / 2;
            }
            case WAVE -> Math.abs(d - front) <= 0.8;
        };
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Object[] x : List.copyOf(LATER)) if (((ServerLevel) x[0]).getGameTime() >= (long) x[1] && LATER.remove(x)) ((Runnable) x[3]).run();
        for (Live x : List.copyOf(LIVE)) {
            if (!LIVE.contains(x)) continue;   // taken back by one that landed in this tick
            if (x.owner != null && (x.owner.isRemoved() || x.owner instanceof net.minecraft.world.entity.LivingEntity e && !e.isAlive())) {
                LIVE.remove(x);
                continue;
            }
            x.t++;
            Mark m = x.mark;
            boolean wave = m.kind() == Shape.WAVE;
            if (x.t < m.warn) continue;
            Entity f = m.follow < 0 ? null : x.level.getEntity(m.follow);
            double ox = f == null ? m.x : f.getX(), oz = f == null ? m.z : f.getZ();
            for (ServerPlayer p : List.copyOf(x.level.players())) {
                if (!p.isAlive() || p.isSpectator() || p.isCreative() || x.done.contains(p)) continue;
                double up = p.getY() - m.y;
                if (up > (wave ? 0.55 : 4) || up < -2.5 || !inside(m, ox, oz, p.getX(), p.getZ(), m.front(x.t - m.warn))) continue;
                x.done.add(p);
                pierce = piercing(x.owner);
                try {
                    x.hit.accept(p);
                } finally {
                    pierce = 0;
                }
            }
            if (x.t >= m.life()) {
                LIVE.remove(x);
                if (x.then != null) x.then.run();
            }
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        LIVE.clear();
        LATER.clear();
    }

    /** CI: the shapes catch what they should. */
    static String selfTest() {
        Mark circle = new Mark(0, 0, 0, 0, 5, 0, 0, 0, 1, -1), donut = new Mark(1, 0, 0, 0, 5, 10, 0, 0, 1, -1), cone = new Mark(2, 0, 0, 0, 10, 45, 90, 0, 1, -1),
                line = new Mark(3, 0, 0, 0, 10, 2, 0, 0, 1, -1), wave = new Mark(4, 0, 0, 0, 20, 40, 0, 0, 1, -1);
        if (!inside(circle, 0, 0, 3, 3, 0) || inside(circle, 0, 0, 4, 4, 0)) return "circle";
        if (inside(donut, 0, 0, 1, 1, 0) || !inside(donut, 0, 0, 7, 0, 0)) return "donut";
        if (!inside(cone, 0, 0, -5, 1, 0) || inside(cone, 0, 0, 5, 1, 0)) return "cone: yaw 90 is west";
        if (!inside(line, 0, 0, 0.8, 9, 0) || inside(line, 0, 0, 0, -1, 0) || inside(line, 0, 0, 2, 5, 0)) return "line";
        if (!inside(wave, 0, 0, 10, 0, wave.front(20)) || inside(wave, 0, 0, 5, 0, wave.front(20))) return "wave";
        return null;
    }
}
