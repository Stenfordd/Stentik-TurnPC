package dev.stentik.ctccore;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** 3.8 the ground a Grand Cog works for (the claimed chunks of the team that hang together with it) and everything it does there. */
@EventBusSubscriber(modid = CtcCore.MODID)
public final class CogZone {
    /** What it can do for the base. The order is the one in which it is paid. */
    public enum Bonus {
        LIGHT, SHIELD, SKY, FEET, GROWTH, REACH, SPEED(MobEffects.MOVEMENT_SPEED), HASTE(MobEffects.DIG_SPEED), RESISTANCE(MobEffects.DAMAGE_RESISTANCE), JUMP(MobEffects.JUMP), STRENGTH(MobEffects.DAMAGE_BOOST), REGENERATION(MobEffects.REGENERATION);

        public static final Bonus[] ALL = values();
        /** Null = it is for the ground, not a Beacon effect. */
        public final Holder<MobEffect> effect;

        Bonus() {
            this(null);
        }

        Bonus(Holder<MobEffect> e) {
            effect = e;
        }

        public int levels() {
            return effect == null || this == REGENERATION ? 1 : 2;
        }

        public int cost(int level) {
            return level <= 0 ? 0 : effect != null ? level == 1 ? CogConfig.EFFECT_ONE.get() : CogConfig.EFFECT_TWO.get() : this == GROWTH ? CogConfig.GROWTH_COST.get() : this == REACH ? CogConfig.REACH_COST.get() : CogConfig.AREA_COST.get();
        }
    }

    /** One Cog's ground; live = the level of every bonus that is paid right now. */
    static final class Ground {
        final BlockPos core;
        final LongOpenHashSet chunks;
        final int[] live = new int[Bonus.ALL.length];

        Ground(BlockPos core, LongOpenHashSet chunks) {
            this.core = core;
            this.chunks = chunks;
        }
    }

    private static final Map<ResourceKey<Level>, Map<BlockPos, Ground>> ALL = new ConcurrentHashMap<>();
    /** Client: the chunks of this world without rain. */
    private static volatile LongOpenHashSet dry = new LongOpenHashSet();

    private CogZone() {
    }

    // ------------------------------------------------------------------ whose ground

    private static Method chunkAt, teamData;
    private static java.lang.reflect.Constructor<?> dimPos;
    private static boolean missing;

