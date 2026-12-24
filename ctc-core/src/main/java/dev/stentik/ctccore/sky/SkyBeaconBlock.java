package dev.stentik.ctccore.sky;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * 3.0 Sky Beacon: put it on your airship and fly high. Above Y 250 in the Overworld a right-click carries everyone
 * within 12 blocks up into the Sky (the ship stays behind). Fall off the Sky to come back.
 */
public class SkyBeaconBlock extends Block implements EntityBlock {
    public static final int MIN_Y = 250;

    /** 3.3: 1 = as crafted, 2 = with a Storm Lens (High Harbour), 3 = with a Zenith Lens too (its Tier 3 gates). */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty TIER = net.minecraft.world.level.block.state.properties.IntegerProperty.create("tier", 1, 3);

    public SkyBeaconBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(TIER, 1));
    }

    @Override
    protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
        b.add(TIER);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        int lens = stack.is(SkyItems.STORM_LENS.get()) ? 2 : stack.is(SkyItems.ZENITH_LENS.get()) ? 3 : 0;
        if (lens == 0) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level.isClientSide) return net.minecraft.world.ItemInteractionResult.SUCCESS;
        if (state.getValue(TIER) != lens - 1) {
            player.displayClientMessage(Component.translatable(state.getValue(TIER) >= lens ? "ctccore.sky_beacon.has_lens" : "ctccore.sky_beacon.storm_first"), true);
            return net.minecraft.world.ItemInteractionResult.CONSUME;
        }
        level.setBlock(pos, state.setValue(TIER, lens), 3);
        stack.consume(1, player);
        play(level, pos, "ascend_charge");
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.5f);
        player.displayClientMessage(Component.translatable("ctccore.sky_beacon.lens" + lens).withStyle(net.minecraft.ChatFormatting.GOLD), true);
        return net.minecraft.world.ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.dimension() != Level.OVERWORLD) {
            player.displayClientMessage(Component.translatable("ctccore.sky_beacon.overworld"), true);
            return InteractionResult.CONSUME;
        }
        // on a ship the block sits in the ship's own far away plot: ask Sable where it really is
        Vec3 here = world(level, Vec3.atCenterOf(pos));
        if (here.y < MIN_Y) {
            play(level, pos, "too_low");
            player.displayClientMessage(Component.translatable("ctccore.sky_beacon.higher", MIN_Y, (int) here.y), true);
            return InteractionResult.CONSUME;
        }
        boolean up = player.isShiftKeyDown() && state.getValue(TIER) >= 2;
        play(level, pos, "ascend_charge");
        ((ServerLevel) level).playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5f, 1.3f);
        for (ServerPlayer p : List.copyOf(((ServerLevel) level).players()))
            if (world(level, p.position()).distanceToSqr(here) < 13 * 13) {
                // 3.3: sneaking with a lens in the beacon goes to the High Harbour
                if (up) SkyHarbour.send(p, state.getValue(TIER) >= 3);
                else SkyWorld.send(p);
            }
        return InteractionResult.CONSUME;
    }

    // ---------- 3.1: Gemini's gyroscope, drawn by client/SkyBeaconRenderer ----------

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BE(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Block.box(1, 0, 1, 15, 16, 15);
    }

    /** A beacon placed before 3.1 has no block entity yet: it gets one now and then the clients see it. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        heal(level, pos, state);
    }

    private static void heal(Level level, BlockPos pos, BlockState state) {
        if (level.getChunkAt(pos).getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK) == null && level.getBlockEntity(pos) != null)
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    public static class BE extends BlockEntity implements GeoBlockEntity {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        public BE(BlockPos pos, BlockState state) {
            super(SkyItems.SKY_BEACON_BE.get(), pos, state);
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<>(this, "main", 5, s -> s.setAndContinue(RawAnimation.begin().thenLoop("idle_deck")))
                    .triggerableAnim("too_low", RawAnimation.begin().then("too_low", Animation.LoopType.PLAY_ONCE)).triggerableAnim("ascend_charge", RawAnimation.begin().then("ascend_charge", Animation.LoopType.PLAY_ONCE)));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        // so the client makes the block entity as soon as it hears of the block
        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
            return saveWithoutMetadata(lookup);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }

    private static void play(Level level, BlockPos pos, String anim) {
        heal(level, pos, level.getBlockState(pos));
        if (level.getBlockEntity(pos) instanceof BE be) be.triggerAnim("main", anim);
    }

    static Vec3 world(Level level, Vec3 pos) {
        return ModList.get().isLoaded("sable") ? SkyShip.world(level, pos) : pos;
    }
}
