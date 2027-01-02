package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** 3.8 the heart of the Grand Cog. So far only what its look needs; what it does comes next. */
public class CogBE extends Machines.Big {
    /** How much SU it takes, 0..1 (few .. millions), the Overdrive store 0..1, the gauge 0..1. */
    public float power, charge, gauge;
    /** Client: the same, eased, and the angle of the shaft. */
    public float on, onOld, shown, shownOld;
    public double turn, turnOld;

    public CogBE(BlockPos pos, BlockState s) {
        super(GrandCog.BE.get(), pos, s);
    }

    @Override
    public Machines.Shape shape() {
        return GrandCog.SHAPE;
    }

    @Override
    protected List<ItemStack> contents() {
        return List.of();
    }

    void tick() {
        base();
    }

    void clientTick() {
        onOld = on;
        shownOld = shown;
        turnOld = turn;
        on += Mth.clamp((power > 0 ? 1 : 0) - on, -.02f, .02f);
        shown += (power - shown) * .05f;
        turn += on * (.03 + .12 * shown);
    }

    public void look(float power, float charge, float gauge) {
        this.power = power;
        this.charge = charge;
        this.gauge = gauge;
        changed();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putFloat("power", power);
        tag.putFloat("charge", charge);
        tag.putFloat("gauge", gauge);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        power = tag.getFloat("power");
        charge = tag.getFloat("charge");
        gauge = tag.getFloat("gauge");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ctccore.grand_cog");
    }

    /** No screen yet. */
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return null;
    }
}
