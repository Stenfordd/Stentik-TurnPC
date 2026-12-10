package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.renderer.entity.layers.CapeLayer;

/** 2.8 Phase 3 fix: no cape over a jetpack. */
@Mixin(CapeLayer.class)
public abstract class JetpackCapeMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$noCape(CallbackInfo ci) {
        if (dev.stentik.ctccore.client.WornHide.jetpack()) ci.cancel();
    }
}
