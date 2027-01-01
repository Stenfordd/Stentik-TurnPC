package dev.stentik.ctccore;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/**
 * What the pack's own weapons and bows are repaired with (ingot clicked onto it, or the anvil). The weapons come from KubeJS
 * with a vanilla tier, so they only took iron, diamond or netherite; the bows took nothing at all. The old metal still works.
 */
public final class Repairs {
    static final Map<String, String> METAL = new HashMap<>(Map.of(
            "ctc:steel_saber", "createnuclear:steel_ingot",
            "ctc:titanium_blade", "#c:ingots/titanium",
            "ctc:tungsten_hammer", "northstar:tungsten_ingot",
            "ctc:martian_glaive", "northstar:martian_steel_ingot",
            "ctc:witherite_cleaver", "cataclysm:witherite_ingot",
            "ctc:voidsteel_sword", "ctc:voidsteel_ingot",
            "ctc:voidsteel_battle_axe", "ctc:voidsteel_ingot",
            "ctccore:titanium_bow", "#c:ingots/titanium",
            "ctccore:voidsteel_bow", "ctc:voidsteel_ingot"));

    public static boolean fits(ItemStack gear, ItemStack metal) {
        if (metal.isEmpty()) return false;
        String want = METAL.get(BuiltInRegistries.ITEM.getKey(gear.getItem()).toString());
        if (want == null) return false;
        if (want.startsWith("#")) return metal.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(want.substring(1))));
        return BuiltInRegistries.ITEM.getKey(metal.getItem()).toString().equals(want);
    }

    private Repairs() {}
}
