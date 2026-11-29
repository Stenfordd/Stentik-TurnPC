package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

@Mixin(AbstractFurnaceBlockEntity.class)
public interface FurnaceAccessor {
    @Accessor("litTime") int ctc$litTime();
    @Accessor("litTime") void ctc$setLitTime(int v);
    @Accessor("litDuration") void ctc$setLitDuration(int v);
    @Accessor("cookingProgress") int ctc$progress();
    @Accessor("cookingProgress") void ctc$setProgress(int v);
    @Accessor("cookingTotalTime") int ctc$total();
}
