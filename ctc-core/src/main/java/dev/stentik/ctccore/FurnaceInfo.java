package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.9: while a player has a Furnace, Smoker or Blast Furnace open, the server sends what the brass furnace screen shows:
 * Power Chip level, the Amplifiers in it, its FE and the furnace's Mastery. Only read from the block, nothing changes.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class FurnaceInfo {
    private static final Map<UUID, BlockPos> OPEN = new HashMap<>();

    private FurnaceInfo() {
    }

    public record Data(int power, List<String> amps, int energy, int level, int xp) implements CustomPacketPayload {
        public static final Type<Data> TYPE = new Type<>(CtcCore.id("furnace_info"));
        public static final StreamCodec<ByteBuf, Data> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Data::power, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8)), Data::amps,
                ByteBufCodecs.VAR_INT, Data::energy, ByteBufCodecs.VAR_INT, Data::level, ByteBufCodecs.VAR_INT, Data::xp, Data::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handle(Data d, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.SteamScreens.furnace(d));
    }

    /** Remember which furnace a player clicks; the menu that opens next is that one. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof ServerPlayer p)) return;
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof AbstractFurnaceBlockEntity) OPEN.put(p.getUUID(), event.getPos());
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        BlockPos pos = OPEN.get(p.getUUID());
        if (pos == null) return;
        if (!(p.containerMenu instanceof AbstractFurnaceMenu) || p.distanceToSqr(pos.getCenter()) > 100
                || !(p.level().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity be)) {
            if (!(p.containerMenu instanceof AbstractFurnaceMenu)) OPEN.remove(p.getUUID());
            return;
        }
        send(p, be);
    }

    /** 3.6: right with the screen, so a powered furnace never shows the normal one first. */
    @SubscribeEvent
    public static void open(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(event.getContainer() instanceof AbstractFurnaceMenu)) return;
        BlockPos pos = OPEN.get(p.getUUID());
        if (pos != null && p.distanceToSqr(pos.getCenter()) <= 100 && p.level().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity be) send(p, be);
    }

    private static void send(ServerPlayer p, AbstractFurnaceBlockEntity be) {
        List<String> amps = new ArrayList<>();
        for (var t : be.getPersistentData().getList("ctcPowerAmps", 8)) if (amps.size() < 8) amps.add(t.getAsString());
        PacketDistributor.sendToPlayer(p, new Data(PoweredFurnace.level(be), amps, ElectricHopper.energy(be),
                FurnaceMastery.level(be), FurnaceMastery.xp(be)));
    }
}
