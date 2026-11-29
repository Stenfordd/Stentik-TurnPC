package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.flowpowered.math.vector.Vector3d;

import de.bluecolored.bluemap.api.BlueMapAPI;
import de.bluecolored.bluemap.api.markers.LineMarker;
import de.bluecolored.bluemap.api.markers.MarkerSet;
import de.bluecolored.bluemap.api.math.Color;
import de.bluecolored.bluemap.api.math.Line;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Only loaded when BlueMap is installed: shows ChainMap's chains as line markers ("Chains" layer on the web map). */
final class BlueMapChains {
    private static final String SET = "ctc_chains";
    private static boolean hooked;

    private BlueMapChains() {
    }

    static void hook() {
        if (hooked) return;
        hooked = true;
        BlueMapAPI.onEnable(api -> {
            var server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) for (ServerLevel l : server.getAllLevels()) update(l);
        });
    }

    static void update(ServerLevel level) {
        hook();
        BlueMapAPI.getInstance().ifPresent(api -> api.getWorld(level).ifPresent(world -> {
            Map<Long, List<Vec3>> chains = ChainMap.Data.get(level).chains;
            for (var map : world.getMaps()) {
                MarkerSet set = map.getMarkerSets().computeIfAbsent(SET,
                        k -> MarkerSet.builder().label("Chains").toggleable(true).defaultHidden(false).build());
                set.getMarkers().clear();
                chains.forEach((pos, pts) -> {
                    List<Vector3d> line = new ArrayList<>();
                    for (Vec3 v : pts) line.add(new Vector3d(v.x, v.y, v.z));
                    set.getMarkers().put("chain_" + pos, LineMarker.builder().label("Chain").line(new Line(line)).centerPosition()
                            .lineWidth(4).lineColor(new Color(58, 58, 64, 1f)).depthTestEnabled(true).listed(false).build());
                });
            }
        }));
    }
}
