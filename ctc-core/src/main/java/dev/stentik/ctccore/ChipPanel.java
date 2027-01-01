package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.6 Chip panel (key H): every chip in worn armor and in both hands can be switched off and on, Quarry picks its size,
 * the tool settings (gathering, Silk Touch, Void filter) live there too. Also the small HUD counters (Combo, Static...)
 * and the Iron tool ore scan travel through here.
 */
public final class ChipPanel {
    public static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND };
    public static final int TOGGLE_CHIP = 0, QUARRY_SIZE = 1, SILK = 2, GATHERING = 3;
    /** 2.7 Mastery tab: buy a perk rank (arg = perk), take the points back, switch a setting (arg = FLAGS index), Chip Focus (arg = chip, -1 none). */
    public static final int PERK = 4, RESPEC = 5, FLAG = 6, FOCUS = 7, OVERFLOW = 8, AWAKEN = 9, PROSPECT = 10, WIDE = 11, GEAR_FOCUS = 12, WORN = 13;
    public static final String[] FLAGS = { "heat_off", "quarry_all" };

    private ChipPanel() {
    }

    // ------------------------------------------------------------------ client -> server: a click in the panel

    public record Action(int slot, int action, int arg) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(CtcCore.id("chip_panel"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Action::slot, ByteBufCodecs.VAR_INT, Action::action, ByteBufCodecs.VAR_INT, Action::arg, Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleAction(Action a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p) || a.slot() < 0 || a.slot() >= SLOTS.length) return;
            if (a.action() == WORN) {   // 3.5: a relic or a gadget in Curios
                Component worn = a.arg() < 0 || a.arg() > 30 ? null : PlanetRelics.toggle(p, a.slot(), a.arg());
                if (worn == null) return;
                p.displayClientMessage(worn, true);
                p.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.1f);
                return;
            }
            ItemStack gear = p.getItemBySlot(SLOTS[a.slot()]);
            if (gear.isEmpty()) return;
            Component msg = switch (a.action()) {
                case TOGGLE_CHIP -> toggleChip(gear, a.arg());
                case QUARRY_SIZE -> quarry(gear, a.arg());
                case SILK -> silk(gear);
                case GATHERING -> gathering(gear);
                case WIDE -> wide(gear);
                case PERK -> a.arg() >= 0 && a.arg() < Mastery.Perk.values().length ? Mastery.buy(gear, Mastery.Perk.values()[a.arg()]) : null;
                case RESPEC -> Mastery.respec(p, gear);
                case FLAG -> a.arg() >= 0 && a.arg() < FLAGS.length ? Mastery.toggle(gear, FLAGS[a.arg()]) : null;
                case FOCUS -> Mastery.setFocus(gear, a.arg());
                case GEAR_FOCUS -> CombatMastery.nextFocus(gear);
                case AWAKEN -> CombatMastery.awaken(p, gear);
                case PROSPECT -> Mastery.setProspect(gear, a.arg());
                case OVERFLOW -> a.arg() >= 0 && a.arg() < Mastery.Overflow.values().length ? Mastery.buyOver(gear, Mastery.Overflow.values()[a.arg()]) : null;
                default -> null;
            };
            if (msg == null) return;
            p.displayClientMessage(msg, true);
            p.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4f, 1.1f);
        });
    }

    private static Component toggleChip(ItemStack gear, int ordinal) {
        if (ordinal < 0 || ordinal >= ChipType.values().length) return null;
        ChipType t = ChipType.values()[ordinal];
        if (!ChipType.implanted(gear, t)) return null;
        List<String> off = new ArrayList<>(gear.getOrDefault(CtcCore.CHIPS_DISABLED.get(), List.of()));
        boolean nowOff = !off.remove(t.id);
        if (nowOff) off.add(t.id);
        if (off.isEmpty()) gear.remove(CtcCore.CHIPS_DISABLED.get());
        else gear.set(CtcCore.CHIPS_DISABLED.get(), off);
        return Component.translatable(nowOff ? "ctccore.panel.chip_off" : "ctccore.panel.chip_on",
                Component.translatable("item.ctccore." + t.id + "_chip")).withStyle(nowOff ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    private static Component quarry(ItemStack gear, int size) {
        int lvl = Chips.full(gear, ChipType.QUARRY);   // with Chip Focus and a Relic chip, as it digs
        if (lvl <= 0 || size < 1 || size > lvl) return null;
        if (size == lvl) gear.remove(CtcCore.QUARRY_SIZE.get());   // the biggest one is the default, so a new level is used right away
        else gear.set(CtcCore.QUARRY_SIZE.get(), size);
        int w = 2 * size + 1;
        return Component.translatable("ctccore.panel.quarry_set", w + "x" + w).withStyle(ChatFormatting.GOLD);
    }

    private static Component silk(ItemStack gear) {
        if (!ChipType.implanted(gear, ChipType.MALEDICTUS) || Gear.of(gear) != Gear.TOOL) return null;
        boolean on = !Boolean.TRUE.equals(gear.get(CtcCore.SILK_MODE.get()));
        if (on) gear.set(CtcCore.SILK_MODE.get(), true);
        else gear.remove(CtcCore.SILK_MODE.get());
        return Component.translatable(on ? "ctccore.panel.silk_on" : "ctccore.panel.silk_off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /** The same switch as right-clicking the tool in the inventory. */
    private static Component gathering(ItemStack gear) {
        if (!gatherSwitch(gear)) return null;
        if (VoidsteelGear.hasBuiltins(gear)) return VoidsteelGear.cycle(gear);
        boolean off = !GatherEvents.off(gear);
        if (off) gear.set(CtcCore.CHIPS_OFF.get(), true);
        else gear.remove(CtcCore.CHIPS_OFF.get());
        return Component.translatable(off ? "ctccore.panel.gather_off" : "ctccore.panel.gather_on").withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    /** 2.9.1: Steel pickaxe / shovel / axe and Tungsten pickaxe: their wide digging on its own. */
    public static boolean wideDig(ItemStack gear) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(gear.getItem()).toString();
        return id.equals("ctccore:steel_pickaxe") || id.equals("ctccore:steel_shovel") || id.equals("ctccore:steel_axe") || id.equals("ctccore:tungsten_pickaxe");
    }

    private static Component wide(ItemStack gear) {
        if (!wideDig(gear)) return null;
        boolean off = !Boolean.TRUE.equals(gear.get(CtcCore.WIDE_OFF.get()));
        if (off) gear.set(CtcCore.WIDE_OFF.get(), true);
        else gear.remove(CtcCore.WIDE_OFF.get());
        return Component.translatable(off ? "ctccore.panel.wide_off" : "ctccore.panel.wide_on").withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    /** Whether the gear has the gathering / smelting / wide-dig switch. */
    public static boolean gatherSwitch(ItemStack gear) {
        if (VoidsteelGear.hasBuiltins(gear) || Chips22.digToggle(gear)) return true;
        for (ChipType t : ChipType.of(gear)) if (t.switchable(Gear.of(gear))) return true;
        return false;
    }

    // ------------------------------------------------------------------ server -> client: HUD counters

    /** A counter for the HUD (Combo x5, Static x3...); stacks < 0 = a plain label (Moon jump ready). */
    public record Counter(String what, int stacks, int color) implements CustomPacketPayload {
        public static final Type<Counter> TYPE = new Type<>(CtcCore.id("hud_counter"));
        public static final StreamCodec<ByteBuf, Counter> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Counter::what, ByteBufCodecs.VAR_INT, Counter::stacks, ByteBufCodecs.INT, Counter::color, Counter::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleCounter(Counter c, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.Hud.counter(c.what(), c.stacks(), c.color()));
    }

    // ------------------------------------------------------------------ server -> client: Iron tool ore scan

    public record OreScan(List<BlockPos> ores) implements CustomPacketPayload {
        public static final Type<OreScan> TYPE = new Type<>(CtcCore.id("ore_scan"));
        public static final StreamCodec<ByteBuf, OreScan> CODEC = BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(1024)).map(OreScan::new, OreScan::ores);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleOreScan(OreScan s, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ItemFinderClient.showOres(s.ores()));
    }
}
