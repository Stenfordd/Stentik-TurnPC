package dev.stentik.ctccore.jei;

import dev.stentik.ctccore.Foundry;
import dev.stentik.ctccore.FoundryRecipes;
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

/** 3.6: what the Foundry melts and casts. */
public final class FoundryCategories {
    public static final RecipeType<FoundryRecipes.Melting> MELTING = RecipeType.create("ctccore", "foundry_melting", FoundryRecipes.Melting.class);
    public static final RecipeType<FoundryRecipes.Casting> CASTING = RecipeType.create("ctccore", "foundry_casting", FoundryRecipes.Casting.class);

    private FoundryCategories() {
    }

    static void recipes(IRecipeRegistration r) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        r.addRecipes(CASTING, FoundryRecipes.castings(level).stream().map(h -> h.value()).toList());
        r.addRecipes(MELTING, level.getRecipeManager().getAllRecipesFor(FoundryRecipes.MELTING.get()).stream().map(h -> h.value())
                .sorted(java.util.Comparator.comparing((FoundryRecipes.Melting m) -> m.metal())).toList());
    }

    private static void metal(GuiGraphics g, FoundryRecipes.Metal m, int mb, int x, int y) {
        var font = Minecraft.getInstance().font;
        g.fill(x, y, x + 12, y + 16, 0xFF2A2F3A);
        g.fill(x + 1, y + 1, x + 11, y + 15, 0xFF000000 | m.color);
        g.fill(x + 1, y + 1, x + 11, y + 3, 0x80FFFFFF);
        String n = mb % 100 == 0 ? String.valueOf(mb / 100) : String.valueOf(mb / 100.0);
        g.drawString(font, Component.translatable("ctccore.metal." + m.getSerializedName()), x + 16, y - 1, 0x404040, false);
        g.drawString(font, n + (mb == 100 ? " ingot" : " ingots"), x + 16, y + 9, 0x806020, false);
    }

    private static void floor(GuiGraphics g, FoundryRecipes.Metal m, int x, int y) {
        g.drawString(Minecraft.getInstance().font, switch (m.floor) { case 1 -> "Foundry"; case 2 -> "Foundry, second floor + FE"; default -> "Foundry, third floor + FE"; }, x, y, 0x606060, false);
    }

    static class Melt implements IRecipeCategory<FoundryRecipes.Melting> {
        private final IDrawable icon, slot;

        Melt(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(Foundry.CORE.get()));
            slot = gui.getSlotDrawable();
        }

        @Override public RecipeType<FoundryRecipes.Melting> getRecipeType() { return MELTING; }
        @Override public Component getTitle() { return Component.literal("Foundry: melting"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 150; }
        @Override public int getHeight() { return 32; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, FoundryRecipes.Melting r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.INPUT, 1, 1).setBackground(slot, -1, -1).addIngredients(r.ingredient());
        }

        @Override
        public void draw(FoundryRecipes.Melting r, IRecipeSlotsView s, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "\u2192", 24, 5, 0x404040, false);
            metal(g, r.metal(), r.amount(), 38, 1);
            floor(g, r.metal(), 1, 23);
        }
    }

    static class Cast implements IRecipeCategory<FoundryRecipes.Casting> {
        private final IDrawable icon, slot;

        Cast(IGuiHelper gui) {
            icon = gui.createDrawableItemStack(new ItemStack(Foundry.TABLE.get()));
            slot = gui.getSlotDrawable();
        }

        @Override public RecipeType<FoundryRecipes.Casting> getRecipeType() { return CASTING; }
        @Override public Component getTitle() { return Component.literal("Foundry: casting"); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 160; }
        @Override public int getHeight() { return 54; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder b, FoundryRecipes.Casting r, IFocusGroup f) {
            b.addSlot(RecipeIngredientRole.CATALYST, 1, 1).setBackground(slot, -1, -1).addItemStack(new ItemStack(Foundry.MOLDS.get(r.mold().ordinal()).get()));
            int x = 1;
            for (var p : r.parts()) {
                var stacks = java.util.Arrays.stream(p.ingredient().getItems()).map(s -> s.copyWithCount(p.count())).toList();
                b.addSlot(RecipeIngredientRole.INPUT, x, 23).setBackground(slot, -1, -1).addItemStacks(stacks);
                x += 19;
            }
            b.addSlot(RecipeIngredientRole.OUTPUT, 139, 23).setBackground(slot, -1, -1).addItemStack(r.result());
        }

        @Override
        public void draw(FoundryRecipes.Casting r, IRecipeSlotsView s, GuiGraphics g, double mx, double my) {
            metal(g, r.metal(), r.amount(), 26, 1);
            g.drawString(Minecraft.getInstance().font, "\u2192", 122, 27, 0x404040, false);
            floor(g, r.metal(), 1, 45);
        }
    }
}
