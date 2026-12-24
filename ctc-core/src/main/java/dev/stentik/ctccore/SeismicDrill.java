package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 2.8 Seismic Drill: one block that goes on an Anomaly Core. Load it with fuel (16 coal / charcoal, 2 coal blocks or a
 * diesel bucket for a run; a Blaze Cake for an overcharged run with more ore, a Relic chance and harder waves) and
 * right-click it with an empty hand. A run is 6 waves, one a minute: a swarm for the turrets, Drill Breakers that go for
 * the machine, snipers further out, Combo Elites (2 chips) from the Moon on or in overcharged runs, and a Rift Champion
 * at the end. Kill the champion to finish the run. If the breakers wreck the drill (integrity 0) it overheats and the run
 * fails, but nothing is destroyed. While running, the drill turns its side shafts (Create rotation) for turrets and traps.
 * After a win a Supply Crate appears next to the drill. (The bonus wave "Push Your Luck" was taken out in 3.2.)
 * 3.1: an anomaly lasts three runs and the drill grows with each of them. After the third it stays for good as a Deep
 * Drill ({@link DeepDrill}): no rotation, it burns diesel or gasoline and digs the ore of the deposit.
 */
public class SeismicDrill extends HorizontalKineticBlock implements IBE<SeismicDrill.DrillBE> {
    public static final int RPM = 32, CAPACITY = 64;   // 64 SU per RPM -> 2048 SU while running
    public static final int RUN_FUEL = 16, WAVES = 6, WAVE_TICKS = 900;
    public static final int IDLE = 0, RUNNING = 1, DONE = 2, OLD_BONUS = 3;

