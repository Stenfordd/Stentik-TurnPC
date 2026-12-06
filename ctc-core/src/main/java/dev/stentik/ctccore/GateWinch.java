package dev.stentik.ctccore;

import java.util.List;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 2.8 Gate Winch next to every gate of the Wall. The first opening is work: put a Create Hand Crank (or any rotation,
 * it needs only a little stress) on top and turn it, or right-click it many times. Once a gate was open, a right-click
 * opens / closes it at once.
 */
public class GateWinch extends KineticBlock implements IBE<GateWinch.WinchBE> {
    public GateWinch(Properties p) {
        super(p);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == Direction.Axis.Y;
    }

    @Override
    public Class<WinchBE> getBlockEntityClass() {
        return WinchBE.class;
    }

    @Override
    public BlockEntityType<? extends WinchBE> getBlockEntityType() {
        return CreateMachines.WINCH_BE.get();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof WinchBE be) be.crank(player);
        return InteractionResult.SUCCESS;
    }

    static void stress() {
        com.simibubi.create.api.stress.BlockStressValues.IMPACTS.register(CreateMachines.WINCH.get(), () -> 2.0);
    }

    public static class WinchBE extends KineticBlockEntity {
        int gate = -1;

        public WinchBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
            super.addBehaviours(behaviours);
        }

        private WallWorks.Gate gate() {
            if (!(level instanceof ServerLevel sl)) return null;
            WallWorks w = WallWorks.get(sl.getServer());
            if (gate >= 0 && gate < w.gates.size()) return w.gates.get(gate);
            WallWorks.Gate g = w.gateNear(worldPosition.getX(), worldPosition.getZ(), 12);
            if (g != null) gate = w.gates.indexOf(g);
            return g;
        }

        void crank(Player p) {
            WallWorks.Gate g = gate();
            if (g == null) return;
            ServerLevel sl = (ServerLevel) level;
            if (g.everOpened) {
                WallWorks.setGate(sl, g, !g.open);
                return;
            }
            add(sl, g, 3);
            p.displayClientMessage(Component.literal("Gate " + (int) g.progress + "%  (a Hand Crank on top is quicker)").withStyle(ChatFormatting.GOLD), true);
        }

        private void add(ServerLevel sl, WallWorks.Gate g, float amount) {
            float before = g.progress;
            g.progress = Math.min(100, g.progress + amount);
            WallWorks.get(sl.getServer()).setDirty();
            if ((int) (before / 10) != (int) (g.progress / 10))
                sl.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1f, 0.6f + g.progress / 200f);
            if (g.progress >= 100 && !g.everOpened) WallWorks.setGate(sl, g, true);
        }

        @Override
        public void tick() {
            super.tick();
            if (level == null || level.isClientSide || getSpeed() == 0) return;
            WallWorks.Gate g = gate();
            if (g != null && !g.everOpened) add((ServerLevel) level, g, Math.abs(getSpeed()) * 0.005f);
        }

        @Override
        protected void write(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.write(tag, lookup, clientPacket);
            tag.putInt("gate", gate);
        }

        @Override
        protected void read(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.read(tag, lookup, clientPacket);
            gate = tag.contains("gate") ? tag.getInt("gate") : -1;
        }
    }
}
