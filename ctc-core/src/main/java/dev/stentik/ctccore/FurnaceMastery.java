package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * 2.8 Phase 3B Furnace Mastery (Gemini, approved by David): a Furnace, Blast Furnace or Smoker learns from every item it
 * smelts (Lv 1-5 at 0 / 250 / 1 000 / 3 000 / 8 000 items). It cooks faster, saves fuel, sometimes gives a bonus
 * output for ores and food (never for anything else, so no loops) and at Lv 4 more XP. Lv 5 burns with soul fire.
 * Create's bulk smelting stays the way to smelt big amounts; this is the precise personal furnace.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FurnaceMastery {
    private static final String XP = "ctcFurnaceXp", PART = "ctcFurnacePart", FUEL = "ctcFurnaceFuel";
    public static final int[] LEVELS = { 0, 0, 250, 1000, 3000, 8000 };
    private static final float[] SPEED = { 0, 0, 0.25f, 0.5f, 0.8f, 1.0f }, FUEL_SAVE = { 0, 0, 0.2f, 0.2f, 0.2f, 0.5f }, BONUS = { 0, 0, 0, 0.08f, 0.14f, 0.2f };

    private FurnaceMastery() {
    }

    public static int xp(BlockEntity be) {
        return be.getPersistentData().getInt(XP);
    }

    public static int level(BlockEntity be) {
        int xp = xp(be), l = 1;
        while (l < 5 && xp >= LEVELS[l + 1]) l++;
        return l;
    }

    // ---------- called from FurnaceMixin around every server tick of a furnace ----------

    private static final ThreadLocal<int[]> BEFORE = ThreadLocal.withInitial(() -> new int[2]);
    private static final ThreadLocal<ItemStack> INPUT = ThreadLocal.withInitial(() -> ItemStack.EMPTY);

    public static void before(AbstractFurnaceBlockEntity be) {
        int[] b = BEFORE.get();
        b[0] = be.getItem(0).getCount();
        b[1] = be.getItem(2).getCount();
        INPUT.set(be.getItem(0).copyWithCount(1));
    }

    public static void after(Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be) {
        int lvl = level(be);
        var acc = (dev.stentik.ctccore.mixin.FurnaceAccessor) be;
        boolean lit = state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
        // faster cooking: the extra progress adds up in hundredths
        if (lvl >= 2 && lit && acc.ctc$progress() > 0 && acc.ctc$total() > 0) {
            int part = be.getPersistentData().getInt(PART) + Math.round(SPEED[lvl] * 100);
            int extra = part / 100;
            be.getPersistentData().putInt(PART, part % 100);
            if (extra > 0) acc.ctc$setProgress(Math.min(acc.ctc$total() - 1, acc.ctc$progress() + extra));
        }
        // fuel lasts longer: now and then the flame does not burn down this tick
        if (lvl >= 2 && lit && acc.ctc$litTime() > 1) {
            int f = be.getPersistentData().getInt(FUEL) + Math.round(FUEL_SAVE[lvl] * 100);
            if (f >= 100) {
                acc.ctc$setLitTime(acc.ctc$litTime() + 1);
                f -= 100;
            }
            be.getPersistentData().putInt(FUEL, f);
        }
        int[] b = BEFORE.get();
        int used = b[0] - be.getItem(0).getCount(), made = be.getItem(2).getCount() - b[1];
        if (used > 0 && made > 0) smelted(level, pos, be, used, lvl);
        if (lvl >= 5 && lit && level instanceof ServerLevel sl && level.getGameTime() % 12 == 0)
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 2, 0.25, 0.1, 0.25, 0.005);
    }

    private static void smelted(Level level, BlockPos pos, AbstractFurnaceBlockEntity be, int count, int lvl) {
        ItemStack out = be.getItem(2);
        int before = level(be);
        be.getPersistentData().putInt(XP, xp(be) + count);
        // bonus output: ores, raw ores and food only
        if (BONUS[lvl] > 0 && out.getCount() < out.getMaxStackSize() && (ore(INPUT.get()) || out.has(net.minecraft.core.component.DataComponents.FOOD))
                && level.getRandom().nextFloat() < BONUS[lvl]) {
            out.grow(1);
            if (level instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 4, 0.2, 0.1, 0.2, 0);
        }
        // Lv 4+: a little extra XP right away
        if (lvl >= 4 && level instanceof ServerLevel sl && level.getRandom().nextFloat() < 0.5f)
            ExperienceOrb.award(sl, net.minecraft.world.phys.Vec3.atCenterOf(pos).add(0, 0.7, 0), 1);
        be.setChanged();
        int now = level(be);
        if (now > before && level instanceof ServerLevel sl) {
            sl.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.3f);
            sl.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.02);
            for (ServerPlayer p : sl.players())
                if (p.blockPosition().closerThan(pos, 12))
                    p.displayClientMessage(Component.literal("★ This furnace reached Furnace Mastery Lv " + now + "!").withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Only ores and raw ores get the bonus (no tools, armor or blocks that could loop). */
    private static boolean ore(ItemStack in) {
        return in.is(Tags.Items.ORES) || in.is(Tags.Items.RAW_MATERIALS);
    }

    /** Sneak + right-click a furnace with an empty hand: its Mastery. */
    @SubscribeEvent
    public static void info(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !event.getEntity().isShiftKeyDown() || !event.getItemStack().isEmpty()) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof AbstractFurnaceBlockEntity be)) return;
        int lvl = level(be), xp = xp(be);
        String next = lvl >= 5 ? "mastered" : xp + " / " + LEVELS[lvl + 1] + " items";
        event.getEntity().displayClientMessage(Component.literal("Furnace Mastery Lv " + lvl + " (" + next + ")").withStyle(ChatFormatting.GOLD), true);
    }
}
