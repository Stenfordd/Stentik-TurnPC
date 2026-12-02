package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.5 Chip menu (key K) for the tool in hand: Void filter (9 ghost slots: items the tool deletes instead of keeping)
 * and the Maledictus Silk Touch switch (button 0). Ghost slots only copy what you click with, nothing is taken.
 */
public class ChipToolMenu extends AbstractContainerMenu {
    public static final int FILTER = 9, GRID_X = 62, GRID_Y = 17, INV_Y = 84;
    private final Player player;
    private final int heldSlot;
    final SimpleContainer filter = new SimpleContainer(FILTER);

    public ChipToolMenu(int id, Inventory inv) {
        super(CtcCore.CHIP_TOOL_MENU.get(), id);
        this.player = inv.player;
        this.heldSlot = inv.selected;
        List<String> ids = tool().getOrDefault(CtcCore.VOID_FILTER.get(), List.of());
        for (int i = 0; i < Math.min(FILTER, ids.size()); i++) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(ids.get(i)));
            filter.setItem(i, new ItemStack(item));
        }
        for (int i = 0; i < FILTER; i++) addSlot(new Ghost(filter, i, GRID_X + (i % 3) * 18, GRID_Y + (i / 3) * 18));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, 8 + col * 18, INV_Y + row * 18));
        for (int col = 0; col < 9; col++) {
            final int c = col;
            addSlot(new Slot(inv, col, 8 + col * 18, INV_Y + 58) {
                @Override
                public boolean mayPickup(Player p) {
                    return c != heldSlot;   // the tool being set up stays in the hand
                }
            });
        }
    }

    ItemStack tool() {
        return player.getInventory().getItem(heldSlot);
    }

    public boolean hasVoid() {
        return ChipType.has(tool(), ChipType.VOID);
    }

    public boolean hasSilk() {
        return ChipType.has(tool(), ChipType.MALEDICTUS);
    }

    public boolean silkOn() {
        return Boolean.TRUE.equals(tool().get(CtcCore.SILK_MODE.get()));
    }

    /** A slot that shows an item but never holds a real one. */
    static final class Ghost extends Slot {
        Ghost(SimpleContainer c, int i, int x, int y) {
            super(c, i, x, y);
        }

        @Override
        public boolean mayPickup(Player p) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack s) {
            return false;
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player p) {
        if (slotId >= 0 && slotId < FILTER) {
            if (!hasVoid()) return;
            ItemStack carried = getCarried();
            filter.setItem(slotId, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
            save();
            return;
        }
        super.clicked(slotId, button, type, p);
    }

    /** Shift-click in the inventory: into the first free filter slot. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (index < FILTER || !hasVoid()) return ItemStack.EMPTY;
        ItemStack s = slots.get(index).getItem();
        if (s.isEmpty()) return ItemStack.EMPTY;
        for (int i = 0; i < FILTER; i++) if (ItemStack.isSameItem(filter.getItem(i), s)) return ItemStack.EMPTY;
        for (int i = 0; i < FILTER; i++) {
            if (filter.getItem(i).isEmpty()) {
                filter.setItem(i, s.copyWithCount(1));
                save();
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    private void save() {
        if (player.level().isClientSide) return;
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < FILTER; i++) {
            ItemStack s = filter.getItem(i);
            if (!s.isEmpty()) ids.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }
        ItemStack t = tool();
        if (ids.isEmpty()) t.remove(CtcCore.VOID_FILTER.get());
        else t.set(CtcCore.VOID_FILTER.get(), ids);
        broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id != 0 || !hasSilk()) return false;
        ItemStack t = tool();
        if (silkOn()) t.remove(CtcCore.SILK_MODE.get());
        else t.set(CtcCore.SILK_MODE.get(), true);
        p.playNotifySound(SoundEvents.UI_BUTTON_CLICK.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.4f, silkOn() ? 1.3f : 0.7f);
        broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.getInventory().selected == heldSlot && (hasVoid() || hasSilk());
    }

    // ------------------------------------------------------------------ opening (key K on the client)

    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(CtcCore.id("chip_menu"));
        public static final Open INSTANCE = new Open();
        public static final StreamCodec<ByteBuf, Open> CODEC = StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleOpen(Open payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p)) return;
            ItemStack held = p.getMainHandItem();
            if (Gear.of(held) != Gear.TOOL || !(ChipType.has(held, ChipType.VOID) || ChipType.has(held, ChipType.MALEDICTUS))) {
                p.displayClientMessage(Component.translatable("ctccore.chipmenu.none").withStyle(net.minecraft.ChatFormatting.GRAY), true);
                return;
            }
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ChipToolMenu(id, inv), Component.translatable("ctccore.chipmenu.title")));
        });
    }
}
