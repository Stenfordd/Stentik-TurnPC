package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.CogGoods.Good;
import dev.stentik.ctccore.CogZone.Bonus;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** 3.8 the heart of the Grand Cog: SU and FE in, bonuses for the base, Matter and goods, the Overdrive, and the Service Platform. */
public class CogBE extends Machines.Big {
    public static final int OUT = 14, MOST_ORDERS = 12, MOST_PIECES = 9999;
    /** What the platform can do once it is paid for. */
    public static final int CHARGE = 0, REPAIR = 1;

    public static final class Order {
        public final Good good;
        public int left;

        Order(Good good, int left) {
            this.good = good;
            this.left = left;
        }
    }

    // ---------- what the players set
    /** The level they want of every bonus. */
    public final int[] want = new int[Bonus.ALL.length];
    /** Percent of the SU that always stays for the base; the most SU it may take (0 = whatever is left); percent put aside for the Overdrive. */
    public int reserve = 10, limit, share;
    public boolean sky = true;
    public int tier = 1;
    public final boolean[] owned = new boolean[2], running = { true, true };
    public final List<Order> orders = new ArrayList<>();
    /** Pieces given so far to learn a good. */
    public final Map<String, Integer> learned = new HashMap<>();

    // ---------- what it has
    public long matter;
    /** Stones of the Moon, Mars, Venus and Mercury. */
    public final int[] stones = new int[4];
    /** Overdrive: work put aside, and how much fits. */
    public double charge, chargeMax;
    /** Work done on the piece at hand; paid = its Matter is taken already. */
    private double progress;
    private boolean paid;

    // ---------- what it does right now
    public double made, others, takes, fromFe, making;
    /** The most it could take right now; FE only count as fast as they come in. Decides which goods it can make. */
    public double could;
    /** FE that come in a tick. With a full battery nobody can tell, then it believes the last number, and every five minutes it tries again whether there is more. */
    private double income = 1e9, flow;
    private int believed;
    /** Why no order is worked on, a translation key, or empty. */
    public String status = "";
    public boolean second;
    /** Bonuses on right now, for the screen. */
    public final int[] live = new int[Bonus.ALL.length];
    public int covered;
    private final int[] back = new int[Bonus.ALL.length];
    private double grant, shaft, feRest;
    private int calm;
    private LongOpenHashSet chunks;
    private long[] order = {};
    private CogZone.Ground ground;
    private final LongOpenHashSet lights = new LongOpenHashSet();

    // ---------- how it looks
    /** How much SU it takes, 0..1 (few .. millions), the gauge 0..1. */
    public float power, gauge;
    /** Client: eased, and the angle of the shaft. */
    public float on, onOld, shown, shownOld;
    public double turn, turnOld;

    public final ItemStackHandler out = new ItemStackHandler(OUT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    public final Battery energy = new Battery();
    /** Stone and raw materials in on slot 0, the goods out of the others, on every block. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return OUT + 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? ItemStack.EMPTY : out.getStackInSlot(slot - 1);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack s, boolean simulate) {
            int n = slot == 0 ? swallow(s, simulate) : 0;
            return n == 0 ? s : s.copyWithCount(s.getCount() - n);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot == 0 ? ItemStack.EMPTY : out.extractItem(slot - 1, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack s) {
            return slot == 0 && (CogGoods.worth(s) > 0 || CogGoods.planet(s) >= 0);
        }
    };

    public static final class Battery extends EnergyStorage {
        private CogBE be;
        /** FE since the last tick. */
        private int got;

        Battery() {
            super(8_000_000, Integer.MAX_VALUE, 0);
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            capacity = CogConfig.SPEC.isLoaded() ? CogConfig.BATTERY.get() : capacity;
            int n = Math.max(0, Math.min(capacity - energy, max));
            if (n > 0 && !simulate) {
                energy += n;
                got += n;
                if (be != null) be.setChanged();
            }
            return n;
        }

        void use(int n) {
            energy = Math.max(0, energy - n);
        }

        public void set(int n) {
            energy = Math.max(0, n);
        }
    }

    public CogBE(BlockPos pos, BlockState s) {
        super(GrandCog.BE.get(), pos, s);
        energy.be = this;
    }

    @Override
    public Machines.Shape shape() {
        return GrandCog.SHAPE;
    }

    @Override
    protected BlockState put(Machines.Spot s) {
        BlockState b = super.put(s);
        return s.block() == GrandCog.drive() && b.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? b.setValue(BlockStateProperties.HORIZONTAL_FACING, front().getClockWise()) : b;
    }

    @Override
    protected boolean loose() {
        return true;
    }

    @Override
    public boolean wears(MachineSkins.Skin s) {
        return s == MachineSkins.Skin.BRASS || s == MachineSkins.Skin.POLISHED;
    }

    // ------------------------------------------------------------------ Matter

