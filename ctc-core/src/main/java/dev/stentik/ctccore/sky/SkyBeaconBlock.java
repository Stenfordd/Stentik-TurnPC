package dev.stentik.ctccore.sky;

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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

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
        if (pos.getY() < MIN_Y) {
            player.displayClientMessage(Component.translatable("ctccore.sky_beacon.higher", MIN_Y, pos.getY()), true);
            return InteractionResult.CONSUME;
        }
        ((ServerLevel) level).playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5f, 1.3f);
        for (Player p : level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(12)))
            if (p instanceof ServerPlayer sp) SkyWorld.send(sp);
        return InteractionResult.CONSUME;
    }
}
