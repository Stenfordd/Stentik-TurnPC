package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.stentik.ctccore.Chips22;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;

/** Mercury boots: sprint across water (sneak to sink). */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "canStandOnFluid", at = @At("RETURN"), cancellable = true, require = 0)
    private void ctc$waterWalk(FluidState fluid, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && fluid.is(FluidTags.WATER) && Chips22.waterWalk((LivingEntity) (Object) this)) cir.setReturnValue(true);
    }
}
