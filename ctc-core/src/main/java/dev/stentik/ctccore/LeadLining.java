package dev.stentik.ctccore;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/**
 * 2.9.2 Lead Lining: put into an armor piece at the Research Station (no chip slot used), the piece gives 25% of
 * Create Nuclear's Radiation Resistance, the same as one piece of its Anti Radiation Armor. A full set = immune.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class LeadLining {
    private LeadLining() {}

    public static final double RESISTANCE = 0.25;
    private static final ResourceLocation ATTRIBUTE = ResourceLocation.fromNamespaceAndPath("createnuclear", "generic.irradiated_resistance");

    public static boolean is(ItemStack stack) {
        return stack.is(Materials.LEAD_LINING.get());
    }

    public static boolean lined(ItemStack gear) {
        return Boolean.TRUE.equals(gear.get(CtcCore.LEAD_LINED.get()));
    }

    /** Armor that can take it: any armor piece (a body slot), not lined yet. */
    public static boolean fits(ItemStack gear) {
        return gear.getItem() instanceof ArmorItem;
    }

    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        if (!lined(s) || !(s.getItem() instanceof ArmorItem armor)) return;
        var attr = BuiltInRegistries.ATTRIBUTE.getHolder(ATTRIBUTE).orElse(null);
        if (attr == null) return;   // Create Nuclear missing: nothing to resist
        event.addModifier(attr, new AttributeModifier(CtcCore.id("lead_lining_" + armor.getType().getName()), RESISTANCE,
                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.bySlot(armor.getEquipmentSlot()));
    }
}
