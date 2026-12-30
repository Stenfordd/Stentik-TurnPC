package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/** 3.7: what the Assembly Bay builds (data/ctccore/recipe/bay). blueprint = the file in assets/ctccore/machine with its pieces, energy = FE for all of it, time in ticks. */
public record BayRecipe(int order, String blueprint, List<FoundryRecipes.Part> parts, ItemStack result, int energy, int time) implements Recipe<SingleRecipeInput> {
    static final MapCodec<BayRecipe> MAP = RecordCodecBuilder.mapCodec(i -> i.group(Codec.INT.optionalFieldOf("order", 0).forGetter(BayRecipe::order), Codec.STRING.fieldOf("blueprint").forGetter(BayRecipe::blueprint),
            FoundryRecipes.Part.CODEC.listOf().fieldOf("parts").forGetter(BayRecipe::parts), ItemStack.STRICT_CODEC.fieldOf("result").forGetter(BayRecipe::result),
            Codec.INT.fieldOf("energy").forGetter(BayRecipe::energy), Codec.INT.fieldOf("time").forGetter(BayRecipe::time)).apply(i, BayRecipe::new));
    static final StreamCodec<RegistryFriendlyByteBuf, BayRecipe> STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT, BayRecipe::order, ByteBufCodecs.STRING_UTF8, BayRecipe::blueprint,
            FoundryRecipes.Part.STREAM.apply(ByteBufCodecs.list()), BayRecipe::parts, ItemStack.STREAM_CODEC, BayRecipe::result, ByteBufCodecs.VAR_INT, BayRecipe::energy, ByteBufCodecs.VAR_INT, BayRecipe::time, BayRecipe::new);

    /** In the order of the screen, the same on both sides. */
    public static List<RecipeHolder<BayRecipe>> all(Level l) {
        List<RecipeHolder<BayRecipe>> out = new ArrayList<>(l.getRecipeManager().getAllRecipesFor(FoundryRecipes.BAY.get()));
        out.sort(Comparator.<RecipeHolder<BayRecipe>>comparingInt(r -> r.value().order).thenComparing(r -> r.id().toString()));
        return out;
    }

    public static BayRecipe of(Level l, ResourceLocation id) {
        return id != null && l.getRecipeManager().byKey(id).orElse(null) instanceof RecipeHolder<?> h && h.value() instanceof BayRecipe r ? r : null;
    }

    @Override
    public boolean matches(SingleRecipeInput in, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider lookup) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider lookup) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return FoundryRecipes.BAY_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return FoundryRecipes.BAY.get();
    }
}
