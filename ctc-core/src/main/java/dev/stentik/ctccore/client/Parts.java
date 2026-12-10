package dev.stentik.ctccore.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.neoforge.client.model.data.ModelData;

/** 2.9: Gemini's JSON part models for the drill and the trophies, drawn by hand in their block entity renderers. */
public final class Parts {
    public static final String[] PLACES = { "wilds", "moon", "mars", "venus", "mercury", "end" };

    private Parts() {
    }

    public static List<String> all() {
        List<String> out = new ArrayList<>(List.of("seismic_drill_body", "seismic_drill_bit"));
        for (String p : PLACES) for (String part : new String[] { "base", "crystal", "shards" }) out.add("rift_trophy_" + p + "_" + part);
        return out;
    }

    public static ModelResourceLocation loc(String id) {
        return ModelResourceLocation.standalone(CtcCore.id("block/" + id));
    }

    static void draw(String id, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BakedModel m = Minecraft.getInstance().getModelManager().getModel(loc(id));
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null, m, 1f, 1f, 1f,
                light, overlay, ModelData.EMPTY, RenderType.cutout());
    }
}
