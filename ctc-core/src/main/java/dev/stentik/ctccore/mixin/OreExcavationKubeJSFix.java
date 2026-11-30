package dev.stentik.ctccore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import net.neoforged.fml.ModList;

/**
 * Create Ore Excavation reads a flag ("is KubeJS Create loaded?") that its own mod constructor sets.
 * Mods are constructed in parallel, so KubeJS sometimes asks before the flag is set and both mods
 * register the same type wrapper: KubeJS fails to load and the game does not start.
 * Ask the mod list directly instead; it is complete before any mod is constructed.
 */
@Pseudo
@Mixin(targets = "com.tom.createores.kubejs.KubeJSExcavation", remap = false)
public class OreExcavationKubeJSFix {
    @Redirect(method = "registerTypeWrappers",
            at = @At(value = "FIELD", target = "Lcom/tom/createores/CreateOreExcavation;kubeJSCreate:Z", opcode = org.objectweb.asm.Opcodes.GETSTATIC),
            require = 0)
    private boolean ctc$kubeJSCreate() {
        return ModList.get().isLoaded("kubejs_create");
    }
}
