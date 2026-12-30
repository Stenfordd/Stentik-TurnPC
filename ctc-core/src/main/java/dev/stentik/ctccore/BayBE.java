package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** 3.7: everything the Assembly Bay holds and does; sits in its core. */
public class BayBE extends Machines.Big {
    public static final int IN = 18, OUT = 18, POWER = 500_000;

    /** What is chosen, and what is being built right now. */
    public ResourceLocation recipe, building;
    /** Ticks of work done, and whether it stands still for want of FE. */
    public int progress;
    public boolean hungry;
    private ItemStack making = ItemStack.EMPTY;
    /** Client: parts put on so far, for the sound. */
    private int heard;

    public final ItemStackHandler items = new ItemStackHandler(IN + 1) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            if (slot >= IN) return false;
            if (level == null) return true;
            for (var r : BayRecipe.all(level)) for (var p : r.value().parts()) if (p.ingredient().test(s)) return true;
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };
    public final Power energy = new Power();
    /** Hoppers, funnels and chutes on any block: parts go in, only the finished machine comes out. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack s, boolean simulate) {
            return items.isItemValid(slot, s) ? items.insertItem(slot, s, simulate) : s;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot < OUT ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            return items.isItemValid(slot, s);
        }
    };

    public final class Power extends EnergyStorage {
        Power() {
            super(POWER, POWER, 0);
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = super.receiveEnergy(max, simulate);
            if (n > 0 && !simulate) setChanged();
            return n;
        }

        void use(int n) {
            energy = Math.max(0, energy - n);
        }

        public void set(int n) {
            energy = Math.max(0, Math.min(capacity, n));
        }
    }

    public BayBE(BlockPos pos, BlockState s) {
        super(Bay.BE.get(), pos, s);
    }

    @Override
    public Machines.Shape shape() {
        return Bay.SHAPE;
    }

    @Override
    protected List<ItemStack> contents() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < items.getSlots(); i++) out.add(items.getStackInSlot(i));
        out.addAll(used);   // broken in the middle of the work: the parts come back
        return out;
    }

    /** The parts that went into the machine on the plate. */
    private final List<ItemStack> used = new ArrayList<>();

    /** A click on the plate takes the finished machine. */
    @Override
    protected boolean take(Player p, BlockPos where) {
        ItemStack s = items.getStackInSlot(OUT);
        if (s.isEmpty() || where.distManhattan(at(0, 0, 0)) > 4 || where.getY() != worldPosition.getY()) return false;
        items.setStackInSlot(OUT, ItemStack.EMPTY);
        if (!p.getInventory().add(s)) p.drop(s, false);
        level.playSound(null, where, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5f, 1.1f);
        return true;
    }

    public int count(net.minecraft.world.item.crafting.Ingredient in) {
        int n = 0;
        for (int i = 0; i < IN; i++) if (in.test(items.getStackInSlot(i))) n += items.getStackInSlot(i).getCount();
        return n;
    }

    /** Null = it can start; otherwise what is missing (a translation key). */
    public String cannot() {
        if (building != null) return hungry ? "ctccore.bay.hungry" : "ctccore.bay.working";
        BayRecipe r = BayRecipe.of(level, recipe);
        if (r == null) return "ctccore.bay.choose";
        if (!items.getStackInSlot(OUT).isEmpty()) return "ctccore.bay.take";
        for (var p : r.parts()) if (count(p.ingredient()) < p.count()) return "ctccore.bay.parts";
        return energy.getEnergyStored() < r.energy() / r.time() ? "ctccore.bay.power" : null;
    }

    /** From the screen: n = choose the machine n, 100 = build it. */
    boolean button(int id) {
        var all = BayRecipe.all(level);
        if (id == 100) return start();
        if (id < 0 || id >= all.size()) return false;
        recipe = all.get(id).id();
        changed();
        return true;
    }

    private boolean start() {
        if (cannot() != null) return false;
        BayRecipe r = BayRecipe.of(level, recipe);
        used.clear();
        for (var p : r.parts()) {
            int n = p.count();
            for (int i = 0; i < IN && n > 0; i++) if (p.ingredient().test(items.getStackInSlot(i))) {
                ItemStack s = items.extractItem(i, n, false);
                n -= s.getCount();
                used.add(s);
            }
        }
        building = recipe;
        making = r.result().copy();
        progress = 0;
        Vec3 m = point(0, 2, 0);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.2f, 0.6f);
        changed();
        return true;
    }

    void tick() {
        base();
        if (!formed || building == null) return;
        BayRecipe r = BayRecipe.of(level, building);
        if (r == null) {   // the recipe is gone (a changed pack): everything comes back
            for (ItemStack s : used) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), s);
            used.clear();
            building = null;
            changed();
            return;
        }
        int need = Math.max(1, r.energy() / r.time());
        boolean no = energy.getEnergyStored() < need;
        if (no != hungry) {
            hungry = no;
            changed();
        }
        if (no) return;
        energy.use(need);
        setChanged();
        if (++progress % 40 == 0) dirty = true;
        if (progress < r.time()) return;
        items.setStackInSlot(OUT, making);
        making = ItemStack.EMPTY;
        used.clear();
        building = null;
        progress = 0;
        Vec3 m = point(0, 2, 0);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7f, 0.7f);
        level.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8f, 0.8f);
        changed();
    }

    void clientTick() {
        if (building == null || hungry) return;
        BayRecipe r = BayRecipe.of(level, building);
        if (r == null || progress >= r.time()) return;
        progress++;
        int now = progress * 24 / r.time();   // a hand every now and then
        if (now == heard) return;
        heard = now;
        Vec3 v = point(0, 2, 0);
        level.playLocalSound(v.x, v.y, v.z, now % 3 == 0 ? SoundEvents.ANVIL_USE : now % 3 == 1 ? SoundEvents.PISTON_CONTRACT : SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, now % 3 == 0 ? 0.25f : 0.6f, 0.8f + level.random.nextFloat() * 0.4f, false);
    }

    /** What stands on the plate or shall be built next, for the picture. */
    public BayRecipe shown() {
        if (building != null) return BayRecipe.of(level, building);
        ItemStack s = items.getStackInSlot(OUT);
        if (!s.isEmpty()) for (var r : BayRecipe.all(level)) if (r.value().result().is(s.getItem())) return r.value();
        return BayRecipe.of(level, recipe);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("items", items.serializeNBT(lookup));
        tag.putInt("energy", energy.getEnergyStored());
        tag.putInt("progress", progress);
        tag.putBoolean("hungry", hungry);
        if (recipe != null) tag.putString("recipe", recipe.toString());
        if (building != null) tag.putString("building", building.toString());
        if (!making.isEmpty()) tag.put("making", making.save(lookup));
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (ItemStack s : used) if (!s.isEmpty()) l.add(s.save(lookup));
        tag.put("used", l);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        items.deserializeNBT(lookup, tag.getCompound("items"));
        energy.set(tag.getInt("energy"));
        progress = tag.getInt("progress");
        hungry = tag.getBoolean("hungry");
        recipe = tag.contains("recipe") ? ResourceLocation.tryParse(tag.getString("recipe")) : null;
        building = tag.contains("building") ? ResourceLocation.tryParse(tag.getString("building")) : null;
        making = tag.contains("making") ? ItemStack.parseOptional(lookup, tag.getCompound("making")) : ItemStack.EMPTY;
        used.clear();
        for (var t : tag.getList("used", 10)) ItemStack.parse(lookup, t).ifPresent(used::add);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ctccore.assembly_bay");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new BayMenu(id, inv, this);
    }
}
