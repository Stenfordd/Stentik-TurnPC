package dev.stentik.ctccore.client;

import dev.stentik.ctccore.ChipType;
import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.GeoArmors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/**
 * 2.8 Phase 3 fixes: which entity is being drawn right now, so the cape and backpack layers can step aside for a
 * jetpack, and Create's goggles (Curios) for a 3D helmet.
 */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class WornHide {
    private static LivingEntity current;

    private WornHide() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    @SuppressWarnings("rawtypes")
    public static void pre(RenderLivingEvent.Pre event) {
        current = event.getEntity();
        // 2.8.2: under the 3D armour the skin's outer layer (hat, jacket, sleeves, trousers) would poke through it
        if (event.getEntity() instanceof net.minecraft.client.player.AbstractClientPlayer p
                && event.getRenderer().getModel() instanceof net.minecraft.client.model.PlayerModel<?> m) {
            if (p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof GeoArmors.Item) m.hat.visible = false;
            if (p.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GeoArmors.Item) {
                m.jacket.visible = false;
                m.leftSleeve.visible = false;
                m.rightSleeve.visible = false;
            }
            if (p.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof GeoArmors.Item) {
                m.leftPants.visible = false;
                m.rightPants.visible = false;
            }
        }
    }

    @SubscribeEvent
    @SuppressWarnings("rawtypes")
    public static void post(RenderLivingEvent.Post event) {
        current = null;
    }

    /** The one being drawn wears a jetpack (hide cape and backpack). */
    public static boolean jetpack() {
        return current != null && ChipType.has(current.getItemBySlot(EquipmentSlot.CHEST), ChipType.JETPACK);
    }

    /** The one being drawn wears one of the 3D (GeckoLib) helmets (hide the goggles). */
    public static boolean geoHelmet() {
        if (current == null) return false;
        ItemStack h = current.getItemBySlot(EquipmentSlot.HEAD);
        return h.getItem() instanceof GeoArmors.Item;
    }
}
