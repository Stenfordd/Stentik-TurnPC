package dev.stentik.ctccore;

import java.util.function.UnaryOperator;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * 2.9: Create's Schematicannon prints Sophisticated Storage chests and barrels in the wood (and colours) saved in the
 * schematic, not in the wood of whatever barrel it took from the chest. Only the look is kept: never the contents,
 * upgrades or settings, so nothing can be copied with a schematic.
 */
final class SchematicNbt {
    private static final String[] KEEP = { "id", "woodType", "materials", "mainColor", "accentColor" };

    private SchematicNbt() {
    }

    static void register() {
        try {
            var add = Class.forName("net.createmod.catnip.nbt.NBTProcessors").getMethod("addProcessor", BlockEntityType.class, UnaryOperator.class);
            UnaryOperator<CompoundTag> looks = tag -> {
                CompoundTag out = new CompoundTag();
                for (String k : KEEP) if (tag.contains(k)) out.put(k, tag.get(k).copy());
                return out;
            };
            int n = 0;
            for (var e : BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet()) {
                if (!e.getKey().location().getNamespace().equals("sophisticatedstorage")) continue;
                add.invoke(null, e.getValue(), looks);
                n++;
            }
            org.slf4j.LoggerFactory.getLogger("ctccore").info("Schematicannon keeps the wood of {} Sophisticated Storage block types", n);
        } catch (Throwable t) {
            org.slf4j.LoggerFactory.getLogger("ctccore").warn("Schematicannon wood fix not applied: {}", t.toString());
        }
    }
}
