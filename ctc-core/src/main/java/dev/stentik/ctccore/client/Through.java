package dev.stentik.ctccore.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * For everything of ours drawn into the world. With Iris installed (a shader pack on or not) the game's buffers are swapped
 * and endBatch(type) is ignored: what was put there came a frame later and, depending on where you stood, not at all. And
 * after the particles nothing shows any more. So: our own buffers, drawn at once, right after the translucent blocks.
 */
public final class Through {
    public static final RenderLevelStageEvent.Stage STAGE = RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS;
    public static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));

    public static volatile boolean old;
    public static RenderLevelStageEvent.Stage stage() { return old ? RenderLevelStageEvent.Stage.AFTER_PARTICLES : STAGE; }
    public static MultiBufferSource.BufferSource buffers() { return old ? net.minecraft.client.Minecraft.getInstance().renderBuffers().bufferSource() : BUFFERS; }

    private Through() {
    }
}
