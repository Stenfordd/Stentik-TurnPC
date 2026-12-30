package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.FoundryRecipes.Casting;
import dev.stentik.ctccore.FoundryRecipes.Melting;
import dev.stentik.ctccore.FoundryRecipes.Metal;
import dev.stentik.ctccore.FoundryRecipes.Mold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** 3.6: everything the Foundry holds and does; sits in its Core. */
public class FoundryBE extends BlockEntity implements MenuProvider, MachineSkins.Skinned {
    public static final int FUEL = 0, MELT = 1, PARTS = 10, OUT = 19, SLOTS = 22;
    /** 40 ingots of every metal. */
    public static final int TANK = 4000, POWER = 200_000, FE = 200;
    public static final int IDLE = 0, WORKING = 1, NO_ROTATION = 2, NO_FUEL = 3, NO_POWER = 4, LOW = 5, FULL = 6;

    /** One of the three places on the table. */
    public static final class Place {
        public ResourceLocation recipe;
        public boolean auto;
        /** Ticks since the metal started to run, 0 = nothing in it. */
        public int progress, time;
        public ItemStack making = ItemStack.EMPTY;
        public Metal metal = Metal.TITANIUM;
    }

    public int floors, burn, burnTotal, status;
    private int skin;
    /** The metal of the glowing pool: what melts or is poured right now. */
    public Metal shown = Metal.TITANIUM;
    public final int[] tanks = new int[Metal.values().length];
    public final Place[] places = { new Place(), new Place(), new Place() };
    public float melt, speed;
    boolean recheck = true;
    private boolean dirty, known;
    private int hint, clock = (int) (Math.random() * 40);
    /** Self test: rotation without a machine at the shaft. */
    float turned;

    /** Client: when a floor came down (milliseconds), for its animation; and a clock that goes on between two packets. */
    public final long[] landed = { -100000, -100000, -100000, -100000 };
    public float angle, lastAngle;
    public long hintUntil;

