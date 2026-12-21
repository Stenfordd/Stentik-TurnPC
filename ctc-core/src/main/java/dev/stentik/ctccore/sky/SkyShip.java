package dev.stentik.ctccore.sky;

import dev.ryanhcode.sable.Sable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where something on an airship (a Sable sub-level) really is in the world. Only touched when Sable is loaded. */
final class SkyShip {
    private SkyShip() {
    }

    static Vec3 world(Level level, Vec3 pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, pos);
    }
}
