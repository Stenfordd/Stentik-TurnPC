package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.client.SteamScreens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** 2.9: the brass look for crafting, furnaces and chests. Paints over the vanilla background (before the buttons) and draws its own labels. */
@Mixin(AbstractContainerScreen.class)
public abstract class SteamScreenMixin {
    @Inject(method = "renderBackground(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"), require = 0)
    private void ctc$steamBg(GuiGraphics g, int mouseX, int mouseY, float partial, CallbackInfo ci) {
        SteamScreens.background((AbstractContainerScreen<?>) (Object) this, g, mouseX, mouseY);
    }

    @Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$steamLabels(GuiGraphics g, int mouseX, int mouseY, CallbackInfo ci) {
        if (SteamScreens.labels((AbstractContainerScreen<?>) (Object) this, g)) ci.cancel();
    }
}