    public final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            if (level == null) return true;
            return slot == FUEL ? fuel(s) : slot < PARTS ? FoundryRecipes.melting(level, s) != null : slot < OUT && part(s);
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };
    /** One place for every mold; one mold is enough for all three places on the table. */
    public final ItemStackHandler molds = new ItemStackHandler(Mold.values().length) {
        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            return s.getItem() instanceof Foundry.MoldItem m && m.mold.ordinal() == slot;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };
    public final Power energy = new Power();
    /** Hoppers, funnels and chutes on any of its blocks: everything finds its slot, only finished things come out. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack s, boolean simulate) {
            return slot >= OUT || !items.isItemValid(slot, s) ? s : items.insertItem(slot, s, simulate);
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
            return slot < OUT && items.isItemValid(slot, s);
        }
    };
    /** Pipes take Molten VoidSteel out (for the Spouts). */
    public final IFluidHandler pipe = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            Fluid f = voidsteel();
            return f == Fluids.EMPTY || tanks[Metal.VOIDSTEEL.ordinal()] <= 0 ? FluidStack.EMPTY : new FluidStack(f, tanks[Metal.VOIDSTEEL.ordinal()]);
        }

        @Override
        public int getTankCapacity(int tank) {
            return TANK;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack s) {
            return false;
        }

        @Override
        public int fill(FluidStack s, FluidAction a) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack s, FluidAction a) {
            return s.is(voidsteel()) ? drain(s.getAmount(), a) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int max, FluidAction a) {
            Fluid f = voidsteel();
            int n = Math.min(max, tanks[Metal.VOIDSTEEL.ordinal()]);
            if (f == Fluids.EMPTY || n <= 0) return FluidStack.EMPTY;
            if (a.execute()) {
                tanks[Metal.VOIDSTEEL.ordinal()] -= n;
                changed();
            }
            return new FluidStack(f, n);
        }
    };

    public final class Power extends EnergyStorage {
        Power() {
            super(POWER, POWER, 0);
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = super.receiveEnergy(max, simulate);
            if (n > 0 && !simulate) changed();
            return n;
        }

        void use(int n) {
            energy = Math.max(0, energy - n);
        }

        public void set(int n) {
            energy = n;
        }
    }

    public FoundryBE(BlockPos pos, BlockState s) {
        super(Foundry.BE.get(), pos, s);
    }

    private static Fluid voidsteel() {
        return BuiltInRegistries.FLUID.get(ResourceLocation.parse("ctc:molten_voidsteel"));
    }

    static boolean fuel(ItemStack s) {
        return !s.isEmpty() && s.getBurnTime(null) > 0;
    }

    private boolean part(ItemStack s) {
        for (var r : FoundryRecipes.castings(level)) for (var p : r.value().parts()) if (p.ingredient().test(s)) return true;
        return false;
    }

    public Direction front() {
        return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    public BlockPos at(int x, int y, int z) {
        return Foundry.at(worldPosition, front(), x, y, z);
    }

    /** A point of the machine: from its middle on the ground, x to the right, z to the front. */
    public Vec3 point(double x, double y, double z) {
        Direction f = front(), r = f.getCounterClockWise();
        Vec3 m = Vec3.atBottomCenterOf(at(0, 0, 0));
        return m.add(r.getStepX() * x + f.getStepX() * z, y, r.getStepZ() * x + f.getStepZ() * z);
    }

    @Override
    public int skin() {
        return skin;
    }

    @Override
    public void skin(int i) {
        skin = i;
        changed();
    }

    void changed() {
        setChanged();
        dirty = true;
    }

    void hint() {
        hint = 400;
        dirty = true;
    }

    // ------------------------------------------------------------------ standing or not

    private List<BlockPos> all(int upTo) {
        List<BlockPos> out = new ArrayList<>();
        out.add(worldPosition);
        for (int f = 1; f <= upTo; f++) for (var s : Foundry.spots(f)) out.add(s.in(worldPosition, front()));
        return out;
    }

    /** Tells the other blocks that they belong to this one. */
    private void register(int n) {
        synchronized (Foundry.class) {
            Map<BlockPos, FoundryBE> m = Foundry.parts(level);
            m.values().removeIf(b -> b == this || b.isRemoved());
            if (n > 0) for (BlockPos p : all(n)) m.put(p.immutable(), this);
        }
    }

    private boolean loaded() {
        BlockPos a = at(-3, 0, -3), b = at(3, 13, 5);
        return level.hasChunksAt(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
    }

    private void check() {
        int now = Foundry.floors(level, worldPosition, front());
        if (now != floors || !known) set(now, true);
        known = true;
    }

    private void set(int now, boolean core) {
        int was = floors;
        floors = now;
        Direction front = front();
        for (int f = 1; f <= 3; f++) for (var s : Foundry.spots(f)) {
            BlockPos p = s.in(worldPosition, front);
            BlockState st = level.getBlockState(p);
            boolean on = f <= now;
            if (Foundry.drive(s) && Seismic.CREATE) {
                boolean is = st.is(CreateMachines.FOUNDRY_DRIVE.get());
                if (on && !is && st.is(Foundry.CASING.get())) { level.setBlock(p, FoundryDrive.state(s.x() > 0 ? front.getCounterClockWise() : front.getClockWise()), 3); continue; }
                if (!on && is) { level.setBlock(p, Foundry.CASING.get().defaultBlockState(), 3); continue; }
                if (is) continue;
            }
            if (st.is(s.block()) && st.getValue(Foundry.FORMED) != on && (on || Foundry.at(level, p) == this || Foundry.at(level, p) == null)) level.setBlock(p, st.setValue(Foundry.FORMED, on), 2 | 16);
        }
        if (core && getBlockState().getValue(Foundry.FORMED) != now > 0) level.setBlock(worldPosition, getBlockState().setValue(Foundry.FORMED, now > 0), 3);
        register(now);
        for (BlockPos p : all(3)) level.invalidateCapabilities(p);
        if (now > was && core) {
            Vec3 m = point(0, Foundry.TOP[now], 0);
            level.playSound(null, m.x, m.y, m.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1f, 0.5f);
            level.playSound(null, m.x, m.y, m.z, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.6f, 0.6f);
        }
        changed();
    }

    /** The Core is gone: everything in it falls out, the metal as ingots. */
    void destroyed() {
        if (level == null || level.isClientSide) return;
        set(0, false);
        register(0);
        for (ItemStackHandler h : new ItemStackHandler[] { items, molds }) for (int i = 0; i < h.getSlots(); i++) drop(h.getStackInSlot(i));
        for (Place p : places) drop(p.making);
        String[] ingots = { "northstar:titanium_ingot", "cataclysm:witherite_ingot", "northstar:martian_steel_ingot", "northstar:tungsten_ingot", "ctc:voidsteel_ingot" };
        for (int i = 0; i < tanks.length; i++) {
            Item it = FoundryRecipes.item(ingots[i]);
            if (it != Items.AIR && tanks[i] >= 100) drop(new ItemStack(it, tanks[i] / 100));
        }
    }

    private void drop(ItemStack s) {
        if (!s.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), s);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) synchronized (Foundry.class) {
            Foundry.parts(level).values().removeIf(b -> b == this);
        }
    }

    // ------------------------------------------------------------------ work

    void tick() {
        if (hint > 0 && --hint == 0) dirty = true;
        long now = clock++;
        if ((recheck || now % 40 == 0) && loaded()) {
            recheck = false;
            check();
        }
        if (floors > 0 && known) {
            if (now % 5 == 0) inside();
            melt();
            for (int i = 0; i < 3; i++) cast(i, now);
            boolean lit = burn > 0 || java.util.Arrays.stream(tanks).sum() > 0;
            if (getBlockState().getValue(Foundry.LIT) != lit) level.setBlock(worldPosition, getBlockState().setValue(Foundry.LIT, lit), 3);
        }
        if (dirty && now % 4 == 0 || now % 20 == 0 && (status == WORKING || busy())) {
            dirty = false;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    private boolean busy() {
        return places[0].progress + places[1].progress + places[2].progress > 0;
    }

    /** What falls in from above is taken, the rest and every player is put in front of the table. */
    private void inside() {
        Vec3 a = point(-1.5, 0.9, -1.5), b = point(1.5, Foundry.TOP[Math.min(floors, 2)] + 0.4, 1.5);
        for (Entity e : level.getEntities((Entity) null, new AABB(a, b), x -> x instanceof ItemEntity || x instanceof Player p && !p.isSpectator() && !p.isCreative())) {
            if (e instanceof ItemEntity it) {
                ItemStack left = it.getItem().copy();
                for (int i = 0; i < SLOTS && !left.isEmpty(); i++) left = automation.insertItem((i + MELT) % SLOTS, left, false);
                if (left.getCount() != it.getItem().getCount()) level.playSound(null, e.blockPosition(), SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.8f, 0.8f);
                if (left.isEmpty()) { it.discard(); continue; }
                it.setItem(left);
            }
            Vec3 out = point(0, 0.7, 5.4);
            e.teleportTo(out.x, out.y, out.z);
            e.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void melt() {
        float was = speed;
        speed = !Seismic.CREATE || turned > 0 ? Math.max(1, turned) : Math.min(4, Math.max(Math.abs(FoundryDrive.speed(level, at(-2, 1, 0))), Math.abs(FoundryDrive.speed(level, at(2, 1, 0)))) / 64f);
        if (was != speed) dirty = true;
        int before = status, slot = -1;
        Melting r = null;
        status = IDLE;
        for (int i = MELT; i < PARTS && slot < 0; i++) {
            Melting m = FoundryRecipes.melting(level, items.getStackInSlot(i));
            if (m == null) continue;
            if (m.metal().floor > floors) { status = Math.max(status, LOW); continue; }
            if (tanks[m.metal().ordinal()] + m.amount() > TANK) { status = Math.max(status, FULL); continue; }
            slot = i;
            r = m;
        }
        if (slot >= 0) {
            boolean arc = r.metal().floor >= 2;
            int need = arc ? Math.max(1, Math.round(FE * speed)) : 0;
            if (speed <= 0) status = NO_ROTATION;
            else if (energy.getEnergyStored() < need) status = NO_POWER;
            else if (burn <= 0 && !ignite()) status = NO_FUEL;
            else {
                status = WORKING;
                if (shown != r.metal()) { shown = r.metal(); dirty = true; }
                burn--;
                energy.use(need);
                melt += speed / r.time();
                if (melt >= 1) {
                    melt = 0;
                    items.extractItem(slot, 1, false);
                    tanks[r.metal().ordinal()] += r.amount();
                    changed();
                }
            }
        } else melt = 0;
        if (before != status) dirty = true;
    }

    private boolean ignite() {
        ItemStack s = items.getStackInSlot(FUEL);
        int t = s.isEmpty() ? 0 : s.getBurnTime(null);
        if (t <= 0) return false;
        ItemStack rest = s.getCraftingRemainingItem();
        s.shrink(1);
        items.setStackInSlot(FUEL, s.isEmpty() ? rest : s);
        burn = burnTotal = t;
        changed();
        return true;
    }

    /** Null = it can start; otherwise what is missing (a translation key). */
    public String cannot(int i) {
        Place p = places[i];
        Casting c = FoundryRecipes.casting(level, p.recipe);
        if (c == null) return "ctccore.foundry.no.recipe";
        if (molds.getStackInSlot(c.mold().ordinal()).isEmpty()) return "ctccore.foundry.no.mold";
        if (c.metal().floor > floors) return "ctccore.foundry.no.floor" + c.metal().floor;
        if (p.progress > 0) return "ctccore.foundry.no.busy";
        ItemStack out = items.getStackInSlot(OUT + i);
        if (!out.isEmpty() && (!ItemStack.isSameItemSameComponents(out, c.result()) || out.getCount() + c.result().getCount() > out.getMaxStackSize())) return "ctccore.foundry.no.room";
        for (var part : c.parts()) if (count(part.ingredient()) < part.count()) return "ctccore.foundry.no.parts";
        return tanks[c.metal().ordinal()] < c.amount() ? "ctccore.foundry.no.metal" : null;
    }

    public int count(net.minecraft.world.item.crafting.Ingredient in) {
        int n = 0;
        for (int i = PARTS; i < OUT; i++) if (in.test(items.getStackInSlot(i))) n += items.getStackInSlot(i).getCount();
        return n;
    }

    private boolean start(int i) {
        if (cannot(i) != null) return false;
        Place p = places[i];
        Casting c = FoundryRecipes.casting(level, p.recipe);
        for (var part : c.parts()) {
            int n = part.count();
            for (int s = PARTS; s < OUT && n > 0; s++) if (part.ingredient().test(items.getStackInSlot(s))) n -= items.extractItem(s, n, false).getCount();
        }
        tanks[c.metal().ordinal()] -= c.amount();
        p.making = c.result().copy();
        p.metal = c.metal();
        p.time = c.time();
        p.progress = 1;
        shown = c.metal();
        sound(SoundEvents.BUCKET_EMPTY_LAVA, i, 0.8f, 0.8f);
        changed();
        return true;
    }

    private void sound(SoundEvent s, int place, float volume, float pitch) {
        Vec3 v = point(place * 1.6 - 1.6, 1, 4.2);
        level.playSound(null, v.x, v.y, v.z, s, SoundSource.BLOCKS, volume, pitch);
    }

    private void cast(int i, long now) {
        Place p = places[i];
        if (p.progress <= 0) {
            if (p.auto && now % 10 == i) start(i);
            return;
        }
        p.progress++;
        setChanged();
        if (p.progress == (int) (p.time * COOL)) sound(SoundEvents.LAVA_EXTINGUISH, i, 0.5f, 0.9f);
        if (p.progress < p.time) return;
        ItemStack out = items.getStackInSlot(OUT + i);
        if (out.isEmpty()) items.setStackInSlot(OUT + i, p.making);
        else if (ItemStack.isSameItemSameComponents(out, p.making) && out.getCount() + p.making.getCount() <= out.getMaxStackSize()) items.setStackInSlot(OUT + i, out.copyWithCount(out.getCount() + p.making.getCount()));
        else { p.progress = p.time; return; }   // something was put in between: wait
        p.progress = 0;
        p.making = ItemStack.EMPTY;
        sound(SoundEvents.ANVIL_USE, i, 0.35f, 1.5f);
        changed();
    }

    /** From this part of the time on the metal no longer runs and cools down. */
    public static final float COOL = 0.55f;

    /** A click on the table takes the finished thing. */
    boolean take(Player p, Vec3 hit) {
        int i = Foundry.place(worldPosition, front(), hit);
        ItemStack s = items.getStackInSlot(OUT + i);
        if (s.isEmpty()) return false;
        items.setStackInSlot(OUT + i, ItemStack.EMPTY);
        if (!p.getInventory().add(s)) p.drop(s, false);
        sound(SoundEvents.ITEM_PICKUP, i, 0.4f, 1.2f);
        return true;
    }

    /** From the screen: 1000 * place + n picks the casting n, 5000 + place casts once, 5010 + place switches Auto, 5020 + place forgets it. */
    boolean button(int id) {
        if (id >= 0 && id < 3000) {
            var all = FoundryRecipes.castings(level);
            if (id % 1000 >= all.size()) return false;
            var r = all.get(id % 1000);
            if (molds.getStackInSlot(r.value().mold().ordinal()).isEmpty()) return false;
            places[id / 1000].recipe = r.id();
        } else if (id >= 5000 && id < 5003) start(id - 5000);
        else if (id >= 5010 && id < 5013) places[id - 5010].auto = !places[id - 5010].auto;
        else if (id >= 5020 && id < 5023) { places[id - 5020].recipe = null; places[id - 5020].auto = false; }
        else return false;
        changed();
        return true;
    }

    // ------------------------------------------------------------------ client

    void clientTick() {
        lastAngle = angle;
        if (floors <= 0) return;
        angle += speed * 0.12f;
        for (Place p : places) if (p.progress > 0 && p.progress < p.time) p.progress++;
        if (status == WORKING) {
            burn = Math.max(0, burn - 1);
            if (level.random.nextInt(24) == 0) {
                Vec3 v = point(0, 1, 2.6);
                level.playLocalSound(v.x, v.y, v.z, level.random.nextInt(3) == 0 ? SoundEvents.LAVA_AMBIENT : SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.6f, 0.7f + level.random.nextFloat() * 0.3f, false);
            }
        }
    }

    // ------------------------------------------------------------------ data

    private CompoundTag data(HolderLookup.Provider lookup, boolean client) {
        CompoundTag t = new CompoundTag();
        t.putInt("floors", floors);
        t.putInt("skin", skin);
        t.putInt("burn", burn);
        t.putInt("burnTotal", burnTotal);
        t.putIntArray("tanks", tanks);
        t.putInt("shown", shown.ordinal());
        t.putFloat("melt", melt);
        t.putInt("energy", energy.getEnergyStored());
        t.put("items", items.serializeNBT(lookup));
        t.put("molds", molds.serializeNBT(lookup));
        ListTag l = new ListTag();
        for (Place p : places) {
            CompoundTag q = new CompoundTag();
            if (p.recipe != null) q.putString("recipe", p.recipe.toString());
            q.putBoolean("auto", p.auto);
            q.putInt("progress", p.progress);
            q.putInt("time", p.time);
            q.putInt("metal", p.metal.ordinal());
            if (!p.making.isEmpty()) q.put("making", p.making.save(lookup));
            l.add(q);
        }
        t.put("places", l);
        if (client) {
            t.putInt("status", status);
            t.putFloat("speed", speed);
            t.putInt("hint", hint);
        }
        return t;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("foundry", data(lookup, false));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        CompoundTag t = tag.getCompound("foundry");
        if (t.isEmpty()) return;
        int was = floors;
        floors = t.getInt("floors");
        skin = t.getInt("skin");
        burn = t.getInt("burn");
        burnTotal = t.getInt("burnTotal");
        int[] a = t.getIntArray("tanks");
        for (int i = 0; i < tanks.length; i++) tanks[i] = i < a.length ? a[i] : 0;
        shown = Metal.values()[Math.floorMod(t.getInt("shown"), Metal.values().length)];
        melt = t.getFloat("melt");
        energy.set(t.getInt("energy"));
        items.deserializeNBT(lookup, t.getCompound("items"));
        CompoundTag rack = t.getCompound("molds");
        rack.putInt("Size", Mold.values().length);   // so that new kinds of molds fit in later
        molds.deserializeNBT(lookup, rack);
        ListTag l = t.getList("places", 10);
        for (int i = 0; i < 3 && i < l.size(); i++) {
            CompoundTag q = l.getCompound(i);
            Place p = places[i];
            p.recipe = q.contains("recipe") ? ResourceLocation.tryParse(q.getString("recipe")) : null;
            p.auto = q.getBoolean("auto");
            p.progress = q.getInt("progress");
            p.time = q.getInt("time");
            p.metal = Metal.values()[Math.floorMod(q.getInt("metal"), Metal.values().length)];
            p.making = q.contains("making") ? ItemStack.parseOptional(lookup, q.getCompound("making")) : ItemStack.EMPTY;
        }
        if (!t.contains("speed")) return;
        status = t.getInt("status");
        speed = t.getFloat("speed");
        if (level != null && level.isClientSide) {
            hintUntil = t.getInt("hint") > 0 ? level.getGameTime() + t.getInt("hint") : 0;
            if (known) for (int f = was + 1; f <= floors; f++) landed[f] = net.minecraft.Util.getMillis();
            if (!known || was != floors) register(floors);
            known = true;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level.isClientSide) {
            register(floors);
            known = true;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag t = super.getUpdateTag(lookup);
        t.put("foundry", data(lookup, true));
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("ctccore.foundry");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new FoundryMenu(id, inv, this);
    }

}
