package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * 3.1 the Deep Drill: what a Seismic Drill becomes after the third won run of an anomaly. It needs no rotation: a bucket of
 * diesel or gasoline lasts a minute (16 or 24 pieces of the deposit's ore, more on other planets). It has its own tank
 * (pipes, Docking Connectors, buckets) and store (funnels, hoppers) and keeps its chunk loaded while it has fuel and
 * someone is online. Everybody can use it.
 */
public final class DeepDrill {
    public static final int STAGE = 4, TANK = 64 * FluidType.BUCKET_VOLUME, SLOTS = 27;
    /** One bucket a minute, taken in steps of 3 seconds. */
    private static final int STEP = 60, STEP_FUEL = 50;

    private static final boolean TEST = System.getenv("CTC_CI_SHIP") != null;   // the CI server has no players

    private final SeismicDrill.DrillBE be;
    boolean running;
    private float progress;

    final FluidTank fuel = new FluidTank(TANK, DeepDrill::isFuel) {
        @Override
        protected void onContentsChanged() {
            be.setChanged();
        }
    };
    final ItemStackHandler store = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            be.setChanged();
        }
    };
    /** What funnels and hoppers see: they only take out. */
    final IItemHandler out = new IItemHandler() {
        @Override
        public int getSlots() {
            return store.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return store.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return store.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return store.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    DeepDrill(SeismicDrill.DrillBE be) {
        this.be = be;
    }

    static boolean isFuel(FluidStack f) {
        String id = BuiltInRegistries.FLUID.getKey(f.getFluid()).getPath();
        return id.contains("diesel") || id.contains("gasoline");
    }

    private boolean gasoline() {
        return BuiltInRegistries.FLUID.getKey(fuel.getFluid().getFluid()).getPath().contains("gasoline");
    }

    /** 0-1, for the tank window of the model. */
    public float level() {
        return fuel.getFluidAmount() / (float) TANK;
    }

    // ---------- becoming one ----------

    /** A solid floor of 9 x 9 at the height of the platform: only holes and plants are filled, nothing is taken away. */
    static void foundation(ServerLevel l, BlockPos drill) {
        BlockPos core = drill.below();
        BlockState floor = l.getBlockState(core.offset(1, 0, 1));
        if (floor.isAir() || !floor.isSolid() || floor.hasBlockEntity()) floor = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) {
                BlockPos p = core.offset(x, 0, z);
                BlockState s = l.getBlockState(p);
                if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) l.setBlock(p, floor, Block.UPDATE_ALL);
                // the ridges and crystals of the rift that stand on it
                if (Math.max(Math.abs(x), Math.abs(z)) < 3) continue;
                for (int y = 1; y <= 3; y++) {
                    BlockState up = l.getBlockState(p.above(y));
                    if (up.is(Blocks.BASALT) || up.is(Blocks.BLACKSTONE) || up.is(Blocks.AMETHYST_CLUSTER) || up.is(Blocks.CALCITE) || up.is(Blocks.CRYING_OBSIDIAN))
                        l.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
    }

    void settle(ServerLevel l, Rifts.Rift rift) {
        BlockPos at = be.getBlockPos();
        foundation(l, at);
        DrillCasing.remove(l, at);   // the shaft ports go, it makes no rotation any more
        DrillCasing.buildDeep(l, at);
        l.invalidateCapabilities(at);
        for (BlockPos p : DrillCasing.deepSpots(at)) l.invalidateCapabilities(p);
        l.playSound(null, at, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1f, 0.8f);
        Fx.at(l, Fx.Shape.RING, be.centre(), 24f, 0xFF000000 | rift.ore.color, 40);
        be.say("The Deep Drill stands: " + rift.ore.label + ", " + rate(rift.ore, false) + " a minute on diesel, " + rate(rift.ore, true)
                + " on gasoline. Pump the fuel in, take the ore out with a funnel.", ChatFormatting.AQUA);
        for (ServerPlayer p : l.players()) if (p.distanceToSqr(be.centre()) < 64 * 64) Seismic.advancement(p, "deep_drill");
    }

    private String rate(Deposit ore, boolean gasoline) {
        float r = ore.perMinute(Rifts.place(be.getLevel()), gasoline);
        return r == Math.round(r) ? Integer.toString(Math.round(r)) : Float.toString(r);
    }

    // ---------- running ----------

    void tick() {
        ServerLevel l = be.sl();
        if (l.getGameTime() % 10 == 0 && running)
            l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 9, be.getBlockPos().getZ() + 0.5, 1, 0.2, 0, 0.2, 0.01);
        if (l.getGameTime() % STEP != 0) return;
        Rifts.Rift rift = Rifts.at(l, be.getBlockPos().below());
        if (rift == null) return;
        be.ore = rift.ore;
        ItemStack piece = new ItemStack(rift.ore.item());
        boolean fuelled = fuel.getFluidAmount() >= STEP_FUEL, was = running;
        running = fuelled && (l.getServer().getPlayerCount() > 0 || TEST) && ItemHandlerHelper.insertItemStacked(store, piece, true).isEmpty();
        if (running) {
            progress += rift.ore.perMinute(Rifts.place(l), gasoline()) * STEP / 1200f;
            fuel.drain(STEP_FUEL, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            int n = (int) progress;
            progress -= n;
            if (n > 0) ItemHandlerHelper.insertItemStacked(store, piece.copyWithCount(n), false);
            l.playSound(null, be.getBlockPos(), SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35f, 0.5f);
        }
        if (rift.pumping != fuelled) {
            rift.pumping = fuelled;
            Rifts.get(l).setDirty();
        }
        if (running || was) be.sendData();
        be.setChanged();
    }

    /** The drill is broken: what is inside falls out and its chunk is let go. */
    void spill() {
        if (be.stage < STAGE || !(be.getLevel() instanceof ServerLevel l)) return;
        for (int i = 0; i < store.getSlots(); i++) Block.popResource(l, be.getBlockPos().above(), store.getStackInSlot(i).copy());
        for (int i = 0; i < store.getSlots(); i++) store.setStackInSlot(i, ItemStack.EMPTY);
        Rifts.Rift rift = Rifts.at(l, be.getBlockPos().below());
        if (rift != null && rift.pumping) {
            rift.pumping = false;
            Rifts.get(l).setDirty();
        }
        for (BlockPos p : DrillCasing.deepSpots(be.getBlockPos())) l.invalidateCapabilities(p);
    }

    // ---------- players ----------

    ItemInteractionResult useItem(ItemStack stack, Player player, InteractionHand hand) {
        if (FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (be.getLevel().isClientSide) return ItemInteractionResult.SUCCESS;
        if (FluidUtil.interactWithFluidHandler(player, hand, fuel)) be.sendData();
        status(player);
        return ItemInteractionResult.SUCCESS;
    }

    /** An empty hand shows how it is doing, sneaking takes the ore out by hand. */
    void use(ServerPlayer p) {
        if (p.isShiftKeyDown()) {
            int got = 0;
            for (int i = 0; i < store.getSlots() && p.getInventory().getFreeSlot() >= 0; i++) {
                ItemStack s = store.extractItem(i, 64, false);
                got += s.getCount();
                if (!s.isEmpty() && !p.getInventory().add(s)) p.drop(s, false);
            }
            if (got > 0) p.level().playSound(null, be.getBlockPos(), SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5f, 1f);
        }
        status(p);
    }

    private void status(Player p) {
        int inside = 0;
        for (int i = 0; i < store.getSlots(); i++) inside += store.getStackInSlot(i).getCount();
        Deposit ore = be.ore == null ? Deposit.IRON : be.ore;
        String tank = fuel.isEmpty() ? "no fuel (needs diesel or gasoline)"
                : fuel.getFluidAmount() / 1000 + " / " + TANK / 1000 + " buckets of " + fuel.getFluid().getHoverName().getString() + ", " + rate(ore, gasoline()) + " a minute";
        p.displayClientMessage(Component.literal("Deep Drill (" + ore.label + "): " + tank + ", " + inside + " inside"
                + (inside >= SLOTS * 64 ? " - full!" : "")).withStyle(fuel.isEmpty() ? ChatFormatting.RED : ChatFormatting.GOLD), true);
    }

    // ---------- saving ----------

    void write(CompoundTag tag, HolderLookup.Provider lookup, boolean client) {
        if (be.stage < STAGE) return;
        CompoundTag d = new CompoundTag();
        d.put("fuel", fuel.writeToNBT(lookup, new CompoundTag()));
        d.putBoolean("running", running);
        if (!client) {
            d.putFloat("progress", progress);
            d.put("store", store.serializeNBT(lookup));
        }
        tag.put("deep", d);
    }

    void read(CompoundTag tag, HolderLookup.Provider lookup, boolean client) {
        CompoundTag d = tag.getCompound("deep");
        fuel.readFromNBT(lookup, d.getCompound("fuel"));
        running = d.getBoolean("running");
        if (client) return;
        progress = d.getFloat("progress");
        if (d.contains("store")) store.deserializeNBT(lookup, d.getCompound("store"));
    }

    // ---------- pipes and funnels on the drill or any part of its body ----------

    static void capabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        var items = net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK;
        var fluids = net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK;
        event.registerBlockEntity(items, CreateMachines.DRILL_BE.get(), (d, side) -> d.stage >= STAGE ? d.deep.out : null);
        event.registerBlockEntity(fluids, CreateMachines.DRILL_BE.get(), (d, side) -> d.stage >= STAGE ? d.deep.fuel : null);
        event.registerBlock(items, (level, pos, state, b, side) -> {
            DeepDrill d = at(level, pos);
            return d == null ? null : d.out;
        }, Seismic.CASING.get());
        event.registerBlock(fluids, (level, pos, state, b, side) -> {
            DeepDrill d = at(level, pos);
            return d == null ? null : d.fuel;
        }, Seismic.CASING.get());
    }

    private static DeepDrill at(net.minecraft.world.level.Level level, BlockPos casing) {
        BlockPos p = DrillCasing.drill(level, casing);
        return p != null && level.getBlockEntity(p) instanceof SeismicDrill.DrillBE d && d.stage >= STAGE ? d.deep : null;
    }
}
