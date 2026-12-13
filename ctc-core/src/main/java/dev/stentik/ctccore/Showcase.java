package dev.stentik.ctccore;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 2.8 /ctcshowcase: a platform with frozen mobs to compare the models. Back row: today's drill mobs and planet bosses;
 * middle row: the same drill mobs in the 3.0 style (a vanilla mob with Gemini's overlay); front row: the six Sky T1 mobs.
 * /ctcshowcase clear removes the mobs (the platform stays).
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Showcase {
    private static final String TAG = "ctc_showcase";

    private Showcase() {
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ctcshowcase").requires(c -> c.hasPermission(2))
                .executes(c -> {
                    build(c.getSource().getPlayerOrException());
                    return 1;
                })
                .then(Commands.literal("clear").executes(c -> {
                    ServerLevel l = c.getSource().getLevel();
                    int n = 0;
                    for (Entity e : l.getAllEntities()) if (e.getTags().contains(TAG)) { e.discard(); n++; }
                    final int m = n;
                    c.getSource().sendSuccess(() -> Component.literal("Showcase: " + m + " mobs removed."), false);
                    return 1;
                })));
    }

    static void build(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos o = p.blockPosition().relative(p.getDirection(), 4);
        int w = 25, d = 13;
        BlockPos c = o.offset(-w / 2, -1, 0);
        var dir = p.getDirection();
        // the platform along the player's view: rows go away from the player
        for (int a = 0; a < w; a++)
            for (int b = 0; b < d; b++) {
                BlockPos q = rowPos(o, dir, a - w / 2, b).below();
                l.setBlockAndUpdate(q, (a + b) % 2 == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState());
                for (int y = 0; y < 5; y++) if (!l.getBlockState(q.above(1 + y)).isAir()) l.setBlockAndUpdate(q.above(1 + y), Blocks.AIR.defaultBlockState());
            }
        // front row (b = 2): Sky T1
        Object[][] sky = { { EntityType.HUSK, "Boiler Stoker", false }, { EntityType.BLAZE, "Steam Foreman", false },
                { EntityType.SKELETON, "Sail Skirmisher", false }, { EntityType.VINDICATOR, "Gale Captain", false },
                { EntityType.SPIDER, "Cog Crawler", false }, { EntityType.VINDICATOR, "Gear Warden", false } };
        row(l, o, dir, 2, sky);
        // middle row (b = 6): drill mobs, 3.0 style
        Object[][] fresh = { { EntityType.ZOMBIE, "Drill Breaker (new)", true }, { EntityType.SKELETON, "Rift Disruptor (new)", false },
                { EntityType.PILLAGER, "Siege Warden (new)", false } };
        row(l, o, dir, 6, fresh);
        // back row (b = 10): today's models
        java.util.List<Object[]> now = new java.util.ArrayList<>();
        for (CtcGeoMob.Kind k : CtcGeoMob.Kind.values()) {
            var t = GeoMobs.TYPES.get(k);
            if (t != null) now.add(new Object[] { t.get(), k.name().charAt(0) + k.name().substring(1).toLowerCase().replace('_', ' ') + " (now)", false });
        }
        now.add(new Object[] { CtcCore.VOID_HERALD.get(), "Void Herald (now)", false });
        row(l, o, dir, 10, now.toArray(Object[][]::new));
        p.sendSystemMessage(Component.literal("Showcase built: front = Sky T1 (3.0), middle = drill mobs in the 3.0 style, back = today's models. /ctcshowcase clear removes them.")
                .withStyle(ChatFormatting.GOLD));
    }

    private static BlockPos rowPos(BlockPos o, net.minecraft.core.Direction dir, int side, int depth) {
        var right = dir.getClockWise();
        return o.relative(right, side).relative(dir, depth);
    }

    private static void row(ServerLevel l, BlockPos o, net.minecraft.core.Direction dir, int depth, Object[][] mobs) {
        int n = mobs.length, gap = n > 6 ? 3 : 4;
        for (int i = 0; i < n; i++) {
            int side = (i - (n - 1) / 2) * gap - ((n - 1) % 2 == 1 ? gap / 2 : 0);
            BlockPos at = rowPos(o, dir, side, depth);
            Entity e = ((EntityType<?>) mobs[i][0]).create(l);
            if (!(e instanceof Mob m)) continue;
            m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, dir.getOpposite().toYRot(), 0);
            m.setYHeadRot(dir.getOpposite().toYRot());
            m.setYBodyRot(dir.getOpposite().toYRot());
            if (m instanceof Zombie z && Boolean.TRUE.equals(mobs[i][2])) z.setBaby(true);
            m.finalizeSpawn(l, l.getCurrentDifficultyAt(at), MobSpawnType.COMMAND, null);
            m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setPersistenceRequired();
            m.setSilent(true);
            m.setCustomName(Component.literal((String) mobs[i][1]));
            m.setCustomNameVisible(true);
            m.addTag(TAG);
            l.addFreshEntity(m);
        }
    }
}
