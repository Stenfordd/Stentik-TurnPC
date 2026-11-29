package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.simibubi.create.content.trains.entity.Train;

import net.minecraft.network.chat.Component;

/** Metro: a Create train whose name starts with [Metro] runs up to 68 blocks/s, corners faster and accelerates twice as hard. */
@Mixin(value = Train.class, remap = false)
public class MetroTrainMixin {
    @Shadow public Component name;

    private boolean ctc$metro() {
        return name != null && name.getString().regionMatches(true, 0, "[Metro]", 0, 7);
    }

    @Inject(method = "maxSpeed", at = @At("RETURN"), cancellable = true, require = 0)
    private void ctc$speed(CallbackInfoReturnable<Float> cir) {
        if (ctc$metro()) cir.setReturnValue(68f / 20f);
    }

    @Inject(method = "maxTurnSpeed", at = @At("RETURN"), cancellable = true, require = 0)
    private void ctc$turn(CallbackInfoReturnable<Float> cir) {
        if (ctc$metro()) cir.setReturnValue(40f / 20f);
    }

    @Inject(method = "acceleration", at = @At("RETURN"), cancellable = true, require = 0)
    private void ctc$accel(CallbackInfoReturnable<Float> cir) {
        if (ctc$metro()) cir.setReturnValue(cir.getReturnValueF() * 2);
    }
}
