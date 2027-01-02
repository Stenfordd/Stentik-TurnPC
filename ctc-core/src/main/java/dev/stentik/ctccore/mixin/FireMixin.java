package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.CogZone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 3.8: under the shield of a Grand Cog fire burns nothing and goes out, except on netherrack and the like. */
@Mixin(FireBlock.class)
public class FireMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void ctc$shield(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (CogZone.at(level, pos, CogZone.Bonus.SHIELD) <= 0) return;
        ci.cancel();
        if (!level.getBlockState(pos.below()).isFireSource(level, pos.below(), Direction.UP)) level.removeBlock(pos, false);
        else level.scheduleTick(pos, (FireBlock) (Object) this, 40);
    }
}