    public SeismicDrill(Properties p) {
        super(p);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState below = ctx.getLevel().getBlockState(ctx.getClickedPos().below());
        if (!below.is(Seismic.CORE.get())) {
            if (ctx.getPlayer() != null && !ctx.getLevel().isClientSide)
                ctx.getPlayer().displayClientMessage(Component.literal("The Seismic Drill only goes on an Anomaly Core.").withStyle(ChatFormatting.RED), true);
            return null;
        }
        return defaultBlockState().setValue(HORIZONTAL_FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** 2.8: a shaft placed against the other pair of sides turns the drill a quarter, so its output faces that shaft. */
    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, block, from, moving);
        if (level.isClientSide || from.getY() != pos.getY()) return;
        if (level.getBlockEntity(pos) instanceof DrillBE d && d.stage >= DeepDrill.STAGE) return;
        Direction side = Direction.fromDelta(from.getX() - pos.getX(), 0, from.getZ() - pos.getZ());
        if (side == null || side.getAxis() == getRotationAxis(state)) return;
        BlockState n = level.getBlockState(from);
        if (!(n.getBlock() instanceof com.simibubi.create.content.kinetics.base.IRotate r) || !r.hasShaftTowards(level, from, n, side.getOpposite())) return;
        // nothing connected on the current axis -> turn
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (d.getAxis() != getRotationAxis(state)) continue;
            BlockState o = level.getBlockState(pos.relative(d));
            if (o.getBlock() instanceof com.simibubi.create.content.kinetics.base.IRotate ro && ro.hasShaftTowards(level, pos.relative(d), o, d.getOpposite())) return;
        }
        com.simibubi.create.content.kinetics.base.KineticBlockEntity.switchToBlockState(level, pos,
                state.setValue(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).getClockWise()));
    }

    /** 2.8.1: a shaft on the outside of a port of the other pair of sides (two blocks out) turns the drill to face it. */
    static void faceShaft(Level level, BlockPos pos, BlockState state) {
        Direction.Axis axis = state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
        boolean other = false;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos o = pos.relative(d, 2);
            BlockState n = level.getBlockState(o);
            if (!(n.getBlock() instanceof com.simibubi.create.content.kinetics.base.IRotate r) || !r.hasShaftTowards(level, o, n, d.getOpposite())) continue;
            if (d.getAxis() == axis) return;
            other = true;
        }
        if (other) com.simibubi.create.content.kinetics.base.KineticBlockEntity.switchToBlockState(level, pos,
                state.setValue(HORIZONTAL_FACING, state.getValue(HORIZONTAL_FACING).getClockWise()));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && !old.is(state.getBlock())) DrillCasing.build(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!level.isClientSide && !now.is(state.getBlock())) {
            if (level.getBlockEntity(pos) instanceof DrillBE be) {
                be.deep.spill();
                be.dropModules();
            }
            DrillCasing.remove(level, pos);
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Seismic.CORE.get());
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof DrillBE be && be.state != IDLE && be.state != DONE) return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** Phase 3: drawn by GeckoLib (Gemini's 3 x 3 x 4 drill), the block itself has no model of its own. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;   // 2.9: drawn by DrillRenderer (Gemini's 3 x 3 x 4 Create rig)
    }

    @Override
    public Class<DrillBE> getBlockEntityClass() {
        return DrillBE.class;
    }

    @Override
    public BlockEntityType<? extends DrillBE> getBlockEntityType() {
        return CreateMachines.DRILL_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.getBlockEntity(pos) instanceof DrillBE d && d.stage >= DeepDrill.STAGE) return d.deep.useItem(stack, player, hand);
        DrillModule part = DrillModule.of(stack);
        if (part != null) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            if (!(level.getBlockEntity(pos) instanceof DrillBE be)) return ItemInteractionResult.FAIL;
            boolean full = be.modules.size() >= DrillModule.SLOTS;
            if (full || be.has(part)) player.displayClientMessage(Component.literal(full ? "Two parts are built in already. Sneak + right-click with an empty hand takes them out."
                    : "This part is built in already.").withStyle(ChatFormatting.GRAY), true);
            else {
                be.modules.add(part);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1f, 1.1f);
                be.status(player);
                be.setChanged();
            }
            return ItemInteractionResult.SUCCESS;
        }
        int fuel = fuelValue(stack);
        boolean cake = isCake(stack), core = stack.is(Seismic.IRRADIATED_CORE.get());
        if (fuel <= 0 && !cake && !core) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof DrillBE be)) return ItemInteractionResult.FAIL;
        if (core) {
            if (be.cores >= 4) {
                player.displayClientMessage(Component.literal("Enough Irradiated Cores loaded.").withStyle(ChatFormatting.GRAY), true);
                return ItemInteractionResult.SUCCESS;
            }
            be.cores++;
            if (!player.getAbilities().instabuild) stack.shrink(1);
        } else if (cake) {
            if (be.cake) {
                player.displayClientMessage(Component.literal("A Blaze Cake is already loaded.").withStyle(ChatFormatting.GRAY), true);
                return ItemInteractionResult.SUCCESS;
            }
            be.cake = true;
            if (!player.getAbilities().instabuild) stack.shrink(1);
        } else {
            if (be.fuel >= RUN_FUEL * 4) {
                player.displayClientMessage(Component.literal("The fuel tank is full.").withStyle(ChatFormatting.GRAY), true);
                return ItemInteractionResult.SUCCESS;
            }
            be.fuel += fuel;
            if (!player.getAbilities().instabuild) {
                ItemStack rest = stack.getCraftingRemainingItem();
                stack.shrink(1);
                if (!rest.isEmpty() && !player.getInventory().add(rest)) player.drop(rest, false);
            }
        }
        level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.4f, 1.6f);
        be.status(player);
        be.setChanged();
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (level.getBlockEntity(pos) instanceof DrillBE be && player instanceof ServerPlayer sp) be.use(sp);
        return InteractionResult.SUCCESS;
    }

    static int fuelValue(ItemStack s) {
        if (s.is(Items.COAL) || s.is(Items.CHARCOAL)) return 1;
        if (s.is(Items.COAL_BLOCK)) return 8;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
        if (id.endsWith("_bucket") && (id.contains("diesel") || id.contains("gasoline") || id.contains("biodiesel"))) return RUN_FUEL;
        return 0;
    }

    static boolean isCake(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals("create:blaze_cake");
    }

    // ================= block entity =================

    public static class DrillBE extends GeneratingKineticBlockEntity implements GeoBlockEntity, DrillMobs.SeismicHook {
        int fuel, cores, state, t, wave, integrity = 100, noPlayers;
        boolean cake, overcharged, ports;
        /** 1-3: how far it has grown (one step a run), 4: the Deep Drill. */
        public int stage = 1;
        /** The ore of the deposit under it (for the look; set by the server). */
        public Deposit ore;
        public final DeepDrill deep = new DeepDrill(this);
        private long growStart = Long.MIN_VALUE / 2;
        final Set<UUID> fighters = new LinkedHashSet<>();
        final List<UUID> mobs = new ArrayList<>();
        UUID champion;
        /** 3.3: the miniboss of this run, whether it fell, and the parts built into the drill. */
        UUID mini;
        boolean miniDown;
        /** When it lands (0 = not called yet) and where. */
        int miniAt;
        private BlockPos miniSpot;
        final List<DrillModule> modules = new ArrayList<>();
        BlockPos crate;
        private ServerBossEvent bar;
        private boolean known;   // client: the first packet is no growth

        public DrillBE(BlockEntityType<?> type, BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        // ---------- GeckoLib (Gemini's model): idle, running, overheat when badly damaged, success after a win ----------

        private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            controllers.add(new AnimationController<>(this, "main", 8, s -> {
                if (level != null && level.getGameTime() - growStart < 50) return s.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation.seismic_drill.grow"));
                if (stage >= DeepDrill.STAGE)
                    return s.setAndContinue(RawAnimation.begin().thenLoop("animation.seismic_drill." + (deep.running ? "running" : deep.fuel.isEmpty() ? "out_of_fuel" : "idle")));
                String a = state == RUNNING ? (integrity < 35 ? "overheat" : "running") : state == DONE ? "success" : "idle";
                return s.setAndContinue(RawAnimation.begin().thenLoop("animation.seismic_drill." + a));
            }));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return geoCache;
        }

        @Override
        public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
            super.addBehaviours(behaviours);
        }

        @Override
        public float getGeneratedSpeed() {
            return state == RUNNING ? RPM : 0;
        }

        @Override
        protected void write(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.write(tag, lookup, clientPacket);
            tag.putInt("fuel", fuel);
            tag.putInt("cores", cores);
            tag.putInt("runState", state);
            tag.putInt("t", t);
            tag.putInt("wave", wave);
            tag.putInt("integrity", integrity);
            tag.putBoolean("cake", cake);
            tag.putBoolean("overcharged", overcharged);
            tag.putBoolean("ports", ports);
            tag.putInt("stage", stage);
            if (ore != null) tag.putString("ore", ore.name());
            deep.write(tag, lookup, clientPacket);
            if (clientPacket) return;
            ListTag f = new ListTag();
            for (UUID u : fighters) f.add(NbtUtils.createUUID(u));
            tag.put("fighters", f);
            ListTag m = new ListTag();
            for (UUID u : mobs) m.add(NbtUtils.createUUID(u));
            tag.put("mobs", m);
            if (champion != null) tag.putUUID("champion", champion);
            if (mini != null) tag.putUUID("mini", mini);
            tag.putBoolean("miniDown", miniDown);
            tag.putInt("miniAt", miniAt);
            ListTag mod = new ListTag();
            for (DrillModule x : modules) mod.add(net.minecraft.nbt.StringTag.valueOf(x.name()));
            tag.put("modules", mod);
            if (crate != null) tag.putLong("crate", crate.asLong());
        }

        @Override
        protected void read(CompoundTag tag, HolderLookup.Provider lookup, boolean clientPacket) {
            super.read(tag, lookup, clientPacket);
            fuel = tag.getInt("fuel");
            cores = tag.getInt("cores");
            state = tag.getInt("runState");
            t = tag.getInt("t");
            wave = tag.getInt("wave");
            integrity = tag.contains("integrity") ? tag.getInt("integrity") : 100;
            cake = tag.getBoolean("cake");
            overcharged = tag.getBoolean("overcharged");
            ports = tag.getBoolean("ports");
            int was = stage;
            stage = tag.contains("stage") ? tag.getInt("stage") : 1;
            ore = Deposit.byName(tag.getString("ore"));
            deep.read(tag, lookup, clientPacket);
            if (clientPacket) {
                if (stage > was && level != null && known) growStart = level.getGameTime();
                known = true;
                return;
            }
            fighters.clear();
            for (Tag x : tag.getList("fighters", Tag.TAG_INT_ARRAY)) fighters.add(NbtUtils.loadUUID(x));
            mobs.clear();
            for (Tag x : tag.getList("mobs", Tag.TAG_INT_ARRAY)) mobs.add(NbtUtils.loadUUID(x));
            champion = tag.hasUUID("champion") ? tag.getUUID("champion") : null;
            mini = tag.hasUUID("mini") ? tag.getUUID("mini") : null;
            miniDown = tag.getBoolean("miniDown");
            miniAt = tag.getInt("miniAt");
            modules.clear();
            for (Tag x : tag.getList("modules", Tag.TAG_STRING)) if (DrillModule.byName(x.getAsString()) instanceof DrillModule d) modules.add(d);
            crate = tag.contains("crate") ? BlockPos.of(tag.getLong("crate")) : null;
        }

        void status(Player p) {
            String run = (cake ? "Blaze Cake loaded (overcharged run)" : "Fuel " + fuel + " / " + RUN_FUEL + " for a run")
                    + (level != null && Rifts.tier(level) >= 3 ? ", Irradiated Cores " + cores + " (1 per run here)" : "");
            for (DrillModule x : modules) run += ", " + x.label;
            p.displayClientMessage(Component.literal("Seismic Drill: " + run).withStyle(ChatFormatting.GOLD), true);
        }

        ServerLevel sl() {
            return (ServerLevel) level;
        }

        Vec3 centre() {
            return Vec3.atCenterOf(worldPosition);
        }

        // ---------- 3.3: parts, and what its mobs may do to it ----------

        boolean has(DrillModule m) {
            return modules.contains(m);
        }

        /** Gives the built-in parts back (taken out by hand, the drill was broken, or it grew into a Deep Drill). */
        void dropModules() {
            for (DrillModule m : modules) Block.popResource(level, worldPosition.above(2), new ItemStack(m.item()));
            modules.clear();
            setChanged();
        }

        @Override
        public void damageDrill(int amount) {
            if (state != RUNNING) return;
            integrity -= has(DrillModule.PLATING) ? Math.max(1, Math.round(amount * 0.65f)) : amount;
            lastHit = level.getGameTime();
        }

        @Override
        public void adopt(Mob m) {
            m.setPersistenceRequired();
            m.getPersistentData().putLong("ctcRiftDrill", worldPosition.asLong());
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
            var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null && follow.getBaseValue() < 48) follow.setBaseValue(48);
            mobs.add(m.getUUID());
        }

        @Override
        public BlockPos where() {
            return worldPosition;
        }

        /** Every tick of a run: what this kind of anomaly does, and the parts. */
        private void extras(Rifts.Rift rift) {
            ServerLevel l = sl();
            boolean shock = has(DrillModule.SHOCK) && t % 120 == 0;
            if (has(DrillModule.REPAIR) && t % 100 == 0 && integrity < 100) {
                integrity++;
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER, centre().x, centre().y + 1.5, centre().z, 6, 1, 1, 1, 0);
            }
            if (rift == null && !shock) return;
            List<Mob> up = new ArrayList<>();
            for (UUID u : mobs) if (l.getEntity(u) instanceof Mob m && m.isAlive()) up.add(m);
            if (rift != null) rift.kind.tick(l, this, worldPosition, rift, t, up, n -> integrity = Math.min(100, integrity + n), this);
            if (shock) {
                int n = 0;
                for (Mob m : up) {
                    if (m.distanceToSqr(centre()) > 6.5 * 6.5 || ++n > 4) continue;
                    Fx.shot(l, Fx.Shape.BOLT, centre().add(0, 2.4, 0), m.position().add(0, m.getBbHeight() * 0.6, 0), 0.5f, 0xFF80E8FF, 8);
                    m.invulnerableTime = 0;
                    m.hurt(l.damageSources().magic(), 8);
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                }
                if (n > 0) l.playSound(null, worldPosition, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 0.4f, 2f);
            }
        }

        void say(String text, ChatFormatting color) {
            for (ServerPlayer p : sl().players())
                if (p.distanceToSqr(centre()) < 80 * 80) p.sendSystemMessage(Component.literal(text).withStyle(color));
        }

        void use(ServerPlayer p) {
            if (stage >= DeepDrill.STAGE) {
                deep.use(p);
                return;
            }
            if (state == RUNNING) {
                p.displayClientMessage(Component.literal("Defend the drill! Integrity " + integrity + "%").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (p.isShiftKeyDown() && !modules.isEmpty()) {
                dropModules();
                p.displayClientMessage(Component.literal("Took the parts out.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            Rifts.Rift rift = Rifts.at(sl(), worldPosition.below());
            if (rift != null && rift.runs <= 0) {
                p.displayClientMessage(Component.literal("The deposit is open. The drill grows into a Deep Drill in a moment.").withStyle(ChatFormatting.GOLD), true);
                return;
            }
            if (rift == null) {
                p.displayClientMessage(Component.literal("This anomaly is exhausted. Find another one with the Seismic Scanner.").withStyle(ChatFormatting.GRAY), true);
                return;
            }
            if (!cake && fuel < RUN_FUEL) {
                p.displayClientMessage(Component.literal("Needs fuel: 16 coal or charcoal, 2 coal blocks or a diesel bucket (" + fuel + "/" + RUN_FUEL
                        + "), or a Blaze Cake for an overcharged run.").withStyle(ChatFormatting.RED), true);
                return;
            }
            if (Rifts.tier(sl()) >= 3 && cores < 1) {
                p.displayClientMessage(Component.literal("Here the drill also needs an Irradiated Core per run (Irradiation Chamber next to a running reactor).").withStyle(ChatFormatting.RED), true);
                return;
            }
            Rifts.walkway(sl(), rift, false);   // old rifts get their bridge too (only fills holes, never removes anything)
            if (Rifts.tier(sl()) >= 3) cores--;
            overcharged = cake;
            if (cake) cake = false;
            else fuel -= RUN_FUEL;
            state = RUNNING;
            t = 0;
            wave = 0;
            integrity = 100;
            noPlayers = 0;
            champion = null;
            mini = null;
            miniDown = false;
            miniAt = 0;
            Omen.cancel(this);
            fighters.clear();
            mobs.clear();
            fighters.add(p.getUUID());
            sl().playSound(null, worldPosition, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.BLOCKS, 2f, 0.5f);
            String run = "Run " + Math.min(Rifts.RUNS, Rifts.RUNS + 1 - rift.runs) + " of " + Rifts.RUNS + ". ";
            events.clear();
            String look = DrillEvents.warning(Rifts.place(sl()));
            say(run + (overcharged ? "The drill roars to life, overcharged! Defend it for 6 waves." : "The drill bites into the rift. Defend it for 6 waves!"), ChatFormatting.GOLD);
            if (look != null) say(look, ChatFormatting.AQUA);
            if (rift.kind != RiftKind.RIFT) say(rift.kind.label + ": " + rift.kind.hint, ChatFormatting.AQUA);
            updateGeneratedRotation();
            sendData();
            setChanged();
        }

        @Override
        public void tick() {
            super.tick();
            if (level == null) return;
            if (level.isClientSide) {
                if ((state == RUNNING) && level.getRandom().nextInt(3) == 0)
                    level.addParticle(integrity < 35 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, worldPosition.getX() + 0.5,
                            worldPosition.getY() + 3.95, worldPosition.getZ() + 0.5, 0, 0.04, 0);
                if ((state == RUNNING) && integrity < 35 && level.getRandom().nextInt(4) == 0)
                    level.addParticle(ParticleTypes.FLAME, worldPosition.getX() + 0.5, worldPosition.getY() + 3.9, worldPosition.getZ() + 0.5, 0, 0.03, 0);
                return;
            }
            if (stage >= DeepDrill.STAGE) {
                hideBar();
                deep.tick();
                return;
            }
            if (level.getGameTime() % 20 == 0 && state == IDLE) grow();
            if (stage >= DeepDrill.STAGE) return;
            if (level.getGameTime() % 20 == 0) {   // 2.8.1: port shafts once (old drills too), then follow a shaft put on another side
                if (!ports) {
                    ports = true;
                    DrillCasing.ports(level, worldPosition);
                    setChanged();
                }
                faceShaft(level, worldPosition, getBlockState());
                if (isRemoved()) return;
            }
            if (state == IDLE) {
                hideBar();
                return;
            }
            t++;
            if (state == OLD_BONUS) {   // a world saved in the middle of a bonus wave: the crate is simply theirs
                despawnMobs();
                if (crate != null && level.getBlockEntity(crate) instanceof SupplyCrate.CrateBE cb) cb.unlock(false);
                state = IDLE;
                champion = null;
                setChanged();
                return;
            }
            if (state == DONE) {
                if (t >= 160) {
                    state = IDLE;
                    setChanged();
                }
                return;
            }
            events();
            extras(Rifts.at(sl(), worldPosition.below()));
            bonus();
            if (t % 20 == 0) second();
            if (state == RUNNING && t % 10 == 1) info();
            if (state == RUNNING && wave < WAVES && t >= wave * WAVE_TICKS + 40) {
                if (wave > 0) CombatMastery.drillXp(sl(), worldPosition, fighters, CombatMastery.WAVE_XP, Rifts.place(sl()));   // 2.8: a wave held
                spawnWave(wave);
                wave++;
                setChanged();
            }
        }

        private final DrillEvents events = new DrillEvents();
        private long lastHit = -100;

        /** 3.2: meteors, storms, geysers, flares and rifts, depending on where the drill stands. */
        private void events() {
            ServerLevel l = sl();
            List<Mob> up = new ArrayList<>();
            for (UUID u : mobs) if (l.getEntity(u) instanceof Mob m && m.isAlive()) up.add(m);
            Mob champ = champion != null && l.getEntity(champion) instanceof Mob m && m.isAlive() ? m : null;
            events.tick(l, worldPosition, Rifts.place(l), t, up, champ, n -> {
                if (up.size() > 40 || !GeoMobs.available()) return;
                for (int i = 0; i < n; i++) {
                    Mob b = spawn(geoType(CtcGeoMob.Kind.DRILL_BREAKER), 9, 13, Math.max(1, Rifts.tier(l)), 0, Seismic.BREAKER);
                    if (b != null) l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, b.getX(), b.getY() + 1, b.getZ(), 25, 0.6, 0.8, 0.6, 0.02);
                }
            });
        }

        /** 3.1: between the runs the drill grows with the anomaly: one step a run won, after the third the Deep Drill. */
        private void grow() {
            ServerLevel l = sl();
            Rifts.Rift rift = Rifts.at(l, worldPosition.below());
            if (rift == null) return;
            int to = rift.runs <= 0 ? DeepDrill.STAGE : Math.max(1, Math.min(3, Rifts.RUNS + 1 - rift.runs));
            if (to == stage && rift.ore == ore) return;
            boolean up = to > stage;
            stage = to;
            ore = rift.ore;
            if (to >= DeepDrill.STAGE) deep.settle(l, rift);
            else DrillCasing.buildStage(l, worldPosition, to);
            if (up) {
                l.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.5f, 0.6f);
                l.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 0.7f);
                l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, centre().x, worldPosition.getY() + 1, centre().z, 30, 1.5, 0.5, 1.5, 0.02);
            }
            sendData();
            setChanged();
        }

        private void second() {
            ServerLevel l = sl();
            Vec3 c = centre();
            int near = 0;
            for (ServerPlayer p : l.players()) {
                double d = p.distanceToSqr(c);
                if (d < 48 * 48 && !p.isSpectator()) fighters.add(p.getUUID());
                if (d < 64 * 64 && !p.isSpectator()) near++;
            }
            noPlayers = near == 0 ? noPlayers + 1 : 0;
            if (noPlayers >= 30) {
                fail("Nobody was near the drill, so it stopped. Come back and try again!");
                return;
            }
            mobs.removeIf(u -> !(l.getEntity(u) instanceof Mob m) || !m.isAlive());
            for (UUID u : mobs) {
                if (!(l.getEntity(u) instanceof Mob m)) continue;
                if (m.getTags().contains(Seismic.BREAKER)) {
                    if (m.distanceToSqr(c) <= 3.2 * 3.2) {
                        damageDrill(overcharged ? 4 : 3);
                        m.swing(InteractionHand.MAIN_HAND);
                        if (m instanceof CtcGeoMob g) g.playSpecial();
                        l.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4f, 1.4f);
                        l.sendParticles(ParticleTypes.CRIT, c.x, c.y + 0.5, c.z, 6, 0.4, 0.4, 0.4, 0.1);
                    } else if (m.getTarget() == null || m.getTarget().distanceToSqr(m) > 36) {
                        m.setTarget(null);
                        m.getNavigation().moveTo(c.x, c.y, c.z, 1.1);
                    }
                } else if (m.getTarget() == null || !m.getTarget().isAlive() || m.getTarget().distanceToSqr(m) > 28 * 28
                        || m.getTarget() instanceof Player tp && (tp.isCreative() || tp.isSpectator())) {
                    Player target = l.getNearestPlayer(m.getX(), m.getY(), m.getZ(), 56, p -> p instanceof Player pp && !pp.isCreative() && !pp.isSpectator());
                    if (target != null) m.setTarget(target);
                    else m.getNavigation().moveTo(c.x, c.y, c.z, 1.0);   // nobody near: go for the drill
                }
            }
            if (mini != null && !miniDown && !(l.getEntity(mini) instanceof Mob m && m.isAlive())) {
                miniDown = true;
                l.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.7f, 1.3f);
                for (ServerPlayer pl : l.players()) if (pl.distanceToSqr(c) < 80 * 80) Momentum.burst(pl, null, "BONUS ENEMY DOWN! +1 SEISMIC CORE", 0xD070FF, 2);
            }
            updateBar();
            sendData();   // integrity for the model's overheat look
            if (integrity <= 0) {
                l.sendParticles(ParticleTypes.LAVA, c.x, c.y + 0.5, c.z, 30, 0.5, 0.5, 0.5, 0.2);
                l.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5f, 0.8f);
                fail("The drill got too hot and stopped. Nothing is broken, load fuel and try again!");
                return;
            }
            boolean champDead = champion == null ? mobs.isEmpty() : !(l.getEntity(champion) instanceof Mob m && m.isAlive());
            if (state == RUNNING && wave >= WAVES && champDead) succeed();
            else if (state == RUNNING && t > WAVES * WAVE_TICKS + 4 * 1200) fail("Time ran out before the champion was beaten. Try again!");
            setChanged();
        }

        private void updateBar() {
            if (bar == null) bar = new ServerBossEvent(Component.literal("Seismic Drill"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
            bar.setProgress(Math.max(0, integrity) / 100f);
            Vec3 c = centre();
            for (ServerPlayer p : sl().players()) {
                if (p.distanceToSqr(c) < 64 * 64) bar.addPlayer(p);
                else bar.removePlayer(p);
            }
        }

        /** 3.2: the panel (client/DrillHud): numbers, and one sentence that says what to do now. */
        private void info() {
            ServerLevel l = sl();
            int alive = 0;
            for (UUID u : mobs) if (l.getEntity(u) instanceof Mob m && m.isAlive()) alive++;
            float champ = champion != null && l.getEntity(champion) instanceof Mob m && m.isAlive() ? m.getHealth() / m.getMaxHealth() : -1;
            int next = wave < WAVES ? Math.max(0, (wave * WAVE_TICKS + 40 - t + 19) / 20) : 0;
            boolean attacked = l.getGameTime() - lastHit < 30;
            String line;
            int color = 0xF6E2C0;
            Rifts.Rift here = Rifts.at(l, worldPosition.below());
            String danger = events.alert(), chance = here == null ? null : here.kind.alert(t);
            Mob small = mini != null && !miniDown && l.getEntity(mini) instanceof Mob x && x.isAlive() ? x : null;
            if (danger != null) {
                line = danger;
                color = events.alertColor();
            } else if (attacked) {
                line = integrity <= 30 ? "The drill needs help! Stop the Drill Breakers" : "Drill Breakers are at the drill, stop them!";
                color = 0xFF9A6A;
            } else if (chance != null) {
                line = chance;
                color = here.kind.color;
            } else if (small instanceof CtcGeoMob g) {
                line = "Beat the " + g.kind.title() + "  " + Math.max(1, Math.round(100 * g.getHealth() / g.getMaxHealth())) + "%";
                color = 0xD8A8FF;
            } else if (champ >= 0) line = alive > 1 ? "Beat the champion and its helpers" : "Beat the champion to win!";
            else if (wave >= WAVES) line = alive > 0 ? "Last ones! " + alive + " to go" : "Well done!";
            else if (wave == 0) line = "Get ready! First wave in " + next + " s";
            else if (alive == 0) {
                line = "All clear! Next wave in " + next + " s";
                color = 0x9BE07A;
            } else line = "Keep them away. Next wave in " + next + " s";
            send(new DrillInfo(DrillInfo.FIGHT, worldPosition, wave, WAVES, Math.max(0, integrity), next, alive, champ, attacked, line, color));
        }

        private void send(DrillInfo i) {
            for (ServerPlayer p : sl().players())
                if (p.distanceToSqr(centre()) < 64 * 64) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, i);
        }

        private void hideBar() {
            if (bar != null) {
                bar.removeAllPlayers();
                bar = null;
            }
        }

        @Override
        public void remove() {
            hideBar();
            super.remove();
        }

        private void despawnMobs() {
            ServerLevel l = sl();
            Omen.cancel(this);
            for (UUID u : mobs) {
                Entity e = l.getEntity(u);
                if (e != null && e.isAlive()) {
                    l.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 1, e.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
                    e.discard();
                }
            }
            mobs.clear();
        }

        private void fail(String why) {
            despawnMobs();
            state = IDLE;
            champion = null;
            hideBar();
            send(new DrillInfo(DrillInfo.LOST, worldPosition, wave, WAVES, 0, 0, 0, -1, false, why, 0));
            for (ServerPlayer pl : sl().players())
                if (pl.distanceToSqr(centre()) < 80 * 80) Momentum.burst(pl, null, "THE DRILL STOPPED", 0xFFB860, 1);
            updateGeneratedRotation();
            sendData();
            setChanged();
        }

        private void succeed() {
            ServerLevel l = sl();
            Fx.at(l, Fx.Shape.RING, Vec3.atBottomCenterOf(worldPosition), 30f, 0xFF7FE07F, 40);
            for (ServerPlayer pl : l.players())
                if (pl.distanceToSqr(centre()) < 80 * 80) Momentum.burst(pl, null, "DRILL DEFENDED!", 0x7FE07F, 3);
            despawnMobs();
            Rifts.Rift rift = Rifts.at(l, worldPosition.below());
            if (rift != null) Rifts.used(l, rift);
            Rifts data = Rifts.get(l);
            boolean first = !data.firstDone;
            data.firstDone = true;
            data.setDirty();
            int rating = integrity >= 75 && miniDown ? 2 : integrity >= 50 || miniDown ? 1 : 0;   // 3.3
            boolean opened = rift != null && rift.runs <= 0;
            if (opened) DeepDrill.foundation(l, worldPosition);   // the crate lands outside the Deep Drill's body
            crate = placeCrate(first, opened ? 4 : 2);
            if (crate != null && l.getBlockEntity(crate) instanceof SupplyCrate.CrateBE cb)
                cb.extra(rift == null ? RiftKind.RIFT : rift.kind, rift == null ? null : rift.ore, rating, miniDown, has(DrillModule.SPLITTER));
            if (opened) dropModules();   // a Deep Drill has no use for them
            state = DONE;
            t = 0;
            champion = null;
            hideBar();
            l.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1f, 1f);
            String then = opened ? " The " + rift.ore.label + " deposit is open too! Bring the drill diesel or gasoline."
                    : rift != null ? " " + rift.runs + (rift.runs == 1 ? " more run" : " more runs") + " and the " + rift.ore.label + " deposit opens." : "";
            send(new DrillInfo(DrillInfo.WON, worldPosition, WAVES, WAVES, Math.max(0, integrity), 0, 0, -1, false, "Your Supply Crate is next to the drill." + then, 0));
            say("Rating " + "BAS".charAt(rating) + (rating == 2 ? "! Perfect defence, the best crate." : rating == 1 ? ". For an S: beat the bonus enemy and keep the drill above 75%."
                    : ". Better crates: beat the bonus enemy and keep the drill above 50%."), ChatFormatting.GOLD);
            say("Drill defended! Your Supply Crate is next to the drill." + then, ChatFormatting.GREEN);
            for (UUID u : fighters) if (l.getPlayerByUUID(u) instanceof ServerPlayer p) Seismic.advancement(p, "drill_defended");
            CombatMastery.drillXp(l, worldPosition, fighters, CombatMastery.CHAMPION_XP, Rifts.place(l));   // 2.8: the champion fell
            updateGeneratedRotation();
            sendData();
            setChanged();
        }

        private BlockPos placeCrate(boolean first, int away) {
            ServerLevel l = sl();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos p = worldPosition.relative(d, away);   // Phase 3B: next to the drill's casing
                if (l.getBlockState(p).canBeReplaced() && l.getBlockState(p.below()).isSolid()) {
                    l.setBlock(p, Seismic.CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (l.getBlockEntity(p) instanceof SupplyCrate.CrateBE cb) cb.setup(fighters, Rifts.place(l), Rifts.tier(l), overcharged, first);
                    l.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0);
                    return p;
                }
            }
            return null;
        }

        /** CI: every wave of a run once, a finished miniboss and the crate of a perfect run. */
        String selfTest() {
            ServerLevel l = sl();
            // the test world is empty: a floor for the mobs, gone again afterwards
            List<BlockPos> floor = new ArrayList<>();
            for (int x = -26; x <= 26; x++) for (int z = -26; z <= 26; z++) {
                BlockPos p = worldPosition.offset(x, -1, z);
                if (Math.max(Math.abs(x), Math.abs(z)) < 5 || !l.getBlockState(p).isAir()) continue;
                l.setBlock(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                floor.add(p);
            }
            state = RUNNING;
            modules.addAll(List.of(DrillModule.SHOCK, DrillModule.SPLITTER));
            java.util.Map<CtcGeoMob.Kind, Integer> seen = new java.util.EnumMap<>(CtcGeoMob.Kind.class);
            for (int k = 0; k < WAVES; k++) {
                spawnWave(k);
                wave = k + 1;
                if (k == 2) for (t = 2 * WAVE_TICKS + 100; t < 3 * WAVE_TICKS; t++) bonus();
            }
            for (UUID u : mobs) if (l.getEntity(u) instanceof CtcGeoMob g) seen.merge(g.kind, 1, Integer::sum);
            String out = seen.toString();
            Rifts.Rift rift = Rifts.at(l, worldPosition.below());
            RiftKind was = rift.kind;
            for (RiftKind k : RiftKind.values()) {
                rift.kind = k;
                for (t = 1; t < 1100; t += 1) extras(rift);
            }
            rift.kind = was;
            info();
            boolean ok = mini != null && seen.size() >= 6;
            damageDrill(10);
            SupplyCrate.CrateBE crateTest = new SupplyCrate.CrateBE(worldPosition, Seismic.CRATE.get().defaultBlockState());
            for (RiftKind k : RiftKind.values()) {
                crateTest.extra(k, Deposit.GOLD, 2, true, true);
                var loot = crateTest.loot(l.random);
                if (loot.stream().noneMatch(s -> s.is(DrillModule.CORE.get())) || loot.stream().noneMatch(s -> s.is(Items.RAW_GOLD))) return "crate of " + k + ": " + loot;
            }
            Omen.cancel(this);
            despawnMobs();
            modules.clear();
            for (BlockPos p : floor) l.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            state = IDLE;
            t = wave = 0;
            integrity = 100;
            champion = mini = null;
            miniDown = false;
            miniAt = 0;
            hideBar();
            return ok ? null : "waves: " + out;
        }

        // ---------- waves ----------

        private void spawnWave(int k) {
            ServerLevel l = sl();
            int tier = Math.max(1, Rifts.tier(l));
            int players = (int) l.players().stream().filter(p -> p.distanceToSqr(centre()) < 64 * 64).count();
            double scale = 1 + 0.5 * Math.max(0, players - 1);
            boolean last = k == WAVES - 1;
            int swarm = (int) Math.round((5 + k * 1.5) * scale), breakers = (int) Math.round((2 + k / 2) * scale);
            int snipers = k >= 1 ? (int) Math.round((1 + k / 3) * scale) : 0;
            int elites = (tier >= 2 || overcharged) && k >= 2 ? (int) Math.round((1 + (overcharged ? 1 : 0)) * scale) : 0;
            String place = Rifts.place(l);
            // 2.8: the wave arrives with a golden ring over the rift, and a wave banner on everybody's HUD
            Vec3 c0 = Vec3.atBottomCenterOf(worldPosition);
            Fx.at(l, Fx.Shape.RING, c0, 22f, 0xFFFFC860, 30);
            Fx.at(l, Fx.Shape.PILLAR, c0, 1.5f, 0xFFB04DFF, 12);
            for (ServerPlayer pl : l.players())
                if (pl.distanceToSqr(centre()) < 80 * 80)
                    Momentum.burst(pl, null, last ? "LAST WAVE!" : "WAVE " + (k + 1) + " OF " + WAVES, 0xFFC860, last ? 3 : 1);
            // 3.3: Skitters take a part of the swarm, a Bulwark walks in front of the breakers, a Mender replaces a sniper
            boolean geo = GeoMobs.available();
            int skitters = geo && k >= 1 ? Math.max(2, swarm * 2 / 5) : 0, bulwarks = geo && k >= 2 ? (int) Math.max(1, Math.round((k - 1) * 0.5 * scale)) : 0,
                    menders = geo && k >= 3 ? (scale > 2 ? 2 : 1) : 0;
            swarm -= skitters;
            breakers = Math.max(1, breakers - bulwarks);
            snipers = Math.max(0, snipers - menders);
            for (int i = 0; i < skitters; i++) spawn(geoType(CtcGeoMob.Kind.RIFT_SKITTER), 12, 22, tier, 0, null);
            for (int i = 0; i < bulwarks; i++) spawn(geoType(CtcGeoMob.Kind.RIFT_BULWARK), 12, 18, tier, 0, null);
            for (int i = 0; i < menders; i++) spawn(geoType(CtcGeoMob.Kind.RIFT_MENDER), 14, 20, tier, 0, null);
            for (int i = 0; i < swarm; i++) spawn(pick(l.random, place.equals("moon") ? new EntityType<?>[] { EntityType.ZOMBIE, EntityType.STRAY, EntityType.SPIDER }
                    : new EntityType<?>[] { EntityType.ZOMBIE, EntityType.HUSK, EntityType.SPIDER }), 12, 22, tier, 0, null);
            // 2.8 Phase 2: Drill Breakers, Rift Disruptors (half of the snipers) and the Siege Warden when GeckoLib is there
            // Phase 3: from the Moon on (or overcharged) the breakers carry a chip, later waves more often
            int breakerChips = tier >= 2 || overcharged ? 1 : 0;
            for (int i = 0; i < breakers; i++) spawn(geo ? geoType(CtcGeoMob.Kind.DRILL_BREAKER) : EntityType.VINDICATOR, 12, 20, tier,
                    breakerChips > 0 && (k >= 3 || i % 2 == 0) ? 1 : 0, Seismic.BREAKER);
            for (int i = 0; i < snipers; i++) spawn(geo && i % 2 == 0 ? geoType(CtcGeoMob.Kind.RIFT_DISRUPTOR)
                    : place.equals("moon") ? EntityType.STRAY : EntityType.SKELETON, 20, 28, tier, 0, null);
            for (int i = 0; i < elites; i++) spawn(pick(l.random, new EntityType<?>[] { EntityType.ZOMBIE, EntityType.WITHER_SKELETON }), 14, 24, tier, 2, null);
            if (last) {
                Mob champ = spawn(geo ? geoType(CtcGeoMob.Kind.SIEGE_WARDEN) : place.equals("end") ? EntityType.WITHER_SKELETON : EntityType.RAVAGER, 14, 22, tier,
                        geo ? 2 : 3, Seismic.CHAMPION);
                if (champ != null) {
                    champion = champ.getUUID();
                    Fx.at(l, Fx.Shape.PILLAR, champ.position(), 2.5f, 0xFFFFB030, 16);
                    Fx.at(l, Fx.Shape.RING, champ.position(), 6f, 0xFFFFB030, 20);
                    for (ServerPlayer pl : l.players())
                        if (pl.distanceToSqr(centre()) < 80 * 80) Momentum.burst(pl, null, "HERE COMES THE CHAMPION", 0xFFB030, 3);
                    var hp = champ.getAttribute(Attributes.MAX_HEALTH);
                    if (hp != null) {
                        hp.addPermanentModifier(new AttributeModifier(CtcCore.id("rift_champion"), champ instanceof CtcGeoMob ? 0.2 * (tier - 1)
                                : 1 + 0.5 * tier, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                        champ.setHealth(champ.getMaxHealth());
                    }
                    // keep the chip words in front (the client reads the implant colours from them)
                    String chipWords = champ.getCustomName() == null ? "" : chipPrefix(champ.getCustomName().getString());
                    champ.setCustomName(Component.literal(chipWords + "Rift Champion").withStyle(ChatFormatting.GOLD));
                    champ.setCustomNameVisible(true);
                    champ.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
                }
            }
            l.playSound(null, worldPosition, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 1f);
        }

        private static String chipPrefix(String name) {
            StringBuilder sb = new StringBuilder();
            for (String w : name.split(" ")) {
                if (ChipType.byId(w.toLowerCase(java.util.Locale.ROOT)) == null) break;
                sb.append(w).append(' ');
            }
            return sb.toString();
        }

        private static EntityType<?> geoType(CtcGeoMob.Kind kind) {
            return GeoMobs.TYPES.get(kind).get();
        }

        private static EntityType<?> pick(RandomSource r, EntityType<?>[] types) {
            return types[r.nextInt(types.length)];
        }

        /** 3.3: the third wave is down, everybody thinks they can breathe ... and then lightning brings the bonus enemy. */
        private void bonus() {
            if (mini != null || miniDown || wave != 3 || !GeoMobs.available()) return;
            ServerLevel l = sl();
            if (miniAt == 0) {
                if (t % 20 != 0 || t < 2 * WAVE_TICKS + 100) return;
                boolean clear = mobs.stream().noneMatch(u -> l.getEntity(u) instanceof Mob m && m.isAlive());
                if (!clear && t < 3 * WAVE_TICKS - 260) return;   // at the latest shortly before the fourth wave
                miniAt = t + 110;
                banner(clear ? "THIRD WAVE DOWN!" : "HALFWAY THROUGH!", 0x9BE07A, 1);
                l.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.5f, 0.8f);
            }
            if (t == miniAt - 60) {
                miniSpot = spot(9, 14);
                banner("... A BONUS ENEMY IS COMING!", 0xD070FF, 2);
                l.playSound(null, worldPosition, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 3f, 0.5f);
                if (miniSpot != null) {
                    Vec3 at = Vec3.atBottomCenterOf(miniSpot);
                    Omen.cast(l, this, null, Omen.Shape.CIRCLE, at, 4, 0, 0, 0xFFC060FF, 60, null, p -> {
                        p.hurt(l.damageSources().lightningBolt(), 8);
                        p.push(0, 0.5, 0);
                        p.hurtMarked = true;
                    }, null);
                    Fx.at(l, Fx.Shape.IMPLODE, at.add(0, 0.2, 0), 7, 0xFFC060FF, 56);
                }
            }
            if (t > miniAt - 60 && t < miniAt && t % 12 == 0 && miniSpot != null) {   // sparks climb out of the sky towards the spot
                Vec3 at = Vec3.atBottomCenterOf(miniSpot);
                double a = l.random.nextDouble() * Math.PI * 2;
                Fx.shot(l, Fx.Shape.BOLT, at.add(Math.cos(a) * 10, 22, Math.sin(a) * 10), at.add(Math.cos(a) * 3, 0, Math.sin(a) * 3), 0.6f, 0xFFD890FF, 9);
            }
            if (t >= miniAt) miniboss(Math.max(1, Rifts.tier(l)), (int) l.players().stream().filter(p -> p.distanceToSqr(centre()) < 64 * 64).count());
        }

        private void banner(String text, int color, int shake) {
            for (ServerPlayer pl : sl().players()) if (pl.distanceToSqr(centre()) < 80 * 80) Momentum.burst(pl, null, text, color, shake);
        }

        /** It holds a Seismic Core; the run can be won without beating it. */
        private void miniboss(int tier, int players) {
            ServerLevel l = sl();
            Rifts.Rift rift = Rifts.at(l, worldPosition.below());
            CtcGeoMob.Kind kind = (rift == null ? RiftKind.RIFT : rift.kind).mini(l.random);
            if (!(spawn(geoType(kind), 13, 18, tier, 0, Seismic.MINI) instanceof CtcGeoMob m)) return;
            mini = m.getUUID();
            if (miniSpot != null) m.moveTo(miniSpot.getX() + 0.5, miniSpot.getY(), miniSpot.getZ() + 0.5, m.getYRot(), 0);
            for (int i = 0; i < 3; i++) {   // three bolts at once, the middle one hits the spot
                var b = EntityType.LIGHTNING_BOLT.create(l);
                if (b == null) break;
                b.moveTo(m.position().add(i == 0 ? 0 : i == 1 ? 1.6 : -1.6, 0, i == 0 ? 0 : i == 1 ? -1.2 : 1.2));
                b.setVisualOnly(true);
                l.addFreshEntity(b);
            }
            Fx.shot(l, Fx.Shape.BEAM, m.position().add(0, 40, 0), m.position(), 2.4f, 0xFFD890FF, 14);
            Fx.at(l, Fx.Shape.RING, m.position(), 10, 0xFFC060FF, 24);
            l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, m.getX(), m.getY() + 0.5, m.getZ(), 1, 0, 0, 0, 0);
            m.playSpecial();
            var hp = m.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null && players > 1) {
                hp.addPermanentModifier(new AttributeModifier(CtcCore.id("rift_party"), 0.45 * (players - 1), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                m.setHealth(m.getMaxHealth());
            }
            m.setCustomName(Component.literal(kind.title()).withStyle(ChatFormatting.LIGHT_PURPLE));
            m.setCustomNameVisible(true);
            Fx.at(l, Fx.Shape.PILLAR, m.position(), 2f, 0xFFD070FF, 16);
            for (ServerPlayer pl : l.players())
                if (pl.distanceToSqr(centre()) < 80 * 80) Momentum.burst(pl, null, "BONUS ENEMY: " + kind.title().toUpperCase(), 0xD070FF, 5);
        }

        private Mob spawn(EntityType<?> type, int rmin, int rmax, int tier, int chips, String tag) {
            ServerLevel l = sl();
            BlockPos at = spot(rmin, rmax);
            if (at == null) return null;
            if (!(type.create(l) instanceof Mob m)) return null;
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, l.random.nextFloat() * 360, 0);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
            m.setPersistenceRequired();
            m.addTag(Seismic.RIFT_MOB);
            if (tag != null) m.addTag(tag);
            m.getPersistentData().putLong("ctcRiftDrill", worldPosition.asLong());
            // undead keep their helmet so the sun does not do the defending
            if (!(m instanceof CtcGeoMob) && m.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                m.setDropChance(EquipmentSlot.HEAD, 0);
            }
            double boost = 0.25 * (tier - 1) + (overcharged ? 0.25 : 0) + 0.125 * (Math.min(3, stage) - 1);   // 3.1: every run of an anomaly is a bit harder
            var hp = m.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null && boost > 0) {
                hp.addPermanentModifier(new AttributeModifier(CtcCore.id("rift_mob"), boost, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                m.setHealth(m.getMaxHealth());
            }
            if (chips > 0) {
                ChipType[] pool = Elites.planet(l);
                if (pool == null) pool = Rifts.place(l).equals("end") ? new ChipType[] { ChipType.VOID, ChipType.EMBER, ChipType.KINETIC }
                        : new ChipType[] { ChipType.COPPER, ChipType.IRON, ChipType.EMBER, ChipType.TERRA, ChipType.KINETIC };
                List<ChipType> pick = new ArrayList<>();
                for (int i = 0; i < chips; i++) pick.add(pool[l.random.nextInt(pool.length)]);
                Elites.equip(m, pick, true);
            }
            // Phase 3: every rift mob glows (easy to find in the dark) and follows players from far away
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
            var follow = m.getAttribute(Attributes.FOLLOW_RANGE);
            if (follow != null && follow.getBaseValue() < 48) follow.setBaseValue(48);
            l.addFreshEntity(m);
            Player target = l.getNearestPlayer(m, 48);
            if (target != null && !target.isCreative() && !target.isSpectator() && (tag == null || !tag.equals(Seismic.BREAKER))) m.setTarget(target);
            l.sendParticles(ParticleTypes.REVERSE_PORTAL, m.getX(), m.getY() + 1, m.getZ(), 20, 0.3, 0.6, 0.3, 0.05);
            mobs.add(m.getUUID());
            return m;
        }

        /** A safe spot rmin..rmax blocks away: solid ground, two blocks of air, no liquid, not far above or below the drill. */
        private BlockPos spot(int rmin, int rmax) {
            ServerLevel l = sl();
            RandomSource r = l.random;
            for (int i = 0; i < 32; i++) {
                double a = r.nextDouble() * Math.PI * 2, d = rmin + r.nextDouble() * (rmax - rmin);
                int x = worldPosition.getX() + (int) Math.round(Math.cos(a) * d), z = worldPosition.getZ() + (int) Math.round(Math.sin(a) * d);
                if (!l.hasChunk(x >> 4, z >> 4)) continue;
                int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                BlockPos p = new BlockPos(x, y, z);
                if (Math.abs(y - worldPosition.getY()) > 12 || y > worldPosition.getY() + 3 && d < 19) continue;   // not on a tower or a floating rock
                BlockState below = l.getBlockState(p.below());
                if (!below.isFaceSturdy(l, p.below(), Direction.UP) || !below.getFluidState().isEmpty()) continue;
                if (!l.getBlockState(p).isAir() || !l.getBlockState(p.above()).isAir()) continue;
                return p;
            }
            return null;
        }
    }
}
