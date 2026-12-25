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
 * here. Three gates lead to the Tier 2 arenas, two to Tier 3 (they open for who came with a Zenith Lens), since 3.5 a sixth one
 * to the Endless Crown. The lodestone in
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
        return new BlockPos((int) Math.rint(32 + Math.cos(a) * 17) - 32, FLOOR, (int) Math.rint(32 + Math.sin(a) * 17) - 32);   // rint: the harbour was drawn with halves rounded to even
    }

    /** 3.5: the sixth gate, south of the middle, to the Endless Crown. */
    static final BlockPos CROWN = new BlockPos(0, FLOOR, 17);

    /** The harbour of older worlds stands already: its sixth gate is built into it. */
    static void crownGate(ServerLevel l) {
        if (l.getBlockState(CROWN).is(Blocks.LODESTONE)) return;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            double d = Math.hypot(x, z);
            if (d < 3.75) l.setBlock(CROWN.offset(x, 0, z), (d < 0.5 ? Blocks.LODESTONE : d < 2.35 ? Blocks.CRYING_OBSIDIAN : Blocks.PURPUR_BLOCK).defaultBlockState(), 3);
        }
        for (int i = 0; i < 240; i++) {
            double b = Math.toRadians(i * 1.5), u = Math.cos(b) * 4, y = Math.sin(b) * 4.6;
            if (y < -4.2) continue;
            BlockPos at = new BlockPos((int) Math.round(u), FLOOR + 5 + (int) Math.round(y), 21);
            l.setBlock(at, (i % 40 < 6 ? Blocks.PEARLESCENT_FROGLIGHT : i % 40 < 24 ? Blocks.GOLD_BLOCK : Blocks.AMETHYST_BLOCK).defaultBlockState(), 3);
        }
        for (int i = -1; i <= 1; i++) l.setBlock(new BlockPos(i * 2, FLOOR + 10 + (i == 0 ? 2 : 1), 21), Blocks.GOLD_BLOCK.defaultBlockState(), 3);   // three points of a crown
    }

    /** CI: the sixth gate fits between the others and can be walked to. */
    public static String crownTest(ServerLevel l) {
        SkySites.ensure(l, "harbour");
        crownGate(l);
        crownGate(l);
        for (int i = 0; i < GATE.length; i++) if (!l.getBlockState(gate(i)).is(Blocks.LODESTONE)) return "gate " + i + " is gone";
        if (!l.getBlockState(CROWN).is(Blocks.LODESTONE)) return "no gate to the Crown";
        for (int z = 5; z <= 19; z++) if (l.getBlockState(new BlockPos(0, FLOOR, z)).isAir() || !l.getBlockState(new BlockPos(0, FLOOR + 1, z)).isAir() || !l.getBlockState(new BlockPos(0, FLOOR + 2, z)).isAir())
            return "the way to the Crown: " + z + " " + l.getBlockState(new BlockPos(0, FLOOR, z)) + " " + l.getBlockState(new BlockPos(0, FLOOR + 1, z));
        return null;
    }

    public static boolean send(ServerPlayer p, boolean zenith) {
        ServerLevel sky = p.server.getLevel(SkyWorld.DIM);
        if (sky == null) return false;
        SkySites.ensure(sky, "harbour");
        crownGate(sky);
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
        boolean crown = pos.equals(CROWN);
        if (gate < 0 && !down && !crown) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (down) {
            SkyWorld.send(p);
            return;
        }
        ServerLevel l = p.serverLevel();
        if (crown) {
            Fx.at(l, Fx.Shape.PILLAR, Vec3.atBottomCenterOf(pos.above()), 1.4f, 0xFFB77CFF, 14);
            dev.stentik.ctccore.EndlessArena.enter(p);
            return;
        }
        if (gate >= 3 && !p.isCreative() && !SkyRewards.hasCleared(l, p.getUUID(), ZENITH)) {
            p.displayClientMessage(Component.translatable("ctccore.sky.harbour.closed").withStyle(ChatFormatting.RED), true);
            return;
        }
        Fx.at(l, Fx.Shape.PILLAR, Vec3.atBottomCenterOf(pos.above()), 1.4f, SkyBoss.Trial.values()[gate].color, 14);
        SkyParkour.to(p, 3 + gate, 0);
    }
}
