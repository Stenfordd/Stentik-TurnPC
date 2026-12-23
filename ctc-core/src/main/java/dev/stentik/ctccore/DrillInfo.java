package dev.stentik.ctccore;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 3.2: what the panel of a running drill defence shows (client/DrillHud): the wave, the drill's health, enemies left, the
 * champion's health (0..1, below 0 = not there) and one line that says what to do now. Sent twice a second to players nearby.
 */
public record DrillInfo(int state, BlockPos drill, int wave, int waves, int integrity, int next, int enemies, float champion, boolean attacked, String line,
        int color) implements CustomPacketPayload {
    public static final int FIGHT = 0, WON = 1, LOST = 2;
    public static final Type<DrillInfo> TYPE = new Type<>(CtcCore.id("drill_info"));
    public static final StreamCodec<ByteBuf, DrillInfo> CODEC = new StreamCodec<>() {
        @Override
        public DrillInfo decode(ByteBuf b) {
            return new DrillInfo(b.readByte(), BlockPos.of(b.readLong()), b.readByte(), b.readByte(), b.readByte(), b.readShort(), b.readShort(), b.readFloat(),
                    b.readBoolean(), ByteBufCodecs.STRING_UTF8.decode(b), b.readInt());
        }

        @Override
        public void encode(ByteBuf b, DrillInfo i) {
            b.writeByte(i.state).writeLong(i.drill.asLong()).writeByte(i.wave).writeByte(i.waves).writeByte(i.integrity).writeShort(i.next).writeShort(i.enemies)
                    .writeFloat(i.champion).writeBoolean(i.attacked);
            ByteBufCodecs.STRING_UTF8.encode(b, i.line);
            b.writeInt(i.color);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DrillInfo i, IPayloadContext ctx) {
        ctx.enqueueWork(() -> dev.stentik.ctccore.client.DrillHud.update(i));
    }
}
