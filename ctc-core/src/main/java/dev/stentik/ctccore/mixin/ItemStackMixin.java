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
    private static final ThreadLocal<Boolean> CTC$AGAIN = ThreadLocal.withInitial(() -> false);

    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$steelNeverBreaks(int amount, ServerLevel level, LivingEntity entity, Consumer<Item> onBreak, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;
        if (!self.isDamageableItem()) return;
        // 2.7 Steady Hands: part of the wear is skipped (the guard keeps the second call from rolling again)
        if (!CTC$AGAIN.get() && dev.stentik.ctccore.Mastery.tool(self) && amount > 0 && level != null) {
            int less = dev.stentik.ctccore.Mastery.wear(self, amount, level.getRandom());
            if (less < amount) {
                ci.cancel();
                if (less <= 0) return;
                CTC$AGAIN.set(true);
                try {
                    self.hurtAndBreak(less, level, entity, onBreak);
                } finally {
                    CTC$AGAIN.set(false);
                }
                return;
            }
        }
        if (!Chips22.sturdy(self)) return;
        int max = self.getMaxDamage();
        if (self.getDamageValue() + amount >= max - 1) {
            self.setDamageValue(max - 1);
            ci.cancel();
        }
    }
}
