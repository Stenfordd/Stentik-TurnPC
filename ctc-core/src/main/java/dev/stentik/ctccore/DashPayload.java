package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Kinetic Chip in boots: jumping again in mid-air dashes forward (cooldown by level, two dashes at level 3). The client asks, the server checks and moves. */
public record DashPayload() implements CustomPacketPayload {
    public static final Type<DashPayload> TYPE = new Type<>(CtcCore.id("dash"));
    public static final DashPayload INSTANCE = new DashPayload();
    public static final StreamCodec<ByteBuf, DashPayload> CODEC = StreamCodec.unit(INSTANCE);
    /** 4 s, 3 s, 2 s (level 1, 2, 3+). */
    public static int cooldown(int lvl) {
        return lvl >= 3 ? 40 : lvl == 2 ? 60 : 80;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            int lvl = Chips.worn(player, net.minecraft.world.entity.EquipmentSlot.FEET, ChipType.KINETIC);
            if (lvl <= 0 || player.onGround() || player.isPassenger()) return;
            long now = player.level().getGameTime();
            var data = player.getPersistentData();
            long last = data.getLong("ctcDash");
            // level 3+: a second dash right after the first one (before landing)
            boolean second = lvl >= 3 && data.getInt("ctcDashN") == 1 && now - last >= 6 && now - last < 40;
            if (now - last < Combos.dashCooldown(player, cooldown(lvl)) && !second) return;
            data.putInt("ctcDashN", second ? 2 : 1);
            data.putLong("ctcDash", now);
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            if (flat.lengthSqr() < 1.0e-4) flat = new Vec3(0, 0, 1);
            Vec3 dir = flat.normalize();
            flat = dir.scale(Combos.dash(player));
            player.setDeltaMovement(flat.x, 0.42, flat.z);
            player.hurtMarked = true;
            player.fallDistance = 0;
            DashFx.start(player, dir, second);   // 3.6.1: ring, gusts, the combo's colour
        });
    }
}
