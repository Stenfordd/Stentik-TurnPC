package dev.stentik.ctccore.sky;

import java.util.List;

import net.minecraft.core.BlockPos;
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
public class SkyBeaconBlock extends Block {
    public static final int MIN_Y = 250;

    public SkyBeaconBlock(Properties p) {
        super(p);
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
            player.displayClientMessage(Component.translatable("ctccore.sky_beacon.higher", MIN_Y, (int) here.y), true);
            return InteractionResult.CONSUME;
        }
        ((ServerLevel) level).playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5f, 1.3f);
        for (ServerPlayer p : List.copyOf(((ServerLevel) level).players()))
            if (world(level, p.position()).distanceToSqr(here) < 13 * 13) SkyWorld.send(p);
        return InteractionResult.CONSUME;
    }

    private static Vec3 world(Level level, Vec3 pos) {
        return ModList.get().isLoaded("sable") ? dev.stentik.ctccore.drive.Ships.world(level, pos) : pos;
    }
}
