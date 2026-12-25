package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * 3.5.2: what the Tunnel Bore digs while it only digs stays inside of it, like in a drawer: one slot for every item, any number in it, as many
 * slots as it takes. Every slot can press nine of its items into the next bigger one (stone into compressed stone, raw iron into its block, ...),
 * but only where a recipe leads back again, so nothing can get lost by it.
 */
public class BoreStock implements IItemHandler {
    static final class Slot {
        final ItemStack one;
        long n;

        Slot(ItemStack one, long n) {
            this.one = one;
            this.n = n;
        }
    }

    private final TunnelBore.BE be;
    final List<Slot> slots = new ArrayList<>();
    /** Which items get pressed; what was never chosen follows the item it is pressed out of. */
    final Map<Item, Boolean> press = new LinkedHashMap<>();
    private final Map<Item, Optional<Item>> bigger = new HashMap<>();

    BoreStock(TunnelBore.BE be) {
        this.be = be;
    }

    boolean isEmpty() {
        return slots.isEmpty();
    }

    long count(Item i) {
        long n = 0;
        for (Slot s : slots) if (s.one.is(i)) n += s.n;
        return n;
    }

    private Slot slot(ItemStack s) {
        for (Slot x : slots) if (ItemStack.isSameItemSameComponents(x.one, s)) return x;
        return null;
    }

    void add(ItemStack s, long n) {
        if (s.isEmpty() || n <= 0) return;
        Slot x = slot(s);
        if (x == null) slots.add(new Slot(s.copyWithCount(1), n));
        else x.n += n;
    }

    /** Takes up to that many out, never more than one stack of the item. */
    ItemStack take(ItemStack s, int n, boolean simulate) {
        Slot x = slot(s);
        if (x == null || n <= 0) return ItemStack.EMPTY;
        int got = (int) Math.min(x.n, Math.min(n, x.one.getMaxStackSize()));
        ItemStack out = x.one.copyWithCount(got);
        if (!simulate) {
            x.n -= got;
            if (x.n <= 0) slots.remove(x);
            be.setChanged();
        }
        return out;
    }

    // ---------- pressing ----------

    /** Compressed stone: 0 = Compressed ... 4 = Pentuple, -1 for everything else. */
    private static int tier(Item i) {
        for (int k = 0; k < CreateMachines.COMPRESSED.size(); k++) if (CreateMachines.COMPRESSED.get(k).get().asItem() == i) return k % 5;
        return -1;
    }

    /** What nine of them make, or null: only if one of that gives nine of them back. */
    Item bigger(Level l, Item i) {
        return bigger.computeIfAbsent(i, k -> {
            ItemStack one = new ItemStack(k);
            var nine = CraftingInput.of(3, 3, java.util.Collections.nCopies(9, one));
            var up = l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, nine, l);
            if (up.isEmpty()) return Optional.empty();
            ItemStack big = up.get().value().assemble(nine, l.registryAccess());
            if (big.getCount() != 1 || big.is(k) || !big.isComponentsPatchEmpty()) return Optional.empty();
            var single = CraftingInput.of(1, 1, List.of(big));
            var down = l.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, single, l);
            if (down.isEmpty()) return Optional.empty();
            ItemStack back = down.get().value().assemble(single, l.registryAccess());
            return back.is(k) && back.getCount() == 9 && back.isComponentsPatchEmpty() ? Optional.of(big.getItem()) : Optional.empty();
        }).orElse(null);
    }

    /** The Cutter Ring this step needs: 0 = none, 1 = 7 x 7, 2 = 9 x 9, 3 = 15 x 15. Without a ring stone goes up to Double, every ring adds one. */
    static int ring(Item to) {
        return Math.max(0, tier(to) - 1);
    }

    boolean pressed(Item i) {
        return press.getOrDefault(i, false);
    }

    void squeeze(Level l) {
        for (boolean more = true; more; ) {
            more = false;
            for (Slot s : List.copyOf(slots)) {
                if (s.n < 9 || !s.one.isComponentsPatchEmpty() || !pressed(s.one.getItem())) continue;
                Item to = bigger(l, s.one.getItem());
                if (to == null || ring(to) > be.cut || Boolean.FALSE.equals(be.voids.get(to))) continue;
                long made = s.n / 9;
                s.n %= 9;
                if (s.n == 0) slots.remove(s);
                press.putIfAbsent(to, true);
                add(new ItemStack(to), made);
                more = true;
            }
        }
    }

    // ---------- saving ----------

    CompoundTag save(HolderLookup.Provider lookup) {
        ListTag list = new ListTag(), marks = new ListTag();
        for (Slot s : slots) {
            CompoundTag t = new CompoundTag();
            t.put("item", s.one.save(lookup));
            t.putLong("n", s.n);
            list.add(t);
        }
        press.forEach((i, on) -> {
            CompoundTag t = new CompoundTag();
            t.putString("item", BuiltInRegistries.ITEM.getKey(i).toString());
            t.putBoolean("on", on);
            marks.add(t);
        });
        CompoundTag out = new CompoundTag();
        out.put("slots", list);
        out.put("press", marks);
        return out;
    }

    void load(CompoundTag tag, HolderLookup.Provider lookup) {
        slots.clear();
        press.clear();
        for (Tag t : tag.getList("slots", Tag.TAG_COMPOUND)) ItemStack.parse(lookup, ((CompoundTag) t).getCompound("item")).ifPresent(s -> add(s, ((CompoundTag) t).getLong("n")));
        for (Tag t : tag.getList("press", Tag.TAG_COMPOUND)) {
            Item i = BuiltInRegistries.ITEM.get(ResourceLocation.parse(((CompoundTag) t).getString("item")));
            if (i != Items.AIR) press.put(i, ((CompoundTag) t).getBoolean("on"));
        }
    }

    // ---------- funnels and pipes: only out, and only while it turns ----------

    @Override
    public int getSlots() {
        return be.turning() ? slots.size() : 0;
    }

    @Override
    public ItemStack getStackInSlot(int i) {
        if (i < 0 || i >= getSlots()) return ItemStack.EMPTY;
        Slot s = slots.get(i);
        return s.one.copyWithCount((int) Math.min(s.n, s.one.getMaxStackSize()));
    }

    @Override
    public ItemStack insertItem(int i, ItemStack s, boolean simulate) {
        return s;
    }

    @Override
    public ItemStack extractItem(int i, int n, boolean simulate) {
        return i < 0 || i >= getSlots() ? ItemStack.EMPTY : take(slots.get(i).one, n, simulate);
    }

    @Override
    public int getSlotLimit(int i) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isItemValid(int i, ItemStack s) {
        return false;
    }
}
