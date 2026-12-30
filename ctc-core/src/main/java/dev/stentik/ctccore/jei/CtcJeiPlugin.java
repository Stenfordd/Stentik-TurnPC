package dev.stentik.ctccore.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

@JeiPlugin
public class CtcJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("ctccore", "jei");
    }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime rt) {
        // 2.8: the removed Cataclysm weapons and armor are not shown
        java.util.List<ItemStack> gone = new java.util.ArrayList<>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(dev.stentik.ctccore.RemoveTagLoot.REMOVED_GEAR)
                .forEach(h -> gone.add(new ItemStack(h)));
        // 3.1: platinum does not grow in the world, and the creative thrusters are not for survival
        for (String id : new String[] { "platinum_ore", "deepslate_platinum_ore", "creative_thruster", "creative_vector_thruster" })
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("createpropulsion", id)).ifPresent(i -> gone.add(new ItemStack(i)));
        // 3.6: the Foundry casts them whole, there is no unfinished VoidSteel gear any more
        for (String id : new String[] { "voidsteel_sword", "voidsteel_battle_axe", "cracked_voidsteel_helmet", "cracked_voidsteel_chestplate", "cracked_voidsteel_leggings", "cracked_voidsteel_boots" })
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("ctc", "unfinished_" + id)).ifPresent(i -> gone.add(new ItemStack(i)));
        gone.add(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ctccore", "incomplete_tunnel_bore"))));   // 3.7: the Assembly Bay builds it
        gone.removeIf(ItemStack::isEmpty);
        if (!gone.isEmpty()) rt.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK, gone);
        // item finder: the ingredient under the mouse in the JEI list, bookmarks or an open recipe
        dev.stentik.ctccore.ItemFinderClient.jeiHovered = () -> {
            ItemStack s = pick(rt.getIngredientListOverlay().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK));
            if (s.isEmpty()) s = pick(rt.getBookmarkOverlay().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK));
            // 2.6: also an item in an open recipe (the JEI recipe screen)
            if (s.isEmpty()) s = pick(rt.getRecipesGui().getIngredientUnderMouse(mezz.jei.api.constants.VanillaTypes.ITEM_STACK));
            return s;
        };
    }

    private static ItemStack pick(Object o) {
        if (o instanceof ItemStack s) return s;
        if (o instanceof java.util.Optional<?> opt && opt.orElse(null) instanceof ItemStack s) return s;
        return ItemStack.EMPTY;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new WhereCategory(gui), new FoundryCategories.Melt(gui), new FoundryCategories.Cast(gui), new BayCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(WhereCategory.TYPE, WhereEntry.load());
        FoundryCategories.recipes(registration);
        BayCategory.recipes(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(Items.FILLED_MAP), WhereCategory.TYPE);
        registration.addRecipeCatalyst(new ItemStack(dev.stentik.ctccore.Foundry.CORE.get()), FoundryCategories.CASTING, FoundryCategories.MELTING);
        registration.addRecipeCatalyst(new ItemStack(dev.stentik.ctccore.Bay.CORE.get()), BayCategory.TYPE);
    }
}
