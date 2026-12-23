package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 3.2: the Astral Key, made of something from every drill but the End's, opens the End for the whole server. Throw it into
 * the portal (or right-click a frame): it rises out of the portal, five streams of ore colours wind up to it, lightning
 * strikes the frame, and the portal is calm. The way is open as soon as the show is over; the flag is saved at the start,
 * so a restart in the middle loses nothing.
 */
public final class EndRitual {
    static final int LENGTH = 130;
    private static final int[] ORES = { 0x66D84E, 0xD8E8FF, 0xE2603A, 0xCFE03C, 0xFFB030 };   // thorium, selenite, rubrium, sulfurite, solarite
    private static final List<EndRitual> RUNNING = new ArrayList<>();

    private final ServerLevel level;
    private final Vec3 centre;
    private final Display.ItemDisplay key;
    private int t;

    private EndRitual(ServerLevel level, Vec3 centre, ItemStack stack) {
        this.level = level;
        this.centre = centre;
        key = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        CompoundTag tag = new CompoundTag();   // three times as big as a dropped item, turning slowly
        tag.put("item", stack.copyWithCount(1).save(level.registryAccess()));
        tag.putInt("teleport_duration", 2);
        tag.putFloat("view_range", 3);
        CompoundTag light = new CompoundTag();
        light.putInt("block", 15);
        light.putInt("sky", 15);
        tag.put("brightness", light);
        CompoundTag shape = new CompoundTag();
        shape.put("translation", floats(0, 0, 0));
        shape.put("scale", floats(1.6f, 1.6f, 1.6f));
        shape.put("left_rotation", floats(0, 0, -0.3827f, 0.9239f));   // the key hangs straight down
        shape.put("right_rotation", floats(0, 0, 0, 1));
        tag.put("transformation", shape);
        key.load(tag);
        key.setPos(centre.x, centre.y + 0.4, centre.z);
        key.addTag("ctc_ritual");
    }

    private static ListTag floats(float... f) {
        ListTag l = new ListTag();
        for (float v : f) l.add(FloatTag.valueOf(v));
        return l;
    }

    /** A key left floating by a crash in the middle of the show. */
    static boolean leftover(Entity e) {
        return e instanceof Display && e.getTags().contains("ctc_ritual") && RUNNING.stream().noneMatch(x -> x.key == e);
    }

    static boolean running() {
        return !RUNNING.isEmpty();
    }

