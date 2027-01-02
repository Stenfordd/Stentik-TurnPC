package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.stentik.ctccore.CogZone;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** 3.8: it does not rain on the ground of a Grand Cog. */
@Mixin(Level.class)
public class RainMixin {
    @Inject(method = "isRainingAt", at = @At("HEAD"), cancellable = true)
    private void ctc$dry(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (CogZone.dry((Level) (Object) this, pos)) cir.setReturnValue(false);
    }
}
