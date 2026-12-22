package dev.stentik.ctccore;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.flowpowered.math.vector.Vector3d;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.LineMarker;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.markers.POIMarker;
import de.bluecolored.bluemap.api.math.Color;
import de.bluecolored.bluemap.api.math.Line;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * 2.8.3, only loaded when BlueMap is installed: the players' bases (config/ctc_bases.json, edit and restart) and
 * the Wall with its gates as layers on the web map.
 */
final class BlueMapPlaces {
    private static final String DEFAULT = """
            [
              { "name": "DanBase",   "owners": "GigaBuch",          "flag": "lime",   "x": 590,  "y": 79,  "z": 2180 },
              { "name": "Bobkns",    "owners": "Stentik, Gabunka",  "flag": "pink",   "x": 971,  "y": 68,  "z": -2685 },
              { "name": "New Wales", "owners": "Hugh_Jass",         "flag": "orange", "x": 1000, "y": 123, "z": 402 }
            ]
            """;
    private static boolean hooked;

    private BlueMapPlaces() {
    }

    static void hook() {
        if (hooked) return;
        hooked = true;
        BlueMapAPI.onEnable(api -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) update(server);
        });
    }

    private static JsonArray bases() {
        try {
            Path p = FMLPaths.CONFIGDIR.get().resolve("ctc_bases.json");
            if (!Files.exists(p)) Files.writeString(p, DEFAULT);
            return JsonParser.parseString(Files.readString(p)).getAsJsonArray();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger("ctccore").warn("ctc_bases.json: {}", e.toString());
            return JsonParser.parseString(DEFAULT).getAsJsonArray();
        }
    }

    /** Names of the members of the FTB team that claimed the chunk (FTB Chunks, read by reflection; empty without it). */
    private static List<String> claimers(MinecraftServer server, ServerLevel level, int x, int z) {
        List<String> out = new ArrayList<>();
        try {
            Object api = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI").getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            Class<?> cdp = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
            Object pos = cdp.getConstructor(net.minecraft.resources.ResourceKey.class, int.class, int.class).newInstance(level.dimension(), x >> 4, z >> 4);
            Object chunk = null;
            for (var m : manager.getClass().getMethods())
                if (m.getName().equals("getChunk") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == cdp) chunk = m.invoke(manager, pos);
            if (chunk == null) return out;
            Object data = chunk.getClass().getMethod("getTeamData").invoke(chunk);
            Object team = data.getClass().getMethod("getTeam").invoke(data);
            @SuppressWarnings("unchecked")
            java.util.Collection<java.util.UUID> members = (java.util.Collection<java.util.UUID>) team.getClass().getMethod("getMembers").invoke(team);
            for (java.util.UUID id : members) {
                var profile = server.getProfileCache() == null ? java.util.Optional.<com.mojang.authlib.GameProfile>empty() : server.getProfileCache().get(id);
                profile.ifPresent(gp -> out.add(gp.getName()));
            }
        } catch (Throwable ignored) {
        }
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    static void update(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) return;
        BlueMapAPI.getInstance().ifPresent(api -> api.getWorld(level).ifPresent(world -> {
            JsonArray bases = bases();
            WallWorks wall = WallWorks.get(server);
            for (var map : world.getMaps()) {
                MarkerSet b = map.getMarkerSets().computeIfAbsent("ctc_bases",
                        k -> MarkerSet.builder().label("Bases").toggleable(true).defaultHidden(false).build());
                b.getMarkers().clear();
                int i = 0;
                for (var el : bases) {
                    JsonObject o = el.getAsJsonObject();
                    String name = o.get("name").getAsString();
                    int bx = o.get("x").getAsInt(), bz = o.get("z").getAsInt();
                    // the players: the FTB team that claimed the spot, else the "owners" written in the file
                    List<String> who = claimers(server, level, bx, bz);
                    if (who.isEmpty() && o.has("owners")) for (String n : o.get("owners").getAsString().split(",")) if (!n.isBlank()) who.add(n.trim());
                    b.getMarkers().put("base_" + i++, POIMarker.builder().label(name)
                            .detail("<b>" + name + "</b>" + (who.isEmpty() ? "" : "<br>" + String.join("<br>", who)))
                            .position(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble())
                            .icon(o.has("flag") ? "assets/ctc/base_" + o.get("flag").getAsString() + ".png" : "assets/ctc/base.png", 16, 16)
                            .maxDistance(100_000).build());
                }
                MarkerSet w = map.getMarkerSets().computeIfAbsent("ctc_wall",
                        k -> MarkerSet.builder().label("The Wall").toggleable(true).defaultHidden(false).build());
                w.getMarkers().clear();
                if (wall.started || wall.built) {
                    List<Vector3d> pts = new ArrayList<>();
                    for (int[] p : Wall.POINTS) pts.add(new Vector3d(p[0], 200, p[1]));
                    pts.add(new Vector3d(Wall.POINTS[0][0], 200, Wall.POINTS[0][1]));
                    w.getMarkers().put("wall", LineMarker.builder().label("The Wall").line(new Line(pts)).centerPosition()
                            .lineWidth(5).lineColor(new Color(200, 150, 60, 0.9f)).depthTestEnabled(false).listed(false).build());
                    int n = 1;
                    for (WallWorks.Gate g : wall.gates)
                        w.getMarkers().put("gate_" + n, POIMarker.builder().label("Wall Gate " + n++)
                                .position(g.x + 0.5, g.ground + 1, g.z + 0.5).icon("assets/ctc/gate.png", 16, 16).maxDistance(100_000).build());
                    n = 1;
                    for (WallBreach.Breach q : wall.breaches) {
                        var c = q.at(WallBreach.MID, q.floor + 1, 0);
                        w.getMarkers().put("passage_" + n, POIMarker.builder().label("Wall Passage " + n++)
                                .position(c.getX() + 0.5, c.getY(), c.getZ() + 0.5).icon("assets/ctc/gate.png", 16, 16).maxDistance(100_000).build());
                    }
                }
            }
        }));
    }
}
