package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 2.8 Phase 3 fix: Create's goggles in the Curios slot are not drawn through a 3D helmet. */
@Pseudo
@Mixin(targets = "com.simibubi.create.compat.curios.GogglesCurioRenderer", remap = false)
public abstract class GogglesHideMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$noGoggles(CallbackInfo ci) {
        if (dev.stentik.ctccore.client.WornHide.geoHelmet()) ci.cancel();
    }
}
