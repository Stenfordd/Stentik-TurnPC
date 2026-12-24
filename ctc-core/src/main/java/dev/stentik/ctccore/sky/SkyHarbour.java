package dev.stentik.ctccore.sky;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 3.3 High Harbour: the hub of the upper Sky, right above the arrival hub. A Sky Beacon with a Storm Lens carries you up
 * here. Three gates lead to the Tier 2 arenas, two to Tier 3 (they open for who came with a Zenith Lens). The lodestone in
 * the middle goes down to the arrival hub.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkyHarbour {
    static final int Y = 164, FLOOR = Y + 22;
    /** Saved with the clears: who has been up here with a Zenith Lens. */
    static final int ZENITH = 99;
    private static final double[] GATE = { -162, -114, -66, 120, 60 };   // where the five gates stand, degrees from east to south

    private SkyHarbour() {
    }

    static BlockPos gate(int i) {
        double a = Math.toRadians(GATE[i]);
        return new BlockPos((int) Math.round(32 + Math.cos(a) * 17) - 32, FLOOR, (int) Math.round(32 + Math.sin(a) * 17) - 32);
    }

    public static boolean send(ServerPlayer p, boolean zenith) {
        ServerLevel sky = p.server.getLevel(SkyWorld.DIM);
        if (sky == null) return false;
        SkySites.ensure(sky, "harbour");
        if (zenith) SkyRewards.mark(sky, p.getUUID(), ZENITH);
        p.stopRiding();
        p.fallDistance = 0;
        p.teleportTo(sky, 0.5, FLOOR + 1.2, 4.5, 180, 0);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false, true));
        sky.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
        return true;
    }

    @SubscribeEvent
    public static void lodestone(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !SkyWorld.isIn(p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        BlockPos pos = event.getPos();
        if (pos.getY() != FLOOR || !event.getLevel().getBlockState(pos).is(Blocks.LODESTONE)) return;
        int gate = -1;
        for (int i = 0; i < GATE.length; i++) if (gate(i).equals(pos)) gate = i;
        boolean down = pos.getX() == 0 && pos.getZ() == 0;
        if (gate < 0 && !down) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (down) {
            SkyWorld.send(p);
            return;
        }
        ServerLevel l = p.serverLevel();
        if (gate >= 3 && !p.isCreative() && !SkyRewards.hasCleared(l, p.getUUID(), ZENITH)) {
            p.displayClientMessage(Component.translatable("ctccore.sky.harbour.closed").withStyle(ChatFormatting.RED), true);
            return;
        }
        Fx.at(l, Fx.Shape.PILLAR, Vec3.atBottomCenterOf(pos.above()), 1.4f, SkyBoss.Trial.values()[gate].color, 14);
        SkyParkour.to(p, 3 + gate, 0);
    }
}
