package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stentik.ctccore.Routes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 2.8: a Northstar rocket station will not assemble a rocket for Mars (or Venus / Mercury) before the route was charted
 * with the Navigation Data from the Seismic Drills.
 */
@Pseudo
@Mixin(targets = "com.lightning.northstar.block.tech.rocket_station.RocketStationBlockEntity", remap = false)
public class NorthstarRouteMixin {
    @Inject(method = "assemble", at = @At("HEAD"), cancellable = true, require = 0)
    private void ctc$route(CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof BlockEntity be) || !(be.getLevel() instanceof ServerLevel level)) return;
        ResourceLocation dim = null;
        try {
            Object dest = self.getClass().getField("destination").get(self);
            if (dest != null) dim = (ResourceLocation) dest.getClass().getMethod("dim").invoke(dest);
        } catch (ReflectiveOperationException | ClassCastException e) {
            return;
        }
        if (dim == null || Routes.allowed(level.getServer(), dim)) return;
        ci.cancel();
        for (ServerPlayer p : level.players())
            if (p.blockPosition().closerThan(be.getBlockPos(), 16))
                p.displayClientMessage(Component.literal(Routes.missing(dim)).withStyle(ChatFormatting.RED), false);
    }
}
