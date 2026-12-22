package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Powered furnaces (Power Chip) burn on FE instead of fuel and cook faster with Amplifiers. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceMixin {
    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void ctc$power(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be, CallbackInfo ci) {
        dev.stentik.ctccore.PoweredFurnace.tick(level, state, be);
        dev.stentik.ctccore.FurnaceMastery.before(be);
    }

    /** 2.8 Phase 3B: Furnace Mastery (faster, saves fuel, bonus output for ores and food). */
    @Inject(method = "serverTick", at = @At("TAIL"))
    private static void ctc$mastery(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be, CallbackInfo ci) {
        dev.stentik.ctccore.PoweredFurnace.light(level, pos, be);
        dev.stentik.ctccore.FurnaceMastery.after(level, pos, level.getBlockState(pos), be);
    }
}
