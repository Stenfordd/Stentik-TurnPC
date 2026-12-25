package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Pictures only (branch metro-shots): the last fight. */
public final class LastPictures {
    static LastFight.Run r;

    /** The camera, relative to the middle of the floor. */
    public static void look(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        ServerLevel l = p.server.getLevel(net.minecraft.world.level.Level.END);
        LastFight.build(l);
        Routes.get(p.server).endStable = true;
        double dx = tx - x, dy = ty - y, dz = tz - z;
        Vec3 o = LastFight.mid();
        p.setGameMode(GameType.SPECTATOR);
        p.teleportTo(l, o.x + x, o.y + y - p.getEyeHeight(), o.z + z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    public static void start(ServerPlayer p, String stage) {
        if (LastFight.run != null) LastFight.end(LastFight.run);
        r = new LastFight.Run((ServerLevel) p.level());
        r.test = List.of(p);
        r.party.add(p.getUUID());
        r.names.put(p.getUUID(), "Stentik");
        r.names.put(new java.util.UUID(1, 2), "KingAdamoss");
        LastFight.run = r;
        r.begin = r.since = r.now();
        r.bar = new net.minecraft.server.level.ServerBossEvent(net.minecraft.network.chat.Component.translatable("entity.ctccore.awakened_herald"), net.minecraft.world.BossEvent.BossBarColor.PURPLE, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
        LastFight.spawn(r, HeraldForm.Form.DUEL, LastFight.mid(), 0);
        for (int i = 0; i < 4; i++) p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.values()[5 - i], new net.minecraft.world.item.ItemStack(Armors.SETS.get("voidsteel")[i].get()));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
        r.duel.put(LastFight.mid());
        switch (stage) {
            case "duel" -> LastFight.duel(r);
            case "broken" -> {
                LastFight.broken(r);
                for (int i = 0; i < 8; i += 2) LastFight.drop(r, i);
                r.duel.put(LastFight.mid().add(0, 0, -4));
            }
            case "mirror" -> LastFight.mirror(r);
            case "rise" -> LastFight.rise(r);
            case "giant" -> {
                r.duel.discard();
                for (int i = 0; i < 8; i++) LastFight.drop(r, i);
                LastFight.giant(r);
                r.titan.put(LastFight.gate());
                r.right.put(LastFight.home(r.right));
                r.left.put(LastFight.home(r.left));
            }
            default -> { }
        }
        for (var h : new HeraldForm[] { r.duel, r.titan, r.right, r.left }) if (h != null) h.face(0);
    }

    public static void attack(int n) {
        LastFight.attack(r, n);
    }

    public static void strike(int n) {
        LastFight.strike(r, n, false);
    }

    public static void heart() {
        LastFight.heart(r);
    }

    public static void finale() {
        LastFight.finale(r);
    }

    public static void roar(boolean giant) {
        (giant ? r.titan : r.duel).act("roar");
    }

    public static void won() {
        LastFight.won(r);
    }

    public static void trophies(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos at = LastFight.CENTRE.offset(-2, 1, 6);
        int i = 0;
        for (String s : new String[] { "moon", "throne", "end" }) {
            BlockPos b = at.offset(i++ * 2, 0, 0);
            l.setBlock(b, Seismic.TROPHY_BLOCK.get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.SOUTH), 3);
            if (l.getBlockEntity(b) instanceof RiftTrophy.BE be) {
                be.place = s;
                be.setChanged();
                l.sendBlockUpdated(b, be.getBlockState(), be.getBlockState(), 3);
            }
        }
    }
}
