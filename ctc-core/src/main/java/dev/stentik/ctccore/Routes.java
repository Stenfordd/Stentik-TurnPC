package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3f;

/**
 * 2.8 progress unlocked by the drills, server-wide:
 * - The End portal is built as always, but stays unstable (red crackling sparks) and lets nobody through until someone
 *   right-clicks a frame with an Astral Keystone (3.2: made of something from every drill but the End's, the End is the
 *   finale). Then it glows a calm blue-green.
 * - Rockets to Mars need the route charted with Navigation Data: Mars (Moon drill), to Venus and Mercury with
 *   Navigation Data: Venus & Mercury (Mars drill). Right-click the data to chart the route for everyone.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Routes extends SavedData {
    public boolean endStable, mars, inner;
    public final List<BlockPos> portals = new ArrayList<>();

    private static final Factory<Routes> FACTORY = new Factory<>(Routes::new, Routes::load, null);

    public static Routes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "ctccore_routes");
    }

    private static Routes load(CompoundTag tag, HolderLookup.Provider lookup) {
        Routes r = new Routes();
        r.endStable = tag.getBoolean("endStable");
        r.mars = tag.getBoolean("mars");
        r.inner = tag.getBoolean("inner");
        for (Tag t : tag.getList("portals", Tag.TAG_LONG)) r.portals.add(BlockPos.of(((LongTag) t).getAsLong()));
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putBoolean("endStable", endStable);
        tag.putBoolean("mars", mars);
        tag.putBoolean("inner", inner);
        ListTag l = new ListTag();
        for (BlockPos p : portals) l.add(LongTag.valueOf(p.asLong()));
        tag.put("portals", l);
        return tag;
    }

    private void remember(BlockPos pos) {
        for (BlockPos p : portals) if (p.closerThan(pos, 8)) return;
        portals.add(pos.immutable());
        if (portals.size() > 8) portals.remove(0);
        setDirty();
    }

    // ---------- the End portal ----------

    public static final String UNSTABLE = "The portal is unstable. Only an Astral Keystone can calm it: it takes something from the drills of the Wilds, the Moon, Mars, Venus and Mercury.";

    @SubscribeEvent
    public static void travel(EntityTravelToDimensionEvent event) {
        if (event.getDimension() != Level.END || event.getEntity().level().dimension() != Level.OVERWORLD) return;
        MinecraftServer server = event.getEntity().getServer();
        if (server == null) return;
        Routes r = get(server);
        if (r.endStable) return;
        event.setCanceled(true);
        r.remember(event.getEntity().blockPosition());
        if (event.getEntity() instanceof ServerPlayer p) {
            long now = p.level().getGameTime();
            if (now - p.getPersistentData().getLong("ctcPortalMsg") > 60) {
                p.getPersistentData().putLong("ctcPortalMsg", now);
                p.displayClientMessage(Component.literal(UNSTABLE).withStyle(ChatFormatting.RED), true);
                p.level().playSound(null, p.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
            }
        }
    }

    /** Filling a frame with an Eye of Ender: remember where the portal is (for its sparks). */
    @SubscribeEvent
    public static void eye(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !event.getItemStack().is(Items.ENDER_EYE)) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(Blocks.END_PORTAL_FRAME) || event.getLevel().getServer() == null) return;
        get(event.getLevel().getServer()).remember(event.getPos());
    }

    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.15f, 0.1f), 1.2f);
    private static final DustParticleOptions CALM = new DustParticleOptions(new Vector3f(0.2f, 1f, 0.85f), 1.0f);

    @SubscribeEvent
    public static void sparks(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 8 != 0) return;
        ServerLevel level = event.getServer().overworld();
        Routes r = get(event.getServer());
        for (BlockPos p : r.portals) {
            if (level.getNearestPlayer(p.getX(), p.getY(), p.getZ(), 48, false) == null || !level.isLoaded(p)) continue;
            var rnd = level.random;
            double x = p.getX() + 0.5 + rnd.nextGaussian() * 1.6, y = p.getY() + 0.6 + rnd.nextDouble() * 0.8, z = p.getZ() + 0.5 + rnd.nextGaussian() * 1.6;
            if (r.endStable) {
                level.sendParticles(CALM, x, y, z, 3, 0.4, 0.2, 0.4, 0);
                if (rnd.nextInt(4) == 0) level.sendParticles(ParticleTypes.END_ROD, x, y + 0.5, z, 1, 0.1, 0.3, 0.1, 0.01);
            } else {
                level.sendParticles(RED, x, y, z, 4, 0.5, 0.2, 0.5, 0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 2, 0.3, 0.2, 0.3, 0.05);
                if (rnd.nextInt(6) == 0) level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.15f, 1.8f);
            }
        }
    }

    // ---------- rockets ----------

    /** Whether a rocket may fly to that dimension (called from the Northstar rocket station). */
    public static boolean allowed(MinecraftServer server, ResourceLocation dim) {
        if (server == null || dim == null) return true;
        String d = dim.getPath();
        Routes r = get(server);
        if (d.contains("mars")) return r.mars;
        if (d.contains("venus") || d.contains("mercury")) return r.inner;
        return true;
    }

    public static String missing(ResourceLocation dim) {
        return dim.getPath().contains("mars") ? "No route to Mars yet: chart it with Navigation Data: Mars (from a drill on the Moon)."
                : "No route there yet: chart it with Navigation Data: Venus & Mercury (from a drill on Mars).";
    }

    // ---------- items ----------

    /** Right-click: charts the route for the whole server. */
    public static class RouteData extends Item {
        final boolean innerRoute;
        final String text;

        public RouteData(Properties p, boolean innerRoute, String text) {
            super(p);
            this.innerRoute = innerRoute;
            this.text = text;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide || level.getServer() == null) return InteractionResultHolder.success(stack);
            Routes r = get(level.getServer());
            if (innerRoute ? r.inner : r.mars) {
                player.displayClientMessage(Component.literal("That route is already charted.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResultHolder.fail(stack);
            }
            if (innerRoute) r.inner = true;
            else r.mars = true;
            r.setDirty();
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(player.getName().getString()
                    + (innerRoute ? " charted the routes to Venus and Mercury!" : " charted the route to Mars!")).withStyle(ChatFormatting.AQUA), false);
            level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1f, 1.2f);
            return InteractionResultHolder.consume(stack);
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Right-click to chart the route for everyone").withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    /** Right-click an End portal frame: the portal is stable for the whole server. */
    public static class Keystone extends net.minecraft.world.item.BlockItem {
        public Keystone(net.minecraft.world.level.block.Block block, Properties p) {
            super(block, p);
        }

        @Override
        public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            if (!level.getBlockState(ctx.getClickedPos()).is(Blocks.END_PORTAL_FRAME)) return super.useOn(ctx);   // anywhere else it is a block to build with
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (level.getServer() == null) return InteractionResult.PASS;
            Routes r = get(level.getServer());
            if (r.endStable) {
                if (ctx.getPlayer() != null) ctx.getPlayer().displayClientMessage(Component.literal("The portal is already stable.").withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.FAIL;
            }
            r.endStable = true;
            r.remember(ctx.getClickedPos());
            r.setDirty();
            if (ctx.getPlayer() != null && !ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            level.playSound(null, ctx.getClickedPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2f, 0.7f);
            level.playSound(null, ctx.getClickedPos(), SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1f, 1.2f);
            level.getServer().getPlayerList().broadcastSystemMessage(Component.literal("The Astral Keystone sings and the End portal grows calm. The way to the End is open.").withStyle(ChatFormatting.DARK_AQUA), false);
            if (level instanceof ServerLevel sl)
                for (ServerPlayer p : sl.players()) if (p.blockPosition().closerThan(ctx.getClickedPos(), 32)) Seismic.advancement(p, "portal_stabilized");
            return InteractionResult.CONSUME;
        }

        @Override
        public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
            lines.add(Component.literal("Something from every Seismic Drill, from the Wilds to Mercury.").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Right-click an End portal frame to stabilize the portal for everyone").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
