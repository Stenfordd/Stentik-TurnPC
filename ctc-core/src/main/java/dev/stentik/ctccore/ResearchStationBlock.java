package dev.stentik.ctccore;

import java.util.List;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The core of the Research Station: since 3.7 a closed room of 5 x 5 x 5 with windows (the old 3 x 3 x 3 frame no longer works). */
public class ResearchStationBlock extends Machines.Core {
    public static final MapCodec<ResearchStationBlock> CODEC = simpleCodec(ResearchStationBlock::new);
    public static final BooleanProperty FORMED = Machines.FORMED;

    public ResearchStationBlock(Properties properties) {
        super(properties, () -> List.of(CtcCore.CASING.get(), CtcCore.RESEARCH_GLASS.get()));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResearchStationBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, CtcCore.STATION_BE.get(), level.isClientSide ? (l, p, s, be) -> be.clientTick() : ResearchStationBlockEntity::serverTick);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 4; i++) lines.add(Component.translatable("ctccore.station.build." + i).withStyle(i == 1 ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY));
    }
}
