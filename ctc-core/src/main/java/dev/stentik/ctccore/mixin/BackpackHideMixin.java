package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 2.8 Phase 3 fix: Sophisticated Backpacks' backpack is not drawn over a jetpack. */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedbackpacks.client.render.BackpackLayerRenderer", remap = false)
public abstract class BackpackHideMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$noBackpack(CallbackInfo ci) {
        if (dev.stentik.ctccore.client.WornHide.jetpack()) ci.cancel();
    }
}
