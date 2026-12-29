package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.entity.Visibility;

/**
 * 3.5.4: the server crashed ("Exception ticking world", LongOpenHashSet) when the last player left the creative world: unloading a chunk
 * can put more chunks on the very list the game is walking through. It walks through a copy now; what is added meanwhile waits for the next tick.
 */
@Mixin(PersistentEntitySectionManager.class)
public abstract class EntityUnloadMixin {
    @Shadow @Final private LongSet chunksToUnload;
    @Shadow @Final private Long2ObjectMap<Visibility> chunkVisibility;

    @Shadow
    private boolean processChunkUnload(long pos) {
        throw new AssertionError();
    }

    @Inject(method = "processUnloads", at = @At("HEAD"), cancellable = true)
    private void ctc$unloadFromCopy(CallbackInfo ci) {
        ci.cancel();
        if (chunksToUnload.isEmpty()) return;
        long[] now;
        try {
            now = chunksToUnload.toLongArray();
        } catch (RuntimeException e) {
            return; // changed by another thread right now: next tick
        }
        for (long pos : now) {
            if (!chunksToUnload.contains(pos)) continue; // came back while the others were unloaded
            if (chunkVisibility.get(pos) != Visibility.HIDDEN || processChunkUnload(pos)) chunksToUnload.remove(pos);
        }
    }
}