    /** The team data that owns the chunk (FTB Chunks by reflection, like the bases on the web map), or null. */
    private static Object owner(Level l, int x, int z) {
        if (missing) return null;
        try {
            Object api = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI").getMethod("api").invoke(null), manager = api.getClass().getMethod("getManager").invoke(api);
            if (chunkAt == null) {
                Class<?> cdp = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
                dimPos = cdp.getConstructor(ResourceKey.class, int.class, int.class);
                for (Method m : manager.getClass().getMethods()) if (m.getName().equals("getChunk") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == cdp) chunkAt = m;
            }
            Object c = chunkAt.invoke(manager, dimPos.newInstance(l.dimension(), x, z));
            if (c == null) return null;
            if (teamData == null) teamData = c.getClass().getMethod("getTeamData");
            return teamData.invoke(c);
        } catch (ClassNotFoundException e) {
            missing = true;
            return null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** All chunks of the same team that touch each other, starting from the middle; without a claim 5 x 5 chunks. */
    static LongOpenHashSet chunks(Level l, BlockPos middle) {
        LongOpenHashSet out = new LongOpenHashSet();
        ChunkPos c = new ChunkPos(middle);
        Object team = owner(l, c.x, c.z);
        if (team == null) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) out.add(ChunkPos.asLong(c.x + x, c.z + z));
            return out;
        }
        ArrayDeque<ChunkPos> next = new ArrayDeque<>(List.of(c));
        out.add(c.toLong());
        int most = CogConfig.MOST_CHUNKS.get();
        while (!next.isEmpty() && out.size() < most) {
            ChunkPos p = next.poll();
            for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                int x = p.x + d[0], z = p.z + d[1];
                if (out.contains(ChunkPos.asLong(x, z)) || out.size() >= most || !team.equals(owner(l, x, z))) continue;
                out.add(ChunkPos.asLong(x, z));
                next.add(new ChunkPos(x, z));
            }
        }
        return out;
    }

    /** Another Cog that was there first and covers this place. */
    static boolean taken(Level l, BlockPos core, BlockPos middle) {
        var m = ALL.get(l.dimension());
        if (m == null) return false;
        for (Ground g : m.values()) if (!g.core.equals(core) && g.chunks.contains(ChunkPos.asLong(middle))) return true;
        return false;
    }

    static Ground set(Level l, BlockPos core, LongOpenHashSet chunks) {
        Ground g = new Ground(core.immutable(), chunks), old = ALL.computeIfAbsent(l.dimension(), k -> new ConcurrentHashMap<>()).put(g.core, g);
        if (old != null) System.arraycopy(old.live, 0, g.live, 0, g.live.length);
        send(l);
        return g;
    }

    static void drop(Level l, BlockPos core) {
        var m = ALL.get(l.dimension());
        if (m != null && m.remove(core) != null) send(l);
    }

    // ------------------------------------------------------------------ what is on here

    /** The level of a bonus at this place, 0 = none. */
    public static int at(Level l, BlockPos p, Bonus b) {
        if (l.isClientSide) return b == Bonus.SKY && dry.contains(ChunkPos.asLong(p)) ? 1 : 0;
        var m = ALL.get(l.dimension());
        if (m == null || m.isEmpty()) return 0;
        int n = 0;
        long c = ChunkPos.asLong(p);
        for (Ground g : m.values()) if (g.live[b.ordinal()] > n && g.chunks.contains(c)) n = g.live[b.ordinal()];
        return n;
    }

    /** No rain and no snow here. Called from the game's own weather. */
    public static boolean dry(Level l, BlockPos p) {
        return l.isClientSide ? dry.contains(ChunkPos.asLong(p)) : at(l, p, Bonus.SKY) > 0;
    }

    /** To the players: where no rain is drawn. */
    public record Dry(long[] chunks) implements CustomPacketPayload {
        public static final Type<Dry> TYPE = new Type<>(CtcCore.id("cog_dry"));
        public static final StreamCodec<FriendlyByteBuf, Dry> CODEC = StreamCodec.of((b, d) -> b.writeLongArray(d.chunks), b -> new Dry(b.readLongArray()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void handle(Dry d, net.neoforged.neoforge.network.handling.IPayloadContext c) {
        c.enqueueWork(() -> dry = new LongOpenHashSet(d.chunks));
    }

    private static Dry dryOf(Level l) {
        LongOpenHashSet s = new LongOpenHashSet();
        var m = ALL.get(l.dimension());
        if (m != null) for (Ground g : m.values()) if (g.live[Bonus.SKY.ordinal()] > 0) s.addAll(g.chunks);
        return new Dry(s.toLongArray());
    }

    static void send(Level l) {
        if (l instanceof ServerLevel s) PacketDistributor.sendToPlayersInDimension(s, dryOf(l));
    }

    private static void send(Player p) {
        if (p instanceof ServerPlayer s && s.connection != null && !(s instanceof net.neoforged.neoforge.common.util.FakePlayer)) PacketDistributor.sendToPlayer(s, dryOf(s.level()));
    }

    @SubscribeEvent
    public static void joined(PlayerEvent.PlayerLoggedInEvent e) {
        send(e.getEntity());
    }

    @SubscribeEvent
    public static void moved(PlayerEvent.PlayerChangedDimensionEvent e) {
        send(e.getEntity());
    }

    @SubscribeEvent
    public static void respawned(PlayerEvent.PlayerRespawnEvent e) {
        send(e.getEntity());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        ALL.clear();
    }

    // ------------------------------------------------------------------ light and shield

    @SubscribeEvent
    public static void spawn(MobSpawnEvent.PositionCheck e) {
        if (!(e.getEntity() instanceof Enemy) || e.getSpawnType() != MobSpawnType.NATURAL && e.getSpawnType() != MobSpawnType.PATROL) return;
        if (at(e.getEntity().level(), BlockPos.containing(e.getX(), e.getY(), e.getZ()), Bonus.LIGHT) > 0) e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    @SubscribeEvent
    public static void boom(ExplosionEvent.Detonate e) {
        if (!e.getLevel().isClientSide && !ALL.isEmpty()) e.getAffectedBlocks().removeIf(p -> at(e.getLevel(), p, Bonus.SHIELD) > 0);
    }

    @SubscribeEvent
    public static void grief(EntityMobGriefingEvent e) {
        if (e.getEntity() instanceof Enemy && !e.getEntity().level().isClientSide && at(e.getEntity().level(), e.getEntity().blockPosition(), Bonus.SHIELD) > 0) e.setCanGrief(false);
    }

    @SubscribeEvent
    public static void lightning(EntityJoinLevelEvent e) {
        if (e.getEntity() instanceof LightningBolt b && !e.getLevel().isClientSide && at(e.getLevel(), b.blockPosition(), Bonus.SHIELD) > 0) b.setVisualOnly(true);
    }

    @SubscribeEvent
    public static void raid(MobEffectEvent.Applicable e) {
        var i = e.getEffectInstance();
        if (i != null && i.is(MobEffects.RAID_OMEN) && !e.getEntity().level().isClientSide && at(e.getEntity().level(), e.getEntity().blockPosition(), Bonus.SHIELD) > 0) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    // ------------------------------------------------------------------ the players

    @SubscribeEvent
    public static void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && !p.level().isClientSide && at(p.level(), p.blockPosition(), Bonus.FEET) > 0) e.setCanceled(true);
    }

    private static void bonus(Player p, Holder<Attribute> a, String id, boolean on, double by, AttributeModifier.Operation how) {
        var i = p.getAttribute(a);
        if (i == null) return;
        var key = CtcCore.id(id);
        var is = i.getModifier(key);
        if (on ? is != null && is.amount() == by : is == null) return;
        i.removeModifier(key);
        if (on) i.addTransientModifier(new AttributeModifier(key, by, how));
    }

    @SubscribeEvent
    public static void player(PlayerTickEvent.Post e) {
        Player p = e.getEntity();
        if (p.level().isClientSide || (p.tickCount + p.getId()) % 20 != 0) return;
        Level l = p.level();
        BlockPos at = p.blockPosition();
        bonus(p, NeoForgeMod.SWIM_SPEED, "cog_swim", at(l, at, Bonus.FEET) > 0, .75, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        boolean far = at(l, at, Bonus.REACH) > 0;
        bonus(p, Attributes.BLOCK_INTERACTION_RANGE, "cog_reach", far, CogConfig.SPEC.isLoaded() ? CogConfig.REACH.get() : 0, AttributeModifier.Operation.ADD_VALUE);
        for (Bonus b : Bonus.ALL) {
            if (b.effect == null) continue;
            int n = at(l, at, b);
            if (n <= 0) continue;
            var has = p.getEffect(b.effect);
            if (has == null || has.getAmplifier() < n - 1 || has.getAmplifier() == n - 1 && has.getDuration() < 120 && !has.isInfiniteDuration()) p.addEffect(new MobEffectInstance(b.effect, 220, n - 1, true, false, true));
        }
    }

    /** The Beacon in the floor belongs to the Cog, its own screen stays closed. */
    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock e) {
        if (!(Machines.at(e.getLevel(), e.getPos()) instanceof CogBE) || !e.getLevel().getBlockState(e.getPos()).is(net.minecraft.world.level.block.Blocks.BEACON)) return;
        if (e.getEntity().isSecondaryUseActive() && !e.getItemStack().isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(Machines.use(e.getLevel(), e.getPos(), e.getEntity()));
    }
}
