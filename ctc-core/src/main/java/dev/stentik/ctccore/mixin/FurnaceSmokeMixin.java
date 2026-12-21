package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.PowerLook;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 3.0.1: a furnace on FE makes blue sparks instead of smoke and flames. */
@Mixin({ FurnaceBlock.class, SmokerBlock.class, BlastFurnaceBlock.class })
public abstract class FurnaceSmokeMixin {
    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$sparks(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (!state.getValue(AbstractFurnaceBlock.LIT) || PowerLook.power(level, pos) <= 0) return;
        ci.cancel();
        if (random.nextInt(3) != 0) return;
        Direction d = state.getValue(AbstractFurnaceBlock.FACING);
        double side = random.nextDouble() * 0.5 - 0.25;
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + d.getStepX() * 0.55 + d.getStepZ() * side, pos.getY() + 0.15 + random.nextDouble() * 0.3,
                pos.getZ() + 0.5 + d.getStepZ() * 0.55 + d.getStepX() * side, d.getStepX() * 0.3, 0.4, d.getStepZ() * 0.3);
    }
}
