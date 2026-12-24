package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.client.PlayerPoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** 3.3: combat moves on top of the vanilla pose, before sleeves, trousers and armor copy it. */
@Mixin(HumanoidModel.class)
public abstract class PlayerPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 0)
    private void ctc$moves(LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (e instanceof Player p && (Object) this instanceof PlayerModel<?>) PlayerPoses.apply((HumanoidModel<?>) (Object) this, p, age);
    }
}
