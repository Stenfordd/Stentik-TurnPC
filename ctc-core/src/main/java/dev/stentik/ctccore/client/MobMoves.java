package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.Map;

import dev.stentik.ctccore.Omen;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** 3.3: the move a mob is making right now (sent by the server with its attack), for the pose of its model. */
public final class MobMoves {
    private record Now(Omen.Move move, long from, int ticks) {}

    private static final Map<Integer, Now> NOW = new HashMap<>();

    private MobMoves() {
    }

    public static void play(Omen.Play p) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (NOW.size() > 100) NOW.clear();
        NOW.put(p.entity(), new Now(Omen.Move.values()[Mth.clamp(p.move(), 0, Omen.Move.values().length - 1)], level.getGameTime(), Math.max(1, p.ticks())));
    }

    static Omen.Move move(int entity) {
        Now n = NOW.get(entity);
        var level = Minecraft.getInstance().level;
        return n == null || level == null || level.getGameTime() - n.from > n.ticks + 6 || level.getGameTime() < n.from ? null : n.move;
    }

    /** 0..1 while it winds up (until the hit), then 1..2 on the way back. */
    static float progress(int entity, float partial) {
        Now n = NOW.get(entity);
        var level = Minecraft.getInstance().level;
        if (n == null || level == null) return 0;
        float t = level.getGameTime() - n.from + partial;
        return t <= n.ticks ? t / n.ticks : 1 + Math.min(1, (t - n.ticks) / 6);
    }
}
