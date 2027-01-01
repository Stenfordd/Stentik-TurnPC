package dev.stentik.ctccore;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * 2.3 Floodlight: while powered it lights up its surroundings for real. It puts invisible light blocks over dark floors (like a
 * Feral Flare, but bigger and on FE) and takes them away again when the power runs out or the floodlight is broken. Cost: 4 FE/t
 * plus a little per light. 3.8: three times everything: lights within 96 blocks, no natural monsters within 192, up to 1200
 * lights, the near ones first. A right-click changes the range (32, 64 or 96), for a mob farm close by.
 */
public class Floodlight extends BaseEntityBlock {
    public static final MapCodec<Floodlight> CODEC = simpleCodec(Floodlight::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int RADIUS = 64, COST = 4, CAPACITY = 120_000, LIGHT_RADIUS = 32, MAX_LIGHTS = 400, SIZES = 3;   // for each of the three sizes
    private static final Map<ResourceKey<Level>, Map<BlockPos, Integer>> ON = new ConcurrentHashMap<>();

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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof BE be && !level.isClientSide) {
            be.size = be.size % SIZES + 1;
            be.reach = 16;
            be.fails = 0;
            be.fitLights(level);
            be.setChanged();
            player.displayClientMessage(Component.translatable("ctccore.floodlight.range", LIGHT_RADIUS * be.size, RADIUS * be.size), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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

        int size = SIZES;
        /** How far out it is already, and how many tries in a row found nothing dark there. */
        int reach = 16, fails;

        void tick(Level level, BlockPos pos, BlockState state) {
            int cost = COST + lights.size() / 20;
            boolean on = energy.getEnergyStored() >= cost;
            if (on) {
                energy.take(cost);
                if (level.getGameTime() % 100 == 0) lights.removeIf(p -> level.isLoaded(p) && !level.getBlockState(p).is(Blocks.LIGHT));   // built over
                if (lights.size() < MAX_LIGHTS * size) placeLights(level, pos);
            } else if (!lights.isEmpty()) {
                // a few at a time: a thousand lights going out at once would be felt
                int n = 0;
                for (var it = lights.iterator(); it.hasNext() && n < 40; n++) {
                    put(level, it.next());
                    it.remove();
                }
                reach = 16;
                fails = 0;
                setChanged();
            }
            Map<BlockPos, Integer> map = ON.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
            if (on) map.put(pos.immutable(), size); else map.remove(pos);
            if (state.getValue(LIT) != on) level.setBlock(pos, state.setValue(LIT, on), 3);
        }

        /** Looks for dark floors: first close by, further out once everything there is lit. */
        private void placeLights(Level level, BlockPos center) {
            var rnd = level.getRandom();
            int far = LIGHT_RADIUS * size, tries = fails > 2000 ? 2 : 24, placed = 0;
            for (int i = 0; i < tries && placed < 3; i++) {
                fails++;
                double a = rnd.nextDouble() * Math.PI * 2, d = Math.min(reach, far) * Math.sqrt(rnd.nextDouble());
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(center.getX() + (int) Math.round(Math.cos(a) * d), center.getY() + rnd.nextInt(32 * size + 1) - 16 * size,
                        center.getZ() + (int) Math.round(Math.sin(a) * d));
                if (!level.isLoaded(p) || !level.getBlockState(p).isAir()) continue;
                int down = 0;
                while (down++ < 24 && level.getBlockState(p.move(0, -1, 0)).isAir()) ;
                if (down > 24 || p.getY() < level.getMinBuildHeight()) continue;   // nothing but air down there
                p.move(0, 1, 0);
                if (!level.getBlockState(p).isAir() || level.getBrightness(LightLayer.BLOCK, p) >= 7) continue;
                if (level.getBlockState(p.above()).isAir()) p.move(0, 1, 0);
                level.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
                lights.add(p.immutable());
                fails = 0;
                placed++;
                setChanged();
            }
            if (fails > 400 && reach < far) {
                reach += 8;
                fails = 0;
            }
        }

        private static void put(Level level, BlockPos p) {
            if (level.isLoaded(p) && level.getBlockState(p).is(Blocks.LIGHT)) level.removeBlock(p, false);
        }

        /** After a change of the range: lights too far out or too many go. */
        void fitLights(Level level) {
            int far = LIGHT_RADIUS * size + 1;
            for (var it = lights.iterator(); it.hasNext();) {
                BlockPos p = it.next();
                double dx = p.getX() - worldPosition.getX(), dz = p.getZ() - worldPosition.getZ();
                if (dx * dx + dz * dz > far * far || lights.size() > MAX_LIGHTS * size) {
                    put(level, p);
                    it.remove();
                }
            }
        }

        void clearLights(Level level) {
            for (BlockPos p : lights) put(level, p);
            lights.clear();
            setChanged();
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            if (level != null) {
                Map<BlockPos, Integer> map = ON.get(level.dimension());
                if (map != null) map.remove(worldPosition);
            }
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.saveAdditional(tag, reg);
            tag.put("energy", energy.serializeNBT(reg));
            tag.putInt("size", size);
            tag.putLongArray("lights", lights.stream().mapToLong(BlockPos::asLong).toArray());
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
            super.loadAdditional(tag, reg);
            if (tag.contains("energy")) energy.deserializeNBT(reg, tag.get("energy"));
            size = tag.contains("size") ? Math.max(1, Math.min(SIZES, tag.getInt("size"))) : SIZES;
            lights.clear();
            for (long l : tag.getLongArray("lights")) lights.add(BlockPos.of(l));
        }
    }

    /** Takes FE from cables, gives none back; the floodlight uses it itself. */
    public static class Buffer extends EnergyStorage {
        private final BlockEntity owner;

        Buffer(BlockEntity owner) {
            super(CAPACITY, 3000, 0);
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
            Map<BlockPos, Integer> map = ON.get(event.getEntity().level().dimension());
            if (map == null || map.isEmpty()) return;
            double x = event.getX(), z = event.getZ();
            for (var e : map.entrySet()) {
                double dx = e.getKey().getX() + 0.5 - x, dz = e.getKey().getZ() + 0.5 - z, r = RADIUS * e.getValue();
                if (dx * dx + dz * dz <= r * r) {
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
            }
        }
    }
}
