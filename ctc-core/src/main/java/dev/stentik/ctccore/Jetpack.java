package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Jetpack Chip (chestplate): hold jump in the air to fly up on the energy in your armor (any charged piece).
 * Players move on their own client, so the client pushes the player up and tells the server every few ticks, which
 * takes the energy, resets the fall and shows the exhaust. Higher levels climb faster.
 */
public final class Jetpack {
    private Jetpack() {
    }

    public static boolean ready(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return ChipType.has(chest, ChipType.JETPACK) && Energy.pool(p) > 0;
    }

    public record Thrust(int ticks) implements CustomPacketPayload {
        public static final Type<Thrust> TYPE = new Type<>(CtcCore.id("jetpack"));
        public static final StreamCodec<ByteBuf, Thrust> CODEC = StreamCodec.composite(
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Thrust::ticks, Thrust::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(Thrust t, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer p) || !ready(p)) return;
            int ticks = Math.max(1, Math.min(10, t.ticks()));
            Energy.usePool(p, EquipmentSlot.CHEST, Energy.JET_TICK * ticks);
            p.fallDistance = 0;
            // Phase 3 fix: two nozzles with a proper flame, smoke and a faint trail
            Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize(), back = look.scale(-0.32), side = new Vec3(-look.z, 0, look.x).scale(0.18);
            for (int s = -1; s <= 1; s += 2) {
                double x = p.getX() + back.x + side.x * s, z = p.getZ() + back.z + side.z * s;
                p.serverLevel().sendParticles(ParticleTypes.FLAME, x, p.getY() + 0.75, z, 4, 0.04, 0.12, 0.04, 0.02);
                p.serverLevel().sendParticles(ParticleTypes.SMALL_FLAME, x, p.getY() + 0.55, z, 3, 0.03, 0.1, 0.03, 0.03);
                p.serverLevel().sendParticles(ParticleTypes.SMOKE, x, p.getY() + 0.4, z, 3, 0.06, 0.08, 0.06, 0.02);
            }
            if (p.tickCount % 3 == 0)
                p.serverLevel().sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX() + back.x, p.getY() + 0.3, p.getZ() + back.z, 1, 0.05, 0.02, 0.05, 0.005);
        });
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class Client {
        private static int pending;

        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            Player p = mc.player;
            if (p == null) return;
            boolean on = mc.screen == null && mc.options.keyJump.isDown() && !p.onGround() && !p.isInWater() && !p.isPassenger()
                    && !p.getAbilities().flying && !p.isFallFlying() && ready(p);
            if (on) {
                int lvl = Math.max(1, Chips.level(p.getItemBySlot(EquipmentSlot.CHEST), ChipType.JETPACK));
                Vec3 v = p.getDeltaMovement();
                double top = 0.3 + 0.05 * lvl;
                p.setDeltaMovement(v.x, Math.min(top, v.y + 0.1 + 0.015 * lvl), v.z);
                p.fallDistance = 0;
                pending++;
            }
            if (pending >= 5 || (!on && pending > 0)) {
                PacketDistributor.sendToServer(new Thrust(pending));
                pending = 0;
            }
        }
    }
}
