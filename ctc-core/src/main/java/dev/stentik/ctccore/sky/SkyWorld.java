package dev.stentik.ctccore.sky;

import com.mojang.serialization.MapCodec;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 3.0 Sky dimension: registration, the way back down, and (for now) an op command to get there. */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class SkyWorld {
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, CtcCore.id("sky"));
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, CtcCore.MODID);
    static {
        GENERATORS.register("sky", () -> SkyChunkGenerator.CODEC);
    }

    /** Arrival: on the hub's grass (hub placed at Y 112, its floor is 10 up). */
    public static final double ARRIVE_Y = 123;

    private SkyWorld() {}

    public static void init(IEventBus modBus) {
        GENERATORS.register(modBus);
    }

    public static boolean isIn(Entity e) {
        return e != null && e.level().dimension() == DIM;
    }

    public static boolean send(ServerPlayer p) {
        ServerLevel sky = p.server.getLevel(DIM);
        if (sky == null) return false;
        SkySites.ensure(sky, "hub");
        p.stopRiding();
        p.teleportTo(sky, 0.5, ARRIVE_Y, 0.5, p.getYRot(), 0);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, true));
        return true;
    }

    /** Fall off the sky: back to the Overworld above the same spot, gliding down. */
    @SubscribeEvent
    public static void fall(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !isIn(p) || p.getY() > -60) return;
        ServerLevel ow = p.server.overworld();
        p.stopRiding();
        p.fallDistance = 0;
        p.teleportTo(ow, p.getX(), ow.getMaxBuildHeight() - 4, p.getZ(), p.getYRot(), p.getXRot());
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 60, 0, false, false, true));
        p.displayClientMessage(Component.literal("You fall out of the sky...").withStyle(s -> s.withColor(0xC8E0F4)), true);
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ctcsky").requires(c -> c.hasPermission(2))
                .executes(c -> send(c.getSource().getPlayerOrException()) ? 1 : 0)
                .then(Commands.literal("sites").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (SkySites.Site s : SkySites.near(p.getBlockX(), p.getBlockZ(), 3000))
                        p.sendSystemMessage(Component.literal(s.key() + " " + s.template() + " @ " + s.x() + " " + s.y() + " " + s.z()));
                    return 1;
                })));
    }
}
