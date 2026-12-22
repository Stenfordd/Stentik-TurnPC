package dev.stentik.ctccore;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** 2.8: the heart of a Seismic anomaly. Unbreakable; the Seismic Drill stands on it. Sends a beam up while runs are left. */
public class AnomalyCore extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final MapCodec<AnomalyCore> CODEC = simpleCodec(AnomalyCore::new);

    public AnomalyCore(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(ACTIVE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BE(pos, state);
    }

    /** For the beam renderer: the ore of the deposit gives the beam its colour. */
    public static class BE extends BlockEntity {
        public Deposit ore;

        public BE(BlockPos pos, BlockState state) {
            super(Seismic.CORE_BE.get(), pos, state);
        }

        void setOre(Deposit d) {
            if (d == null || d == ore) return;
            ore = d;
            setChanged();
            if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            if (ore != null) tag.putString("ore", ore.name());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            ore = Deposit.byName(tag.getString("ore"));
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
            return saveWithoutMetadata(lookup);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
