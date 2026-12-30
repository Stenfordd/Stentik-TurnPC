package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 3.6 the Foundry's two kinds of recipes (data/ctccore/recipe/foundry): what melts into which metal, and what a mold makes of it. */
public final class FoundryRecipes {
    /** 100 mB are one ingot. floor = the floor of the Foundry that can melt it, time = ticks for one ingot at 64 RPM. */
    public enum Metal implements StringRepresentable {
        TITANIUM(1, 40, 0xC6D2E2, 0), WITHERITE(1, 60, 0x9C5A5A, 0), MARTIAN_STEEL(1, 60, 0xC0714E, 0), TUNGSTEN(2, 80, 0x7A8CA6, 1), VOIDSTEEL(3, 120, 0x9A6BE0, 2);

        /** look: which of the three glowing liquids it is (orange, white hot, violet). */
        public final int floor, time, color, look;

        Metal(int floor, int time, int color, int look) {
            this.floor = floor;
            this.time = time;
            this.color = color;
            this.look = look;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static final Codec<Metal> CODEC = StringRepresentable.fromEnum(Metal::values);
        public static final StreamCodec<io.netty.buffer.ByteBuf, Metal> STREAM = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], Metal::ordinal);
    }

    public enum Mold implements StringRepresentable {
        INGOT, PLATE, HELMET, CHESTPLATE, LEGGINGS, BOOTS, PICKAXE, AXE, SHOVEL, HOE, BLADE, HAMMER, BATTLE_AXE, BOW;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static final Codec<Mold> CODEC = StringRepresentable.fromEnum(Mold::values);
        public static final StreamCodec<io.netty.buffer.ByteBuf, Mold> STREAM = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], Mold::ordinal);
    }

    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, CtcCore.MODID);
    public static final Supplier<RecipeType<Melting>> MELTING = TYPES.register("foundry_melting", () -> RecipeType.simple(CtcCore.id("foundry_melting")));
    public static final Supplier<RecipeType<Casting>> CASTING = TYPES.register("foundry_casting", () -> RecipeType.simple(CtcCore.id("foundry_casting")));
    public static final Supplier<RecipeSerializer<Melting>> MELTING_SERIALIZER = CtcCore.SERIALIZERS.register("foundry_melting", () -> serializer(Melting.MAP, Melting.STREAM));
    public static final Supplier<RecipeSerializer<Casting>> CASTING_SERIALIZER = CtcCore.SERIALIZERS.register("foundry_casting", () -> serializer(Casting.MAP, Casting.STREAM));

    /** 3.7: the Assembly Bay's recipes. */
    public static final Supplier<RecipeType<BayRecipe>> BAY = TYPES.register("bay_assembly", () -> RecipeType.simple(CtcCore.id("bay_assembly")));
    public static final Supplier<RecipeSerializer<BayRecipe>> BAY_SERIALIZER = CtcCore.SERIALIZERS.register("bay_assembly", () -> serializer(BayRecipe.MAP, BayRecipe.STREAM));

    private FoundryRecipes() {
    }

    static void init() {
    }

    private static <T extends Recipe<?>> RecipeSerializer<T> serializer(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> stream) {
        return new RecipeSerializer<>() {
            @Override
            public MapCodec<T> codec() {
                return codec;
            }

            @Override
            public StreamCodec<RegistryFriendlyByteBuf, T> streamCodec() {
                return stream;
            }
        };
    }

    public record Melting(Ingredient ingredient, Metal metal, int amount) implements Recipe<SingleRecipeInput> {
        static final MapCodec<Melting> MAP = RecordCodecBuilder.mapCodec(i -> i.group(Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Melting::ingredient),
                Metal.CODEC.fieldOf("metal").forGetter(Melting::metal), Codec.INT.fieldOf("amount").forGetter(Melting::amount)).apply(i, Melting::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Melting> STREAM = StreamCodec.composite(Ingredient.CONTENTS_STREAM_CODEC, Melting::ingredient, Metal.STREAM, Melting::metal, ByteBufCodecs.VAR_INT, Melting::amount, Melting::new);

        /** Ticks at 64 RPM. */
        public int time() {
            return Math.max(10, metal.time * amount / 100);
        }

        @Override
        public boolean matches(SingleRecipeInput in, Level level) {
            return ingredient.test(in.item());
        }

        @Override
        public ItemStack assemble(SingleRecipeInput in, HolderLookup.Provider lookup) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canCraftInDimensions(int w, int h) {
            return true;
        }

        @Override
        public ItemStack getResultItem(HolderLookup.Provider lookup) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean isSpecial() {
            return true;   // not for the recipe book
        }

        @Override
        public RecipeSerializer<?> getSerializer() {
            return MELTING_SERIALIZER.get();
        }

        @Override
        public RecipeType<?> getType() {
            return MELTING.get();
        }
    }

    /** What has to lie in the mold before the metal goes in. */
    public record Part(Ingredient ingredient, int count) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(Part::ingredient),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Part::count)).apply(i, Part::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM = StreamCodec.composite(Ingredient.CONTENTS_STREAM_CODEC, Part::ingredient, ByteBufCodecs.VAR_INT, Part::count, Part::new);
    }

    public record Casting(Mold mold, Metal metal, int amount, List<Part> parts, ItemStack result) implements Recipe<SingleRecipeInput> {
        static final MapCodec<Casting> MAP = RecordCodecBuilder.mapCodec(i -> i.group(Mold.CODEC.fieldOf("mold").forGetter(Casting::mold), Metal.CODEC.fieldOf("metal").forGetter(Casting::metal),
                Codec.INT.fieldOf("amount").forGetter(Casting::amount), Part.CODEC.listOf().optionalFieldOf("parts", List.of()).forGetter(Casting::parts),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Casting::result)).apply(i, Casting::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Casting> STREAM = StreamCodec.composite(Mold.STREAM, Casting::mold, Metal.STREAM, Casting::metal, ByteBufCodecs.VAR_INT, Casting::amount,
                Part.STREAM.apply(ByteBufCodecs.list()), Casting::parts, ItemStack.STREAM_CODEC, Casting::result, Casting::new);

        /** Ticks: the metal runs in, then it cools down. */
        public int time() {
            return (mold == Mold.INGOT || mold == Mold.PLATE ? 60 : 160) * (metal.floor + 1) / 2;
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
            return CASTING_SERIALIZER.get();
        }

        @Override
        public RecipeType<?> getType() {
            return CASTING.get();
        }
    }

    public static Melting melting(Level l, ItemStack s) {
        if (s.isEmpty()) return null;
        for (RecipeHolder<Melting> r : l.getRecipeManager().getAllRecipesFor(MELTING.get())) if (r.value().ingredient.test(s)) return r.value();
        return null;
    }

    /** All castings in the order of the screen: by floor and metal, then by mold. The same on both sides. */
    public static List<RecipeHolder<Casting>> castings(Level l) {
        List<RecipeHolder<Casting>> out = new ArrayList<>(l.getRecipeManager().getAllRecipesFor(CASTING.get()));
        out.sort(Comparator.<RecipeHolder<Casting>>comparingInt(r -> r.value().metal.floor * 100 + r.value().metal.ordinal()).thenComparing(r -> r.value().mold).thenComparing(r -> r.id().toString()));
        return out;
    }

    public static Casting casting(Level l, ResourceLocation id) {
        return id != null && l.getRecipeManager().byKey(id).orElse(null) instanceof RecipeHolder<?> h && h.value() instanceof Casting c ? c : null;
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
