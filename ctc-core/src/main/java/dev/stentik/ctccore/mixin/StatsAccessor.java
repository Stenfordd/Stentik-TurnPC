package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatsCounter;

@Mixin(StatsCounter.class)
public interface StatsAccessor {
    @Accessor("stats") Object2IntMap<Stat<?>> ctc$stats();
}
