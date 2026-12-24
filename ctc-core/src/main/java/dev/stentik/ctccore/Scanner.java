package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Seismic Scanner: a right-click finds the nearest Seismic anomaly in this dimension (makes a new one when none is
 * left). 3.1: sneak + right-click picks one ore to look for (those are further away), a thick line in the ore's colour
 * shows the way for 10 s, and while it is in the hand the HUD shows arrow, distance, ore and runs left (client/ScannerHud).
 */
public class Scanner extends Item {
    public Scanner(Properties p) {
        super(p);
    }

    /** What the scanner remembers; filter = null means any ore, dim = "" means nothing found yet. */
    public record Found(Deposit filter, String dim, int x, int z, Deposit ore, int runs) {
        static final Found NONE = new Found(null, "", 0, 0, null, 0);

        public static Found of(ItemStack s) {
            String raw = s.get(CtcCore.SCAN.get());
            if (raw == null) return NONE;
            String[] f = raw.split(";", -1);
            try {
                return new Found(Deposit.byName(f[0]), f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]), Deposit.byName(f[4]), Integer.parseInt(f[5]));
            } catch (RuntimeException e) {
                return NONE;
            }
        }

        void to(ItemStack s) {
            String raw = (filter == null ? "" : filter.name()) + ";" + dim + ";" + x + ";" + z + ";" + (ore == null ? "" : ore.name()) + ";" + runs;
            if (!raw.equals(s.get(CtcCore.SCAN.get()))) s.set(CtcCore.SCAN.get(), raw);
        }

        Found with(Deposit f) {
            return new Found(f, "", 0, 0, null, 0);
        }
    }

    private static void say(Player p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        String place = Rifts.place(sl);
        if (place == null) {
            say(sp, "No seismic activity in this dimension.", ChatFormatting.GRAY);
            return InteractionResultHolder.success(stack);
        }
        Found found = Found.of(stack);
        if (sp.isShiftKeyDown()) {
            // any -> first ore of this place -> ... -> any
            List<Deposit> here = Deposit.of(place);
            int i = here.indexOf(found.filter()) + 1;
            Deposit next = i >= here.size() ? null : here.get(i);
            found.with(next).to(stack);
            sp.displayClientMessage(next == null ? Component.literal("Scanner: any deposit").withStyle(ChatFormatting.GOLD)
                    : Component.literal("Scanner: only ").withStyle(ChatFormatting.GOLD).append(Component.literal(next.label).withStyle(s -> s.withColor(text(next))))
                            .append(Component.literal(" deposits (further away)").withStyle(ChatFormatting.GRAY)), true);
            level.playSound(null, sp.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.5f, 1.4f);
            return InteractionResultHolder.success(stack);
        }
        player.getCooldowns().addCooldown(this, 40);
        if (place.equals("wilds") && Wall.inside(sp.getX(), sp.getZ())) {
            say(sp, "The ground here is quiet. The anomalies are out in the Wilds, beyond the Wall.", ChatFormatting.GRAY);
            return InteractionResultHolder.success(stack);
        }
        Rifts.Rift r = Rifts.nearest(sl, sp.blockPosition(), found.filter());
        if (r == null) {
            say(sp, "No anomaly found.", ChatFormatting.GRAY);
            return InteractionResultHolder.success(stack);
        }
        Deposit filter = Deposit.of(place).contains(found.filter()) ? found.filter() : null;
        new Found(filter, sl.dimension().location().toString(), r.x, r.z, r.ore, r.runs).to(stack);
        double d = Math.hypot(r.x - sp.getX(), r.z - sp.getZ());
        String runs = r.runs + (r.runs == 1 ? " run" : " runs") + " left";
        say(sp, d < 12 ? "You are at the anomaly: " + r.kind.label + ", " + r.ore.label + " (" + runs + "). " + r.kind.hint
                : (r.kind == RiftKind.RIFT ? "" : r.kind.label + ", ") + r.ore.label + " deposit: " + Rifts.direction(sp.blockPosition(), r.x, r.z) + " (" + runs + ")", ChatFormatting.GOLD);
        level.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6f, d < 100 ? 1.8f : d < 300 ? 1.3f : 0.8f);
        if (d >= 12) {
            Vec3 dir = new Vec3(r.x - sp.getX(), 0, r.z - sp.getZ()).normalize(), from = sp.position().add(0, 1.1, 0).add(dir.scale(1.5));
            Guide.beam(sp, from, from.add(dir.scale(Math.min(48, d - 2))), text(r.ore), 200);
        }
        return InteractionResultHolder.success(stack);
    }

    /** The ore's colour, light enough to read (coal is nearly black). */
    public static int text(Deposit d) {
        return d == Deposit.COAL ? 0x8A8A96 : d.color;
    }

    /** In the hand: keeps the number of runs up to date. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (level.isClientSide || !(e instanceof ServerPlayer p) || p.tickCount % 40 != 0 || p.getMainHandItem() != stack && p.getOffhandItem() != stack) return;
        Found f = Found.of(stack);
        if (f.dim().isEmpty() || !f.dim().equals(level.dimension().location().toString()) || Rifts.place(level) == null) return;
        for (Rifts.Rift r : Rifts.get((ServerLevel) level).list)
            if (Math.abs(r.x - f.x()) < 200 && Math.abs(r.z - f.z()) < 200 && r.ore == f.ore()) {   // it may have moved a little to find ground
                new Found(f.filter(), f.dim(), r.x, r.z, r.ore, r.runs).to(stack);
                return;
            }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack a, ItemStack b, boolean slotChanged) {
        return slotChanged || !a.is(b.getItem());
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
        lines.add(Component.literal("Right-click: find the nearest Seismic anomaly").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Sneak + right-click: look for one ore only (further away)").withStyle(ChatFormatting.GRAY));
        Deposit filter = Found.of(s).filter();
        lines.add(Component.literal("Looking for: ").withStyle(ChatFormatting.GRAY).append(filter == null ? Component.literal("any deposit").withStyle(ChatFormatting.WHITE)
                : Component.literal(filter.label).withStyle(st -> st.withColor(text(filter)))));
        lines.add(Component.literal("Wilds (beyond the Wall), Moon, Mars, Venus, Mercury, the outer End").withStyle(ChatFormatting.DARK_GRAY));
    }
}