    /** Takes what it can use and says how many pieces; a piece goes in whole or not at all. */
    int swallow(ItemStack s, boolean simulate) {
        if (s.isEmpty() || !formed) return 0;
        int p = CogGoods.planet(s);
        if (p >= 0) {
            int n = Math.min(s.getCount(), 4096 - stones[p]);
            if (n > 0 && !simulate) {
                stones[p] += n;
                setChanged();
            }
            return Math.max(0, n);
        }
        long w = CogGoods.worth(s);
        if (w <= 0) return 0;
        int n = (int) Math.min(s.getCount(), Math.max(0, (CogConfig.MATTER_CAP.get() - matter) / w));
        if (n > 0 && !simulate) {
            matter += n * w;
            setChanged();
        }
        return n;
    }

    public boolean knows(Good g) {
        return learned.getOrDefault(g.id(), 0) >= g.learn();
    }

    private int planet(Good g) {
        if (g.planet() < 0) return -1;
        if (g.planet() < 4) return stones[g.planet()] >= g.stones() ? g.planet() : -2;
        int best = 0;
        for (int i = 1; i < 4; i++) if (stones[i] > stones[best]) best = i;
        return stones[best] >= g.stones() ? best : -2;
    }

    public boolean strong(Good g) {
        return could >= g.su() * .995;
    }

    /** Null = this order can be worked on; the first one can be paid already. */
    private String waits(int i) {
        Good g = orders.get(i).good;
        boolean mine = i == 0 && paid;
        if (!strong(g)) return "ctccore.cog.no_su";
        if (!mine && planet(g) == -2) return "ctccore.cog.no_stone";
        if (!mine && matter < g.price()) return "ctccore.cog.no_matter";
        if (!ItemHandlerHelper.insertItemStacked(out, new ItemStack(g.item()), true).isEmpty()) return "ctccore.cog.full";
        return null;
    }

    /** Null = there is work. What has too few SU or no stone of its planet lets the others go first. */
    private String waits() {
        if (orders.isEmpty()) return "";
        String first = waits(0);
        if (first == null || paid || !first.endsWith("no_su") && !first.endsWith("no_stone")) return first;
        for (int i = 1; i < orders.size(); i++) if (waits(i) == null) {
            orders.add(0, orders.remove(i));
            return null;
        }
        return first;
    }

    /** Spends the work of one tick on the orders: first what the Overdrive has, all at once, then what the SU give. */
    private void work(double now) {
        for (int i = 0; i < 64; i++) {
            String no = waits();
            if (no != null) {
                status = no;
                return;
            }
            status = "";
            Order o = orders.get(0);
            double price = o.good.price();
            if (!paid) {
                int p = planet(o.good);
                if (p >= 0) stones[p] -= o.good.stones();
                matter -= o.good.price();
                paid = true;
                progress = 0;
            }
            double need = price - progress, c = Math.min(charge, need);
            charge -= c;
            progress += c;
            need -= c;
            c = Math.min(now, need);
            now -= c;
            progress += c;
            setChanged();
            if (progress < price - 1e-6) return;
            ItemHandlerHelper.insertItemStacked(out, new ItemStack(o.good.item()), false);
            paid = false;
            progress = 0;
            if (--o.left <= 0) {
                orders.remove(0);
                if (orders.isEmpty()) {
                    Vec3 m = point(0, 2, 0);
                    level.playSound(null, m.x, m.y, m.z, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.5f, 1.3f);
                }
                changed();
            }
        }
    }

    public float done() {
        return orders.isEmpty() || !paid ? 0 : (float) (progress / orders.get(0).good.price());
    }

    // ------------------------------------------------------------------ power

    private static double perFe() {
        return 16_384.0 / CogConfig.FE_MOTOR.get();
    }

    /** Pictures: it looks the way it was told to. */
    public static boolean held;

