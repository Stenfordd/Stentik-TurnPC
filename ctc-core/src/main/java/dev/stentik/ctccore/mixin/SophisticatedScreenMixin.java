package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.client.SteamScreens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * 2.9.3: brass look for Sophisticated Storage. Their screen paints its own background (and the player inventory) in its
 * renderBg, after our usual hook, so the brass goes in there: after their background and slot grid, before their slot
 * overlays and the upgrade tabs. Missing mod or changed screen: nothing happens.
 */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase", remap = false)
public abstract class SophisticatedScreenMixin {
    @Inject(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
            at = @At(value = "INVOKE", target = "drawSlotOverlays(Lnet/minecraft/client/gui/GuiGraphics;)V"), require = 0, remap = false)
    private void ctc$brass(GuiGraphics g, float partial, int mouseX, int mouseY, CallbackInfo ci) {
        SteamScreens.sophisticatedBg((AbstractContainerScreen<?>) (Object) this, g);
    }
}
