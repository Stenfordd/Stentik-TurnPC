package dev.stentik.ctccore;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 3.8 the Grand Cog: the goods that are ready and the player's own slots (both only on the Orders page), everything else goes by {@link Act}. */
public class CogMenu extends AbstractContainerMenu {
    public static final int W = 318, H = 236, OUT_X = 60, OUT_Y = 132, INV_X = 78, INV_Y = 153;
    public static final int BONUS = 0, RESERVE = 1, LIMIT = 2, SHARE = 3, LEARN = 4, ORDER = 5, CANCEL = 6, PLATFORM = 7, TIER = 8, SKY = 9;
    public final CogBE be;
    public final ContainerData skins;
    /** Client: the slots are there to be seen. */
    public boolean open;

    /** A click on the screen. */
    public record Act(int op, int a, int b) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(CtcCore.id("cog_act"));
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of((b, x) -> {
            b.writeVarInt(x.op);
            b.writeVarInt(x.a);
            b.writeVarInt(x.b);
        }, b -> new Act(b.readVarInt(), b.readVarInt(), b.readVarInt()));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    static void handle(Act x, IPayloadContext c) {
        c.enqueueWork(() -> {
            if (c.player().containerMenu instanceof CogMenu m && m.stillValid(c.player())) m.be.act(c.player(), x.op, x.a, x.b);
        });
    }

    public CogMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, (CogBE) inv.player.level().getBlockEntity(buf.readBlockPos()));
    }

    public CogMenu(int id, Inventory inv, CogBE be) {
        super(GrandCog.MENU.get(), id);
        this.be = be;
        boolean client = inv.player.level().isClientSide;
        for (int i = 0; i < CogBE.OUT; i++) addSlot(new SlotItemHandler(be.out, i, OUT_X + i * 18, OUT_Y) {
            @Override
            public boolean mayPlace(ItemStack s) {
                return false;
            }

            @Override
            public boolean isActive() {
                return !client || open;
            }
        });
        for (int i = 0; i < 36; i++) addSlot(new Slot(inv, i < 27 ? i + 9 : i - 27, INV_X + i % 9 * 18, i < 27 ? INV_Y + i / 9 * 18 : INV_Y + 58) {
            @Override
            public boolean isActive() {
                return !client || open;
            }
        });
        skins = MachineSkins.track(inv.player);
        addDataSlots(skins);
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        return id >= MachineSkins.BUTTON && MachineSkins.button(p, be, id);
    }

    /** Shift-click: goods into the inventory, stone and raw materials into the Cog. */
    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem(), copy = s.copy();
        if (index < CogBE.OUT) {
            if (!moveItemStackTo(s, CogBE.OUT, CogBE.OUT + 36, true)) return ItemStack.EMPTY;
        } else {
            if (p.level().isClientSide) return ItemStack.EMPTY;   // the server knows how much fits
            int n = be.swallow(s, false);
            if (n == 0) return ItemStack.EMPTY;
            s.shrink(n);
        }
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return index < CogBE.OUT ? copy : ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return !be.isRemoved() && be.formed && p.distanceToSqr(be.point(0, 1, 0)) < 18 * 18;
    }
}
