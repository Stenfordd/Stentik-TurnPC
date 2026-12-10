package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 2.8 Phase 3: the Voidsteel Battle Axe can be thrown like the Leviathan Axe (Gemini's model and spin). Right-click
 * (not sneaking) throws it; it spins, bites into the first mob or block it meets, and then flies back to your hand by
 * itself. Sneak + right-click with an empty hand calls it back at once. It never gets lost: if its owner is gone it
 * drops as an item.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public class ThrownAxe extends AbstractArrow implements GeoEntity {
    public static final String AXE = "ctc:voidsteel_battle_axe";
    private static final EntityDataAccessor<Boolean> RETURNING = SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private float damage = 10;
    private boolean hit;
    private int flying;

    public ThrownAxe(EntityType<? extends ThrownAxe> type, Level level) {
        super(type, level);
    }

    public ThrownAxe(Level level, LivingEntity owner, ItemStack axe, float damage) {
        super(CtcCore.THROWN_AXE.get(), owner, level, axe, null);
        this.damage = damage;
        pickup = Pickup.ALLOWED;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(RETURNING, false);
    }

    public boolean returning() {
        return entityData.get(RETURNING);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.IRON_AXE);
    }

    @Override
    public void tick() {
        if (!level().isClientSide) {
            flying++;
            // bites in, waits a moment, then comes back; also if it flew too far
            if (!returning() && ((inGroundTime > 8) || (hit && flying > 6) || flying > 40)) startReturn();
        }
        Entity owner = getOwner();
        if (returning()) {
            if (!(owner instanceof Player p) || !p.isAlive() || p.level() != level()) {
                if (!level().isClientSide) dropAxe();
                return;
            }
            noPhysics = true;
            Vec3 to = p.getEyePosition().subtract(position());
            setPos(getX(), getY() + to.y * 0.015, getZ());
            setDeltaMovement(getDeltaMovement().scale(0.9).add(to.normalize().scale(0.25)));
            if (!level().isClientSide && to.length() < 1.6) give(p);
        }
        super.tick();
        if (level() instanceof ServerLevel sl && !inGround && tickCount % 2 == 0)
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 2, 0.1, 0.1, 0.1, 0.01);
    }

    void startReturn() {
        entityData.set(RETURNING, true);
        inGround = false;
        level().playSound(null, blockPosition(), SoundEvents.TRIDENT_RETURN.value(), SoundSource.PLAYERS, 1f, 0.7f);
    }

    private void give(Player p) {
        ItemStack axe = getPickupItemStackOrigin().copy();
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, axe);
        else if (!p.getInventory().add(axe)) p.drop(axe, false);
        level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.6f);
        discard();
    }

    private void dropAxe() {
        spawnAtLocation(getPickupItemStackOrigin().copy(), 0.1f);
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        if (hit || target == getOwner()) return;
        Entity owner = getOwner();
        var src = damageSources().trident(this, owner == null ? this : owner);
        if (target.hurt(src, damage)) {
            if (target instanceof LivingEntity l) l.knockback(0.6, -getDeltaMovement().x, -getDeltaMovement().z);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + 1, target.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
        }
        hit = true;
        setDeltaMovement(getDeltaMovement().multiply(-0.05, -0.1, -0.05));
        playSound(SoundEvents.TRIDENT_HIT, 1f, 0.7f);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    public void playerTouch(Player p) {
        if (ownedBy(p) || getOwner() == null) {
            if (!level().isClientSide && (inGround || returning())) give(p);
        }
    }

    @Override
    protected boolean tryPickup(Player p) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("axeDamage", damage);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.contains("axeDamage") ? tag.getFloat("axeDamage") : 10;
        flying = 100;   // after a reload it comes straight back
    }

    // ---------- GeckoLib: spinning in flight, the return animation on the way back ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "spin", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop(
                returning() ? "animation.voidsteel_battle_axe.return" : inGround ? "animation.voidsteel_battle_axe.idle" : "animation.voidsteel_battle_axe.spin"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // ---------- throwing and calling back ----------

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickItem event) {
        ItemStack s = event.getItemStack();
        Player p = event.getEntity();
        if (p.isShiftKeyDown() || event.getHand() != InteractionHand.MAIN_HAND || !AXE.equals(Energy.id(s))) return;
        event.setCanceled(true);
        if (!(p.level() instanceof ServerLevel level)) return;
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.2f;
        ThrownAxe axe = new ThrownAxe(level, p, s.copy(), dmg);
        axe.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 2.2f, 0.5f);
        if (p.getAbilities().instabuild) axe.pickup = Pickup.CREATIVE_ONLY;
        level.addFreshEntity(axe);
        if (!p.getAbilities().instabuild) p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        level.playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1f, 0.6f);
        p.swing(InteractionHand.MAIN_HAND, true);
    }

    /** Sneak + right-click on a block with an empty hand: your thrown axes come back at once. */
    @SubscribeEvent
    public static void recall(PlayerInteractEvent.RightClickBlock event) {
        Player p = event.getEntity();
        if (!p.isShiftKeyDown() || !event.getItemStack().isEmpty() || !(p.level() instanceof ServerLevel level)) return;
        boolean any = false;
        for (ThrownAxe a : level.getEntitiesOfClass(ThrownAxe.class, p.getBoundingBox().inflate(64), a -> a.ownedBy(p) && !a.returning())) {
            a.startReturn();
            any = true;
        }
        if (any) p.displayClientMessage(Component.literal("Your axe flies back.").withStyle(ChatFormatting.DARK_PURPLE), true);
    }
}
