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
 * 2.8 Phase 3B: the Voidsteel Battle Axe is thrown like the Leviathan Axe (Gemini's model and spin). Right-click (not
 * sneaking) throws it. It bites into the first mob it hits and stays in it (Void Frost: Slowness III, a little damage
 * every second and -4 armor) or sticks in a block. Right-click into the air with an empty hand (or sneak + right-click
 * anything with an empty hand) calls it back: it rips out of the mob for extra damage and cuts every mob on its way
 * back. It never gets lost: after 90 s it comes back by itself, and if its owner is gone it drops as an item.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public class ThrownAxe extends AbstractArrow implements GeoEntity {
    public static final String AXE = "ctc:voidsteel_battle_axe";
    private static final EntityDataAccessor<Boolean> RETURNING = SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> IN_MOB = SynchedEntityData.defineId(ThrownAxe.class, EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.resources.ResourceLocation SHRED = CtcCore.id("axe_shred");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final java.util.Set<Integer> cut = new java.util.HashSet<>();
    private float damage = 10;
    private int out, stuckIn = -1;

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
        b.define(IN_MOB, false);
    }

    public boolean returning() {
        return entityData.get(RETURNING);
    }

    public boolean stuck() {
        return inGround || entityData.get(IN_MOB);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.IRON_AXE);
    }

    @Override
    public void tick() {
        Entity owner = getOwner();
        if (level().isClientSide && entityData.get(IN_MOB) && !returning()) return;   // sits in a mob (the server moves it)
        if (!level().isClientSide) {
            entityData.set(IN_MOB, stuckIn >= 0);
            out++;
            if (!returning() && out > 90 * 20) startReturn();   // never lost
            if (stuckIn >= 0 && !returning()) {
                // Void Frost while it sits in the mob
                if (level().getEntity(stuckIn) instanceof LivingEntity l && l.isAlive()) {
                    setPos(l.getX(), l.getY() + l.getBbHeight() * 0.6, l.getZ());
                    setDeltaMovement(Vec3.ZERO);
                    l.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
                    if (out % 20 == 0) {
                        l.invulnerableTime = 0;
                        l.hurt(damageSources().trident(this, owner == null ? this : owner), 1.5f);
                        if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SNOWFLAKE, l.getX(), l.getY() + 1, l.getZ(), 6, 0.3, 0.4, 0.3, 0.02);
                    }
                    return;   // no flying while stuck
                }
                stuckIn = -1;   // the mob died: the axe drops to the ground
                setNoGravity(false);
            }
        }
        if (returning()) {
            if (!(owner instanceof Player p) || !p.isAlive() || p.level() != level()) {
                if (!level().isClientSide) dropAxe();
                return;
            }
            noPhysics = true;
            Vec3 to = p.getEyePosition().subtract(position());
            setPos(getX(), getY() + to.y * 0.015, getZ());
            setDeltaMovement(getDeltaMovement().scale(0.85).add(to.normalize().scale(0.35)));
            if (!level().isClientSide) {
                // it cuts through every mob on its way back
                for (LivingEntity l : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.6), e -> e != p && e.isAlive() && cut.add(e.getId()))) {
                    l.invulnerableTime = 0;
                    l.hurt(damageSources().trident(this, p), damage * 0.8f);
                    if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.SWEEP_ATTACK, l.getX(), l.getY() + 1, l.getZ(), 1, 0, 0, 0, 0);
                }
                if (to.length() < 1.6) give(p);
            }
        }
        super.tick();
        if (level() instanceof ServerLevel sl && !inGround && tickCount % 2 == 0)
            Vfx.one(sl, returning() ? Vfx.AXE_RECALL : Vfx.AXE_TRAIL, getX(), getY(), getZ(), 0, 0, 0);   // 2.8 Gemini trail
    }

    /** Called back: rips out of the mob it sits in (extra damage) and flies home. */
    void startReturn() {
        if (returning()) return;
        if (level().getEntity(stuckIn) instanceof LivingEntity l && l.isAlive()) {
            Entity owner = getOwner();
            l.invulnerableTime = 0;
            l.hurt(damageSources().trident(this, owner == null ? this : owner), damage * 0.6f);
            unshred(l);
            if (level() instanceof ServerLevel sl) sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, l.getX(), l.getY() + 1, l.getZ(), 8, 0.3, 0.4, 0.3, 0.1);
            cut.add(l.getId());
        }
        stuckIn = -1;
        setNoGravity(false);
        entityData.set(RETURNING, true);
        inGround = false;
        level().playSound(null, blockPosition(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1f, 0.7f);
    }

    private static void unshred(LivingEntity l) {
        var armor = l.getAttribute(Attributes.ARMOR);
        if (armor != null) armor.removeModifier(SHRED);
    }

    private void give(Player p) {
        ItemStack axe = getPickupItemStackOrigin().copy();
        if (p.getMainHandItem().isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, axe);
        else if (!p.getInventory().add(axe)) p.drop(axe, false);
        level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 1.6f);
        discard();
    }

    private void dropAxe() {
        if (level().getEntity(stuckIn) instanceof LivingEntity l) unshred(l);
        spawnAtLocation(getPickupItemStackOrigin().copy(), 0.1f);
        discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        Entity target = result.getEntity();
        if (stuckIn >= 0 || returning() || target == getOwner()) return;
        Entity owner = getOwner();
        var src = damageSources().trident(this, owner == null ? this : owner);
        if (target.hurt(src, damage) && target instanceof LivingEntity l && l.isAlive()) {
            // it bites in and stays: Void Frost
            stuckIn = l.getId();
            setNoGravity(true);
            var armor = l.getAttribute(Attributes.ARMOR);
            if (armor != null && armor.getModifier(SHRED) == null)
                armor.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(SHRED, -4,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            if (level() instanceof ServerLevel sl) Vfx.ring(sl, Vfx.AXE_RECALL, l.position().add(0, 1, 0), 0.3, 8, 0.15);
        } else setDeltaMovement(getDeltaMovement().multiply(-0.05, -0.1, -0.05));
        playSound(SoundEvents.TRIDENT_HIT, 1f, 0.7f);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    public void playerTouch(Player p) {
        if ((ownedBy(p) || getOwner() == null) && !level().isClientSide && (returning() || inGround && stuckIn < 0 && out > 10)) give(p);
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
        out = 90 * 20;   // after a reload it comes straight back
    }

    // ---------- GeckoLib: spinning in flight, the return animation on the way back ----------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "spin", 0, s -> s.setAndContinue(RawAnimation.begin().thenLoop(
                returning() ? "animation.voidsteel_battle_axe.return" : stuck() ? "animation.voidsteel_battle_axe.idle" : "animation.voidsteel_battle_axe.spin"))));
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
        if (p instanceof net.minecraft.server.level.ServerPlayer sp) PlayerMoves.play(sp, PlayerMoves.Move.THROW);
    }

    /** Calls back all of a player's thrown axes nearby; true if there was one. */
    static boolean recall(ServerPlayer p) {
        boolean any = false;
        for (ThrownAxe a : p.serverLevel().getEntitiesOfClass(ThrownAxe.class, p.getBoundingBox().inflate(96), a -> a.ownedBy(p) && !a.returning())) {
            a.startReturn();
            any = true;
        }
        return any;
    }

    /** Right-click into the air with an empty hand (the client tells the server). */
    public record Recall() implements net.minecraft.network.protocol.common.custom.CustomPacketPayload {
        public static final Type<Recall> TYPE = new Type<>(CtcCore.id("axe_recall"));
        public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Recall> CODEC = net.minecraft.network.codec.StreamCodec.unit(new Recall());

        @Override
        public Type<? extends net.minecraft.network.protocol.common.custom.CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(Recall r, net.neoforged.neoforge.network.handling.IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p && p.getMainHandItem().isEmpty()) recall(p);
        });
    }

    @SubscribeEvent
    public static void recallAir(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty())
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Recall());
    }

    /** Sneak + right-click a block or a mob with an empty hand also calls it. */
    @SubscribeEvent
    public static void recall(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && event.getItemStack().isEmpty() && event.getHand() == InteractionHand.MAIN_HAND && recall(p))
            p.displayClientMessage(Component.literal("Your axe flies back.").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    @SubscribeEvent
    public static void recallEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && event.getItemStack().isEmpty() && event.getHand() == InteractionHand.MAIN_HAND) recall(p);
    }
}
