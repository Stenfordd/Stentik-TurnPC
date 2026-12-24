package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.client.PlayerPoses;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** 3.3: combat moves on top of the pose, also on top of Punchy! Moves (priority: later than its own). */
@Mixin(value = PlayerModel.class, priority = 3000)
public abstract class PlayerPoseMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;
    @Shadow @Final public ModelPart jacket;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"), require = 0)
    private void ctc$moves(LivingEntity e, float limb, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
        if (!(e instanceof Player p) || !PlayerPoses.apply(m, p, age)) return;
        leftSleeve.copyFrom(m.leftArm);
        rightSleeve.copyFrom(m.rightArm);
        leftPants.copyFrom(m.leftLeg);
        rightPants.copyFrom(m.rightLeg);
        jacket.copyFrom(m.body);
        m.hat.copyFrom(m.head);
    }
}
