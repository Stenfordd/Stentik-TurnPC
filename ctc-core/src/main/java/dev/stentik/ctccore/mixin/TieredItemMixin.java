package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.stentik.ctccore.Repairs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;

/** The pack's own weapons are repaired with the metal they are made of (see {@link Repairs}). */
@Mixin(TieredItem.class)
public class TieredItemMixin {
    @Inject(method = "isValidRepairItem", at = @At("HEAD"), cancellable = true)
    private void ctccore$ownMetal(ItemStack gear, ItemStack metal, CallbackInfoReturnable<Boolean> cir) {
        if (Repairs.fits(gear, metal)) cir.setReturnValue(true);
    }
}
