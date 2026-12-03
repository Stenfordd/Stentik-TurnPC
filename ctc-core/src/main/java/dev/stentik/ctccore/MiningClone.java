package dev.stentik.ctccore;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * 2.7 Excavator (Tool Mastery level 7): a copy of you appears and tunnels 2 blocks high in the direction you look for 10 s.
 * With a working Quarry Chip the tunnel is as wide as the Quarry (3x3 / 5x5 / 7x7).
 * It only takes natural ground (stone, dirt, sand, gravel, ores, planet rock), never anything with a block entity, never
 * liquids, and it stops at the first block it may not break (claims, builds). The blocks drop into your inventory and
 * wear your tool (or its battery) like normal mining.
 */
public class MiningClone extends LivingEntity {
    public static final int LIFE = 200, STEP = 5;
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(MiningClone.class, EntityDataSerializers.OPTIONAL_UUID);
    private Direction dir = Direction.NORTH;
    private int age, mined;
    private ItemStack tool = ItemStack.EMPTY;

    public MiningClone(EntityType<? extends MiningClone> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    /** Spawns the clone in front of the player; false when there is no room or nothing to dig. */
    public static boolean spawn(ServerPlayer p, ItemStack tool) {
        Direction d = p.getDirection();
        BlockPos feet = p.blockPosition();
        MiningClone c = new MiningClone(CtcCore.MINING_CLONE.get(), p.level());
        c.dir = d;
        c.tool = tool;
        c.entityData.set(OWNER, Optional.of(p.getUUID()));
        c.setItemSlot(EquipmentSlot.MAINHAND, tool.copyWithCount(1));
        c.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, d.toYRot(), 0);
        c.setYHeadRot(d.toYRot());
        c.setYBodyRot(d.toYRot());
        p.level().addFreshEntity(c);
        p.level().playSound(null, feet, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1f, 1.2f);
        Momentum.text(p, "Excavator!", 0xC9A35A);
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(OWNER, Optional.empty());
    }

    public UUID owner() {
        return entityData.get(OWNER).orElse(null);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tickCount % 3 == 0) level().addParticle(ParticleTypes.SOUL, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.02, 0);
            return;
        }
        age++;
        ServerPlayer p = owner() == null ? null : (ServerPlayer) level().getPlayerByUUID(owner());
        if (p == null || age > LIFE || p.distanceToSqr(this) > 64 * 64 || p.getMainHandItem() != tool) {
            vanish();
            return;
        }
        if (age % STEP != 0) return;
        BlockPos at = blockPosition(), front = at.relative(dir);
        boolean ok = true;
        for (BlockPos q : List.of(front, front.above())) {
            BlockState s = level().getBlockState(q);
            if (s.isAir()) continue;
            if (!dig(p, q, s)) { ok = false; break; }
        }
        if (!ok) {
            vanish();
            return;
        }
        // with a working Quarry the tunnel is 3x3 / 5x5 / 7x7 around your head height; blocks it may not take stay
        if (VoidsteelGear.active(tool, ChipType.QUARRY) && !GatherEvents.off(tool)) {
            int r = GatherEvents.quarryRadius(tool);
            BlockPos c = front.above();
            for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++) {
                BlockPos q = dir.getAxis() == Direction.Axis.X ? c.offset(0, b, a) : c.offset(a, b, 0);
                if (q.equals(front) || q.equals(front.above())) continue;
                BlockState s = level().getBlockState(q);
                if (!s.isAir()) dig(p, q, s);
            }
        }
        swing(InteractionHand.MAIN_HAND);
        moveTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, dir.toYRot(), 0);
    }

    private boolean dig(ServerPlayer p, BlockPos q, BlockState s) {
        ServerLevel level = (ServerLevel) level();
        if (!s.getFluidState().isEmpty() || level.getBlockEntity(q) != null || s.getDestroySpeed(level, q) < 0) return false;
        if (!GatherEvents.natural(s) || !tool.isCorrectToolForDrops(s)) return false;
        if (Chips22.broken(tool) && Chips22.sturdy(tool)) return false;
        if (tool.isDamageableItem() && tool.getDamageValue() >= tool.getMaxDamage() - 1) return false;
        // claims and protection mods get their say, the same event a player's mining sends
        var event = GatherEvents.quietly(() -> NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, q, s, p)));
        if (event.isCanceled()) return false;
        NonNullList<ItemStack> drops = NonNullList.create();
        drops.addAll(Block.getDrops(s, level, q, null, p, tool));
        level.destroyBlock(q, false, this);
        for (ItemStack d : drops) if (!p.getInventory().add(d)) p.drop(d, false);
        if (!(ChipType.has(tool, ChipType.ENERGY) && Energy.use(tool, Energy.TOOL_BLOCK))) tool.hurtAndBreak(1, level, p, item -> { });
        mined++;
        return true;
    }

    private void vanish() {
        if (level() instanceof ServerLevel s)
            s.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity e) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;   // never left behind in the world
    }

    @Override
    public Iterable<ItemStack> getArmorSlots() {
        return NonNullList.withSize(4, ItemStack.EMPTY);
    }

    private ItemStack held = ItemStack.EMPTY;

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? held : ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        if (slot == EquipmentSlot.MAINHAND) held = stack;
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
    }
}
