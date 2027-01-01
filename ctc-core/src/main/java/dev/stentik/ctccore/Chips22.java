package dev.stentik.ctccore;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Pack 2.2: chips with their own mechanics instead of enchant copies, the Steel set, special weapons and tools,
 * and food variety.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Chips22 {
    private static final EquipmentSlot HEAD = EquipmentSlot.HEAD, CHEST = EquipmentSlot.CHEST, LEGS = EquipmentSlot.LEGS, FEET = EquipmentSlot.FEET;
    public static final TagKey<Item> STEEL = TagKey.create(Registries.ITEM, CtcCore.id("steel_gear"));
    /** 2.5: Steel, Titanium and Tungsten gear never breaks; worn out it does nothing until repaired with its ingot. */
    public static final TagKey<Item> STURDY = TagKey.create(Registries.ITEM, CtcCore.id("sturdy_gear"));
    private static final ResourceLocation COMBO = CtcCore.id("kinetic_combo"), SPRINT = CtcCore.id("kinetic_sprint"),
            ROOTS = CtcCore.id("terra_roots"), ROOTS_KB = CtcCore.id("terra_roots_kb");

    private Chips22() {
    }

    static int lvl(LivingEntity e, EquipmentSlot slot, ChipType t) {
        return Chips.worn(e, slot, t);
    }

    static String id(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
    }

    // ================================================================== while worn (every tick)

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide) return;
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        int n;

        // Kinetic weapon: the combo fades after 2 s without a hit
        if (data.getInt("ctcCombo") > 0 && now - data.getLong("ctcComboAt") > 40) {
            data.putInt("ctcCombo", 0);
            attr(p, Attributes.ATTACK_SPEED, COMBO, 0);
        }

        // Kinetic legs: sprinting without a break ramps up to +(15 + 5 x level) % speed over 5 s
        if ((n = lvl(p, LEGS, ChipType.KINETIC)) > 0 && p.isSprinting()) {
            int t = Math.min(100, data.getInt("ctcSprint") + Combos.sprintGain(p));
            data.putInt("ctcSprint", t);
            attr(p, Attributes.MOVEMENT_SPEED, SPRINT, (0.15 + 0.05 * n) * t / 100.0);
        } else if (data.getInt("ctcSprint") > 0 && !(lvl(p, LEGS, ChipType.KINETIC) > 0 && Combos.keepSprint(p))) {
            data.putInt("ctcSprint", 0);
            attr(p, Attributes.MOVEMENT_SPEED, SPRINT, 0);
        }

        // Copper legs: running charges static (max 100), the next hit spends it
        if ((n = lvl(p, LEGS, ChipType.COPPER)) > 0 && p.isSprinting() && p.tickCount % 2 == 0) {
            int c = data.getInt("ctcStatic");
            if (c < 100) {
                data.putInt("ctcStatic", Math.min(100, c + 2));
                if ((c + 2) % 20 == 0) Momentum.show(p, "Static", (c + 2) / 20, 0xF5C542);
            }
        }

        // Terra chest: sneaking still roots you (-40 % damage, no knockback, can't walk); the client draws roots
        boolean rooted = lvl(p, CHEST, ChipType.TERRA) > 0 && p.isShiftKeyDown() && p.onGround()
                && p.getDeltaMovement().horizontalDistanceSqr() < 1e-4;
        int rt = rooted ? Math.min(40, data.getInt("ctcRoot") + 1) : 0;
        if (rt != data.getInt("ctcRoot")) {
            data.putInt("ctcRoot", rt);
            boolean on = rt >= 20;
            attr(p, Attributes.KNOCKBACK_RESISTANCE, ROOTS_KB, on ? 1.0 : 0);
            attr(p, Attributes.MOVEMENT_SPEED, ROOTS, on ? -0.9 : 0);
            if (rt == 20) {
                p.level().playSound(null, p.blockPosition(), SoundEvents.ROOTS_PLACE, SoundSource.PLAYERS, 1f, 0.8f);
                if (p.level() instanceof ServerLevel s)
                    s.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.ROOTED_DIRT.defaultBlockState()),
                            p.getX(), p.getY() + 0.1, p.getZ(), 20, 0.4, 0.05, 0.4, 0.05);
            }
        }

        // Lunar boots: crouching on the ground charges a moon jump (see jump())
        if (lvl(p, FEET, ChipType.LUNAR) > 0 && p.onGround() && p.isShiftKeyDown()) {
            int c = Math.min(30, data.getInt("ctcMoon") + 1);
            data.putInt("ctcMoon", c);
            if (c == 30 && p.tickCount % 10 == 0) Momentum.badge(p, "Moon jump", 0xC9D7FF);
        } else if (p.onGround() && !p.isShiftKeyDown()) {
            data.putInt("ctcMoon", 0);
        }
        if (data.getBoolean("ctcMoonFall") && p.onGround()) data.remove("ctcMoonFall");
    }

    private static void attr(Player p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, ResourceLocation id, double v) {
        var inst = p.getAttribute(a);
        if (inst == null) return;
        if (v == 0) inst.removeModifier(id);
        else inst.addOrUpdateTransientModifier(new AttributeModifier(id, v, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ================================================================== fighting

    /** Player melee hits: Kinetic combo, Copper static, Ember backlash, Martian berserk, special weapons. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void hit(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        var src = event.getSource();
        if (!(src.getEntity() instanceof Player p) || src.getDirectEntity() != p || p == target) return;
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        ItemStack weapon = p.getMainHandItem();
        float amount = event.getAmount();
        int n;

        // broken steel does nothing
        if (sturdy(weapon) && broken(weapon)) {
            event.setAmount(Math.min(amount, 1f));
            return;
        }
        boolean backlash = false;
        if (Gear.of(weapon) == Gear.WEAPON) {
            if ((n = Chips.level(weapon, ChipType.KINETIC)) > 0) {
                int c = now - data.getLong("ctcComboAt") <= 40 ? Math.min(10 * n, data.getInt("ctcCombo") + Combos.comboGain(p, weapon)) : 1;
                data.putInt("ctcCombo", c);
                data.putLong("ctcComboAt", now);
                attr(p, Attributes.ATTACK_SPEED, COMBO, 0.02 * c);
                Momentum.show(p, "Combo", c, 0x7FD4FF);
            }
            if (Chips.level(weapon, ChipType.EMBER) > 0) {
                int c = data.getInt("ctcBacklash") + 1;
                if (c >= 6) {   // 2.8: every 6th hit a fire nova around the target (no more backlash on you)
                    c = 0;
                    backlash = true;
                    WeaponChips28.fireNova(p, target, Combos.weapon(weapon, ChipType.EMBER, ChipType.MARTIAN));
                } else Momentum.show(p, "Nova", c, 0xFF8A3A);
                data.putInt("ctcBacklash", c);
            }
        }
        int st = data.getInt("ctcStatic");
        if ((n = lvl(p, LEGS, ChipType.COPPER)) > 0 && st >= 20) {
            amount += st / 100f * (2 + 2 * n);
            data.putInt("ctcStatic", 0);
            if (p.level() instanceof ServerLevel s)
                s.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 16, 0.3, 0.4, 0.3, 0.1);
            p.level().playSound(null, target.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.3f, 2f);
        }
        if (lvl(p, LEGS, ChipType.MARTIAN) > 0 && now >= data.getLong("ctcBerserkOff")) amount *= 1 + 0.5f * (1 - p.getHealth() / p.getMaxHealth());
        if (lvl(p, LEGS, ChipType.LUNAR) > 0 && !p.onGround() && p.fallDistance > 0.5f) {   // 2.8 Plunge Strike: a hit while falling +30 %
            amount *= 1.3f;
            if (p.level() instanceof ServerLevel s) {
                s.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.7, target.getZ(), 14, 0.3, 0.3, 0.3, 0.25);
                Fx.at(s, Fx.Shape.RING, target.position(), 3f, 0xFFC9D7FF, 10);
                Fx.shot(s, Fx.Shape.BEAM, p.position().add(0, 3, 0), target.position().add(0, target.getBbHeight() / 2, 0), 0.5f, 0xC0C9D7FF, 6);
            }
            Momentum.burst(p, ChipType.LUNAR, "Plunge Strike!", 0xC9D7FF, 5);
        }
        if (Gear.of(weapon) == Gear.WEAPON) amount = Combos.weaponHit(p, weapon, target, amount, data.getInt("ctcCombo"), backlash);

        String w = id(weapon);
        if (w.equals("ctc:voidsteel_sword")) {   // Abyssal Blade: every 5th hit on the same target tears it open
            CompoundTag t = target.getPersistentData();
            int c = t.hasUUID("ctcRiftBy") && t.getUUID("ctcRiftBy").equals(p.getUUID()) ? t.getInt("ctcRift") + 1 : 1;
            t.putUUID("ctcRiftBy", p.getUUID());
            if (c >= 5) {
                c = 0;
                final float extra = amount;
                p.level().getServer().execute(() -> {
                    if (target.isAlive()) {
                        target.invulnerableTime = 0;
                        target.hurt(p.damageSources().source(DamageTypes.MAGIC, p), extra);
                    }
                });
                if (p.level() instanceof ServerLevel s)
                    s.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 30, 0.3, 0.5, 0.3, 0.2);
            }
            t.putInt("ctcRift", c);
        } else if (w.equals("ctc:witherite_cleaver")) {
            target.getPersistentData().putUUID("ctcWitherBy", p.getUUID());
        } else if (w.equals("ctc:steel_saber")) {   // the cut goes through into the next mob behind
            Vec3 dir = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            AABB box = target.getBoundingBox().move(dir.scale(1.5)).inflate(0.5);
            final float half = amount * 0.6f;
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != target && x != p && x.isAlive())) {
                p.level().getServer().execute(() -> e.hurt(p.damageSources().playerAttack(p), half));
                break;
            }
        }
        event.setAmount(amount);
    }

    /** Getting hurt: the Kinetic combo breaks, Steel armor softens the first hit every 30 s. */
    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        var data = p.getPersistentData();
        if (data.getInt("ctcCombo") > 0 && event.getSource().getEntity() != null) {
            data.putInt("ctcCombo", 0);
            attr(p, Attributes.ATTACK_SPEED, COMBO, 0);
        }
        if (data.getInt("ctcRoot") >= 20) event.setAmount(event.getAmount() * 0.6f);
        if (fullSteel(p) && !event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) {
            long now = p.level().getGameTime();
            if (now - data.getLong("ctcSteelGuard") >= 600) {
                data.putLong("ctcSteelGuard", now);
                data.putLong("ctcSteelNoKb", now);
                event.setAmount(event.getAmount() * 0.5f);
                p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.6f);
            }
        }
    }

    @SubscribeEvent
    public static void knockback(LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        if (p.level().getGameTime() - p.getPersistentData().getLong("ctcSteelNoKb") <= 1) event.setCanceled(true);
        if (lvl(p, CHEST, ChipType.GRAVITY) > 0) event.setCanceled(true);   // heavy
    }

    /** Witherite Cleaver: Wither damage on its targets heals the one who hit them. */
    @SubscribeEvent
    public static void witherHeal(LivingDamageEvent.Post event) {
        LivingEntity e = event.getEntity();
        if (!event.getSource().is(DamageTypes.WITHER) || !e.getPersistentData().hasUUID("ctcWitherBy")) return;
        if (e.level() instanceof ServerLevel s && s.getEntity(e.getPersistentData().getUUID("ctcWitherBy")) instanceof Player p && p.distanceTo(e) < 32)
            p.heal(event.getNewDamage() * 0.5f);
    }

    /** Iron chest: arrows bounce back at the one who shot them. */
    @SubscribeEvent
    public static void reflect(ProjectileImpactEvent event) {
        HitResult r = event.getRayTraceResult();
        if (!(r instanceof EntityHitResult eh) || !(eh.getEntity() instanceof Player p) || lvl(p, CHEST, ChipType.IRON) <= 0) return;
        Projectile pr = event.getProjectile();
        if (pr.getOwner() == p) return;
        event.setCanceled(true);
        Vec3 v = pr.getDeltaMovement();
        pr.setDeltaMovement(v.scale(-0.8));
        pr.setOwner(p);
        if (pr instanceof AbstractArrow a) a.setBaseDamage(a.getBaseDamage() * 1.2);
        pr.hurtMarked = true;
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.8f, 1.4f);
    }

    // ================================================================== moving

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player p) || p.level().isClientSide) return;
        var data = p.getPersistentData();
        if (Combos.rootJump(p)) return;   // 2.7 Terra + Gravity
        if (lvl(p, CHEST, ChipType.GRAVITY) > 0) {   // heavy: no boosted jumps
            Vec3 v = p.getDeltaMovement();
            if (v.y > 0.42) { p.setDeltaMovement(v.x, 0.42, v.z); p.hurtMarked = true; }
            return;
        }
        int c = data.getInt("ctcMoon");
        if (lvl(p, FEET, ChipType.LUNAR) > 0 && c >= 10) {
            double up = 0.42 + 0.9 * (c / 30.0);   // up to about 8 blocks
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, up, v.z);
            p.hurtMarked = true;
            data.putInt("ctcMoon", 0);
            data.putBoolean("ctcMoonFall", true);
            Combos.moonJump(p);
            p.level().playSound(null, p.blockPosition(), SoundEvents.GOAT_LONG_JUMP, SoundSource.PLAYERS, 0.8f, 1.2f);
        }
    }

    /** A moon jump never hurts when you land. */
    @SubscribeEvent
    public static void fall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity().getPersistentData().getBoolean("ctcMoonFall")) {
            event.getEntity().getPersistentData().remove("ctcMoonFall");
            event.setDamageMultiplier(0);
        }
    }

    /** Mercury boots: sprinting on water (sneak to sink); used by LivingEntityMixin. */
    public static boolean waterWalk(LivingEntity e) {
        return e instanceof Player p && p.isSprinting() && !p.isShiftKeyDown() && lvl(p, FEET, ChipType.MERCURY) > 0;
    }

    // ================================================================== tools

    /** Iron tool: sneak + right-click outlines the ores within 7 blocks through walls for 10 s, coloured by ore (2.6). */
    @SubscribeEvent
    public static void prospect(PlayerInteractEvent.RightClickItem event) {
        prospect(event.getEntity(), event.getItemStack());
    }

    @SubscribeEvent
    public static void prospectBlock(PlayerInteractEvent.RightClickBlock event) {
        if (prospect(event.getEntity(), event.getItemStack())) event.setCanceled(true);
    }

    public static final int SCAN = 7;

    private static boolean prospect(Player p, ItemStack tool) {
        if (p.level().isClientSide || !p.isShiftKeyDown() || Gear.of(tool) != Gear.TOOL || !ChipType.has(tool, ChipType.IRON)) return false;
        if (!(p instanceof ServerPlayer sp)) return false;
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        if (now - data.getLong("ctcProspect") < 30) return true;   // soon again, so a scan at the next spot always answers
        data.putLong("ctcProspect", now);
        java.util.List<BlockPos> found = new java.util.ArrayList<>();
        BlockPos c = p.blockPosition();
        final int SCAN = Combos.scanRadius(p, tool, Chips22.SCAN);   // 2.7 Iron + Kinetic: further with momentum
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-SCAN, -SCAN, -SCAN), c.offset(SCAN, SCAN, SCAN))) {
            if (q.distSqr(c) > (SCAN + 0.5) * (SCAN + 0.5)) continue;
            if (p.level().getBlockState(q).is(Tags.Blocks.ORES) && found.size() < 1024) found.add(q.immutable());
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new ChipPanel.OreScan(found));
        p.displayClientMessage(found.isEmpty() ? Component.literal("No ores within " + SCAN + " blocks.").withStyle(s -> s.withColor(0xAAAAAA))
                : Component.literal(found.size() + " ores within " + SCAN + " blocks (outlined for 10 s)").withStyle(s -> s.withColor(0xF5C542)), true);
        p.level().playSound(null, c, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1f, 1.2f);
        return true;
    }

    /** Steel pickaxe / shovel / axe: 1x2; Tungsten pickaxe: 3 deep through natural stone. Off: sneak or inventory toggle. */
    private static boolean digging;

    @SubscribeEvent
    public static void dig(BlockEvent.BreakEvent event) {
        if (digging || !(event.getPlayer() instanceof ServerPlayer p) || p.isShiftKeyDown() || p.isCreative()) return;
        ItemStack tool = p.getMainHandItem();
        String t = id(tool);
        if (GatherEvents.off(tool) || GatherEvents.busy() || Boolean.TRUE.equals(tool.get(CtcCore.WIDE_OFF.get()))) return;
        // 2.6: a working Quarry Chip already digs the area, Steel/Tungsten wide digging steps aside (switch Quarry off in the Chip panel to get it back)
        if (VoidsteelGear.active(tool, ChipType.QUARRY) && !p.isShiftKeyDown()) return;
        BlockPos pos = event.getPos();
        java.util.List<BlockPos> extra = new java.util.ArrayList<>();
        if (t.equals("ctccore:steel_pickaxe") || t.equals("ctccore:steel_shovel")) {
            extra.add(p.getXRot() > 60 ? pos.below() : p.getXRot() < -60 ? pos.above() : pos.below());
        } else if (t.equals("ctccore:steel_axe") && event.getState().is(BlockTags.LOGS)) {
            extra.add(pos.above());
        } else if (t.equals("ctccore:tungsten_pickaxe") && natural(event.getState())) {
            Direction d = Direction.orderedByNearest(p)[0];
            extra.add(pos.relative(d));
            extra.add(pos.relative(d, 2));
        }
        if (extra.isEmpty()) return;
        digging = true;
        try {
            for (BlockPos q : extra) {
                BlockState s = p.level().getBlockState(q);
                if (s.isAir() || !tool.isCorrectToolForDrops(s) || s.getDestroySpeed(p.level(), q) < 0) continue;
                if (t.equals("ctccore:tungsten_pickaxe") && !natural(s)) continue;
                // 2.6.1: the second block of the Steel pickaxe / shovel is only natural ground, never a machine, shaft or building block
                if ((t.equals("ctccore:steel_pickaxe") || t.equals("ctccore:steel_shovel"))
                        && (p.level().getBlockEntity(q) != null || !(natural(s) || s.is(Tags.Blocks.ORES) || s.is(BlockTags.SAND) || s.is(BlockTags.SNOW)))) continue;
                if (sturdy(tool) && broken(tool)) break;
                p.gameMode.destroyBlock(q);
            }
        } finally {
            digging = false;
        }
    }

    private static boolean natural(BlockState s) {
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER) || s.is(Tags.Blocks.STONES)
                || s.is(Tags.Blocks.NETHERRACKS) || s.is(Tags.Blocks.END_STONES) || s.is(BlockTags.DIRT) || s.is(Tags.Blocks.GRAVELS)
                || s.is(BlockTags.TERRACOTTA) || s.is(Tags.Blocks.SANDSTONE_BLOCKS) || s.is(BlockTags.SAND) || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE))
            return true;
        // Phase 3 fix: the other natural ground (calcite, dripstone, basalt, Create's stones, the planets' stone...)
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        if (NATURAL.contains(id.toString())) return true;
        String path = id.getPath();
        boolean worked = path.contains("brick") || path.contains("polished") || path.contains("cut_") || path.contains("smooth_stone") || path.contains("chiseled")
                || path.contains("pillar") || path.contains("tile") || path.endsWith("_slab") || path.endsWith("_stairs") || path.endsWith("_wall") || path.contains("ore");
        if (worked) return false;
        if (id.getNamespace().equals("create")) return NATURAL_CREATE.contains(path);
        return id.getNamespace().equals("northstar") && (path.contains("stone") || path.contains("rock") || path.contains("regolith") || path.contains("soil")
                || path.contains("sand") || path.contains("basalt") || path.contains("slate") || path.contains("ice") || path.contains("frost"));
    }

    private static final java.util.Set<String> NATURAL = java.util.Set.of("minecraft:calcite", "minecraft:dripstone_block", "minecraft:pointed_dripstone",
            "minecraft:mud", "minecraft:packed_mud", "minecraft:moss_block", "minecraft:magma_block", "minecraft:soul_sand", "minecraft:soul_soil",
            "minecraft:clay", "minecraft:basalt", "minecraft:smooth_basalt", "minecraft:blackstone", "minecraft:tuff", "minecraft:deepslate",
            "minecraft:cobbled_deepslate", "minecraft:cobblestone", "minecraft:mossy_cobblestone", "minecraft:snow_block", "minecraft:powder_snow",
            "minecraft:sculk");
    private static final java.util.Set<String> NATURAL_CREATE = java.util.Set.of("asurine", "crimsite", "ochrum", "veridium", "limestone", "scoria",
            "scorchia");

    public static boolean digToggle(ItemStack tool) {
        String t = id(tool);
        return t.equals("ctccore:steel_pickaxe") || t.equals("ctccore:steel_shovel") || t.equals("ctccore:steel_axe") || t.equals("ctccore:tungsten_pickaxe");
    }

    @SubscribeEvent
    public static void speed(PlayerEvent.BreakSpeed event) {
        ItemStack tool = event.getEntity().getMainHandItem();
        if (sturdy(tool) && broken(tool)) event.setNewSpeed(0.5f);
    }

    // ================================================================== Steel: never breaks, repaired with ingots

    /** Gear that stops at 1 durability instead of breaking: Steel, Titanium, Tungsten, and 2.7 tools with Mastery 3+. */
    public static boolean sturdy(ItemStack s) {
        return s.is(STURDY) || Mastery.failSafe(s);
    }

    public static boolean broken(ItemStack s) {
        return s.isDamageableItem() && s.getDamageValue() >= s.getMaxDamage() - 1;
    }

    static boolean fullSteel(Player p) {
        for (EquipmentSlot slot : Chips.ARMOR) if (!p.getItemBySlot(slot).is(STEEL) || broken(p.getItemBySlot(slot))) return false;
        return true;
    }

    /** Click the ingot onto worn-out Steel / Titanium / Tungsten gear in the inventory: +25 % durability per ingot. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void repair(ItemStackedOnOtherEvent event) {
        ItemStack gear = event.getStackedOnItem(), ingot = event.getCarriedItem();
        if (!sturdy(gear) || !gear.isDamaged() || !gear.getItem().isValidRepairItem(gear, ingot)) return;
        gear.setDamageValue(Math.max(0, gear.getDamageValue() - gear.getMaxDamage() / 4));
        ingot.shrink(1);
        event.getPlayer().playSound(SoundEvents.ANVIL_USE, 0.5f, 1.4f);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        if (sturdy(s) && broken(s)) {   // worn out steel gives nothing until repaired
            event.clearModifiers();
            return;
        }
        String t = id(s);
        if (t.startsWith("ctccore:voidsteel_") && (s.is(ItemTags.PICKAXES) || s.is(ItemTags.AXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.HOES)))
            event.addModifier(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(CtcCore.id("voidsteel_reach"), 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
        if (t.equals("ctc:martian_glaive"))
            event.addModifier(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(CtcCore.id("glaive_reach"), 1.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }

    /** The Netherite Upgrade Template comes only from the Wither now (2 of them). */
    @SubscribeEvent
    public static void witherDrops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss w)) return;
        event.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(w.level(), w.getX(), w.getY(), w.getZ(),
                new ItemStack(net.minecraft.world.item.Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 2)));
    }

    // ================================================================== food variety

    /** Eating the same food again and again gets slower (from the 3rd time, up to 30 s); other food resets it slowly. */
    @SubscribeEvent
    public static void eat(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof Player p) || !event.getItem().has(DataComponents.FOOD)) return;
        int same = boredom(p, id(event.getItem()));
        if (same < 3) return;
        int dur = (int) Math.min(600, event.getDuration() * Math.pow(1.8, same - 2));
        event.setDuration(dur);
        if (!p.level().isClientSide) p.displayClientMessage(net.minecraft.network.chat.Component.literal("You're getting tired of this food...").withStyle(s -> s.withColor(0xD9A066)), true);
    }

    @SubscribeEvent
    public static void ate(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof Player p) || !event.getItem().has(DataComponents.FOOD) || p.level().isClientSide) return;
        CompoundTag f = p.getPersistentData().getCompound("ctcFood");
        String id = id(event.getItem());
        long now = p.level().getGameTime();
        for (String k : new java.util.ArrayList<>(f.getAllKeys())) {
            if (k.equals(id) || k.startsWith("@")) continue;
            int v = f.getInt(k) - 1;   // eating something else lets the others recover
            if (v <= 0) { f.remove(k); f.remove("@" + k); } else f.putInt(k, v);
        }
        f.putInt(id, boredom(p, id) + 1);
        f.putLong("@" + id, now);
        p.getPersistentData().put("ctcFood", f);
    }

    /** How many times in a row this food was eaten lately (one less for every 5 minutes since). */
    static int boredom(Player p, String id) {
        CompoundTag f = p.getPersistentData().getCompound("ctcFood");
        int v = f.getInt(id);
        long since = p.level().getGameTime() - f.getLong("@" + id);
        return Math.max(0, v - (int) (since / 6000));
    }
}
