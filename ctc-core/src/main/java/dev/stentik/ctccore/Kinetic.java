package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * 2.9.1 Kinetic in a tool = the tunnelling chip, the opposite of Quarry.
 * Momentum grows by one per block mined in a row (no cap) and speeds mining up; a pause of 2 s halves it, 20 s resets it.
 * From 32 stacks every mined block also rips the ores around it out of the rock (Ore Rip I: 3x3x3, from 128 II: 5x5x5
 * plus the block behind, from 512 III: 7x7x7). It does nothing while Quarry digs (sneak or switch Quarry off in H).
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = CtcCore.MODID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME)
public final class Kinetic {
    public static final int RIP_1 = 32, RIP_2 = 128, RIP_3 = 512;
    private static final int MAX_RIP = 24;

    private Kinetic() {
    }

    /** +2/3/4 % mining speed per Momentum stack at Kinetic I/II/III. */
    public static float speedPerStack(int level) {
        return 0.01f * (1 + Math.max(1, level));
    }

    /** Kinetic and Quarry don't work together: while Quarry digs, Momentum doesn't build. */
    public static boolean works(Player p, ItemStack tool) {
        boolean quarry = !GatherEvents.off(tool) && VoidsteelGear.active(tool, ChipType.QUARRY);
        return !quarry || p.isShiftKeyDown();
    }

    /** 3.0.1: a block mined with another tool (shovel for gravel, axe for a plank) keeps the chain alive, adds nothing. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void otherTool(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        Player p = event.getPlayer();
        if (p == null || p.level().isClientSide || GatherEvents.busy()) return;
        if (Chips.level(p.getMainHandItem(), ChipType.KINETIC) > 0) return;   // the Kinetic tool counts on its own
        var d = p.getPersistentData();
        if (d.getInt("ctcMomentum") > 0 && p.level().getGameTime() - d.getLong("ctcMined") < 40) d.putLong("ctcMined", p.level().getGameTime());
    }

    /** 3.6.1: placing blocks in between (a bridge, a torch) keeps the chain alive too; it used to be cut in half. */
    @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void placed(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) keep(p);
    }

    static void keep(ServerPlayer p) {
        var d = p.getPersistentData();
        long now = p.level().getGameTime();
        int m = d.getInt("ctcMomentum");
        if (m <= 0 || now - d.getLong("ctcMined") >= 100) return;   // 5 s to change to the blocks and back
        d.putLong("ctcMined", now);
        Momentum.show(p, "Momentum", m, 0x7FD4FF);
    }

    public static int rip(int momentum) {
        return momentum >= RIP_3 ? 3 : momentum >= RIP_2 ? 2 : momentum >= RIP_1 ? 1 : 0;
    }

    static void mined(ServerPlayer p, ItemStack tool, int level, ServerLevel world, BlockPos pos, BlockState state) {
        var data = p.getPersistentData();
        long now = world.getGameTime(), gap = now - data.getLong("ctcMined");
        int before = data.getInt("ctcMomentum");
        int m = gap < 40 ? before : gap < 400 ? before / 2 : 0;
        m += Combos.momentumGain(tool);
        data.putInt("ctcMomentum", m);
        data.putLong("ctcMined", now);
        Momentum.show(p, "Momentum", m, 0x7FD4FF);
        int r = rip(m);
        if (r > rip(before) && gap < 40) Momentum.text(p, "Ore Rip " + Chips.ROMAN[r] + "!", 0x7FD4FF);
        if (r == 0) return;

        List<BlockPos> out = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-r, -r, -r), pos.offset(r, r, r))) {
            if (q.equals(pos)) continue;
            BlockState s = world.getBlockState(q);
            if (s.is(Tags.Blocks.ORES) && world.getBlockEntity(q) == null && tool.isCorrectToolForDrops(s)) out.add(q.immutable());
            if (out.size() >= MAX_RIP) break;
        }
        if (r >= 2) {   // the tunnel goes one block deeper on its own
            Direction d = Direction.orderedByNearest(p)[0];
            BlockPos behind = pos.relative(d);
            BlockState b = world.getBlockState(behind);
            float hard = state.getDestroySpeed(world, pos);
            if (!out.contains(behind) && !b.isAir() && GatherEvents.natural(b) && world.getBlockEntity(behind) == null
                    && tool.isCorrectToolForDrops(b) && b.getDestroySpeed(world, behind) >= 0 && b.getDestroySpeed(world, behind) <= Math.max(3f, hard * 2)) out.add(behind);
        }
        if (!out.isEmpty()) GatherEvents.breakAs(p, tool, out);
    }
}
