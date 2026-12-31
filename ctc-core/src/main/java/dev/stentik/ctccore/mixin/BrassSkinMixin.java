package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.stentik.ctccore.client.BrassSkin;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** 3.6.1: while a grey screen of another mod is drawn, its pictures are taken from the brass copy and its dark writing is gold (see BrassSkin). */
@Mixin(GuiGraphics.class)
public abstract class BrassSkinMixin {
    @ModifyVariable(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private ResourceLocation ctc$brass(ResourceLocation tex) {
        return BrassSkin.swap(tex);
    }

    @ModifyVariable(method = { "drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;FFIZ)I",
            "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;FFIZ)I" }, at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int ctc$ink(int color) {
        return BrassSkin.ink(color);
    }

    @ModifyVariable(method = "fill(IIIII)V", at = @At("HEAD"), argsOnly = true, ordinal = 4, require = 0)
    private int ctc$box(int color) {
        return BrassSkin.box(color);
    }
}
