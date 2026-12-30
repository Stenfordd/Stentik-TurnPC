package dev.stentik.ctccore.jei;

import dev.stentik.ctccore.Bay;
import dev.stentik.ctccore.BayRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 3.7: what the Assembly Bay builds. */
public class BayCategory implements IRecipeCategory<BayRecipe> {
    public static final RecipeType<BayRecipe> TYPE = RecipeType.create("ctccore", "bay_assembly", BayRecipe.class);
    private final IDrawable icon, slot;

    BayCategory(IGuiHelper gui) {
        icon = gui.createDrawableItemStack(new ItemStack(Bay.CORE.get()));
        slot = gui.getSlotDrawable();
    }

    static void recipes(IRecipeRegistration r) {
        var level = Minecraft.getInstance().level;
        if (level != null) r.addRecipes(TYPE, BayRecipe.all(level).stream().map(h -> h.value()).toList());
    }

    @Override
    public RecipeType<BayRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.literal("Assembly Bay");
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 150;
    }

    @Override
    public int getHeight() {
        return 52;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, BayRecipe r, IFocusGroup f) {
        int i = 0;
        for (var p : r.parts()) {
            var stacks = java.util.Arrays.stream(p.ingredient().getItems()).map(s -> s.copyWithCount(p.count())).toList();
            b.addSlot(RecipeIngredientRole.INPUT, 1 + i % 5 * 19, 1 + i / 5 * 19).setBackground(slot, -1, -1).addItemStacks(stacks);
            i++;
        }
        b.addSlot(RecipeIngredientRole.OUTPUT, 129, 10).setBackground(slot, -1, -1).addItemStack(r.result());
    }

    @Override
    public void draw(BayRecipe r, IRecipeSlotsView s, GuiGraphics g, double mx, double my) {
        g.drawString(Minecraft.getInstance().font, "\u2192", 108, 14, 0x404040, false);
        g.drawString(Minecraft.getInstance().font, String.format(java.util.Locale.ROOT, "%,d FE, %d s", r.energy(), r.time() / 20), 1, 42, 0x606060, false);
    }
}
