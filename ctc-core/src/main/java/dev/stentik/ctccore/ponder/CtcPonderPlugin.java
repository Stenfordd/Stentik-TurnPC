package dev.stentik.ctccore.ponder;

import dev.stentik.ctccore.CtcCore;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

/** Ponder scenes (hold W over the block in a GUI), the same system Create uses. Ponder ships inside Create. */
public class CtcPonderPlugin implements PonderPlugin {
    public static void register() {
        PonderIndex.addPlugin(new CtcPonderPlugin());
    }

    @Override
    public String getModId() {
        return CtcCore.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(rl("ctccore:grand_cog"), rl("ctccore:grand_casing"), rl("ctccore:grand_glass"), rl("ctccore:grand_ring"), rl("ctccore:grand_bearing"))
                .addStoryBoard("grand_cog", CogScenes::building)
                .addStoryBoard("grand_cog", CogScenes::goods)
                .addStoryBoard("grand_cog", CogScenes::base);
        helper.forComponents(rl("ctccore:assembly_bay"), rl("ctccore:bay_plate"), rl("ctccore:bay_girder"), rl("ctccore:assembly_arm"), rl("ctccore:bay_crane"))
                .addStoryBoard("assembly_bay", BayScenes::building)
                .addStoryBoard("assembly_bay", BayScenes::using);
        helper.forComponents(rl("ctccore:sky_beacon"), rl("ctccore:seismic_drill"))
                .addStoryBoard("assembly_bay", BayScenes::using)
                .addStoryBoard("assembly_bay", BayScenes::building);
        helper.forComponents(rl("ctccore:chip_socket"), rl("ctccore:chip_socket_ii"), rl("ctccore:chip_socket_iii"), rl("ctccore:chip_socket_iv"), rl("ctccore:lead_lining"))
                .addStoryBoard("research_station", ResearchStationScenes::using);
        helper.forComponents(CtcCore.STATION.getId(), CtcCore.CASING.getId(), CtcCore.RESEARCH_GLASS.getId())
                .addStoryBoard("research_station", ResearchStationScenes::building)
                .addStoryBoard("research_station", ResearchStationScenes::using);
        helper.forComponents(rl("ctccore:tunnel_bore"), rl("ctccore:tunnel_plan"))
                .addStoryBoard("tunnel_bore_use", BoreScenes::using)
                .addStoryBoard("tunnel_bore_parts", BoreScenes::making)
                .addStoryBoard("assembly_bay", BayScenes::using);
        helper.forComponents(rl("ctccore:cutter_head"), rl("ctccore:void_chamber"), rl("ctccore:placer_array"), rl("ctccore:plan_reader"), rl("ctccore:drive_unit"), rl("ctccore:bore_frame"))
                .addStoryBoard("tunnel_bore_parts", BoreScenes::making);
        // 3.6: the Foundry, and everything that is made in it (VoidSteel itself comes from the KubeJS scripts of the pack, namespace ctc)
        java.util.List<ResourceLocation> foundry = new java.util.ArrayList<>();
        for (String id : new String[] { "foundry_core", "foundry_casing", "foundry_glass", "casting_table", "titanium_casing", "arc_core", "void_casing", "void_claw", "rift_core" }) foundry.add(rl("ctccore:" + id));
        helper.forComponents(foundry.toArray(new ResourceLocation[0]))
                .addStoryBoard("foundry", FoundryScenes::building)
                .addStoryBoard("foundry", FoundryScenes::casting);
        java.util.List<ResourceLocation> cast = new java.util.ArrayList<>(java.util.List.of(rl("ctccore:blank_mold"), rl("ctc:voidsteel_ore"), rl("ctc:raw_voidsteel"), rl("ctc:crushed_voidsteel"),
                rl("ctc:voidsteel_ingot"), rl("ctc:molten_voidsteel_bucket"), rl("ctc:voidsteel_sword"), rl("ctc:voidsteel_battle_axe"), rl("ctc:titanium_blade"), rl("ctc:tungsten_hammer"),
                rl("ctc:witherite_cleaver"), rl("ctc:martian_glaive"), rl("northstar:raw_tungsten_ore"), rl("northstar:tungsten_ingot"), rl("northstar:raw_titanium_ore")));
        for (var m : dev.stentik.ctccore.Foundry.MOLDS) cast.add(m.getId());
        for (String part : new String[] { "helmet", "chestplate", "leggings", "boots", "pickaxe", "axe", "shovel", "hoe" }) {
            cast.add(rl("ctccore:titanium_" + part));
            cast.add(rl("ctccore:tungsten_" + part));
            if (part.length() > 7 || part.equals("helmet") || part.equals("boots")) cast.add(rl("ctccore:cracked_voidsteel_" + part));
        }
        cast.add(rl("ctccore:titanium_bow"));
        helper.forComponents(cast.toArray(new ResourceLocation[0]))
                .addStoryBoard("foundry", FoundryScenes::casting)
                .addStoryBoard("foundry", FoundryScenes::building);
        helper.forComponents(chipIds())
                .addStoryBoard("chip_assembly", VoidsteelScenes::chips);
        helper.forComponents(rl("ctccore:void_tipped_arrow"), rl("ctccore:diamond_tipped_arrow"),
                        rl("ctccore:voidforge_template"), rl("ctccore:void_sigil"))
                .addStoryBoard("voidsteel_finishing", VoidsteelScenes::finishing);
    }

    private static ResourceLocation rl(String id) {
        return ResourceLocation.parse(id);
    }

    private static ResourceLocation[] chipIds() {
        java.util.List<ResourceLocation> out = new java.util.ArrayList<>();
        for (String s : new String[]{"blank_chip", "chip_socket", "chip_socket_ii", "chip_socket_iii", "chip_socket_iv", "compressed_redstone", "chip_scrap"}) out.add(rl("ctccore:" + s));
        for (String s : new String[]{"copper", "iron", "terra", "kinetic", "ember", "lunar", "martian", "mercury", "gravity", "dust",
                "acid", "flare", "void", "harbinger", "ignis", "leviathan", "remnant", "maledictus", "guardian", "lumber", "vein",
                "quarry", "harvest"}) out.add(rl("ctccore:" + s + "_chip"));
        for (String s : new String[]{"incomplete_blank_chip", "incomplete_chip", "incomplete_chip_socket"}) out.add(rl("ctc:" + s));
        return out.toArray(new ResourceLocation[0]);
    }
}
