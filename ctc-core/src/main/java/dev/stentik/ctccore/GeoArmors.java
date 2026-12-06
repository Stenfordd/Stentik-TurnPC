package dev.stentik.ctccore;

import java.util.function.Consumer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** 2.8: steel, titanium, tungsten and Voidsteel armor as GeckoLib 3D armor. Only loaded when GeckoLib is in the pack. */
public final class GeoArmors {
    private GeoArmors() {
    }

    static ArmorItem item(Holder<ArmorMaterial> material, ArmorItem.Type type, net.minecraft.world.item.Item.Properties props, String set) {
        return new Item(material, type, props, set);
    }

    public static class Item extends ArmorItem implements GeoItem {
        public final String set;
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        public Item(Holder<ArmorMaterial> material, Type type, Properties props, String set) {
            super(material, type, props);
            this.set = set;
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
            consumer.accept(new GeoRenderProvider() {
                private HumanoidModel<?> renderer;

                @Override
                public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(T entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<T> original) {
                    if (renderer == null) renderer = dev.stentik.ctccore.client.GeoArmorClient.renderer(set);
                    return renderer;
                }
            });
        }
    }
}
