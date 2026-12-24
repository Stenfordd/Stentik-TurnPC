package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * 3.3: not every seismic anomaly is the same crack any more. Each kind looks different, does something of its own while the
 * drill is defended and puts something extra into the Supply Crate:
 * a Rift (more of its ore), a Crystal Geode (circles that repair the drill), Old Works (coils that shoot at the mobs),
 * a Storm Eye (lightning that you can lead into the mobs) and a Skitter Nest (burrows that open next to the drill).
 */
public enum RiftKind {
    RIFT("Rift", 0xE8C8FF, "A plain rift with a rich deposit: extra ore in the crate."),
    GEODE("Crystal Geode", 0x9AE8FF, "Stand in the blue circles before they fill up: they repair the drill."),
    WORKS("Old Works", 0xFFB060, "The coils on the old towers shoot at the mobs. Fight close to them!"),
    STORM("Storm Eye", 0xFFF08A, "Lightning strikes the marked spots and hurts mobs too. Lead it into them!"),
    NEST("Skitter Nest", 0xB8F060, "Skitters dig themselves out near the drill. Watch the marked spots.");

    public final String label, hint;
    public final int color;

    RiftKind(String label, int color, String hint) {
        this.label = label;
        this.color = color;
        this.hint = hint;
    }

    /** RIFT for the ones from before 3.3. */
    public static RiftKind byName(String name) {
        for (RiftKind k : values()) if (k.name().equalsIgnoreCase(name)) return k;
        return RIFT;
    }

    /** The miniboss that likes this kind of place best (it comes every second time). */
    CtcGeoMob.Kind mini(RandomSource r) {
        CtcGeoMob.Kind[] all = { CtcGeoMob.Kind.TWIN_BORER, CtcGeoMob.Kind.RIFT_CALLER, CtcGeoMob.Kind.CORE_COLOSSUS };
        if (this == RIFT || r.nextBoolean()) return all[r.nextInt(3)];
        return this == WORKS ? all[0] : this == GEODE ? all[2] : all[1];
    }

    // ================= how it looks: added to the basin and the crack =================

    /** Where the coils stand on the towers of the Old Works, from the core. */
    private static List<BlockPos> coils(Rifts.Rift r) {
        List<BlockPos> out = new ArrayList<>();
        for (int a : new int[] { -1, 1 }) for (int b : new int[] { -1, 1 }) out.add(r.northSouth ? new BlockPos(r.x + b * 8, r.y + 7, r.z + a * 10) : new BlockPos(r.x + a * 10, r.y + 7, r.z + b * 8));
        return out;
    }

