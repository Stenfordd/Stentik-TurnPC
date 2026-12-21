package dev.stentik.ctccore.drive;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelData;
import dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer;
import dev.ryanhcode.sable.util.SableNBTUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * 3.1: moves a whole Create Aeronautics ship (a Sable sub-level) to another dimension. Only touched when Sable is loaded.
 *
 * The idea of a Dimensional Drive for Northstar and the order of the steps come from AeroStar by Gabriel Martire (BEGA),
 * a fork of Create: Northstar-Aeronautics Compatibility by Vladi-YT-Dev, both under the MIT License (see
 * META-INF/LICENSE_aerostar.txt). Written anew for Northstar 0.6.6 and Sable 2: the ship is built at the destination
 * first and only then removed at the start, so a failed jump costs nothing, and every jump leaves a backup file.
 */
public final class Ships {
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/ships");
    private static final int BACKUPS = 20;

    private Ships() {
    }

    // ------------------------------------------------------------------ lookups

    /** The ship that block belongs to, or null. */
    public static ServerSubLevel at(ServerLevel level, BlockPos pos) {
        return Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel s && !s.isRemoved() ? s : null;
    }

    /** Where a position inside a ship really is in the world (unchanged when it is not on a ship). */
    public static Vec3 world(Level level, Vec3 pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, pos);
    }

    public static double altitude(ServerSubLevel ship) {
        return ship.logicalPose().position().y;
    }

    /** Docked to another ship, or built with parts that are ships of their own (swivel bearings): these can't jump yet. */
    public static boolean connected(ServerSubLevel ship) {
        return SubLevelHelper.getConnectedChain(ship).size() > 1 || SubLevelHelper.getLoadingDependencyChain(ship).size() > 1;
    }

    public static boolean has(ServerSubLevel ship, Block block) {
        for (PlotChunkHolder h : ship.getPlot().getLoadedChunks()) {
            if (h.getChunk() == null) continue;
            for (LevelChunkSection s : h.getChunk().getSections())
                if (s != null && !s.hasOnlyAir() && s.maybeHas(b -> b.is(block))) return true;
        }
        return false;
    }

    /** Everybody standing or sitting on the ship. */
    public static List<ServerPlayer> crew(ServerSubLevel ship) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : ship.getLevel().players())
            if (Sable.HELPER.getTrackingOrVehicleSubLevel(p) == ship) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------ the jump

    private record Rider(UUID player, Vec3 local, CompoundTag seat) {
    }

    /** Moves the ship with everything on it. Returns the new ship, or null when nothing happened. */
    public static ServerSubLevel transfer(ServerSubLevel ship, ServerLevel to) {
        ServerLevel from = ship.getLevel();
        ServerSubLevelContainer source = SubLevelContainer.getContainer(from), target = SubLevelContainer.getContainer(to);
        if (from == to || source == null || target == null || ship.isRemoved() || connected(ship)) return null;

        CompoundTag tag = SubLevelSerializer.toData(ship, List.of()).fullTag().copy();
        Pose3d oldPose = SableNBTUtils.readPose3d(tag.getCompound("pose"));

        // everything that lives inside the ship: glue, contraptions, item frames, minecarts, seats
        List<Entity> inside = new ArrayList<>(), onDeck = new ArrayList<>();
        List<Rider> riders = new ArrayList<>();
        ListTag entities = new ListTag();
        for (ServerPlayer p : crew(ship)) {
            Entity seat = p.getVehicle();
            CompoundTag seatTag = null;
            if (seat != null && ship.getPlot().contains(seat.position())) {
                seatTag = new CompoundTag();
                if (!seat.save(seatTag)) seatTag = null;
                else seatTag.remove("Passengers");
            }
            Vec3 local = ship.getPlot().contains(p.position()) ? p.position() : oldPose.transformPositionInverse(p.position());
            riders.add(new Rider(p.getUUID(), local, seatTag));
        }
        for (Entity e : from.getAllEntities()) {
            if (e instanceof ServerPlayer || e.isRemoved()) continue;
            if (ship.getPlot().contains(e.position())) {
                inside.add(e);
                if (e.isPassenger() || e.hasPassenger(x -> x instanceof ServerPlayer)) continue;   // saved with its vehicle / its rider
                CompoundTag t = new CompoundTag();
                if (e.save(t)) entities.add(t);
            } else if (!e.isPassenger() && Sable.HELPER.getTrackingSubLevel(e) == ship) {
                onDeck.add(e);
            }
        }
        tag.put("ctc_entities", entities);
        backup(from.getServer(), ship, tag, from);

        double low = Math.max(0, oldPose.position().y - ship.boundingBox().minY());
        ServerSubLevel now = place(tag, to, oldPose.position().x, oldPose.position().z, low);
        if (now == null) return null;   // the old ship was not touched

        // from here on the ship exists at the destination: take the crew over, then remove the old one
        Pose3d pose = now.logicalPose();
        int dx = now.getPlot().getCenterBlock().getX() - ship.getPlot().getCenterBlock().getX();
        int dz = now.getPlot().getCenterBlock().getZ() - ship.getPlot().getCenterBlock().getZ();
        for (Entity e : onDeck) {
            Vec3 at = pose.transformPosition(oldPose.transformPositionInverse(e.position()).add(dx, 0, dz));
            e.changeDimension(new DimensionTransition(to, at, Vec3.ZERO, e.getYRot(), e.getXRot(), DimensionTransition.DO_NOTHING));
        }
        for (Rider r : riders) {
            ServerPlayer p = from.getServer().getPlayerList().getPlayer(r.player());
            if (p == null) continue;
            Vec3 local = r.local().add(dx, 0, dz), at = pose.transformPosition(local);
            p.stopRiding();
            p.teleportTo(to, at.x, at.y, at.z, p.getYRot(), p.getXRot());
            p.fallDistance = 0;
            CompoundTag seat = r.seat() == null ? null : r.seat().copy();
            if (seat != null) shift(seat, box(ship), dx, dz);
            HOLDS.add(new Hold(p.getUUID(), now, local, seat));
        }
        for (Entity e : inside) if (!e.isRemoved()) e.discard();
        source.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        LOG.info("Ship {} jumped {} -> {} with {} players", now.getUniqueId(), from.dimension().location(), to.dimension().location(), riders.size());
        return now;
    }

    /** Builds a saved ship (with its entities) in that dimension above x/z. Null when it did not work, then nothing is left behind. */
    private static ServerSubLevel place(CompoundTag saved, ServerLevel to, double x, double z, double low) {
        ServerSubLevelContainer target = SubLevelContainer.getContainer(to);
        CompoundTag tag = saved.copy();
        CompoundTag plot = tag.getCompound("plot");
        int log = plot.getInt("log_size"), side = 1 << target.getLogSideLength();
        int px = plot.getInt("plot_x"), pz = plot.getInt("plot_z"), nx = px, nz = pz;
        if (log != target.getLogPlotSize()) return null;
        // the same plot keeps every saved position valid; otherwise the first free one, and the positions are moved along
        if (px >= side || pz >= side || target.getOccupancy().get(target.getIndex(px, pz))) {
            nx = -1;
            search:
            for (int i = 0; i < side; i++)
                for (int j = 0; j < side; j++)
                    if (!target.getOccupancy().get(target.getIndex(i, j))) {
                        nx = i;
                        nz = j;
                        break search;
                    }
            if (nx < 0) return null;
        }
        int blocks = 1 << (log + 4), ox = target.getOrigin().x, oz = target.getOrigin().y;
        int dx = (nx - px) * blocks, dz = (nz - pz) * blocks;
        int[] box = { (px + ox) * blocks, (pz + oz) * blocks, blocks };
        if (dx != 0 || dz != 0) shift(tag, box, dx, dz);
        plot = tag.getCompound("plot");
        plot.putInt("plot_x", nx);
        plot.putInt("plot_z", nz);
        tag.remove("linear_velocity");
        tag.remove("angular_velocity");
        tag.remove("loading_dependencies");

        Pose3d pose = SableNBTUtils.readPose3d(tag.getCompound("pose"));
        Vec3 spot = freeSpot(to, target, x, z, low);
        pose.position().set(spot.x, spot.y, spot.z);
        tag.put("pose", SableNBTUtils.writePose3d(pose));
        UUID id = tag.getUUID("uuid");
        if (target.getSubLevel(id) != null) {
            id = UUID.randomUUID();
            tag.putUUID("uuid", id);
        }
        ListTag entities = tag.getList("ctc_entities", Tag.TAG_COMPOUND);
        tag.remove("ctc_entities");

        ServerSubLevel now = null;
        try {
            now = SubLevelSerializer.fullyLoad(to, new SubLevelData(id, new BoundingBox3d(spot.x - 1, spot.y - 1, spot.z - 1, spot.x + 1, spot.y + 1, spot.z + 1),
                    new Pose3d(pose), List.of(), tag));
        } catch (RuntimeException e) {
            LOG.error("Could not build the ship in {}", to.dimension().location(), e);
        }
        if (now == null || now.isRemoved()) {
            if (target.getSubLevel(id) instanceof ServerSubLevel half) target.removeSubLevel(half, SubLevelRemovalReason.REMOVED);
            return null;
        }
        for (Tag t : entities) {
            Entity e = EntityType.loadEntityRecursive((CompoundTag) t, to, x0 -> x0);
            if (e == null || !to.tryAddFreshEntityWithPassengers(e)) LOG.warn("Entity {} did not come along", ((CompoundTag) t).getString("id"));
        }
        return now;
    }

    /** High above the ground (or in the middle of the orbit), not inside another ship. */
    private static Vec3 freeSpot(ServerLevel to, ServerSubLevelContainer target, double x, double z, double low) {
        for (int tries = 0; tries < 32; tries++, x += 160) {
            double max = to.getWorldBorder().getSize() / 2 - 64;
            x = Math.clamp(x, to.getWorldBorder().getCenterX() - max, to.getWorldBorder().getCenterX() + max);
            z = Math.clamp(z, to.getWorldBorder().getCenterZ() - max, to.getWorldBorder().getCenterZ() + max);
            boolean free = true;
            for (ServerSubLevel s : target.getAllSubLevels()) {
                double ax = s.logicalPose().position().x - x, az = s.logicalPose().position().z - z;
                if (ax * ax + az * az < 128 * 128) free = false;
            }
            if (free) break;
        }
        to.getChunk(BlockPos.containing(x, 0, z));
        double y = Destinations.orbit(to.dimension()) ? 160
                : Math.max(300, to.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z)) + 100 + low);
        return new Vec3(x, y, z);
    }

    // ------------------------------------------------------------------ positions inside the saved ship

    private static int[] box(ServerSubLevel ship) {
        int blocks = 1 << (SubLevelContainer.getContainer(ship.getLevel()).getLogPlotSize() + 4);
        return new int[] { ship.getPlot().plotPos.x * blocks, ship.getPlot().plotPos.z * blocks, blocks };
    }

    private static boolean in(int[] box, double x, double z) {
        return x >= box[0] && x <= box[0] + box[2] && z >= box[1] && z <= box[1] + box[2];
    }

    /**
     * Blocks remember positions in many ways (tank controllers, glue, links). Ships live at coordinates around 20 million,
     * so any x/z pair inside this ship's own plot is such a position and moves along.
     */
    static void shift(CompoundTag tag, int[] box, int dx, int dz) {
        for (String[] k : KEYS) {
            if (!(tag.get(k[0]) instanceof net.minecraft.nbt.NumericTag a) || !(tag.get(k[1]) instanceof net.minecraft.nbt.NumericTag b)) continue;
            if (!in(box, a.getAsDouble(), b.getAsDouble())) continue;
            if (a.getId() == Tag.TAG_INT && b.getId() == Tag.TAG_INT) {
                tag.putInt(k[0], a.getAsInt() + dx);
                tag.putInt(k[1], b.getAsInt() + dz);
            } else if (a.getId() == Tag.TAG_DOUBLE && b.getId() == Tag.TAG_DOUBLE) {
                tag.putDouble(k[0], a.getAsDouble() + dx);
                tag.putDouble(k[1], b.getAsDouble() + dz);
            }
        }
        for (String key : List.copyOf(tag.getAllKeys())) {
            Tag t = shifted(tag.get(key), box, dx, dz);
            if (t != null) tag.put(key, t);
        }
    }

    private static final String[][] KEYS = { { "x", "z" }, { "X", "Z" }, { "TileX", "TileZ" } };

    /** Moves positions inside t; a new tag when it has to be replaced, else null. */
    private static Tag shifted(Tag t, int[] box, int dx, int dz) {
        if (t instanceof CompoundTag c) {
            shift(c, box, dx, dz);
        } else if (t instanceof net.minecraft.nbt.IntArrayTag a) {
            int[] v = a.getAsIntArray();
            if (v.length == 3 && in(box, v[0], v[2])) return new net.minecraft.nbt.IntArrayTag(new int[] { v[0] + dx, v[1], v[2] + dz });
        } else if (t instanceof net.minecraft.nbt.LongTag l) {
            BlockPos p = BlockPos.of(l.getAsLong());
            if (in(box, p.getX(), p.getZ())) return net.minecraft.nbt.LongTag.valueOf(p.offset(dx, 0, dz).asLong());
        } else if (t instanceof ListTag list) {
            if (list.size() == 3 && list.getElementType() == Tag.TAG_DOUBLE && in(box, list.getDouble(0), list.getDouble(2))) {
                list.set(0, net.minecraft.nbt.DoubleTag.valueOf(list.getDouble(0) + dx));
                list.set(2, net.minecraft.nbt.DoubleTag.valueOf(list.getDouble(2) + dz));
            } else if (list.size() == 3 && list.getElementType() == Tag.TAG_INT && in(box, list.getInt(0), list.getInt(2))) {
                list.set(0, net.minecraft.nbt.IntTag.valueOf(list.getInt(0) + dx));
                list.set(2, net.minecraft.nbt.IntTag.valueOf(list.getInt(2) + dz));
            } else {
                for (int i = 0; i < list.size(); i++) {
                    Tag n = shifted(list.get(i), box, dx, dz);
                    if (n != null) list.set(i, n);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ the first seconds after a jump

    /** Until the client has the ship, a player would fall through the deck: hold them there, then put them back on the seat. */
    private static final class Hold {
        final UUID player;
        final ServerSubLevel ship;
        final Vec3 local;
        final CompoundTag seat;
        int age;

        Hold(UUID player, ServerSubLevel ship, Vec3 local, CompoundTag seat) {
            this.player = player;
            this.ship = ship;
            this.local = local;
            this.seat = seat;
        }
    }

    private static final List<Hold> HOLDS = new ArrayList<>();
    private static final List<Runnable> JOBS = new ArrayList<>();

    /** Runs at the end of the tick: a ship must not vanish while its own blocks are ticking. */
    static void later(Runnable job) {
        JOBS.add(job);
    }

    static void tick(MinecraftServer server) {
        if (!JOBS.isEmpty()) {
            List<Runnable> now = List.copyOf(JOBS);
            JOBS.clear();
            now.forEach(Runnable::run);
        }
        for (Iterator<Hold> it = HOLDS.iterator(); it.hasNext();) {
            Hold h = it.next();
            h.age++;
            ServerPlayer p = server.getPlayerList().getPlayer(h.player);
            if (p == null || !p.isAlive() || h.ship.isRemoved() || p.level() != h.ship.getLevel()) {
                it.remove();
                continue;
            }
            p.fallDistance = 0;
            if (h.seat != null) {
                if (h.age < 15) continue;
                Entity seat = EntityType.loadEntityRecursive(h.seat, p.level(), e -> e);
                if (seat != null && ((ServerLevel) p.level()).addFreshEntity(seat)) p.startRiding(seat, true);
                it.remove();
            } else if (h.age % 5 == 0) {
                Vec3 at = h.ship.logicalPose().transformPosition(h.local);
                if (p.position().distanceToSqr(at) > 2.25 || h.age <= 10) p.teleportTo(at.x, at.y + 0.1, at.z);
                p.setDeltaMovement(Vec3.ZERO);
                if (h.age >= 40) it.remove();
            }
        }
    }

    static void clear() {
        HOLDS.clear();
        JOBS.clear();
    }

    // ------------------------------------------------------------------ backups

    private static Path folder(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("ctccore_ships");
    }

    private static void backup(MinecraftServer server, ServerSubLevel ship, CompoundTag tag, ServerLevel from) {
        try {
            Path dir = Files.createDirectories(folder(server));
            CompoundTag t = tag.copy();
            t.putString("ctc_from", from.dimension().location().toString());
            NbtIo.writeCompressed(t, dir.resolve(System.currentTimeMillis() + "-" + ship.getUniqueId().toString().substring(0, 8) + ".nbt"));
            List<String> all = backups(server);
            for (int i = BACKUPS; i < all.size(); i++) Files.deleteIfExists(dir.resolve(all.get(i) + ".nbt"));
        } catch (Exception e) {
            LOG.error("Ship backup failed", e);
        }
    }

    /** Names, newest first. */
    static List<String> backups(MinecraftServer server) {
        Path dir = folder(server);
        if (!Files.isDirectory(dir)) return List.of();
        try (var s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".nbt")).map(n -> n.substring(0, n.length() - 4))
                    .sorted(Comparator.reverseOrder()).toList();
        } catch (java.io.IOException e) {
            return List.of();
        }
    }

    static boolean restore(ServerLevel level, String name, Vec3 at) {
        if (!backups(level.getServer()).contains(name)) return false;
        try {
            CompoundTag tag = NbtIo.readCompressed(folder(level.getServer()).resolve(name + ".nbt"), NbtAccounter.unlimitedHeap());
            return place(tag, level, at.x, at.z, 0) != null;
        } catch (java.io.IOException e) {
            LOG.error("Ship backup {} is not readable", name, e);
            return false;
        }
    }
}
