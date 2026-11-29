package dev.stentik.ctccore;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * 2.3 Floodlight: while powered it lights up its surroundings for real. It puts invisible light blocks on dark air
 * spots within 32 blocks (like a Feral Flare, but bigger and on FE) and takes them away again when the power runs out
 * or the floodlight is broken. Cost: 4 FE/t plus a little per light. No monster spawns naturally within 64 blocks.
 */
public class Floodlight extends BaseEntityBlock {
    public static final MapCodec<Floodlight> CODEC = simpleCodec(Floodlight::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int RADIUS = 64, COST = 4, CAPACITY = 40_000, LIGHT_RADIUS = 32, MAX_LIGHTS = 400;
    private static final Map<ResourceKey<Level>, Set<BlockPos>> ON = new ConcurrentHashMap<>();

    public Floodlight(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(LIT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BE be) be.clearLights(level);
        super.onRemove(state, level, pos, newState, moved);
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
        return level.isClientSide ? null : createTickerHelper(type, CtcCore.FLOODLIGHT_BE.get(), (l, p, s, be) -> be.tick(l, p, s));
    }

    public static class BE extends BlockEntity {
        public final Buffer energy = new Buffer(this);

        public BE(BlockPos pos, BlockState state) {
            super(CtcCore.FLOODLIGHT_BE.get(), pos, state);
        }

        /** Light blocks this floodlight placed. */
        final java.util.Set<BlockPos> lights = new java.util.HashSet<>();

        void tick(Level level, BlockPos pos, BlockState state) {
            int cost = COST + lights.size() / 20;
            boolean on = energy.getEnergyStored() >= cost;
            if (on) {
                energy.take(cost);
                if (lights.size() < MAX_LIGHTS) placeLights(level, pos);
            } else if (!lights.isEmpty()) {
                clearLights(level);
            }
            Set<BlockPos> set = ON.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet());
            if (on) set.add(pos.immutable()); else set.remove(pos);
            if (state.getValue(LIT) != on) level.setBlock(pos, state.setValue(LIT, on), 3);
        }

        private void placeLights(Level level, BlockPos center) {
            var rnd = level.getRandom();
            for (int i = 0; i < 6; i++) {
                BlockPos p = center.offset(rnd.nextInt(LIGHT_RADIUS * 2 + 1) - LIGHT_RADIUS, rnd.nextInt(33) - 16, rnd.nextInt(LIGHT_RADIUS * 2 + 1) - LIGHT_RADIUS);
                if (p.distSqr(center) > LIGHT_RADIUS * LIGHT_RADIUS || !level.isLoaded(p)) continue;
                if (!level.getBlockState(p).isAir() || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p) >= 8) continue;
                level.setBlock(p, net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15), 3);
                lights.add(p.immutable());
                setChanged();
            }
        }

        void clearLights(Level level) {
            for (BlockPos p : lights)
                if (level.isLoaded(p) && level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT)) level.removeBlock(p, false);
            lights.clear();
            setChanged();
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null) {
                Set<BlockPos> set = ON.get(level.dimension());
                if (set != null) set.remove(worldPosition);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.saveAdditional(tag, reg);
            tag.put("energy", energy.serializeNBT(reg));
            tag.putLongArray("lights", lights.stream().mapToLong(BlockPos::asLong).toArray());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.loadAdditional(tag, reg);
            if (tag.contains("energy")) energy.deserializeNBT(reg, tag.get("energy"));
            lights.clear();
            for (long l : tag.getLongArray("lights")) lights.add(BlockPos.of(l));
        }
    }

    /** Takes FE from cables, gives none back; the floodlight uses it itself. */
    public static class Buffer extends EnergyStorage {
        private final BlockEntity owner;

        Buffer(BlockEntity owner) {
            super(CAPACITY, 1000, 0);
            this.owner = owner;
        }

        @Override
        public int receiveEnergy(int max, boolean sim) {
            int n = super.receiveEnergy(max, sim);
            if (n > 0 && !sim) owner.setChanged();
            return n;
        }

        void take(int n) {
            energy = Math.max(0, energy - n);
            owner.setChanged();
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
    public static final class Spawns {
        @SubscribeEvent
        public static void spawn(MobSpawnEvent.PositionCheck event) {
            if (!(event.getEntity() instanceof Enemy) || event.getSpawnType() != MobSpawnType.NATURAL) return;
            Set<BlockPos> set = ON.get(event.getEntity().level().dimension());
            if (set == null || set.isEmpty()) return;
            double x = event.getX(), z = event.getZ();
            for (BlockPos p : set) {
                double dx = p.getX() + 0.5 - x, dz = p.getZ() + 0.5 - z;
                if (dx * dx + dz * dz <= RADIUS * RADIUS) {
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
            }
        }
    }
}
