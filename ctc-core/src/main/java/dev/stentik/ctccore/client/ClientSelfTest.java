package dev.stentik.ctccore.client;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Branch metro-shots only: builds the metro module in the real game and takes pictures of it. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ClientSelfTest {
    private static final boolean ON = System.getenv("CTC_CI_CLIENT") != null;
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/clienttest");
    private static final int WAIT = 160;
    private static final String[] VIEWS = { "1_tunnel", "2_wall", "3_ceiling", "4_front", "5_half", "6_half_close" };
    private static final BlockPos T = new BlockPos(0, -50, 0), H = new BlockPos(60, -58, 0);
    private static int waiting, shot, t;
    private static boolean made;

    private ClientSelfTest() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            if (++waiting % 60 != 0 || mc.screen == null) return;
            LOG.info("waiting on {}", mc.screen.getClass().getName());
            if (mc.screen instanceof TitleScreen && !made) {
                made = true;
                mc.createWorldOpenFlows().createFreshLevel("metro", new LevelSettings("metro", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1L, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            } else for (var c : mc.screen.children()) if (c instanceof Button b && b.active && b.getMessage().getString().toLowerCase().matches(".*(know what|proceed|yes|continue|skip).*")) {
                b.onPress();
                break;
            }
            return;
        }
        if (mc.screen != null) mc.setScreen(null);
        mc.options.hideGui = true;
        var server = mc.getSingleplayerServer();
        if (server == null) return;
        if (t == 0) {
            if (shot >= VIEWS.length) {
                LOG.info("CTC CLIENT OK ({} pictures)", shot);
                mc.stop();
                return;
            }
            int n = shot;
            server.execute(() -> {
                try {
                    look(server.getPlayerList().getPlayers().get(0), n);
                } catch (Throwable e) {
                    LOG.error("CTC CLIENT FAILED", e);
                }
            });
        }
        if (++t == WAIT + (shot == 0 ? 300 : 0)) Screenshot.grab(mc.gameDirectory, VIEWS[shot] + ".png", mc.getMainRenderTarget(), c -> LOG.info("picture"));
        if (t > WAIT + 5 + (shot == 0 ? 300 : 0)) {
            t = 0;
            shot++;
        }
    }

    private static void look(ServerPlayer p, int n) throws Exception {
        ServerLevel l = p.serverLevel();
        if (n == 0) {
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(5000);
            l.setWeatherParameters(99999, 0, false, false);
            l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server);
            var tag = NbtIo.readCompressed(Path.of(System.getenv("CTC_MODULE")), NbtAccounter.unlimitedHeap());
            for (var e : tag.getList("palette", 10)) {
                String id = ((net.minecraft.nbt.CompoundTag) e).getString("Name");
                if (!BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.ResourceLocation.parse(id))) LOG.info("clienttest missing block {}", id);
            }
            StructureTemplate s = new StructureTemplate();
            s.load(BuiltInRegistries.BLOCK.asLookup(), tag);
            var set = new StructurePlaceSettings().setKnownShape(true);
            // four modules in a row, in rock
            for (int i = 0; i < 4; i++) s.placeInWorld(l, T.offset(0, 0, 17 * i), T, set, l.random, 18);
            for (int z = 0; z < 68; z++) for (int y = -2; y < 10; y++) for (int side = 0; side < 2; side++)
                for (int x = -3; x <= 6; x++) {
                    BlockPos b = T.offset(side == 0 ? x : 12 - x, y, z);
                    boolean in = y >= 0 && y < 8;
                    if (in && !l.getBlockState(b).isAir()) break;
                    if (in && x > 4) break;
                    l.setBlock(b, Blocks.DEEPSLATE.defaultBlockState(), 18);
                }
            // one module cut in half, in daylight
            s.placeInWorld(l, H, H, set, l.random, 18);
            for (int x = 7; x < 13; x++) for (int y = 0; y < 8; y++) for (int z = 0; z < 17; z++) l.setBlock(H.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(T).inflate(100))) e.discard();
        }
        switch (n) {
            case 0 -> aim(p, l, T, 6.5, 3.2, 6, 6.5, 3.0, 40);
            case 1 -> aim(p, l, T, 9.2, 3.4, 26, 1.5, 3.2, 26);
            case 2 -> aim(p, l, T, 8.6, 2.6, 19, 3, 5.0, 27);
            case 3 -> aim(p, l, T, 6.5, 4.0, -11, 6.5, 3.8, 10);
            case 4 -> aim(p, l, H, 20, 5.5, 8.5, 3, 3.6, 8.5);
            default -> aim(p, l, H, 9.5, 3.6, 4.5, 2, 3.2, 4.5);
        }
    }

    /** The given height is that of the eyes. */
    private static void aim(ServerPlayer p, ServerLevel l, BlockPos o, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        p.teleportTo(l, o.getX() + x, o.getY() + y - p.getEyeHeight(), o.getZ() + z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }
}