    /** The middle of the open portal near a block, or null. */
    static Vec3 portal(Level level, BlockPos near) {
        double x = 0, z = 0;
        int n = 0, y = 0;
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-5, -2, -5), near.offset(5, 2, 5))) if (level.getBlockState(p).is(Blocks.END_PORTAL)) {
            x += p.getX() + 0.5;
            z += p.getZ() + 0.5;
            y = p.getY();
            n++;
        }
        return n == 0 ? null : new Vec3(x / n, y + 0.8, z / n);
    }

    /** Starts the show and opens the End; false when there is no open portal here or it is already calm. */
    static boolean start(ServerLevel level, BlockPos near, ItemStack stack) {
        Routes r = Routes.get(level.getServer());
        Vec3 c = portal(level, near);
        if (r.endStable || c == null) return false;
        r.endStable = true;
        r.remember(BlockPos.containing(c));
        r.setDirty();
        EndRitual e = new EndRitual(level, c, stack);
        RUNNING.add(e);
        level.addFreshEntity(e.key);
        e.sound(SoundEvents.BEACON_ACTIVATE, 2f, 0.6f);
        e.sound(SoundEvents.END_PORTAL_FRAME_FILL, 2f, 0.6f);
        return true;
    }

    static void tick() {
        RUNNING.removeIf(EndRitual::step);
    }

    static void clear() {
        RUNNING.clear();
    }

    private boolean step() {
        t++;
        double up = 3.2 * Math.min(1, t / 70.0);
        Vec3 k = centre.add(0, 0.4 + up, 0);
        if (key.isAlive()) {
            key.setPos(k.x, k.y + 0.4, k.z);
            key.setYRot(key.getYRot() + 4 + t * 0.12f);
        }
        Vec3 mid = k.add(0, 0.35, 0);
        if (t < 100) {   // five streams of ore light wind up to the key, tighter and faster
            double close = 3.6 * (1 - t / 115.0);
            for (int i = 0; i < ORES.length; i++) for (int j = 0; j < 3; j++) {
                double f = j / 3.0, a = i * Math.PI * 2 / ORES.length + (t + f) * (0.06 + t * 0.0011);
                level.sendParticles(dust(ORES[i], 1.5f), centre.x + Math.cos(a) * close, centre.y - 0.2 + (up + 0.8) * ((t * 0.02 + f) % 1), centre.z + Math.sin(a) * close, 1, 0.03, 0.03, 0.03, 0);
            }
            level.sendParticles(ParticleTypes.PORTAL, centre.x, centre.y, centre.z, 10, 1.4, 0.3, 1.4, 0.6);
            if (t % 10 == 0) sound(SoundEvents.NOTE_BLOCK_CHIME.value(), 2f, 0.5f + t * 0.012f);
            if (t % 25 == 0) Fx.at(level, Fx.Shape.RING, centre, 5f, 0xFF000000 | ORES[t / 25 % 5], 24);
        }
        if (t == 60 || t == 76 || t == 90) strike(centre.add(t == 76 ? 2.5 : -2.5, 0, t == 90 ? 2.5 : -2.5));   // three bolts into the frame
        if (t == 100) {   // the big one through the key
            strike(centre);
            Fx.at(level, Fx.Shape.PILLAR, centre, 2.4f, 0xFF7FFFE8, 40);
            Fx.at(level, Fx.Shape.RING, centre, 14f, 0xFF7FFFE8, 40);
            Fx.at(level, Fx.Shape.SPHERE, mid, 3f, 0xFFD8B0FF, 24);
            for (int c : ORES) level.sendParticles(dust(c, 2f), mid.x, mid.y, mid.z, 40, 1.4, 1.4, 1.4, 0);
            level.sendParticles(ParticleTypes.END_ROD, mid.x, mid.y, mid.z, 90, 0.2, 0.2, 0.2, 0.35);
            level.sendParticles(ParticleTypes.FLASH, mid.x, mid.y, mid.z, 1, 0, 0, 0, 0);
            sound(SoundEvents.END_PORTAL_SPAWN, 3f, 1f);
            key.discard();
        }
        if (t < LENGTH) return false;
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("The Astral Key turned. The way to the End is open!").withStyle(ChatFormatting.AQUA), false);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(centre) < 48 * 48) {
            Momentum.burst(p, null, "THE END IS OPEN", 0x7FFFE8, 2);
            Seismic.advancement(p, "portal_stabilized");
        }
        key.discard();
        return true;
    }

    /** Lightning to look at: it burns nothing and hurts nobody. */
    private void strike(Vec3 at) {
        var bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private void sound(net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
        level.playSound(null, centre.x, centre.y, centre.z, s, SoundSource.BLOCKS, volume, pitch);
    }

    private static DustParticleOptions dust(int c, float size) {
        return new DustParticleOptions(new Vector3f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f), size);
    }

    /** The key itself. */
    public static class Key extends Item {
        public Key(Properties p) {
            super(p);
        }

        /** Thrown into the portal. */
        @Override
        public boolean onEntityItemUpdate(ItemStack stack, ItemEntity e) {
            if (!(e.level() instanceof ServerLevel l) || e.tickCount % 2 != 0) return false;
            BlockPos p = e.blockPosition();
            if (!l.getBlockState(p).is(Blocks.END_PORTAL) && !l.getBlockState(p.below()).is(Blocks.END_PORTAL)) return false;
            if (start(l, p, stack)) {
                stack.shrink(1);
                if (stack.isEmpty()) e.discard();
            }
            return false;
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            BlockPos p = ctx.getClickedPos();
            if (!level.getBlockState(p).is(Blocks.END_PORTAL_FRAME)) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
            Player who = ctx.getPlayer();
            if (start(sl, p, ctx.getItemInHand())) {
                if (who == null || !who.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
                return InteractionResult.CONSUME;
            }
            if (who != null) who.displayClientMessage(Component.literal(Routes.get(sl.getServer()).endStable ? "The End is already open." : "Put all 12 Eyes of Ender into the frame first.")
                    .withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.FAIL;
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Forged from the ores of every Seismic Drill, from the Wilds to Mercury.").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Throw it into the End portal to open the End for everyone").withStyle(ChatFormatting.DARK_AQUA));
        }

        @Override
        public boolean isFoil(ItemStack s) {
            return true;
        }
    }

    /** A small portal, the key thrown into it, the whole show. */
    static String selfTest(ServerLevel l, BlockPos at) {
        Routes r = Routes.get(l.getServer());
        boolean was = r.endStable;
        r.endStable = false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(at.offset(x, 0, z), Blocks.END_PORTAL.defaultBlockState(), 2);
        ItemEntity e = new ItemEntity(l, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, new ItemStack(Seismic.KEY.get()));
        e.tickCount = 2;
        Seismic.KEY.get().onEntityItemUpdate(e.getItem(), e);
        String bad = null;
        if (!r.endStable || !running() || !e.getItem().isEmpty()) bad = "the key does nothing";
        for (int i = 0; i < LENGTH + 5; i++) tick();
        if (running()) bad = "the show never ends";
        if (start(l, at, new ItemStack(Seismic.KEY.get()))) bad = "it starts twice";
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.removeBlock(at.offset(x, 0, z), false);
        r.endStable = was;
        r.setDirty();
        return bad;
    }
}
