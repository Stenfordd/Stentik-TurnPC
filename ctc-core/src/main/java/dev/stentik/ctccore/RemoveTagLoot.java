package dev.stentik.ctccore;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** 2.8: takes every item of a tag out of all loot (the Cataclysm weapons and armor, ctccore:removed_gear). */
public class RemoveTagLoot extends LootModifier {
    public static final TagKey<Item> REMOVED_GEAR = TagKey.create(Registries.ITEM, CtcCore.id("removed_gear"));
    public static final MapCodec<RemoveTagLoot> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(m -> m.tag)).apply(i, RemoveTagLoot::new));

    private final TagKey<Item> tag;

    public RemoveTagLoot(LootItemCondition[] conditions, TagKey<Item> tag) {
        super(conditions);
        this.tag = tag;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        loot.removeIf(s -> s.is(tag));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
