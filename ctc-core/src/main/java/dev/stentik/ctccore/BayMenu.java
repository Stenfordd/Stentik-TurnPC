package dev.stentik.ctccore;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** 3.7 the Assembly Bay: 18 slots for parts, one for the finished machine, and the player's own. */
public class BayMenu extends AbstractContainerMenu {
    public static final int W = 212, H = 240, PARTS_X = 12, PARTS_Y = 112, OUT_X = 160, OUT_Y = 30, INV_X = 26, INV_Y = 160;
    public final BayBE be;
    public final ContainerData skins, power;

    public BayMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (BayBE) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public BayMenu(int id, Inventory inv, BayBE be) {
        super(Bay.MENU.get(), id);
        this.be = be;
        for (int i = 0; i < BayBE.IN; i++) addSlot(new SlotItemHandler(be.items, i, PARTS_X + i % 9 * 18, PARTS_Y + i / 9 * 18));
        addSlot(new SlotItemHandler(be.items, BayBE.OUT, OUT_X, OUT_Y));
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, INV_X + i % 9 * 18, INV_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, INV_X + i * 18, INV_Y + 58));
        skins = MachineSkins.track(inv.player);
        addDataSlots(skins);
        power = be.getLevel().isClientSide ? new SimpleContainerData(1) : new ContainerData() {
            @Override
            public int get(int i) {
                return be.energy.getEnergyStored() / 100;
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return 1;
            }
        };
        addDataSlots(power);
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        return id >= MachineSkins.BUTTON ? MachineSkins.button(p, be, id) : be.button(id);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        int own = BayBE.IN + 1;
        if (index < own ? !moveItemStackTo(s, own, own + 36, true) : !moveItemStackTo(s, 0, BayBE.IN, false)) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return !be.isRemoved() && be.formed && p.distanceToSqr(be.point(0, 1, 0)) < 225;
    }
}
