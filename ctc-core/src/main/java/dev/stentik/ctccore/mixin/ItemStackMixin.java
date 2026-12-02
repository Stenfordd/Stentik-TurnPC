package dev.stentik.ctccore.mixin;

import java.util.function.Consumer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.Chips22;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Steel, Titanium and Tungsten gear never breaks: it stops at 1 durability and works again after a repair with steel ingots. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$steelNeverBreaks(int amount, ServerLevel level, LivingEntity entity, Consumer<Item> onBreak, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;
        if (!self.is(Chips22.STURDY) || !self.isDamageableItem()) return;
        int max = self.getMaxDamage();
        if (self.getDamageValue() + amount >= max - 1) {
            self.setDamageValue(max - 1);
            ci.cancel();
        }
    }
}
