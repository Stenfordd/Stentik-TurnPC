package dev.stentik.ctccore;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;
import org.joml.Vector3f;

/**
 * 2.8 Irradiation Chamber: put it within 6 blocks of a Create Nuclear reactor. While the reactor runs (its Reactor Output
 * turns), each Lead Block inside becomes an Irradiated Core in 60 s. Load by right-click or a hopper / funnel, take the
 * cores out by right-click with an empty hand or from below.
 */
public class IrradiationChamber extends BaseEntityBlock {
    public static final MapCodec<IrradiationChamber> CODEC = simpleCodec(IrradiationChamber::new);
    public static final int TIME = 1200, MAX_IN = 16;

    public IrradiationChamber(Properties p) {
        super(p);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BE(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Seismic.CHAMBER_BE.get(), (l, p, s, be) -> be.tick());
    }

    static Item lead() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse("createnuclear:lead_block"));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(lead())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof BE be) {
            int n = Math.min(stack.getCount(), MAX_IN - be.input);
            be.input += n;
            if (!player.getAbilities().instabuild) stack.shrink(n);
            be.setChanged();
            be.status(player);
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof BE be) {
            if (be.output > 0) {
                ItemStack out = new ItemStack(Seismic.IRRADIATED_CORE.get(), be.output);
                be.output = 0;
                if (!player.getInventory().add(out)) player.drop(out, false);
                be.setChanged();
            } else be.status(player);
        }
        return InteractionResult.SUCCESS;
    }

    public static class BE extends BlockEntity {
        int input, output, progress;
        boolean running;

        public BE(BlockPos pos, BlockState state) {
            super(Seismic.CHAMBER_BE.get(), pos, state);
        }

        void status(Player p) {
            p.displayClientMessage(Component.literal("Irradiation Chamber: " + input + " Lead Blocks, " + output + " Irradiated Cores"
                    + (running ? " (reactor running)" : " (needs a running reactor within 6 blocks)")).withStyle(running ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
        }

        void tick() {
            ServerLevel l = (ServerLevel) level;
            if (l.getGameTime() % 40 == 0) running = reactorRunning(l, worldPosition);
            if (!running || input <= 0 || output >= 64) return;
            if (++progress >= TIME) {
                progress = 0;
                input--;
                output++;
                l.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6f, 1.6f);
            }
            if (l.getGameTime() % 10 == 0)
                l.sendParticles(new DustParticleOptions(new Vector3f(0.4f, 1f, 0.2f), 1f), worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                        worldPosition.getZ() + 0.5, 2, 0.25, 0.05, 0.25, 0);
            setChanged();
        }

        /** A Reactor Output that turns within 6 blocks. */
        static boolean reactorRunning(ServerLevel l, BlockPos at) {
            if (!Seismic.CREATE) return false;
            Item probe = BuiltInRegistries.ITEM.get(ResourceLocation.parse("createnuclear:reactor_output"));
            if (probe == null) return false;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-6, -6, -6), at.offset(6, 6, 6))) {
                if (!BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).toString().equals("createnuclear:reactor_output")) continue;
                if (CreateMachines.turning(l.getBlockEntity(p))) return true;
            }
            return false;
        }

        public final IItemHandler handler = new IItemHandler() {
            @Override
            public int getSlots() {
                return 2;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot == 0 ? (input > 0 ? new ItemStack(lead(), input) : ItemStack.EMPTY)
                        : (output > 0 ? new ItemStack(Seismic.IRRADIATED_CORE.get(), output) : ItemStack.EMPTY);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot != 0 || !stack.is(lead())) return stack;
                int n = Math.min(stack.getCount(), MAX_IN - input);
                if (n <= 0) return stack;
                if (!simulate) {
                    input += n;
                    setChanged();
                }
                return stack.copyWithCount(stack.getCount() - n);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (slot != 1 || output <= 0) return ItemStack.EMPTY;
                int n = Math.min(amount, output);
                if (!simulate) {
                    output -= n;
                    setChanged();
                }
                return new ItemStack(Seismic.IRRADIATED_CORE.get(), n);
            }

            @Override
            public int getSlotLimit(int slot) {
                return slot == 0 ? MAX_IN : 64;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot == 0 && stack.is(lead());
            }
        };

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            tag.putInt("in", input);
            tag.putInt("out", output);
            tag.putInt("progress", progress);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            input = tag.getInt("in");
            output = tag.getInt("out");
            progress = tag.getInt("progress");
        }
    }
}