    private void power() {
        if (held) return;
        CogShaft d = level.getBlockEntity(at(-7, 2, 0)) instanceof CogShaft s ? s : null;
        made = others = 0;
        double free = 0;
        if (d != null) {
            made = d.made();
            others = d.others();
            if (d.over()) calm = 60;
            free = Math.max(0, made * (100 - reserve) / 100 - others);
        }
        if (calm > 0) {
            calm--;
            free = 0;
        }
        // whatever is in the upper half of the battery flows out within five seconds or so: in the end as much as comes in
        double fe = Math.max(0, energy.getEnergyStored() - energy.getMaxEnergyStored() / 2) / 100.0;
        flow += (energy.got - flow) / 200;
        energy.got = 0;
        if (energy.getEnergyStored() < energy.getMaxEnergyStored() * .95) income = income > 1e8 ? Math.max(fe, flow) : income + (flow - income) / 40;
        else {
            income = Math.max(income, flow);
            if (++believed > 6000) { income = 1e9; believed = 0; }
        }
        double avail = free + fe * perFe();
        could = free + Math.min(fe, income * 1.02) * perFe();
        if (limit > 0) { avail = Math.min(avail, limit); could = Math.min(could, limit); }
        double left = avail, sum = 0;
        boolean news = false;
        for (Bonus b : Bonus.ALL) {
            int i = b.ordinal(), cost = b.cost(want[i]);
            boolean can = want[i] > 0 && !second && left >= cost;
            if (!can) back[i] = want[i] > 0 ? 60 : 0;
            else if (live[i] == 0 && back[i] > 0) {   // comes back by itself, but not at every flicker
                back[i]--;
                can = false;
            }
            int is = can ? want[i] : 0;
            if (can) { left -= cost; sum += cost; }
            if (is != live[i]) {
                live[i] = is;
                news = true;
            }
        }
        if (news) {
            if (ground != null) {
                boolean dry = ground.live[Bonus.SKY.ordinal()] != live[Bonus.SKY.ordinal()];
                System.arraycopy(live, 0, ground.live, 0, live.length);
                if (dry) CogZone.send(level);
            }
            changed();
        }
        boolean busy = waits() == null;
        double most = left * share / 100.0;
        if (!busy && share > 0) chargeMax = Math.max(1, most / CogConfig.SU_PER_MATTER.get() * 60 * CogConfig.HOURS.get());
        if (share == 0) chargeMax = charge = 0;
        double ask = busy ? left : share > 0 && charge < chargeMax ? most : 0;
        grant = ask <= grant ? ask : Math.min(ask, grant + Math.max(512, left * .02));
        double total = sum + grant, target = Math.min(total, free);
        // the network is told only now and then, except when it has to be less at once
        if (d != null && (target < shaft - 1 && (shaft > free || level.getGameTime() % 10 == 0) || target > shaft + 1 && level.getGameTime() % 10 == 0 || news)) {
            shaft = target;
            d.take(shaft);
        } else if (d != null && level.getGameTime() % 20 == 5) d.take(shaft);   // the speed may have changed
        if (d == null) shaft = 0;
        double got = calm > 0 ? 0 : Math.min(shaft, total), rest = Math.max(0, total - got);
        double burn = Math.min(fe, rest / perFe()) + feRest;
        feRest = burn - Math.floor(burn);
        energy.use((int) burn);
        fromFe = Math.min(fe * perFe(), rest);
        takes = got + fromFe;
        making = Math.max(0, takes - sum);
        double work = making / CogConfig.SU_PER_MATTER.get() / 1200;
        if (busy) work(work);
        else {
            status = orders.isEmpty() ? "" : waits();
            if (share > 0) {
                charge = Math.min(Math.max(charge, chargeMax), charge + work);
                if (work > 0) setChanged();
            }
        }
        float p = takes < 1 ? 0 : (float) Mth.clamp(Math.log10(Math.max(1, takes / 8000)) / 2.1, .08, 1), g = made <= 0 ? 0 : (float) Mth.clamp((others + shaft) / made, 0, 1);
        if (Math.abs(p - power) > .02 || p == 0 != (power == 0) || Math.abs(g - gauge) > .02) {
            power = p;
            gauge = g;
            dirty = true;
        }
    }

    // ------------------------------------------------------------------ every tick

    void tick() {
        base();
        if (!formed || !(level instanceof ServerLevel l)) {
            if (known) release();
            return;
        }
        long t = l.getGameTime() + (worldPosition.asLong() & 127);
        if (chunks == null || t % 200 == 0) survey(l);
        power();
        if (t % 8 == 0) belts(l);
        if (t % 10 == 0) {
            for (Player p : l.players()) if (p.containerMenu instanceof CogMenu m && m.be == this) dirty = true;
        }
        service(l);
        shine(l);
        if (live[Bonus.GROWTH.ordinal()] > 0) grow(l, t);
    }

    /** What belongs to it, and whether another Cog is there already. */
    private void survey(ServerLevel l) {
        BlockPos m = at(0, 0, 0);
        boolean was = second;
        second = CogZone.taken(l, worldPosition, m);
        LongOpenHashSet now = second ? new LongOpenHashSet() : CogZone.chunks(l, m);
        if (chunks == null || !now.equals(chunks) || ground == null) {
            chunks = now;
            order = now.toLongArray();
            covered = now.size();
            if (second) CogZone.drop(l, worldPosition);
            ground = second ? null : CogZone.set(l, worldPosition, now);
            if (ground != null) {
                System.arraycopy(live, 0, ground.live, 0, live.length);
                CogZone.send(l);
            }
            changed();
        }
        if (was != second) changed();
        // a bearing placed by hand can look the wrong way
        BlockPos d = at(-7, 2, 0);
        BlockState s = l.getBlockState(d);
        if (s.is(GrandCog.drive()) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && s.getValue(BlockStateProperties.HORIZONTAL_FACING) != front().getClockWise())
            l.setBlock(d, s.setValue(BlockStateProperties.HORIZONTAL_FACING, front().getClockWise()), 3);
    }

