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
 * Momentum grows by one per block mined in a row (no cap) and speeds mining up; a pause of 10 s halves it, 30 s resets it.
 * From 32 stacks it digs two blocks high (3.6.1) and every mined block also rips the ores around it out of the rock (Ore Rip I: 3x3x3, from 128 II: 5x5x5
 * plus the block behind, from 512 III: 7x7x7). It does nothing while Quarry digs (sneak or switch Quarry off in H).
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = CtcCore.MODID, bus = net.neoforged.fml.common.EventBusSubscriber.Bus.GAME)
public final class Kinetic {
    public static final int RIP_1 = 32, RIP_2 = 128, RIP_3 = 512;
    /** Ticks without a block until half of it is gone, and until all of it is: enough to sort the inventory in between. */
    public static final int HOLD = 200, END = 600;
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
        if (d.getInt("ctcMomentum") > 0 && p.level().getGameTime() - d.getLong("ctcMined") < HOLD) d.putLong("ctcMined", p.level().getGameTime());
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
        if (m <= 0 || now - d.getLong("ctcMined") >= HOLD) return;
        d.putLong("ctcMined", now);
        Momentum.show(p, "Momentum", m, 0x7FD4FF);
    }

    public static int rip(int momentum) {
        return momentum >= RIP_3 ? 3 : momentum >= RIP_2 ? 2 : momentum >= RIP_1 ? 1 : 0;
    }

    /** Natural ground this tool mines properly and not much harder than the block just mined; never a machine or a building block. */
    private static boolean ground(ServerLevel world, ItemStack tool, BlockPos q, float hard) {
        BlockState b = world.getBlockState(q);
        float h = b.getDestroySpeed(world, q);
        return !b.isAir() && GatherEvents.natural(b) && world.getBlockEntity(q) == null && tool.isCorrectToolForDrops(b) && h >= 0 && h <= Math.max(3f, hard * 2);
    }

    /**
     * 3.6.1: from Ore Rip I a tool without its own 1x2 digs two blocks high: the block under the one you mined, or the one above it when
     * you mine at your feet (the floor stays whole). Sneaking, or wide digging / gathering switched off, digs one block. Null = one block.
     */
    private static BlockPos second(ServerPlayer p, ItemStack tool, BlockPos pos) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(tool.getItem()).toString();
        if (id.equals("ctccore:steel_pickaxe") || id.equals("ctccore:steel_shovel") || p.isShiftKeyDown() || GatherEvents.off(tool)
                || Boolean.TRUE.equals(tool.get(CtcCore.WIDE_OFF.get()))) return null;
        if (p.getXRot() > 60) return pos.below();
        return p.getXRot() < -60 || pos.getY() <= p.blockPosition().getY() ? pos.above() : pos.below();
    }

    static void mined(ServerPlayer p, ItemStack tool, int level, ServerLevel world, BlockPos pos, BlockState state) {
        var data = p.getPersistentData();
        long now = world.getGameTime(), gap = now - data.getLong("ctcMined");
        int before = data.getInt("ctcMomentum");
        int m = gap < HOLD ? before : gap < END ? before / 2 : 0;
        m += Combos.momentumGain(tool);
        data.putInt("ctcMomentum", m);
        data.putLong("ctcMined", now);
        Momentum.show(p, "Momentum", m, 0x7FD4FF);
        int r = rip(m);
        if (r == 0) return;

        List<BlockPos> out = new ArrayList<>();
        float hard = state.getDestroySpeed(world, pos);
        BlockPos second = second(p, tool, pos);
        if (second != null && ground(world, tool, second, hard)) out.add(second);
        else second = null;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-r, -r, -r), pos.offset(r, r, r))) {
            if (q.equals(pos)) continue;
            BlockState s = world.getBlockState(q);
            if (!q.equals(second) && s.is(Tags.Blocks.ORES) && world.getBlockEntity(q) == null && tool.isCorrectToolForDrops(s)) out.add(q.immutable());
            if (out.size() >= MAX_RIP) break;
        }
        if (r >= 2) {   // the tunnel goes one block deeper on its own
            Direction d = Direction.orderedByNearest(p)[0];
            for (BlockPos from : second == null ? List.of(pos) : List.of(pos, second)) {
                BlockPos behind = from.relative(d);
                if (!behind.equals(pos) && !out.contains(behind) && ground(world, tool, behind, hard)) out.add(behind);
            }
        }
        if (!out.isEmpty()) GatherEvents.breakAs(p, tool, out);
    }
}
