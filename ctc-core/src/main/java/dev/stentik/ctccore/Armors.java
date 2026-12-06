package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One armor set per tier metal, next to the weapons. Each full set has its own bonus. */
public final class Armors {
    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, CtcCore.MODID);
    public static final List<DeferredItem<?>> ALL = new ArrayList<>();
    /** 2.8: with GeckoLib in the pack, these sets render as 3D GeckoLib armor (assets/ctccore/geo/armor). */
    public static final boolean GEO = net.neoforged.fml.ModList.get().isLoaded("geckolib");
    public static final List<String> GEO_SETS = List.of("steel", "titanium", "tungsten", "voidsteel");

    /** Whether this stack is a piece of the GeckoLib armor (checked by id, no GeckoLib classes). */
    public static boolean geo(net.minecraft.world.item.ItemStack s) {
        if (!GEO || !(s.getItem() instanceof ArmorItem)) return false;
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        for (String set : GEO_SETS) if (id.startsWith("ctccore:" + set + "_")) return true;
        return false;
    }
    public static final Map<String, DeferredItem<ArmorItem>[]> SETS = new java.util.LinkedHashMap<>();

    private static Ingredient repair(String id) {
        if (id.startsWith("#")) return Ingredient.of(TagKey.create(Registries.ITEM, ResourceLocation.parse(id.substring(1))));
        return Ingredient.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    @SuppressWarnings("unchecked")
    private static void set(String name, int helmet, int chest, int legs, int boots, float toughness, float knockback, int durability, String repairId) {
        DeferredHolder<ArmorMaterial, ArmorMaterial> material = MATERIALS.register(name, () -> new ArmorMaterial(
                Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                    m.put(ArmorItem.Type.HELMET, helmet); m.put(ArmorItem.Type.CHESTPLATE, chest);
                    m.put(ArmorItem.Type.LEGGINGS, legs); m.put(ArmorItem.Type.BOOTS, boots); m.put(ArmorItem.Type.BODY, chest);
                }), 12, SoundEvents.ARMOR_EQUIP_IRON, () -> repair(repairId),
                List.of(new ArmorMaterial.Layer(CtcCore.id(name))), toughness, knockback));
        ArmorItem.Type[] types = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
        String[] suffix = { "helmet", "chestplate", "leggings", "boots" };
        DeferredItem<ArmorItem>[] items = new DeferredItem[4];
        for (int i = 0; i < 4; i++) {
            ArmorItem.Type type = types[i];
            items[i] = CtcCore.ITEMS.register(name + "_" + suffix[i],
                    () -> GEO && GEO_SETS.contains(name) ? GeoArmors.item(material, type, new Item.Properties().durability(type.getDurability(durability)), name)
                            : new ArmorItem(material, type, new Item.Properties().durability(type.getDurability(durability))));
            ALL.add(items[i]);
        }
        SETS.put(name, items);
    }

    static {
        set("steel", 2, 7, 5, 2, 0.5f, 0.0f, 22, "createnuclear:steel_ingot");
        set("titanium", 3, 8, 7, 3, 2.5f, 0.0f, 30, "#c:ingots/titanium");
        set("tungsten", 3, 9, 8, 3, 3.5f, 0.15f, 38, "northstar:tungsten_ingot");
        set("voidsteel", 4, 9, 7, 4, 3.5f, 0.1f, 40, "ctc:voidsteel_ingot");
    }

    static void init() {}

    /** Armor from other mods that gets a set bonus too (Northstar already has Martian Steel armor, so we do not add our own). */
    private static final Map<String, String[]> OTHER = Map.of("martian", new String[] { "northstar:martian_steel_helmet",
            "northstar:martian_steel_chestplate", "northstar:martian_steel_leggings", "northstar:martian_steel_boots" });

    private static boolean isId(ItemStack stack, String id) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(id);
    }

    /** The full set a player wears ("steel", "titanium", "tungsten", "voidsteel", "martian"), or null. */
    public static String fullSet(Player player) {
        String found = null;
        EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
        for (var e : SETS.entrySet()) {
            boolean all = true;
            for (int i = 0; i < 4; i++) if (!player.getItemBySlot(slots[i]).is(e.getValue()[i].get())) { all = false; break; }
            if (all) found = e.getKey();
        }
        for (var e : OTHER.entrySet()) {
            boolean all = true;
            for (int i = 0; i < 4; i++) if (!isId(player.getItemBySlot(slots[i]), e.getValue()[i])) { all = false; break; }
            if (all) found = e.getKey();
        }
        return found;
    }

    /** Called every 2 seconds from the chip tick. */
    static void setBonus(Player player) {
        String set = fullSet(player);
        if (set == null) return;
        // 2.8: each tier keeps the bonuses of the tiers below it (steel -> titanium -> tungsten -> voidsteel); Martian Steel stands apart
        if (set.equals("martian")) {
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, true));
            return;
        }
        int tier = List.of("steel", "titanium", "tungsten", "voidsteel").indexOf(set);
        if (tier >= 0) player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 100, 0, true, false, true));
        if (tier >= 1) player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0, true, false, true));
        if (tier >= 2) player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0, true, false, true));
        if (tier >= 3) player.fallDistance = 0;
    }

    /** "Full set: ..." line for the tooltip, or null. */
    public static String bonusKey(ItemStack stack) {
        for (var e : SETS.entrySet()) {
            for (var item : e.getValue()) if (stack.is(item.get())) return "ctccore.armor." + e.getKey() + ".bonus";
        }
        for (var e : OTHER.entrySet()) {
            for (String id : e.getValue()) if (isId(stack, id)) return "ctccore.armor." + e.getKey() + ".bonus";
        }
        return null;
    }

    public static Holder<ArmorMaterial> material(String name) {
        return BuiltInRegistries.ARMOR_MATERIAL.getHolder(CtcCore.id(name)).orElseThrow();
    }
}
