package dev.stentik.ctccore.drive;

import java.util.List;

import dev.stentik.ctccore.Routes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** Where the Dimensional Drive can go, how high the ship has to be, and what is still locked (the same rules as for rockets). */
final class Destinations {
    private Destinations() {
    }

    static final ResourceKey<Level> ORBIT = northstar("earth_orbit"), MOON = northstar("moon"), MARS = northstar("mars"),
            VENUS = northstar("venus"), MERCURY = northstar("mercury");
    static final List<ResourceKey<Level>> ALL = List.of(Level.OVERWORLD, ORBIT, MOON, MARS, VENUS, MERCURY);

    private static ResourceKey<Level> northstar(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("northstar", path));
    }

    static boolean orbit(ResourceKey<Level> dim) {
        return dim.location().getPath().endsWith("orbit");
    }

    /** How high the ship must climb before the Drive fires. In orbit it can go at once. */
    static int altitude(ResourceKey<Level> from) {
        return orbit(from) ? Integer.MIN_VALUE : from == Level.OVERWORLD ? 1000 : 600;
    }

    static boolean needsNavigator(ResourceKey<Level> dim) {
        return dim == MARS || dim == VENUS || dim == MERCURY;
    }

    static boolean open(MinecraftServer server, ResourceKey<Level> dim) {
        return Routes.allowed(server, dim.location());
    }

    static ResourceKey<Level> next(ResourceKey<Level> now, ResourceKey<Level> here) {
        int i = Math.max(0, ALL.indexOf(now));
        do i = (i + 1) % ALL.size(); while (ALL.get(i) == here);
        return ALL.get(i);
    }

    static ResourceKey<Level> byName(String id) {
        for (ResourceKey<Level> k : ALL) if (k.location().toString().equals(id)) return k;
        return ORBIT;
    }

    static Component name(ResourceKey<Level> dim) {
        return Component.translatable("ctccore.drive.to." + dim.location().getPath());
    }
}