    private void release() {
        if (ground != null || chunks != null) {
            CogZone.drop(level, worldPosition);
            ground = null;
            chunks = null;
        }
        java.util.Arrays.fill(live, 0);
        takes = making = fromFe = shaft = grant = 0;
        if (power != 0) {
            power = gauge = 0;
            dirty = true;
        }
        if (!lights.isEmpty() && level instanceof ServerLevel l) douse(l, 40);
    }

    @Override
    void destroyed() {
        if (level instanceof ServerLevel l) {
            CogZone.drop(l, worldPosition);
            douse(l, Integer.MAX_VALUE);
        }
        super.destroyed();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) CogZone.drop(level, worldPosition);
    }

    /** The two belts at the back: stone is pulled in on the left, the goods are pushed out on the right. */
    private void belts(ServerLevel l) {
        var back = front();
        var in = l.getCapability(Capabilities.ItemHandler.BLOCK, at(-2, 1, -8), back);
        if (in != null && Machines.at(l, at(-2, 1, -8)) == null) for (int i = 0; i < in.getSlots(); i++) {
            ItemStack s = in.extractItem(i, 64, true);
            int n = swallow(s, true);
            if (n <= 0) continue;
            s = in.extractItem(i, n, false);
            swallow(s, false);
            break;
        }
        var to = l.getCapability(Capabilities.ItemHandler.BLOCK, at(2, 1, -8), back);
        if (to != null && Machines.at(l, at(2, 1, -8)) == null) for (int i = 0; i < OUT; i++) {
            ItemStack s = out.getStackInSlot(i);
            if (s.isEmpty()) continue;
            ItemStack rest = ItemHandlerHelper.insertItem(to, s.copy(), false);
            if (rest.getCount() == s.getCount()) continue;
            out.setStackInSlot(i, rest);
            break;
        }
    }

    // ------------------------------------------------------------------ the platform

    public boolean works(int what) {
        return owned[what] && running[what];
    }

    // who is being served, how long already, and who was and still stands there
    private java.util.UUID guest;
    private int age;
    private final java.util.Set<java.util.UUID> done = new java.util.HashSet<>();
    /** Synced: somebody is served right now; how often it was finished. */
    public boolean serving;
    public int bursts;
    /** Client: how far it is, and how long ago the last one was finished. */
    public float served, servedOld;
    public int burstAge = 1000;
    private int burstsSeen = -1;

    private boolean onGlass(Player p) {
        Vec3 m = point(0, 1, 0);
        return p.isAlive() && !p.isSpectator() && Math.abs(p.getX() - m.x) < 1.6 && Math.abs(p.getZ() - m.z) < 1.6 && p.getY() > m.y - .3 && p.getY() < m.y + 1.5;
    }

    /** Main hand, other hand, armor from head to feet, then the rest. */
    private static List<ItemStack> gear(Player p) {
        Inventory inv = p.getInventory();
        List<ItemStack> l = new ArrayList<>(List.of(inv.getItem(inv.selected), inv.getItem(40), inv.getItem(39), inv.getItem(38), inv.getItem(37), inv.getItem(36)));
        for (int i = 0; i < 36; i++) if (i != inv.selected) l.add(inv.getItem(i));
        var worn = CreativeWorld.curios(p);
        if (worn != null) for (var h : worn.values()) for (int i = 0; i < h.getSlots(); i++) l.add(h.getStackInSlot(i));
        l.removeIf(ItemStack::isEmpty);
        return l;
    }

    private static boolean hungry(ItemStack s) {
        var e = s.getCapability(Capabilities.EnergyStorage.ITEM);
        return e != null && e.canReceive() && e.receiveEnergy(Integer.MAX_VALUE, true) > 0;
    }

    private static long repair(ItemStack s, int n) {
        return Math.max(1, Math.round(CogGoods.ingot(s) * CogConfig.PRICES.get() * 4 * n / s.getMaxDamage()));
    }

    /** Somebody steps on the glass in the middle, the Cog takes its time to show it, and then everything is done at once. */
    private void service(ServerLevel l) {
        boolean on = works(CHARGE) || works(REPAIR);
        if (guest == null) {
            if (!on || l.getGameTime() % 5 != 0) return;
            done.removeIf(u -> !(l.getPlayerByUUID(u) instanceof Player p) || !onGlass(p));
            for (Player p : l.players()) {
                if (!onGlass(p) || done.contains(p.getUUID())) continue;
                boolean fe = false, mend = false;
                for (ItemStack s : gear(p)) {
                    fe |= works(CHARGE) && hungry(s);
                    mend |= works(REPAIR) && s.isDamaged();
                }
                if (!fe && !mend) continue;
                if (!(fe && energy.getEnergyStored() > 0) && !(mend && matter > 0)) {
                    done.add(p.getUUID());
                    say(p, fe ? "ctccore.cog.battery_empty" : "ctccore.cog.no_matter");
                    continue;
                }
                guest = p.getUUID();
                age = 0;
                serving = true;
                Vec3 m = point(0, 1, 0);
                l.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1f, 1.2f);
                changed();
                return;
            }
            return;
        }
        Player p = l.getPlayerByUUID(guest);
        Vec3 m = point(0, 1, 0);
        if (!on || p == null || !onGlass(p)) {
            l.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, .7f, 1.4f);
            guest = null;
            serving = false;
            changed();
            return;
        }
        int most = CogConfig.SERVICE.get();
        if (++age % 10 == 0 && age < most) l.playSound(null, m.x, m.y, m.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, .6f + 1.2f * age / most);
        if (age < most) return;
        int charged = 0, mended = 0;
        for (ItemStack s : gear(p)) {
            if (works(CHARGE) && hungry(s)) {
                var e = s.getCapability(Capabilities.EnergyStorage.ITEM);
                int n = 1, sum = 0;
                for (int i = 0; i < 1000 && n > 0 && energy.getEnergyStored() > 0; i++) {   // some take only a little at a time
                    n = e.receiveEnergy(energy.getEnergyStored(), false);
                    energy.use(n);
                    sum += n;
                }
                if (sum > 0) charged++;
            }
            if (works(REPAIR) && s.isDamaged()) {
                int n = s.getDamageValue();
                if (repair(s, n) > matter) n = (int) Math.min(n, matter * s.getMaxDamage() / Math.max(1, repair(s, s.getMaxDamage())));
                if (n <= 0) continue;
                matter = Math.max(0, matter - repair(s, n));
                s.setDamageValue(s.getDamageValue() - n);
                mended++;
            }
        }
        var worn = CreativeWorld.curios(p);   // a new stack, so that Curios sees the change and sends it
        if (worn != null) for (var h : worn.values()) for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) h.setStackInSlot(i, h.getStackInSlot(i).copy());
        say(p, charged > 0 && mended > 0 ? "ctccore.cog.served_both" : mended > 0 ? "ctccore.cog.served_mended" : "ctccore.cog.served", charged > 0 ? charged : mended, mended);
        done.add(guest);
        guest = null;
        serving = false;
        bursts++;
        l.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.2f, 1.3f);
        l.playSound(null, m.x, m.y, m.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.BLOCKS, 1f, 1f);
        l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 40, .4, .8, .4, .12);
        changed();
    }

    /** The button on the desk, right of the gauge: the service on or off. Everything else opens the screen. */
    @Override
    protected boolean take(Player p, BlockPos pos) {
        if (!pos.equals(at(4, 1, 6))) return super.take(p, pos);
        if (!owned[0] && !owned[1]) {
            say(p, "ctccore.cog.button_locked");
            return true;
        }
        boolean on = !(works(CHARGE) || works(REPAIR));
        running[0] = running[1] = on;
        say(p, on ? "ctccore.cog.button_on" : "ctccore.cog.button_off");
        level.playSound(null, pos, on ? SoundEvents.NOTE_BLOCK_CHIME.value() : SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1f, on ? 1.4f : .8f);
        changed();
        return true;
    }

    // ------------------------------------------------------------------ light and growth

    private int mostLights() {
        return Math.min(3000, covered * 14);
    }

    /** Invisible light over dark floors, like the Floodlight does it. */
    private void shine(ServerLevel l) {
        if (live[Bonus.LIGHT.ordinal()] <= 0 || chunks == null || order.length == 0) {
            if (!lights.isEmpty()) douse(l, 40);
            return;
        }
        if (l.getGameTime() % 100 == 0) lights.removeIf((java.util.function.LongPredicate) p -> l.isLoaded(BlockPos.of(p)) && (!l.getBlockState(BlockPos.of(p)).is(Blocks.LIGHT) || !chunks.contains(ChunkPos.asLong(BlockPos.of(p)))));
        if (lights.size() >= mostLights()) return;
        var rnd = l.getRandom();
        for (int i = 0, n = 0; i < 24 && n < 3; i++) {
            long c = order[rnd.nextInt(order.length)];
            var p = new BlockPos.MutableBlockPos(ChunkPos.getX(c) * 16 + rnd.nextInt(16), worldPosition.getY() - 40 + rnd.nextInt(121), ChunkPos.getZ(c) * 16 + rnd.nextInt(16));
            if (!l.isLoaded(p) || !l.getBlockState(p).isAir()) continue;
            int down = 0;
            while (down++ < 24 && l.getBlockState(p.move(0, -1, 0)).isAir()) ;
            if (down > 24 || p.getY() < l.getMinBuildHeight()) continue;
            p.move(0, 1, 0);
            if (!l.getBlockState(p).isAir() || l.getBrightness(LightLayer.BLOCK, p) >= 7) continue;
            if (l.getBlockState(p.above()).isAir()) p.move(0, 1, 0);
            l.setBlock(p, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
            lights.add(p.asLong());
            n++;
            setChanged();
        }
    }

    private void douse(ServerLevel l, int most) {
        int n = 0;
        for (var it = lights.iterator(); it.hasNext() && n < most; n++) {
            BlockPos p = BlockPos.of(it.nextLong());
            if (l.isLoaded(p) && l.getBlockState(p).is(Blocks.LIGHT)) l.removeBlock(p, false);
            it.remove();
        }
        setChanged();
    }

    private static boolean grows(BlockState s) {
        Block b = s.getBlock();
        return b instanceof CropBlock || b instanceof SaplingBlock || b instanceof StemBlock || b instanceof SugarCaneBlock || b instanceof CactusBlock || b instanceof NetherWartBlock || b instanceof CocoaBlock
                || b instanceof SweetBerryBushBlock || b instanceof BambooStalkBlock || b instanceof BambooSaplingBlock || b instanceof GrowingPlantHeadBlock || b instanceof ChorusFlowerBlock;
    }

    /** More random ticks for plants, for at most 48 chunks in a tick; bigger bases take turns. */
    private void grow(ServerLevel l, long t) {
        int turns = (order.length + 47) / 48, per = CogConfig.GROWTH.get() * turns;
        var rnd = l.getRandom();
        for (int i = (int) (t % turns); i < order.length; i += turns) {
            var c = l.getChunkSource().getChunkNow(ChunkPos.getX(order[i]), ChunkPos.getZ(order[i]));
            if (c == null) continue;
            var sec = c.getSections();
            for (int y = 0; y < sec.length; y++) {
                if (!sec[y].isRandomlyTickingBlocks()) continue;
                for (int k = 0; k < per; k++) {
                    int a = rnd.nextInt(16), b = rnd.nextInt(16), d = rnd.nextInt(16);
                    BlockState s = sec[y].getBlockState(a, b, d);
                    if (s.isRandomlyTicking() && grows(s)) s.randomTick(l, new BlockPos(c.getPos().getMinBlockX() + a, l.getSectionYFromSectionIndex(y) * 16 + b, c.getPos().getMinBlockZ() + d), rnd);
                }
            }
        }
    }

    // ------------------------------------------------------------------ the buttons

    /** How many Beacon effects fit, and up to which level. */
    public int effects() {
        return tier * 2;
    }

    public int effectLevel() {
        return tier > 1 ? 2 : 1;
    }

    private int chosen() {
        int n = 0;
        for (Bonus b : Bonus.ALL) if (b.effect != null && want[b.ordinal()] > 0) n++;
        return n;
    }

    /** What it costs to unlock: 0 = charging, 1 = repairing, 2 = tier II, 3 = tier III. Item and count by turns. */
    public static Object[] price(int what) {
        return switch (what) {
            case 0 -> new Object[] { "minecraft:copper_block", 16, "minecraft:redstone_block", 16, "minecraft:gold_block", 4 };
            case 1 -> new Object[] { "minecraft:iron_block", 16, "minecraft:diamond_block", 2, "minecraft:anvil", 4 };
            case 2 -> new Object[] { "northstar:titanium_ingot", 64, "create:brass_block", 16, "create:precision_mechanism", 8 };
            default -> new Object[] { "northstar:martian_steel_ingot", 64, "northstar:tungsten_ingot", 32, "create:precision_mechanism", 16 };
        };
    }

    private static Item item(Object id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse((String) id));
    }

    private static boolean pay(Player p, Object... what) {
        if (p.getAbilities().instabuild) return true;
        for (int i = 0; i < what.length; i += 2) if (p.getInventory().countItem(item(what[i])) < (int) what[i + 1]) return false;
        for (int i = 0; i < what.length; i += 2) take(p, item(what[i]), (int) what[i + 1]);
        return true;
    }

    private static int take(Player p, Item it, int n) {
        int got = 0;
        for (int k = 0; k < p.getInventory().getContainerSize() && got < n; k++) {
            ItemStack s = p.getInventory().getItem(k);
            if (!s.is(it)) continue;
            int c = Math.min(n - got, s.getCount());
            s.shrink(c);
            got += c;
        }
        return got;
    }

    private void say(Player p, String key, Object... with) {
        p.displayClientMessage(Component.translatable(key, with).withStyle(ChatFormatting.GOLD), true);
    }

    /** From the screen. */
    void act(Player p, int op, int a, int b) {
        switch (op) {
            case CogMenu.BONUS -> {
                if (a < 0 || a >= Bonus.ALL.length) return;
                Bonus x = Bonus.ALL[a];
                int most = x.effect == null ? 1 : Math.min(x.levels(), effectLevel()), next = want[a] >= most ? 0 : want[a] + 1;
                if (x.effect != null && want[a] == 0 && chosen() >= effects()) {
                    say(p, "ctccore.cog.too_many", effects());
                    return;
                }
                want[a] = next;
                back[a] = 0;
            }
            case CogMenu.RESERVE -> reserve = Mth.clamp(a, 0, 90);
            case CogMenu.LIMIT -> limit = Mth.clamp(a, 0, 100_000_000);
            case CogMenu.SHARE -> {
                share = Mth.clamp(a, 0, 50);
                if (share == 0) charge = 0;
            }
            case CogMenu.LEARN -> {
                if (a < 0 || a >= CogGoods.all().size()) return;
                Good g = CogGoods.all().get(a);
                int had = learned.getOrDefault(g.id(), 0), need = g.learn() - had;
                if (need <= 0) return;
                int n = p.getAbilities().instabuild ? need : take(p, g.item(), need);
                if (n == 0) {
                    say(p, "ctccore.cog.learn_need", need, g.item().getDefaultInstance().getHoverName());
                    return;
                }
                learned.put(g.id(), had + n);
                if (n == need) level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, .7f, 1.5f);
            }
            case CogMenu.ORDER -> {
                if (a < 0 || a >= CogGoods.all().size() || b <= 0) return;
                Good g = CogGoods.all().get(a);
                if (!knows(g)) return;
                for (Order o : orders) if (o.good == g) {
                    o.left = Math.min(MOST_PIECES, o.left + Math.min(b, MOST_PIECES));
                    changed();
                    return;
                }
                if (orders.size() >= MOST_ORDERS) return;
                orders.add(new Order(g, Math.min(b, MOST_PIECES)));
            }
            case CogMenu.CANCEL -> {
                if (a < 0 || a >= orders.size()) return;
                if (a == 0 && paid) {   // what it was paid for comes back
                    Good g = orders.get(0).good;
                    matter = Math.min(Math.max(matter, CogConfig.MATTER_CAP.get()), matter + g.price());
                    if (g.planet() >= 0) stones[g.planet() & 3] += g.stones();
                    paid = false;
                    progress = 0;
                }
                orders.remove(a);
            }
            case CogMenu.SKY -> sky = !sky;
            case CogMenu.PLATFORM -> {
                if (a < 0 || a > 1) return;
                if (owned[a]) running[a] = !running[a];
                else if (pay(p, price(a))) {
                    owned[a] = true;
                    level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, .8f, 1f);
                } else say(p, "ctccore.cog.cannot_pay");
            }
            case CogMenu.TIER -> {
                if (tier >= 3) return;
                if (pay(p, price(tier + 1))) {
                    tier++;
                    Vec3 m = point(0, 2, 0);
                    level.playSound(null, m.x, m.y, m.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1f, 1f);
                } else say(p, "ctccore.cog.cannot_pay");
            }
            default -> {
                return;
            }
        }
        changed();
    }

    // ------------------------------------------------------------------ on the client

    void clientTick() {
        servedOld = served;
        served = Mth.clamp(served + (serving ? 1f / (CogConfig.SPEC.isLoaded() ? CogConfig.SERVICE.get() : 60) : -.12f), 0, 1);
        burstAge++;
        if (burstsSeen != bursts) {
            if (burstsSeen >= 0) burstAge = 0;
            burstsSeen = bursts;
        }
        onOld = on;
        shownOld = shown;
        turnOld = turn;
        on += Mth.clamp((power > 0 ? 1 : 0) - on, -.02f, .02f);
        // an order that is paid out of the Overdrive lets it run at full speed
        shown += ((charge > 0 && !orders.isEmpty() && status.isEmpty() ? 1 : power) - shown) * .05f;
        turn += on * (.03 + .12 * shown);
        if (power > 0 && level.getGameTime() % 80 == 0) {
            Vec3 m = point(0, 5, 0);
            level.playLocalSound(m.x, m.y, m.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, .5f, .8f + .4f * power, false);
        }
    }

    public float charged() {
        return chargeMax <= 0 ? 0 : (float) Mth.clamp(charge / chargeMax, 0, 1);
    }

    // ------------------------------------------------------------------ saved

    /** Everything that is worth keeping when it is taken down. */
    private CompoundTag keep() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("want", want);
        t.putInt("reserve", reserve);
        t.putInt("limit", limit);
        t.putInt("share", share);
        t.putBoolean("dark", !sky);
        t.putInt("tier", tier);
        t.putByte("owned", (byte) ((owned[0] ? 1 : 0) | (owned[1] ? 2 : 0) | (running[0] ? 4 : 0) | (running[1] ? 8 : 0)));
        CompoundTag k = new CompoundTag();
        learned.forEach(k::putInt);
        t.put("known", k);
        t.putLong("matter", matter);
        t.putIntArray("stones", stones);
        t.putDouble("charge", charge);
        t.putDouble("chargeMax", chargeMax);
        t.putInt("energy", energy.getEnergyStored());
        return t;
    }

    /** The goods, and the core itself with its Matter, its tier and what it knows. */
    @Override
    protected List<ItemStack> contents() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < OUT; i++) l.add(out.getStackInSlot(i));
        ItemStack core = new ItemStack(GrandCog.CORE.get());
        if (paid && !orders.isEmpty()) matter += orders.get(0).good.price();
        CompoundTag t = new CompoundTag();
        t.put("cog", keep());
        BlockItem.setBlockEntityData(core, GrandCog.BE.get(), t);
        l.add(core);
        return l;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.put("cog", keep());
        tag.put("out", out.serializeNBT(lookup));
        tag.putDouble("progress", progress);
        tag.putBoolean("paid", paid);
        ListTag l = new ListTag();
        for (Order o : orders) {
            CompoundTag t = new CompoundTag();
            t.putString("id", o.good.id());
            t.putInt("n", o.left);
            l.add(t);
        }
        tag.put("orders", l);
        tag.putLongArray("lights", lights.toLongArray());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        CompoundTag t = tag.getCompound("cog");
        if (!t.isEmpty()) {
            int[] w = t.getIntArray("want"), s = t.getIntArray("stones");
            for (int i = 0; i < want.length; i++) want[i] = i < w.length ? w[i] : 0;
            for (int i = 0; i < 4; i++) stones[i] = i < s.length ? s[i] : 0;
            reserve = t.getInt("reserve");
            limit = t.getInt("limit");
            share = t.getInt("share");
            sky = !t.getBoolean("dark");
            tier = Mth.clamp(t.getInt("tier"), 1, 3);
            int o = t.getByte("owned");
            owned[0] = (o & 1) != 0;
            owned[1] = (o & 2) != 0;
            running[0] = (o & 4) != 0;
            running[1] = (o & 8) != 0;
            learned.clear();
            CompoundTag k = t.getCompound("known");
            for (String id : k.getAllKeys()) learned.put(id, k.getInt(id));
            matter = t.getLong("matter");
            charge = t.getDouble("charge");
            chargeMax = t.getDouble("chargeMax");
            energy.set(t.getInt("energy"));
        }
        if (tag.contains("out")) out.deserializeNBT(lookup, tag.getCompound("out"));
        progress = tag.getDouble("progress");
        paid = tag.getBoolean("paid");
        orders.clear();
        for (var e : tag.getList("orders", 10)) {
            Good g = CogGoods.of(((CompoundTag) e).getString("id"));
            if (g != null) orders.add(new Order(g, Math.max(1, ((CompoundTag) e).getInt("n"))));
        }
        if (orders.isEmpty()) paid = false;
        if (tag.contains("lights")) {
            lights.clear();
            for (long p : tag.getLongArray("lights")) lights.add(p);
        }
        if (tag.contains("now")) {   // for the screen and the picture
            CompoundTag n = tag.getCompound("now");
            power = n.getFloat("power");
            gauge = n.getFloat("gauge");
            made = n.getDouble("made");
            others = n.getDouble("others");
            takes = n.getDouble("takes");
            fromFe = n.getDouble("fe");
            making = n.getDouble("making");
            could = n.getDouble("could");
            serving = n.getBoolean("serving");
            bursts = n.getInt("bursts");
            status = n.getString("status");
            second = n.getBoolean("second");
            covered = n.getInt("covered");
            int[] v = n.getIntArray("live");
            for (int i = 0; i < live.length; i++) live[i] = i < v.length ? v[i] : 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag t = super.getUpdateTag(lookup), n = new CompoundTag();
        t.remove("lights");
        t.remove("out");
        n.putFloat("power", power);
        n.putFloat("gauge", gauge);
        n.putDouble("made", made);
        n.putDouble("others", others);
        n.putDouble("takes", takes);
        n.putDouble("fe", fromFe);
        n.putDouble("making", making);
        n.putDouble("could", could);
        n.putBoolean("serving", serving);
        n.putInt("bursts", bursts);
        n.putString("status", status == null ? "" : status);
        n.putBoolean("second", second);
        n.putInt("covered", covered);
        n.putIntArray("live", live);
        t.put("now", n);
        return t;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ctccore.grand_cog");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new CogMenu(id, inv, this);
    }

    /** Tests and pictures. */
    public void look(float power, float charge, float gauge) {
        this.power = power;
        this.gauge = gauge;
        this.chargeMax = 1;
        this.charge = charge;
        changed();
    }
}
