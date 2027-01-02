package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import dev.stentik.ctccore.CogZone;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;

/** 3.8: and nobody sees or hears rain or snow there. */
@Mixin(LevelRenderer.class)
public class RainLookMixin {
    @Shadow
    private ClientLevel level;

    @Redirect(method = { "renderSnowAndRain", "tickRain" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"), require = 0)
    private Biome.Precipitation ctc$dry(Biome biome, BlockPos pos) {
        return level != null && CogZone.dry(level, pos) ? Biome.Precipitation.NONE : biome.getPrecipitationAt(pos);
    }
}
