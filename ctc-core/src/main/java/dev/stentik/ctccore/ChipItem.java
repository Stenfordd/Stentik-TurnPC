package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class ChipItem extends Item {
    public final ChipType type;

    public ChipItem(ChipType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (relic(stack)) lines.add(Component.literal("Relic: +1 level in the gear it goes into (up to V)").withStyle(ChatFormatting.GOLD));
        if (type.legacy()) {   // 2.9.2: old chip, no recipe; implanted it goes in as a Terra Chip
            lines.add(Component.translatable("ctccore.chip.legacy").withStyle(ChatFormatting.RED));
            lines.add(Component.translatable("ctccore.chip.legacy_terra").withStyle(s -> s.withColor(ChipType.TERRA.color)));
            lines.add(Component.translatable("ctccore.chip.hint_basic").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        lines.add(Component.translatable(type.basic() ? "ctccore.chip.hint_basic" : "ctccore.chip.hint").withStyle(ChatFormatting.DARK_GRAY));
        String[] parts = type.leveled() ? new String[] { "weapon", "helmet", "chest", "legs", "boots", "tool" } : new String[] { "weapon", "armor", "tool" };
        for (String part : parts) {
            lines.add(Component.translatable("ctccore.gear." + part).withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(": "))
                    .append(Component.translatable("ctccore.chip." + type.id + "." + part).withStyle(s -> s.withColor(type.color))));
        }
        if (type.leveled()) lines.add(Component.translatable("ctccore.chip.stack_hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return type.boss || relic(stack);
    }

    /** 2.8: Relic chips come only from Seismic Drill crates. */
    public static boolean relic(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(CtcCore.RELIC.get()));
    }

    public static ItemStack relicOf(ChipType type) {
        ItemStack s = new ItemStack(CtcCore.CHIP_ITEMS.get(type).get());
        s.set(CtcCore.RELIC.get(), true);
        return s;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        return relic(stack) ? Component.literal("Relic ").append(name).withStyle(ChatFormatting.GOLD) : name;
    }
}