    void decorate(ServerLevel l, Rifts.Rift r, BlockState ridgeA, BlockState ridgeB, BlockState glassA, BlockState glassB, BlockState crystal, RandomSource rnd) {
        int f = Block.UPDATE_CLIENTS, y = r.y;
        java.util.function.BiFunction<Integer, Integer, BlockPos> at = (u, v) -> r.northSouth ? new BlockPos(r.x + v, 0, r.z + u) : new BlockPos(r.x + u, 0, r.z + v);
        switch (this) {
            case GEODE -> {   // two halves of a broken geode around the drill, open along the crack, at the bridge and at the top
                double ru = 15.5, rv = 12.5, rh = 12;
                for (int u = -16; u <= 16; u++)
                    for (int v = -13; v <= 13; v++)
                        for (int h = -3; h <= 12; h++) {
                            double e = Math.sqrt(u * u / (ru * ru) + v * v / (rv * rv) + h * h / (rh * rh));
                            if (e < 0.8 || e > 1.0 || Math.abs(v) < 5 || Math.abs(u) > 12) continue;
                            int gate = h < 5 ? 3 : 0;   // the way to the bridge
                            if (Math.abs(u) < gate) continue;
                            if (h > 6 + 3 * Math.sin(u * 0.9 + (v > 0 ? 1.7 : 0)) + (Math.abs(u) < 4 ? 1 : 0)) continue;   // a jagged edge
                            BlockState s = e > 0.94 ? (rnd.nextInt(4) == 0 ? ridgeB : ridgeA) : e > 0.87 ? Blocks.CALCITE.defaultBlockState()
                                    : rnd.nextInt(5) == 0 ? glassA : rnd.nextInt(7) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.AMETHYST_BLOCK.defaultBlockState();
                            l.setBlock(at.apply(u, v).atY(y + h), s, f);
                        }
                // big crystals that grow out of the ground inside
                for (int[] c : new int[][] { { -9, 5 }, { 9, -5 }, { -10, -4 }, { 10, 4 }, { 6, 7 }, { -6, -7 } }) {
                    int base = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.apply(c[0], c[1]).getX(), at.apply(c[0], c[1]).getZ());
                    if (base > y + 3) continue;
                    int hgt = 3 + rnd.nextInt(4);
                    for (int i = 0; i < hgt; i++) l.setBlock(at.apply(c[0] + (i > hgt / 2 ? Integer.signum(-c[0]) : 0), c[1]).atY(base + i), i == hgt - 1 ? glassB : i % 2 == 0 ? glassA : Blocks.AMETHYST_BLOCK.defaultBlockState(), f);
                    l.setBlock(at.apply(c[0], c[1] - Integer.signum(c[1])).atY(base), Blocks.AMETHYST_BLOCK.defaultBlockState(), f);
                }
            }
            case WORKS -> {   // four rusty towers with a coil on top, pipes between them and a broken boiler
                BlockState post = Blocks.EXPOSED_CUT_COPPER.defaultBlockState(), rust = Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(), bars = Blocks.IRON_BARS.defaultBlockState();
                for (BlockPos c : coils(r)) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        int base = Math.min(y, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX() + dx, c.getZ() + dz));
                        boolean corner = dx != 0 && dz != 0;
                        for (int yy = base - 1; yy <= y + 5; yy++) {
                            BlockPos p = new BlockPos(c.getX() + dx, yy, c.getZ() + dz);
                            if (corner) l.setBlock(p, rnd.nextInt(3) == 0 ? rust : post, f);
                            else if (dx == 0 && dz == 0) l.setBlock(p, Blocks.WAXED_COPPER_GRATE.defaultBlockState(), f);
                            else if (yy == y + 2) l.setBlock(p, rust, f);
                            else if (yy > base && rnd.nextInt(3) > 0) l.setBlock(p, bars, Block.UPDATE_ALL);
                        }
                        l.setBlock(new BlockPos(c.getX() + dx, y + 6, c.getZ() + dz), corner ? rust : Blocks.CUT_COPPER_SLAB.defaultBlockState(), f);
                    }
                    l.setBlock(c.below(), Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), f);
                    l.setBlock(c, Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), f);
                    l.setBlock(c.above(), Blocks.LIGHTNING_ROD.defaultBlockState(), f);
                }
                for (int side : new int[] { -1, 1 }) for (int u = -8; u <= 8; u++) {   // the pipe between two towers, broken in the middle
                    if (Math.abs(u) < 2 + rnd.nextInt(2)) continue;
                    BlockPos p = at.apply(u, side * 8).atY(y + 5);
                    if (l.getBlockState(p).canBeReplaced()) l.setBlock(p, u % 4 == 0 ? Blocks.OXIDIZED_COPPER.defaultBlockState() : Blocks.WEATHERED_COPPER.defaultBlockState(), f);
                    if (rnd.nextInt(5) == 0) for (int k = 1; k <= 1 + rnd.nextInt(2); k++) if (l.getBlockState(p.below(k)).isAir()) l.setBlock(p.below(k), Blocks.CHAIN.defaultBlockState(), f);
                }
            }
            case STORM -> {   // pieces of rock that hang in the air on chains, burnt ground and lightning rods
                for (int i = 0; i < 9; i++) {
                    double a = i * Math.PI * 2 / 9 + rnd.nextDouble() * 0.3, d = 9 + rnd.nextDouble() * 5;
                    int cx = r.x + (int) Math.round(Math.cos(a) * d), cz = r.z + (int) Math.round(Math.sin(a) * d), cy = y + 8 + rnd.nextInt(7);
                    double s = 1.4 + rnd.nextDouble() * 1.4;
                    for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 2; dy++) for (int dz = -3; dz <= 3; dz++) {
                        double e = Math.sqrt(dx * dx + dy * dy * (dy < 0 ? 0.55 : 1.6) + dz * dz) + rnd.nextDouble() * 0.4;
                        if (e > s) continue;
                        l.setBlock(new BlockPos(cx + dx, cy + dy, cz + dz), rnd.nextInt(6) == 0 ? glassA : rnd.nextInt(3) == 0 ? ridgeB : ridgeA, f);
                    }
                    if (i % 3 == 0) l.setBlock(l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(cx, 0, cz)), Blocks.LIGHTNING_ROD.defaultBlockState(), f);
                    else if (i % 3 == 1) for (int k = 1; k < 12; k++) {   // a chain down to the ground
                        BlockPos p = new BlockPos(cx, cy - (int) s - 1 - k, cz);
                        if (p.getY() <= y - 2 || !l.getBlockState(p).isAir() && k > 2) break;
                        l.setBlock(p, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, net.minecraft.core.Direction.Axis.Y), f);
                    }
                }
                for (int i = 0; i < 60; i++) {
                    BlockPos p = at.apply(rnd.nextInt(27) - 13, rnd.nextInt(19) - 9);
                    BlockPos g = p.atY(l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1);
                    if (g.getY() <= y - 1) l.setBlock(g, rnd.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK.defaultBlockState() : Blocks.COAL_BLOCK.defaultBlockState(), f);
                }
            }
            case NEST -> {   // four mounds with glowing eggs, and the growth between them
                for (int i = 0; i < 150; i++) {
                    BlockPos p = at.apply(rnd.nextInt(31) - 15, rnd.nextInt(21) - 10);
                    BlockPos g = p.atY(l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1);
                    if (g.getY() <= y - 1) l.setBlock(g, rnd.nextInt(4) == 0 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.SCULK.defaultBlockState(), f);
                }
                for (int[] c : mounds()) {
                    BlockPos m = at.apply(c[0], c[1]);
                    int g = Math.min(y - 1, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ()) - 1);
                    for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -1; dy <= 4; dy++) {
                        double e = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.5) + rnd.nextDouble() * 0.5;
                        BlockPos p = new BlockPos(m.getX() + dx, g + dy, m.getZ() + dz);
                        if (e > 4.6 || Math.hypot(p.getX() - r.x, p.getZ() - r.z) < 5) continue;
                        boolean hole = dy >= 2 && dx * dx + dz * dz <= 2;   // a burrow in the top
                        boolean egg = !hole && e > 3 && rnd.nextInt(6) == 0;
                        l.setBlock(p, hole ? Blocks.AIR.defaultBlockState() : dy == 1 && dx * dx + dz * dz <= 2 ? Blocks.SHROOMLIGHT.defaultBlockState()
                                : egg ? (rnd.nextBoolean() ? Blocks.VERDANT_FROGLIGHT : Blocks.OCHRE_FROGLIGHT).defaultBlockState()
                                : rnd.nextInt(5) == 0 ? Blocks.MOSS_BLOCK.defaultBlockState() : rnd.nextInt(4) == 0 ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.SCULK.defaultBlockState(), f);
                    }
                }
                // the ribs of something big that lies here, arching over the crack; the middle stays free for the drill
                for (int u : new int[] { -13, -9, -5, 5, 9, 13 }) for (int side : new int[] { -1, 1 }) {
                    int reach = Math.abs(u) > 11 ? 7 : 9;
                    for (int k = 0; k <= 22; k++) {
                        double a = Math.PI * 0.62 * k / 22;
                        int v = (int) Math.round(side * reach * Math.cos(a * 0.92)), h = (int) Math.round((reach - 1) * Math.sin(a));
                        if (side * v < 1) break;
                        BlockPos p = at.apply(u + (k > 14 ? Integer.signum(u) : 0), v).atY(y - 2 + h);
                        l.setBlock(p, Blocks.BONE_BLOCK.defaultBlockState(), f);
                        if (k < 8) l.setBlock(p.below(), Blocks.BONE_BLOCK.defaultBlockState(), f);
                    }
                }
            }
            default -> { }
        }
    }

    private static int[][] mounds() {
        return new int[][] { { -10, 6 }, { 10, 6 }, { -10, -6 }, { 10, -6 } };
    }

    // ================= what it does while the drill is defended =================

    /** The line for the panel, or null. */
    String alert(int t) {
        return this == GEODE && resonance(t) ? "Stand in the blue circle to repair the drill!" : null;
    }

    private static boolean resonance(int t) {
        int k = t % 520;
        return t > 300 && k >= 0 && k < 120;
    }

    void tick(ServerLevel l, Object group, BlockPos drill, Rifts.Rift rift, int t, List<Mob> mobs, IntConsumer repair, DrillMobs.SeismicHook hook) {
        Vec3 c = Vec3.atBottomCenterOf(drill);
        RandomSource r = l.random;
        switch (this) {
            case GEODE -> {
                if (t > 300 && t % 520 == 0) {
                    double a = r.nextDouble() * Math.PI * 2;
                    Vec3 at = DrillEvents.ground(l, c.add(Math.cos(a) * 6.5, 0, Math.sin(a) * 6.5));
                    l.playSound(null, drill, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 3f, 0.8f);
                    int[] n = { 0 };
                    Omen.cast(l, group, null, Omen.Shape.CIRCLE, at, 2.8, 0, 0, Omen.SAFE, 120, null, p -> {
                        n[0]++;
                        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                    }, () -> {
                        if (n[0] == 0) return;
                        repair.accept(10 + 4 * Math.min(4, n[0]));
                        l.playSound(null, drill, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 3f, 1.4f);
                        Fx.at(l, Fx.Shape.RING, c, 6f, 0xFF58D8FF, 24);
                        l.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 2, c.z, 40, 1.2, 1.5, 1.2, 0.05);
                    });
                }
            }
            case WORKS -> {
                if (rift == null || t < 60 || t % 15 != 0) return;
                List<BlockPos> coils = coils(rift);
                BlockPos coil = coils.get(t / 15 % coils.size());
                if (!l.getBlockState(coil).is(Blocks.WAXED_COPPER_BULB)) return;
                Vec3 from = Vec3.atCenterOf(coil);
                Mob best = null;
                for (Mob m : mobs) if (m.distanceToSqr(from) < 14 * 14 && (best == null || m.distanceToSqr(from) < best.distanceToSqr(from))) best = m;
                if (best == null) return;
                Vec3 to = best.position().add(0, best.getBbHeight() * 0.6, 0);
                Fx.shot(l, Fx.Shape.BOLT, from.add(0, 0.8, 0), to, 0.5f, 0xFFFFB060, 7);
                l.sendParticles(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, 10, 0.3, 0.4, 0.3, 0.1);
                l.playSound(null, coil, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 0.8f, 1.8f);
                best.invulnerableTime = 0;
                best.hurt(l.damageSources().magic(), 6);
            }
            case STORM -> {
                if (t < 200 || t % 130 != 0) return;
                List<Vec3> spots = new ArrayList<>();
                for (ServerPlayer p : l.players()) if (p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(c) < 30 * 30) spots.add(p.position());
                for (int i = 0; i < 2; i++) {
                    double a = r.nextDouble() * Math.PI * 2, q = 5 + r.nextDouble() * 9;
                    spots.add(DrillEvents.ground(l, c.add(Math.cos(a) * q, 0, Math.sin(a) * q)));
                }
                for (Vec3 at : spots) Omen.cast(l, group, null, Omen.Shape.CIRCLE, at, 2.6, 0, 0, 0xFFFFE860, 30, null, p -> p.hurt(l.damageSources().lightningBolt(), 9), () -> strike(l, at));
            }
            case NEST -> {
                if (t < 300 || t % 450 != 0 || !GeoMobs.available()) return;
                int n = Math.min(5, 2 + (int) l.players().stream().filter(p -> p.distanceToSqr(c) < 48 * 48).count() / 2);
                for (int i = 0; i < n; i++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    Vec3 at = DrillEvents.ground(l, c.add(Math.cos(a) * 8, 0, Math.sin(a) * 8));
                    Omen.cast(l, group, null, Omen.Shape.CIRCLE, at, 1.8, 0, 0, 0xFFB8F060, 34, null, p -> {
                        p.hurt(l.damageSources().generic(), 5);
                        p.push(0, 0.6, 0);
                        p.hurtMarked = true;
                    }, () -> {
                        l.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3, at.z, 14, 0.6, 0.3, 0.6, 0.02);
                        l.playSound(null, at.x, at.y, at.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.5f, 0.6f);
                        for (int k = 0; k < 2; k++) DrillMobs.skitter(l, at.add(k * 0.6 - 0.3, 0, 0), hook, null);
                    });
                }
            }
            default -> { }
        }
    }

    private static void strike(ServerLevel l, Vec3 at) {
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
        if (b != null) {
            b.moveTo(at);
            b.setVisualOnly(true);
            l.addFreshEntity(b);
        }
        for (Mob m : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.8, 3, 2.8), m -> m.getTags().contains(Seismic.RIFT_MOB)))
            m.hurt(l.damageSources().lightningBolt(), m.getMaxHealth() > 150 ? 16 : 26);
    }
}
