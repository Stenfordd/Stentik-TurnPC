package dev.stentik.ctccore.sky;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Fx;
import dev.stentik.ctccore.Omen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** 3.3: the gadgets of the five upper arenas. Right-click, then a cooldown. They only ever touch hostile mobs. */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public class HighGadget extends Item {
    final String key;
    private final int seconds;

    HighGadget(String key, int seconds) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.key = key;
        this.seconds = seconds;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (!(p instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        return activate(sp) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    /** From the hand or from a Curios slot. */
    boolean activate(ServerPlayer sp) {
        ServerLevel l = sp.serverLevel();
        if (sp.getCooldowns().isOnCooldown(this)) {
            sp.displayClientMessage(Component.translatable("ctccore.sky.gadget.wait", Component.translatable(getDescriptionId()),
                    Math.max(1, Math.round(sp.getCooldowns().getCooldownPercent(this, 0) * seconds))).withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        return !busy(sp) && fire(sp);
    }

    /** One after the other: while a gadget works, no other one starts. */
    static boolean busy(ServerPlayer p) {
        var d = p.getPersistentData();
        long left = d.getLong("ctcGadgetUntil") - p.level().getGameTime();
        if (left <= 0 || left > 200) return false;
        p.displayClientMessage(Component.translatable("ctccore.sky.gadget.busy", Component.translatable("item.ctccore." + d.getString("ctcGadgetOn")),
                Math.max(1, Math.round(left / 20f))).withStyle(ChatFormatting.GRAY), true);
        return true;
    }

    static void lock(ServerPlayer p, String key, int ticks) {
        p.getPersistentData().putString("ctcGadgetOn", key);
        p.getPersistentData().putLong("ctcGadgetUntil", p.level().getGameTime() + ticks);
    }

    /** How long a gadget works, in ticks. */
    private static int works(String key) {
        return switch (key) {
            case "star_astrolabe" -> 40;
            case "tide_conch" -> 100;
            case "eclipse_locket" -> 120;
            case "storm_capacitor" -> 60;
            default -> 20;
        };
    }

    /** What it does, without asking whether it may. */
    boolean fire(ServerPlayer sp) {
        ServerLevel l = sp.serverLevel();
        boolean done = switch (key) {
            case "star_astrolabe" -> stars(l, sp);
            case "tide_conch" -> tide(l, sp);
            case "eclipse_locket" -> eclipse(l, sp);
            case "storm_capacitor" -> storm(l, sp);
            default -> back(l, sp);
        };
        if (!done) return false;
        lock(sp, key, works(key));
        sp.getCooldowns().addCooldown(this, seconds * 20);
        dev.stentik.ctccore.PlayerMoves.play(sp, switch (key) {
            case "storm_capacitor" -> dev.stentik.ctccore.PlayerMoves.Move.POINT;
            case "tide_conch" -> dev.stentik.ctccore.PlayerMoves.Move.BURST;
            case "eclipse_locket" -> dev.stentik.ctccore.PlayerMoves.Move.SPIN;
            default -> dev.stentik.ctccore.PlayerMoves.Move.CAST;
        });
        return true;
    }

    // ---------- worn in the two Gadget slots of Curios, used with G (Mastery.ability) ----------

    /** Uses the first worn gadget that is ready; when all of them charge, says how long the first one takes. False = none worn. */
    public static boolean useWorn(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return false;
        var all = dev.stentik.ctccore.CreativeWorld.curios(p);
        var h = all == null ? null : all.get("gadget/getStacks");
        HighGadget first = null;
        for (int i = 0; h != null && i < h.getSlots(); i++) {
            if (!(h.getStackInSlot(i).getItem() instanceof HighGadget g)) continue;
            if (!p.getCooldowns().isOnCooldown(g)) {
                g.activate(p);
                return true;
            }
            if (first == null) first = g;
        }
        return first != null && (first.activate(p) || true);
    }

    static ItemStack worn(ServerPlayer p, int slot) {
        var all = dev.stentik.ctccore.CreativeWorld.curios(p);
        var h = all == null ? null : all.get("gadget/getStacks");
        return h == null || slot < 0 || slot >= h.getSlots() ? ItemStack.EMPTY : h.getStackInSlot(slot);
    }

    static List<LivingEntity> foes(ServerLevel l, Vec3 at, double r) {
        return l.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r), e -> e instanceof Enemy && e.isAlive() && e.position().distanceTo(at) <= r);
    }

    /** Five stars fall where you look, one after the other. */
    private static boolean stars(ServerLevel l, ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        starsAt(l, p, l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(32)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation());
        return true;
    }

    static void starsAt(ServerLevel l, ServerPlayer p, Vec3 at) {
        l.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 2f, 0.7f);
        Fx.at(l, Fx.Shape.IMPLODE, at.add(0, 0.1, 0), 5, 0xFF7FB2FF, 20);
        for (int i = 0; i < 5; i++) {
            double a = i * Math.PI * 0.8;
            Vec3 s = i == 4 ? at : at.add(Math.cos(a) * 2.2, 0, Math.sin(a) * 2.2);
            Omen.later(l, p, 12 + i * 5, () -> {
                Fx.shot(l, Fx.Shape.BEAM, s.add(2, 18, 1), s, 0.8f, 0xFF9FC8FF, 10);
                Fx.at(l, Fx.Shape.RING, s, 3, 0xFF7FB2FF, 12);
                l.sendParticles(ParticleTypes.END_ROD, s.x, s.y + 0.5, s.z, 26, 0.5, 0.4, 0.5, 0.12);
                l.playSound(null, s.x, s.y, s.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 1f, 0.8f);
                for (LivingEntity e : foes(l, s, 3)) {
                    e.invulnerableTime = 0;
                    e.hurt(l.damageSources().playerAttack(p), 12);
                }
            });
        }
    }

    /** A ring of water: heals and puts out you and your friends, throws hostile mobs back. */
    private static boolean tide(ServerLevel l, ServerPlayer p) {
        Vec3 at = p.position();
        l.playSound(null, p.blockPosition(), SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.5f, 1.2f);
        Fx.at(l, Fx.Shape.RING, at, 9, 0xFF3FD8C8, 20);
        l.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.4, at.z, 160, 3, 0.4, 3, 0.2);
        for (ServerPlayer q : l.players()) if (q.position().distanceTo(at) < 9) {
            q.heal(8);
            q.clearFire();
            q.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        }
        for (LivingEntity e : foes(l, at, 9)) {
            Vec3 d = e.position().subtract(at).multiply(1, 0, 1).normalize();
            e.hurt(l.damageSources().playerAttack(p), 4);
            e.push(d.x * 1.3, 0.5, d.z * 1.3);
        }
        return true;
    }

    /** Six seconds in the shadow: the next blow that would hit you misses, and you cannot be targeted. */
    private static boolean eclipse(ServerLevel l, ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 120, 1));
        p.getPersistentData().putLong("ctcEclipse", l.getGameTime() + 120);
        for (LivingEntity e : foes(l, p.position(), 24)) if (e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p) m.setTarget(null);
        Fx.at(l, Fx.Shape.SPHERE, p.position().add(0, 1, 0), 3, 0xFFB080FF, 16);
        l.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.5f, 0.7f);
        return true;
    }

    /** Lightning that jumps between up to six hostile mobs. */
    private static boolean storm(ServerLevel l, ServerPlayer p) {
        Vec3 from = p.getEyePosition().subtract(0, 0.4, 0);
        java.util.Set<LivingEntity> hit = new java.util.HashSet<>();
        for (int i = 0; i < 6; i++) {
            LivingEntity best = null;
            for (LivingEntity e : foes(l, from, i == 0 ? 14 : 8)) if (!hit.contains(e) && (best == null || e.position().distanceToSqr(from) < best.position().distanceToSqr(from))) best = e;
            if (best == null) break;
            hit.add(best);
            Vec3 to = best.position().add(0, best.getBbHeight() * 0.6, 0);
            Fx.shot(l, Fx.Shape.BOLT, from, to, 0.5f, 0xFF8FE8FF, 12);
            best.invulnerableTime = 0;
            best.hurt(l.damageSources().playerAttack(p), 18 - i * 2);
            best.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            from = to;
        }
        if (hit.isEmpty()) {
            p.displayClientMessage(Component.translatable("ctccore.sky.gadget.no_target").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        l.playSound(null, p.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 1f, 1.5f);
        return true;
    }

    // ---------- the Chrono Key: where you were and how you were five seconds ago ----------

    private record Past(ResourceKey<Level> dim, Vec3 at, float yaw, float pitch, float health) {}

    private static final Map<UUID, Deque<Past>> PAST = new HashMap<>();

    @SubscribeEvent
    public static void remember(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        if (!p.getInventory().contains(new ItemStack(SkyItems.CHRONO_KEY.get())) && !worn(p, 0).is(SkyItems.CHRONO_KEY.get()) && !worn(p, 1).is(SkyItems.CHRONO_KEY.get())) {
            PAST.remove(p.getUUID());
            return;
        }
        Deque<Past> d = PAST.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        if (!p.isAlive()) d.clear();
        else d.addLast(new Past(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth()));
        while (d.size() > 11) d.removeFirst();
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        PAST.remove(event.getEntity().getUUID());
    }

    private static boolean back(ServerLevel l, ServerPlayer p) {
        Deque<Past> d = PAST.get(p.getUUID());
        Past then = d == null ? null : d.peekFirst();
        if (then == null || then.dim != l.dimension() || then.at.distanceTo(p.position()) > 128) {
            p.displayClientMessage(Component.translatable("ctccore.sky.gadget.no_past").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        Fx.at(l, Fx.Shape.IMPLODE, p.position().add(0, 0.2, 0), 4, 0xFFC58CFF, 14);
        l.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1, p.getZ(), 60, 0.4, 0.8, 0.4, 0.1);
        p.stopRiding();
        p.teleportTo(l, then.at.x, then.at.y, then.at.z, then.yaw, then.pitch);
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        if (then.health > p.getHealth()) p.setHealth(Math.min(p.getMaxHealth(), then.health));
        p.clearFire();
        Fx.at(l, Fx.Shape.RING, then.at, 5, 0xFFC58CFF, 18);
        l.playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.5f, 1.6f);
        d.clear();
        return true;
    }

    /** Eclipse Locket: the next blow passes through. */
    @SubscribeEvent
    public static void missed(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().getEntity() == null) return;
        long until = p.getPersistentData().getLong("ctcEclipse");
        if (until < p.level().getGameTime()) return;
        event.setCanceled(true);
        p.getPersistentData().remove("ctcEclipse");
        Fx.at(p.serverLevel(), Fx.Shape.SHIELD, p.position().add(0, 1, 0), 1.6f, 0xFFB080FF, 12);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 1.8f);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ctccore." + key + ".desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("ctccore.sky.gadget.cooldown", seconds).withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("ctccore.sky.gadget.duo", Component.keybind("key.ctccore.mastery_ability")).withStyle(ChatFormatting.LIGHT_PURPLE));
        if (flag.hasShiftDown()) lines.add(Component.translatable("ctccore.sky.gadget.leads").withStyle(ChatFormatting.WHITE));
        if (flag.hasShiftDown()) for (GadgetDuo d : GadgetDuo.values()) if (d.a.equals(key))
            lines.add(Component.literal("  + ").append(Component.translatable("item.ctccore." + d.b)).append(": ")
                    .append(Component.translatable("ctccore.sky.duo." + d.name().toLowerCase(java.util.Locale.ROOT))).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("ctccore.sky.gadget.curios", Component.keybind("key.ctccore.mastery_ability")).withStyle(ChatFormatting.DARK_GRAY));
    }
}
