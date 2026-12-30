package dev.stentik.ctccore;

import dev.stentik.ctccore.FoundryRecipes.Mold;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** 3.6 the Foundry: fuel, 9 to melt, 9 parts, 3 finished, the mold rack, and the player's own slots. The rest is read from the block. */
public class FoundryMenu extends AbstractContainerMenu {
    public static final int W = 278, H = 240, FUEL_X = 75, FUEL_Y = 66, MELT_X = 101, PARTS_X = 163, GRID_Y = 30, OUT_X = 200, PLACE_Y = 90, STEP = 21, MOLD_X = 229, MOLD_Y = 30, INV_X = 58, INV_Y = 160;
    public final FoundryBE be;
    private final int own;
    /** What was paid for each skin. */
    public final net.minecraft.world.inventory.ContainerData skins;

    public FoundryMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (FoundryBE) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public FoundryMenu(int id, Inventory inv, FoundryBE be) {
        super(Foundry.MENU.get(), id);
        this.be = be;
        addSlot(new SlotItemHandler(be.items, FoundryBE.FUEL, FUEL_X, FUEL_Y));
        for (int i = 0; i < 9; i++) addSlot(new SlotItemHandler(be.items, FoundryBE.MELT + i, MELT_X + i % 3 * 18, GRID_Y + i / 3 * 18));
        for (int i = 0; i < 9; i++) addSlot(new SlotItemHandler(be.items, FoundryBE.PARTS + i, PARTS_X + i % 3 * 18, GRID_Y + i / 3 * 18));
        for (int i = 0; i < 3; i++) addSlot(new SlotItemHandler(be.items, FoundryBE.OUT + i, OUT_X, PLACE_Y + i * STEP + 1) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return false;
            }
        });
        for (int i = 0; i < Mold.values().length; i++) addSlot(new SlotItemHandler(be.molds, i, MOLD_X + i % 2 * 18, MOLD_Y + i / 2 * 18));
        own = slots.size();
        for (int i = 0; i < 27; i++) addSlot(new Slot(inv, i + 9, INV_X + i % 9 * 18, INV_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inv, i, INV_X + i * 18, INV_Y + 58));
        skins = MachineSkins.track(inv.player);
        addDataSlots(skins);
    }

    public int own() {
        return own;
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
        if (index < own) {
            if (!moveItemStackTo(s, own, own + 36, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(s, 22, own, false) && !moveItemStackTo(s, 1, 19, false) && !moveItemStackTo(s, 0, 1, false)) return ItemStack.EMPTY;
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return !be.isRemoved() && be.floors > 0 && p.distanceToSqr(be.point(0, 1, 1)) < 144;
    }
}
