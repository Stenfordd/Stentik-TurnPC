package dev.stentik.ctccore.client;

import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.stentik.ctccore.CtcCore;
import net.minecraft.world.phys.Vec3;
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
    private static boolean hand;
    private static final boolean ON = System.getenv("CTC_CI_CLIENT") != null;
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/clienttest");
    private record Shot(String name, int ticks, Act act) {}
    private interface Act { void go(ServerPlayer p) throws Exception; }
    private static final java.util.List<Shot> SHOTS = new java.util.ArrayList<>();
    private static final BlockPos T = new BlockPos(0, -50, 0), M = new BlockPos(200, -60, 0), G = new BlockPos(200, -60, 640);
    private static Object[] hudKeep = {};
    private static int waiting, shot, t;
    private static boolean made;

    static {
        SHOTS.add(new Shot("metro_1_tunnel", 460, p -> { metro(p); aim(p, T, 6.5, 3.2, 6, 6.5, 3.0, 40); }));
        SHOTS.add(new Shot("metro_2_wall", 120, p -> aim(p, T, 9.2, 3.4, 26, 1.5, 3.2, 26)));
        SHOTS.add(new Shot("metro_3_ceiling", 120, p -> aim(p, T, 8.6, 2.6, 19, 3, 5.0, 27)));
        SHOTS.add(new Shot("metro_4_front", 120, p -> aim(p, T, 6.5, 4.0, -8, 6.5, 3.8, 10)));
        String[][] mobs = { { "ctccore:siege_warden", "" }, { "ctccore:drill_breaker", "" }, { "ctccore:rift_disruptor", "" }, { "ctccore:lunar_sentinel", "" },
                { "ctccore:martian_warden", "" }, { "ctccore:venusian_oracle", "" }, { "ctccore:solar_herald", "" }, { "ctccore:void_herald", "" },
                { "minecraft:wither", "" }, { "minecraft:ender_dragon", "" },
                { "minecraft:husk", "Boiler Stoker" }, { "minecraft:skeleton", "Sail Skirmisher" }, { "minecraft:spider", "Cog Crawler" },
                { "minecraft:vindicator", "Steam Foreman" }, { "minecraft:vindicator", "Gale Captain" }, { "minecraft:vindicator", "Gear Warden" },
                { "minecraft:zombie", "+KINETIC" }, { "minecraft:skeleton", "+LUNAR" }, { "minecraft:creeper", "+EMBER" }, { "minecraft:enderman", "+VOID" } };
        for (int i = 0; i < mobs.length; i++) {
            int n = i;
            String nm = mobs[i][1].isEmpty() ? mobs[i][0].split(":")[1] : mobs[i][1].startsWith("+") ? "elite_" + mobs[i][0].split(":")[1] : mobs[i][1].toLowerCase().replace(' ', '_');
            SHOTS.add(new Shot("mob_" + (i < 10 ? "0" : "") + i + "_" + nm, i == 0 ? 260 : 70, p -> mob(p, n, mobs[n][0], mobs[n][1])));
        }
        String[] fresh = { "Boiler Stoker", "minecraft:husk", "Sail Skirmisher", "minecraft:skeleton", "Cog Crawler", "minecraft:spider", "Steam Foreman", "minecraft:vindicator", "Gale Captain", "minecraft:vindicator", "Gear Warden", "minecraft:vindicator" };
        for (int i = 0; i < fresh.length; i += 2) {
            int n = i;
            String nm = fresh[i].toLowerCase().replace(' ', '_');
            SHOTS.add(new Shot("new_" + nm + "_1", n == 0 ? 260 : 90, p -> mob(p, 30 + n, fresh[n + 1], fresh[n] + "@-28")));
            SHOTS.add(new Shot("new_" + nm + "_2", 90, p -> mob(p, 31 + n, fresh[n + 1], fresh[n] + "@148")));
        }
        String[][] teams = { { "t1_0", "Boiler Stoker", "Steam Foreman" }, { "t1_1", "Sail Skirmisher", "Gale Captain" }, { "t1_2", "Cog Crawler", "Gear Warden" } };
        for (String[] a : teams) SHOTS.add(new Shot("arena_" + a[0], 700, p -> team(p, a[0], a[1], a[2])));
        String[] places = { "wilds", "moon", "mars", "venus", "mercury", "end" };
        for (int i = 0; i < 6; i++) {
            int n = i;
            SHOTS.add(new Shot("drill_" + i + places[i] + "_1", i == 0 ? 300 : 110, p -> drillMobs(p, places[n], n, 0)));
            SHOTS.add(new Shot("drill_" + i + places[i] + "_2", 110, p -> drillMobs(p, places[n], n, 180)));
        }
        SHOTS.add(new Shot("hud_1", 120, p -> hud(p, 0, 1, 100, 14, 0, -1, false, "Get ready! First wave in 2 s", 0xF6E2C0)));
        SHOTS.add(new Shot("hud_2", 120, p -> hud(p, 0, 3, 72, 21, 9, -1, true, "Drill Breakers are at the drill, stop them!", 0xFF9A6A)));
        SHOTS.add(new Shot("hud_3", 120, p -> hud(p, 0, 4, 55, 8, 6, -1, false, "Solar flare! Hide behind a block  4", 0xFFC040)));
        SHOTS.add(new Shot("hud_4", 120, p -> hud(p, 0, 6, 41, 0, 4, 0.63f, false, "Beat the champion and its helpers", 0xF6E2C0)));
        SHOTS.add(new Shot("hud_5", 120, p -> hud(p, 1, 6, 41, 0, 0, -1, false, "Your Supply Crate is next to the drill. 2 more runs and the Gold deposit opens.", 0)));
        SHOTS.add(new Shot("hud_6", 120, p -> hud(p, 2, 6, 0, 0, 0, -1, false, "The drill got too hot and stopped. Nothing is broken, load fuel and try again!", 0)));
        SHOTS.add(new Shot("end_00", 200, p -> endPortal(p, false)));
        SHOTS.add(new Shot("end_01", 40, p -> endPortal(p, true)));
        for (int i = 2; i < 14; i++) SHOTS.add(new Shot("end_" + (i < 10 ? "0" : "") + i, 9, p -> { }));
        for (int i = 0; i < 6; i++) {
            int n = i;
            SHOTS.add(new Shot("high_" + i + "a", i == 0 ? 600 : 420, p -> high(p, n)));
            if (i < 5) {
                SHOTS.add(new Shot("high_" + i + "b", 70, p -> highBoss(p, n, 0)));
                SHOTS.add(new Shot("high_" + i + "c", 60, p -> highBoss(p, n, 1)));
            }
        }
        SHOTS.add(new Shot("pose_00", 200, p -> pose(p, null)));
        for (var m : dev.stentik.ctccore.PlayerMoves.Move.values()) {
            SHOTS.add(new Shot("pose_" + (m.ordinal() < 9 ? "0" : "") + (m.ordinal() + 1) + "_" + m.name().toLowerCase(), 4, p -> pose(p, m)));
            SHOTS.add(new Shot("pose_" + (m.ordinal() < 9 ? "0" : "") + (m.ordinal() + 1) + "_" + m.name().toLowerCase() + "_z", 26, p -> { }));
        }
        for (int i = 0; i < 8; i++) SHOTS.add(new Shot("swing_" + i, 5, p -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND))));
        SHOTS.add(new Shot("bore_1", 420, ClientSelfTest::bore));
        SHOTS.add(new Shot("bore_2", 260, p -> aim(p, T, 9.5, 3.6, 60, 5.5, 4.0, 69)));
        SHOTS.add(new Shot("bore_3", 260, p -> aim(p, T, 6.5, 3.4, 58, 6.5, 4.0, 69)));
        SHOTS.add(new Shot("long_1", 200, ClientSelfTest::boreLong));
        SHOTS.add(new Shot("long_2", 60, p -> aim(p, T, 6.5, 3.6, 72, 6.5, 3.6, 119)));
        SHOTS.add(new Shot("long_3", 60, p -> aim(p, T, 8.8, 4.4, 109, 5, 4.4, 119)));
        SHOTS.add(new Shot("long_4", 100, ClientSelfTest::parts));
        SHOTS.add(new Shot("gho_1", 200, p -> ghost(p, true)));
        SHOTS.add(new Shot("gho_2", 80, p -> ghost(p, false)));
        SHOTS.add(new Shot("gho_3", 60, p -> aim(p, G, -9, 6, -6, 7, 2.5, 8)));
        SHOTS.add(new Shot("gho_4", 100, p -> { aim(p, G, 0.5, 2.6, 1.5, 0.5, 1, -2); if (p.serverLevel().getBlockEntity(G.above()) instanceof dev.stentik.ctccore.TunnelBore.BE be) be.picture(p); }));
        SHOTS.add(new Shot("duo_0", 260, p -> duo(p, null)));
        int[] peak = { 46, 76, 58, 24, 69, 35, 103, 53, 93, 16 };
        for (var d : dev.stentik.ctccore.sky.GadgetDuo.values()) SHOTS.add(new Shot("duo_" + (d.ordinal() + 1 < 10 ? "0" : "") + (d.ordinal() + 1), peak[d.ordinal()], p -> duo(p, d)));
        SHOTS.add(new Shot("pond_1", 60, p -> { p.setGameMode(GameType.SPECTATOR); ponder("tunnel_bore", 0); }));
        for (int i = 2; i <= 9; i++) SHOTS.add(new Shot("pond_" + i, i == 2 ? 150 : 115, p -> { }));
        SHOTS.add(new Shot("ponf_1", 100, p -> ponder("cutter_head", 0)));
        for (int i = 2; i <= 5; i++) SHOTS.add(new Shot("ponf_" + i, 115, p -> { }));
        SHOTS.add(new Shot("bore_4", 60, ClientSelfTest::boreScreen));
        SHOTS.add(new Shot("bore_5", 60, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); aim(p, T, -2.5, 13.4, 73, -8, 10.6, 70); }));
        SHOTS.add(new Shot("bore_6", 90, p -> {
            for (int x = 0; x <= 12; x++) for (int y = 0; y <= 7; y++) for (int z = 72; z <= 92; z++) p.serverLevel().setBlock(T.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
            for (int z = 74; z <= 92; z += 3) for (int x : new int[] { -1, 13 }) p.serverLevel().setBlock(T.offset(x, 4, z), Blocks.SHROOMLIGHT.defaultBlockState(), 18);
            aim(p, T, 9.5, 4.6, 83, 5.8, 3.8, 70);
        }));
        for (int i = 0; i < 6; i++) {
            int n = i;
            SHOTS.add(new Shot("deep_" + i + places[i], i == 0 ? 300 : 120, p -> deep(p, places[n], n)));
        }
        for (int i = 0; i < 3; i++) {
            int n = i;
            SHOTS.add(new Shot("mini_" + i, 85, p -> mini(p, n)));
        }
        for (int i = 0; i < 5; i++) {
            int n = i;
            SHOTS.add(new Shot("rift_" + i + "a", 420, p -> rift(p, n, true)));
            SHOTS.add(new Shot("rift_" + i + "b", 90, p -> rift(p, n, false)));
        }
        for (int i = 0; i < 4; i++) {
            int n = i;
            SHOTS.add(new Shot("pla_" + i + "a", i == 0 ? 500 : 300, p -> {
                p.setGameMode(GameType.SPECTATOR);
                p.serverLevel().setDayTime(n == 0 ? 17000 : n == 3 ? 12600 : 6000);
                if (n == 0) p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 100000, 0, false, false));
                else p.removeAllEffects();
                BlockPos c = dev.stentik.ctccore.PlanetPictures.site(p, n);
                dev.stentik.ctccore.PlanetPictures.clear(p.serverLevel(), c);
                aim(p, c, 22, 19, 31, 0, 6, -7);
            }));
            SHOTS.add(new Shot("pla_" + i + "b", 90, p -> { BlockPos c = dev.stentik.ctccore.PlanetPictures.site(p, n); dev.stentik.ctccore.PlanetPictures.group(p, n, c); aim(p, c, 2.5, 3.2, 7.4, 0.5, 2.5, 0); }));
            int[][] st = { { 1, 3 }, { 1, 2 }, { 0, 1 }, { 2, 4 } };
            for (int q = 0; q < 2; q++) {
                int s = q;
                SHOTS.add(new Shot("pla_" + i + "cd".charAt(q), new int[][] { { 60, 78 }, { 66, 70 }, { 84, 78 }, { 100, 110 } }[i][q], p -> {
                    BlockPos c = dev.stentik.ctccore.PlanetPictures.site(p, n);
                    aim(p, c, 5.5, 1 + p.getEyeHeight(), 12.5, 0.5, 2, 0);
                    dev.stentik.ctccore.PlanetPictures.attack(p, n, c, st[n][s]);
                }));
            }
        }
        for (int i = 0; i < 4; i++) {
            int n = i;
            SHOTS.add(new Shot("real_" + i + "a", 700, p -> {
                p.setGameMode(GameType.SPECTATOR);
                p.serverLevel().setDayTime(6000);
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 100000, 0, false, false));
                dev.stentik.ctccore.PlanetPictures.real(p, n, 38, 26, 50, 0, 4, 0);
            }));
            SHOTS.add(new Shot("real_" + i + "b", 200, p -> dev.stentik.ctccore.PlanetPictures.real(p, n, -46, 7, 24, 0, 5, 0)));
        }
        double[][] VE = { { -34, 20, 40 }, { 0, 20, 46 }, { 40, 20, 14 }, { -40, 20, 4 }, { 14, 14, 34 } };
        for (int i = 0; i < VE.length; i++) {
            double[] v = VE[i];
            SHOTS.add(new Shot("ven_" + i, i == 0 ? 700 : 160, p -> {
                p.setGameMode(GameType.SPECTATOR);
                p.serverLevel().setDayTime(6000);
                dev.stentik.ctccore.PlanetPictures.real(p, 2, v[0], v[1], v[2], 0, 4, 0);
            }));
        }
        SHOTS.add(new Shot("ven_moon", 500, p -> dev.stentik.ctccore.PlanetPictures.real(p, 0, 26, 17, 36, 0, 4, 0)));
        SHOTS.add(new Shot("ven_mars", 500, p -> dev.stentik.ctccore.PlanetPictures.real(p, 1, 26, 17, 36, 0, 4, 0)));
        SHOTS.add(new Shot("ven_mercury", 500, p -> dev.stentik.ctccore.PlanetPictures.real(p, 3, 26, 17, 36, 0, 6, 0)));
        BlockPos Q = new BlockPos(400, -60, 0);
        SHOTS.add(new Shot("met_1", 300, p -> { p.setGameMode(GameType.SPECTATOR); p.serverLevel().setDayTime(6000); dev.stentik.ctccore.PlanetPictures.piece(p, "metro_station", Q); aim(p, Q, 16.2, 5.2, 2.6, 8, 4.0, 26); }));
        SHOTS.add(new Shot("met_2", 60, p -> aim(p, Q, 12.5, 4.0, 1.4, 12.5, 4.4, 30)));
        SHOTS.add(new Shot("met_3", 200, p -> { dev.stentik.ctccore.PlanetPictures.piece(p, "metro_crossing", Q.offset(48, 0, 0)); aim(p, Q.offset(48, 0, 0), 6.5, 6.5, 5.5, 20, 3, 22); }));
        SHOTS.add(new Shot("met_4", 200, p -> { dev.stentik.ctccore.PlanetPictures.piece(p, "metro_exit", Q.offset(96, 0, 0)); aim(p, Q.offset(96, 0, 0), 42, 20, -2, 13, 14, 20); }));
        SHOTS.add(new Shot("met_5", 60, p -> aim(p, Q.offset(96, 0, 0), 17.6, 3.0, 5, 17.6, 8.4, 12)));
        SHOTS.add(new Shot("met_6", 200, p -> { dev.stentik.ctccore.PlanetPictures.piece(p, "metro_depot", Q.offset(144, 0, 0)); aim(p, Q.offset(144, 0, 0), 27, 6.5, 2.5, 12, 2.5, 30); }));
        SHOTS.add(new Shot("met_7", 160, p -> { p.setGameMode(GameType.CREATIVE); BlockPos b = Q.offset(-20, 0, 0); aim(p, b, 0.5, 2.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.screen(p, b); }));
        BlockPos R = new BlockPos(800, -40, 0);
        SHOTS.add(new Shot("met_8", 700, p -> { p.setGameMode(GameType.SPECTATOR); LOG.info("clienttest LINE {}", dev.stentik.ctccore.PlanetPictures.line(p, R)); aim(p, R, 4.5, 4, 32, 0.5, 2.6, 60); }));
        SHOTS.add(new Shot("met_9", 100, p -> aim(p, R, 5.5, 3.6, 135, 9, 8, 146)));
        SHOTS.add(new Shot("dump_1", 600, p -> {
            dev.stentik.ctccore.DataDump.run(p.serverLevel(), Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots"));
            LOG.info("clienttest dumped");
        }));
        BlockPos N = new BlockPos(1200, 40, 0);
        SHOTS.add(new Shot("n35_00", 500, p -> { p.setGameMode(GameType.SPECTATOR); p.serverLevel().setDayTime(6000); aim(p, N, 0.5, 30, 0.5, 20, 0, 40); LOG.info("clienttest METRO35 {}", dev.stentik.ctccore.PlanetPictures.metro35(p, N)); }));
        Object[][] v35 = {
            { "01_switch_in", "SWITCH_LEFT", 1.5, 22, 3.6, 16, 17, 2.6 }, { "02_curve_in", "TURN_RIGHT", 1.0, 5.2, 3.8, 20, 10, 2.6 }, { "02b_slant", "SLANT_RIGHT", 1, 9.5, 3.8, 20, 28.5, 3.0 }, { "03_ramp_in", "RAMP_DOWN", 1, 6, 14, 24, 6, 7.5 }, { "04_glass_in", "GLASS", 3, 5.0, 3.4, 26, 8.0, 3.8 },
            { "05_glass_out", "GLASS", 6, -8, 9, 28, 7, 3 }, { "06_split_in", "SPLIT", 0.5, 9, 3.8, 12, 9, 2.6 }, { "07_double_in", "DOUBLE", 1, 12.8, 4.2, 22, 8, 2.8 }, { "08_double_curve", "DOUBLE_RIGHT", 0.5, 8, 4.4, 18, 14, 2.4 },
            { "09_depot_fan", "DEPOT_6", 4, 25, 6.4, 44, 22, 1.5 }, { "10_depot_in", "DEPOT_6", 46, 39, 7.6, 100, 14, 0.5 }, { "11_depot_back", "DEPOT_6", 104, 21.5, 7.4, 60, 34, 1 } };
        for (Object[] a : v35) SHOTS.add(new Shot("n35_" + a[0], 240, p -> { if (a[0].equals("01_switch_in")) LOG.info("clienttest CHECK35 {}", dev.stentik.ctccore.PlanetPictures.check35(p));
            dev.stentik.ctccore.PlanetPictures.look(p, (String) a[1], ((Number) a[2]).doubleValue(), ((Number) a[3]).doubleValue(), ((Number) a[4]).doubleValue(), ((Number) a[5]).doubleValue(), ((Number) a[6]).doubleValue(), ((Number) a[7]).doubleValue()); }));
        Object[][] w35 = { { "20_switch", "SWITCH_LEFT", 5, -10, 34, 26, 14, 8, 1 }, { "21_curve", "TURN_RIGHT", 5, -8, 36, 26, 15, 12, 1 }, { "21b_slant", "SLANT_RIGHT", 5, -22, 8, 34, 14, 22, 1 }, { "22_double", "DOUBLE_RIGHT", 5, -8, 40, 26, 15, 16, 1 }, { "23_depot", "DEPOT_6", 7, -26, 60, 62, 72, 24, 0 }, { "24_depot2", "DEPOT_6", 7, 20, -22, 40, 78, 26, 0 } };
        for (Object[] a : w35) SHOTS.add(new Shot("n35_" + a[0], 300, p -> { dev.stentik.ctccore.PlanetPictures.open(p, (String) a[1], (int) a[2]);
            dev.stentik.ctccore.PlanetPictures.look(p, (String) a[1], (int) a[3], (int) a[4], (int) a[5], (int) a[6], (int) a[7], (int) a[8]); }));
        BlockPos N2 = new BlockPos(3000, 40, 0);
        SHOTS.add(new Shot("n35_40_base", 700, p -> { p.setGameMode(GameType.SPECTATOR); p.serverLevel().setDayTime(6000); LOG.info("clienttest BASE35 {}", dev.stentik.ctccore.PlanetPictures.base35(p, N2));
            dev.stentik.ctccore.PlanetPictures.look(p, "SWITCH_RIGHT", -48, 46, 74, 24, 84, 0); }));
        SHOTS.add(new Shot("n35_41_base", 300, p -> dev.stentik.ctccore.PlanetPictures.look(p, "SWITCH_RIGHT", -44, 6, 26, 14, 14, 0)));
        SHOTS.add(new Shot("n35_42_base", 300, p -> dev.stentik.ctccore.PlanetPictures.look(p, "WORKSHOP", 80, 40, 46, -20, 10, 0)));
        SHOTS.add(new Shot("throne_00_arena", 500, p -> { dev.stentik.ctccore.LastPictures.look(p, 34, 26, 58, 0, 6, -8); }));
        SHOTS.add(new Shot("throne_01_gate", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 3, 24, 0, 12, -38); }));
        SHOTS.add(new Shot("throne_02_duel", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 4.6, 2.2, 9.5, 0, 4.4, 0); dev.stentik.ctccore.LastPictures.start(p, "duel"); }));
        SHOTS.add(new Shot("throne_03_cut", 20, p -> { dev.stentik.ctccore.LastPictures.attack(0); }));
        SHOTS.add(new Shot("throne_04_back", 110, p -> { dev.stentik.ctccore.LastPictures.look(p, -7, 4, -9, 0, 4, 0); dev.stentik.ctccore.LastPictures.start(p, "duel"); }));
        SHOTS.add(new Shot("throne_05_rifts", 26, p -> { dev.stentik.ctccore.LastPictures.look(p, 4, 13, 19, 0, 0, 0); dev.stentik.ctccore.LastPictures.start(p, "duel"); dev.stentik.ctccore.LastPictures.attack(1); }));
        SHOTS.add(new Shot("throne_06_fall", 34, p -> { dev.stentik.ctccore.LastPictures.look(p, 2, 7, 24, 0, 6, 12); dev.stentik.ctccore.LastPictures.start(p, "duel"); dev.stentik.ctccore.LastPictures.attack(2); }));
        SHOTS.add(new Shot("throne_07_whirl", 22, p -> { dev.stentik.ctccore.LastPictures.look(p, 14, 13, 22, 4, 1, 6); dev.stentik.ctccore.LastPictures.start(p, "duel"); dev.stentik.ctccore.LastPictures.attack(3); }));
        SHOTS.add(new Shot("throne_08_broken", 30, p -> { dev.stentik.ctccore.LastPictures.look(p, 18, 17, 30, 0, 0, -4); dev.stentik.ctccore.LastPictures.start(p, "broken"); }));
        SHOTS.add(new Shot("throne_09_collapse", 50, p -> { dev.stentik.ctccore.LastPictures.look(p, 6, 10, 22, 0, 1, 0); dev.stentik.ctccore.LastPictures.start(p, "broken"); dev.stentik.ctccore.LastPictures.attack(4); }));
        SHOTS.add(new Shot("throne_10_stars", 28, p -> { dev.stentik.ctccore.LastPictures.look(p, 8, 14, 26, 0, 1, 0); dev.stentik.ctccore.LastPictures.start(p, "broken"); dev.stentik.ctccore.LastPictures.attack(5); }));
        SHOTS.add(new Shot("throne_11_grid", 34, p -> { dev.stentik.ctccore.LastPictures.look(p, 10, 20, 30, 0, 0, 0); dev.stentik.ctccore.LastPictures.start(p, "broken"); dev.stentik.ctccore.LastPictures.attack(6); }));
        SHOTS.add(new Shot("throne_12_mirror", 80, p -> { dev.stentik.ctccore.LastPictures.look(p, 5, 3, 9, -1, 2.6, -6); dev.stentik.ctccore.LastPictures.start(p, "mirror"); }));
        SHOTS.add(new Shot("throne_13_copy", 30, p -> { dev.stentik.ctccore.LastPictures.look(p, 1.6, 1.8, -5.4, 0, 1.3, -9); }));
        SHOTS.add(new Shot("throne_14_rise", 200, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 3, 13, 0, 9, -34); dev.stentik.ctccore.LastPictures.start(p, "rise"); }));
        SHOTS.add(new Shot("throne_15_giant", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 2, 13, 0, 9, -34); dev.stentik.ctccore.LastPictures.start(p, "giant"); }));
        SHOTS.add(new Shot("throne_16_side", 30, p -> { dev.stentik.ctccore.LastPictures.look(p, 26, 16, 14, 0, 6, -26); }));
        SHOTS.add(new Shot("throne_17_palm", 50, p -> { dev.stentik.ctccore.LastPictures.look(p, 6, 9, 20, 0, 3, -8); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.strike(0); }));
        SHOTS.add(new Shot("throne_18_sweep", 32, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 12, 22, 0, 2, -8); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.strike(1); }));
        SHOTS.add(new Shot("throne_19_clap", 40, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 9, 21, 0, 2, -4); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.strike(2); }));
        SHOTS.add(new Shot("throne_20_gaze", 50, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 12, 22, 0, 6, -20); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.strike(3); }));
        SHOTS.add(new Shot("throne_21_heart", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 3, 2.4, 1, 0, 7, -22); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.heart(); }));
        SHOTS.add(new Shot("throne_22_heart", 30, p -> { dev.stentik.ctccore.LastPictures.look(p, 24, 7, 0, 0, 7, -20); }));
        SHOTS.add(new Shot("throne_23_end", 90, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 6, 20, 0, 10, -34); dev.stentik.ctccore.LastPictures.start(p, "giant"); dev.stentik.ctccore.LastPictures.finale(); }));
        SHOTS.add(new Shot("throne_24_end", 60, p -> { }));
        SHOTS.add(new Shot("throne_25_text", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 0, 3, 10, 0, 10, -26); dev.stentik.ctccore.LastPictures.won(); }));
        SHOTS.add(new Shot("throne_26_trophy", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 0.5, 1.6, 9.2, 0.5, .9, 6.5); dev.stentik.ctccore.LastPictures.trophies(p); }));
        SHOTS.add(new Shot("throne_30_face", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 7, 14, -13, 0, 16.5, -31); dev.stentik.ctccore.LastPictures.start(p, "giant"); }));
        SHOTS.add(new Shot("throne_31_roar", 36, p -> { dev.stentik.ctccore.LastPictures.roar(true); }));
        SHOTS.add(new Shot("throne_32_side", 30, p -> { dev.stentik.ctccore.LastPictures.look(p, 17, 19, -27, 0, 17.5, -31); }));
        SHOTS.add(new Shot("throne_33_front", 40, p -> { dev.stentik.ctccore.LastPictures.look(p, 3, 1.7, 4, 0, 13, -32); }));
        SHOTS.add(new Shot("throne_34_duel", 60, p -> { dev.stentik.ctccore.LastPictures.look(p, 1.8, 6.6, 4.4, 0, 6.9, 0); dev.stentik.ctccore.LastPictures.start(p, "duel"); }));
        SHOTS.add(new Shot("throne_35_duel_roar", 34, p -> { dev.stentik.ctccore.LastPictures.roar(false); }));
        double[][] con = {   // scene, moment, camera, look at
            { 0, 3.5, 5.6, 3.4, 8.6, 0, 2.5, 1.2 }, { 0, 5.9, 9.0, 5.2, 11.2, 0, 3.0, 0 }, { 0, 10.4, -8.6, 7.6, 12.4, 0, 4.9, 0 }, { 0, 15.9, 5.0, 8.4, 17.6, 0, 6.5, 0 }, { 0, 17.2, 1.4, 13.4, 7.6, 0, 11.3, 0 },
            { 1, 4.4, 5.6, 5.8, 12.6, 0, 3.6, 0 }, { 1, 8.6, -2.6, 3.0, 8.0, 0, 2.6, 0 }, { 1, 14.8, 3.6, 4.6, 12.2, 0, 3.8, 0 },
            { 3, 5.2, 4.6, 5.2, 12.2, 0, 3.2, 0 }, { 3, 12, 2.6, 4.2, 10.6, 0, 3.0, 0 }, { 2, 2.0, 7.2, 3.6, 8.4, 0, 2.6, 0 }, { 2, 3.05, 5.0, 2.6, 8.2, 0, 2.5, 0 }, { 2, 5.5, .0, 2.6, 5.4, 0, 2.5, 0 }, { 2, 13, -6.6, 5.8, 7.8, 0, 2.4, 0 } };
        for (int i = 0; i < con.length; i++) {
            double[] c = con[i];
            SHOTS.add(new Shot("con_" + (char) ('a' + (int) c[0]) + i, i == 0 || con[i - 1][0] != c[0] ? 400 : 30, p -> ConceptView.still(p, c)));
        }
        String R1 = "raw:northstar:raw_titanium_ore", R2 = "raw:northstar:raw_tungsten_ore", R3 = "raw:ctc:raw_voidsteel";
        Object[][] fnd = {   // which one, wait, what, camera, look at
            { 0, 400, "some hint", 6.0, 4.0, 8.5, 0, 1.6, 0 }, { 0, 90, "build:1", 6.0, 3.8, 8.5, 0, 2.0, 0 },
            { 1, 200, "build:1 molds fill shaft turn " + R1 + " cast:0:titanium_pickaxe cast:1:titanium_helmet cast:2:titanium_plate", 5.4, 3.2, 7.6, 0, 1.9, .6 }, { 1, 40, "take cast:0:titanium_pickaxe cast:1:titanium_blade cast:2:titanium_plate", 2.2, 2.8, 6.4, 0, 1.4, 1.6 }, { 1, 90, "", -3.2, 2.6, 6.4, 0, 1.4, 1.6 },
            { 2, 24, "build:1 molds fill shaft turn", 9.0, 6.0, 13, 0, 5, 0 }, { 2, 12, "build:2", 9.0, 6.0, 13, 0, 5, 0 }, { 2, 160, R2 + " night cast:0:tungsten_axe cast:2:tungsten_boots", 8, 6.5, 12.5, 0, 4.6, 0 },
            { 3, 100, "build:3 molds fill shaft turn " + R3 + " night cast:1:voidsteel_blade cast:0:voidsteel_chestplate", 6, 8.4, 17.5, 0, 6.4, 0 }, { 3, 60, "night", 2, 13.4, 7.4, 0, 11.3, -2 },
            { 1, 60, "take pick:0:titanium_pickaxe:a pick:1:titanium_helmet pick:2:tungsten_axe open", 5.4, 3.2, 7.6, 0, 1.9, .6 }, { 1, 30, "pickopen open", 5.4, 3.2, 7.6, 0, 1.9, .6 }, { 1, 60, "hold:ctccore:titanium_casing", 7, 5.2, 11, 0, 4, 0 } };
        for (int i = 0; i < fnd.length; i++) {
            Object[] a = fnd[i];
            boolean list = ((String) a[2]).startsWith("pickopen"), gui = ((String) a[2]).endsWith("open");
            SHOTS.add(new Shot("fnd_" + (char) ('a' + i), (int) a[1], p -> {
                p.serverLevel().setDayTime(((String) a[2]).contains("night") ? 18000 : 6000);
                dev.stentik.ctccore.FoundryPictures.go(p, (int) a[0], (String) a[2]);
                double[] v = new double[6];
                for (int k = 0; k < 6; k++) v[k] = ((Number) a[k + 3]).doubleValue();
                if (!gui) { p.setGameMode(GameType.SPECTATOR); Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null)); }
                aim(p, dev.stentik.ctccore.FoundryPictures.at((int) a[0]), v[0] + .5, v[1], v[2] - 1.5, v[3] + .5, v[4], v[5] - 1.5);
                if (list) Minecraft.getInstance().tell(() -> FoundryScreen.next = 0);
            }));
        }
        for (int i = 0; i < 4; i++) {
            int n = i;
            SHOTS.add(new Shot("film_" + "abcd".charAt(i), 200, p -> ConceptView.film(p, n, "film_" + "abcd".charAt(n))));
        }
        SHOTS.add(new Shot("fpon_1", 100, p -> { p.setGameMode(GameType.SPECTATOR); ponder("foundry_core", 0); }));
        for (int i = 2; i <= 9; i++) SHOTS.add(new Shot("fpon_" + i, 105, p -> { }));
        SHOTS.add(new Shot("fpoo_1", 140, p -> ponder("blank_mold", 0)));
        for (int i = 2; i <= 9; i++) SHOTS.add(new Shot("fpoo_" + i, 105, p -> { }));
        Object[][] cog = {   // wait, power, charge, gauge, night, camera, look at
            { 500, 0f, 0f, 0f, 0, 0, 9.5, 15.2, 0, 5.9, 0 }, { 80, .3f, .62f, .5f, 0, 0, 9.5, 15.2, 0, 5.9, 0 }, { 80, 1f, 1f, .9f, 1, 0, 9.5, 15.2, 0, 6.3, 0 },
            { 60, .3f, .62f, .5f, 0, -14.5, 8, 7, 0, 5.2, 0 }, { 60, .3f, .62f, .5f, 0, 6, 10, -14.5, 0, 5.0, 0 }, { 60, .7f, .62f, .5f, 0, 1.4, 2.62, 5.4, .1, 5.4, -1 }, { 60, .3f, .62f, .5f, 0, 2.6, 3.0, 9.2, 2.7, 2.4, 6.3 }, { 60, 1f, 1f, .7f, 1, -9.5, 3.4, 12.5, 0, 6.2, 0 } };
        for (int i = 0; i < cog.length; i++) {
            Object[] a = cog[i];
            boolean first = i == 0;
            SHOTS.add(new Shot("gcog_" + i, (int) a[0], p -> {
                p.setGameMode(GameType.SPECTATOR);
                p.serverLevel().setDayTime((int) a[4] == 1 ? 18000 : 6000);
                double[] v = new double[6];
                for (int k = 0; k < 6; k++) v[k] = ((Number) a[k + 5]).doubleValue();
                aim(p, dev.stentik.ctccore.CogPictures.AT, v[0] + .5, v[1], v[2] + .5, v[3] + .5, v[4], v[5] + .5);
                dev.stentik.ctccore.CogPictures.go(p, (float) a[1], (float) a[2], (float) a[3], first);
            }));
        }
        for (int i = 0; i < cog.length; i++) {
            Object[] a = cog[i];
            
            SHOTS.add(new Shot("gcogd_" + i, 60, p -> {
                p.setGameMode(GameType.SPECTATOR);
                p.serverLevel().setDayTime((int) a[4] == 1 ? 18000 : 6000);
                double[] v = new double[6];
                for (int k = 0; k < 6; k++) v[k] = ((Number) a[k + 5]).doubleValue();
                aim(p, dev.stentik.ctccore.CogPictures.AT, v[0] + .5, v[1], v[2] + .5, v[3] + .5, v[4], v[5] + .5);
                dev.stentik.ctccore.CogPictures.go(p, (float) a[1], (float) a[2], (float) a[3], false);
                dev.stentik.ctccore.CogPictures.skin(p, 10);
            }));
        }
        for (int i = 0; i < 16; i++) {
            int n = i;
            SHOTS.add(new Shot("gcor_" + (char) ('a' + i), i == 0 ? 500 : i < 7 || i == 14 || i == 13 ? 130 : 60, p -> {
                Minecraft.getInstance().execute(() -> { if (!(Minecraft.getInstance().screen instanceof CogScreen) || n < 7 || n > 12) Minecraft.getInstance().setScreen(null); });
                if (n == 12) CogScreen.nextSkins = true;
                dev.stentik.ctccore.CogPictures.real(p, n);
                if (n >= 7 && n < 13) Minecraft.getInstance().execute(() -> { CogScreen.page = (n - 7) % 4; });
                if (n < 7 || n > 12) { p.setGameMode(GameType.SPECTATOR); aim(p, dev.stentik.ctccore.CogPictures.AT, n == 13 ? 6.5 : n > 13 ? .5 : -5.5, n == 13 ? 6 : n > 13 ? 3.4 : 8, n == 13 ? -14 : n == 14 ? 4 : n == 15 ? 30 : 15, .5, n == 13 ? 2 : n > 13 ? 5 : 5, n == 14 ? 40 : n == 15 ? 45 : 0); }
            }));
        }
        SHOTS.add(new Shot("gpon_1", 150, p -> { p.setGameMode(GameType.SPECTATOR); ponder("grand_cog", 0); }));
        for (int i = 2; i <= 7; i++) SHOTS.add(new Shot("gpon_" + i, 110, p -> { }));
        SHOTS.add(new Shot("gpoo_1", 110, p -> { Minecraft.getInstance().execute(() -> { if (Minecraft.getInstance().screen instanceof net.createmod.ponder.foundation.ui.PonderUI u) u.keyPressed(Minecraft.getInstance().options.keyRight.getKey().getValue(), 0, 0); }); }));
        for (int i = 2; i <= 7; i++) SHOTS.add(new Shot("gpoo_" + i, 110, p -> { }));
        double[][] sky = { { 0, 70, 6, 90, 24, 0 }, { 0, 70, 6, 90, 32, 0 }, { 0, 90, 6, 90, 40, 0 }, { 1, 90, 6, 90, 40, 0 }, { 1, 9, 2.6, 19, 40, 1 }, { 1, 135, 12, 20, 40, 0 }, { 0, 12, 50, 40, 60, 0 }, { 1, 4.5, 5.5, 10.5, 3, 0 }, { 1, 4.5, 5.5, 10.5, 3, 0 } };
        for (int i = 0; i < sky.length; i++) {
            int n = i;
            SHOTS.add(new Shot("gsky_" + i, i == 0 ? 500 : i == 7 ? 36 : i == 8 ? 12 : 90, p -> {
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
                p.setGameMode(GameType.SPECTATOR);
                if (n == 0) dev.stentik.ctccore.CogPictures.go(p, 0, 0, 0, true);
                p.serverLevel().setDayTime(sky[n][0] == 1 ? 18000 : 6000);
                aim(p, dev.stentik.ctccore.CogPictures.AT, sky[n][1] + .5, sky[n][2], sky[n][3] + .5, .5, sky[n][4], .5);
                dev.stentik.ctccore.CogPictures.sky(p, n);
            }));
        }
        Object[][] mac = {   // which one, wait, what, camera, look at (middle of the machine), skin tab
            { 0, 200, "hint", 7.0, 4.6, 9.4, 0, 1.8, 0, -1 }, { 0, 60, "build", 6.2, 4.0, 8.4, 0, 2.2, 0, -1 },
            { 0, 110, "gear=ctccore:titanium_chestplate chip=ctccore:void_chip start", 3.6, 3.0, 6.6, 0, 2.3, 0, -1 }, { 0, 70, "", 1.2, 2.9, 4.6, 0, 2.4, 0, -1 },
            { 1, 90, "build skin=1 gear=minecraft:netherite_sword", 6.2, 4.6, 8.4, 0, 2.2, 0, -1 }, { 2, 90, "build skin=4", 6.2, 4.6, 8.4, 0, 2.2, 0, -1 },
            { 0, 40, "open", 6.2, 4.6, 8.4, 0, 2.2, 0, -1 }, { 0, 40, "paid survival open", 6.2, 4.6, 8.4, 0, 2.2, 0, 3 },
            { 4, 200, "hint", 10, 8, 15, 0, 3.0, 0, -1 }, { 4, 60, "build make=seismic_drill", 8.4, 7.2, 14.4, 0, 3.6, 0, -1 }, { 4, 90, "go", 7, 5.4, 12, 0, 3.0, 0, -1 }, { 4, 12, "progress=0.45", 4.4, 3.6, 9, 0, 2.4, 0, -1 },
            { 4, 60, "out=ctccore:seismic_drill", 7, 5.4, 12, 0, 3.0, 0, -1 },
            { 5, 60, "build skin=1 make=tunnel_bore go", 8, 6.4, 13, 0, 3.0, 0, -1 }, { 5, 12, "progress=0.5", 6, 5, 11, 0, 2.6, 0, -1 }, { 5, 40, "progress=0.93", 5, 4, 10.4, 0, 2.6, 0, -1 },
            { 6, 60, "build skin=8 make=sky_beacon go progress=0.6", 5, 4, 9, 0, 1.6, 0, -1 },
            { 4, 40, "make=seismic_drill=few open", 7, 5.4, 12, 0, 3.0, 0, -1 }, { 5, 40, "open", 7, 5.4, 12, 0, 3.0, 0, 5 }, { 3, 60, "blocks", 0, 2.6, 14.4, 0, .4, 8.5, -1 } };
        for (int i = 0; i < mac.length; i++) {
            Object[] a = mac[i];
            boolean gui = ((String) a[2]).endsWith("open");
            SHOTS.add(new Shot("mac_" + (char) ('a' + i), (int) a[1], p -> {
                p.serverLevel().setDayTime(6000);
                var mc = Minecraft.getInstance();
                if (!gui) mc.execute(() -> mc.setScreen(null));
                if (gui) { p.closeContainer(); int sk = (int) a[9]; mc.execute(() -> { if ((int) a[0] < 4) StationRenderer.nextSkin = sk; else BayScreen.nextSkin = sk; }); }
                p.server.setDifficulty(Difficulty.PEACEFUL, true);
                dev.stentik.ctccore.MachinePictures.go(p, (int) a[0], (String) a[2]);
                if (!gui) p.setGameMode(GameType.SPECTATOR);
                double[] v = new double[6];
                for (int k = 0; k < 6; k++) v[k] = ((Number) a[k + 3]).doubleValue();
                aim(p, dev.stentik.ctccore.MachinePictures.at((int) a[0]), v[0] + .5, v[1], v[2] + .5, v[3] + .5, v[4], v[5] + .5);
            }));
        }
        SHOTS.add(new Shot("zon_1", 200, p -> { p.setGameMode(GameType.SPECTATOR); p.serverLevel().setDayTime(6000); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 99999)); var q = new net.minecraft.core.BlockPos(600, 100, 600); p.serverLevel().getChunk(37, 37);
            for (int x = -8; x <= 20; x++) for (int y = -4; y <= 8; y++) for (int z = -8; z <= 20; z++) p.serverLevel().setBlock(q.offset(x, y, z), (x > 1 && x < 5 && y > 0 && y < 5 && z < 12 ? net.minecraft.world.level.block.Blocks.AIR : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState(), 2);
            Minecraft.getInstance().execute(() -> { Minecraft.getInstance().setScreen(null); int n = Zones.read("dig|Nether hall|ff7a3c|600 101 600|606 105 608\ndig|Corridor|4fc3f7|607 101 600|609 104 614\nkeep|Piston rod|ff0000|601 102 606|605 102 606\nmark|Frogport: Compost|7ed957|603 101 596|603 101 596\nnonsense"); System.out.println("CTC ZONES READ " + n); });
            aim(p, q, 3.5, 3.2, -6, 3.5, 2, 8); }));
        SHOTS.add(new Shot("zon_2", 60, p -> aim(p, new net.minecraft.core.BlockPos(600, 100, 600), -12, 16, -14, 5, 2, 7)));
        SHOTS.add(new Shot("zon_3", 40, p -> Minecraft.getInstance().execute(() -> { try { Class.forName("dev.stentik.ctccore.client.ZoneScreen"); java.lang.invoke.MethodHandles.publicLookup().findStatic(ZoneScreen.class, "open", java.lang.invoke.MethodType.methodType(void.class)).invoke(); } catch (Throwable t) { System.out.println("CTC ZONES OPEN FAILED " + t); } })));
        SHOTS.add(new Shot("tab_1", 120, p -> {
            p.awardStat(net.minecraft.stats.Stats.BLOCK_MINED.get(net.minecraft.world.level.block.Blocks.STONE), 1234); p.awardStat(net.minecraft.stats.Stats.BLOCK_MINED.get(net.minecraft.world.level.block.Blocks.GRASS_BLOCK), 77); p.awardStat(net.minecraft.stats.Stats.BLOCK_MINED.get(net.minecraft.world.level.block.Blocks.OAK_LOG), 777);
            try { var dir = p.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_STATS_DIR); java.nio.file.Files.createDirectories(dir); var id = new java.util.UUID(5, 7); p.server.getProfileCache().add(new com.mojang.authlib.GameProfile(id, "AwayFriend"));
                java.nio.file.Files.writeString(dir.resolve(id + ".json"), "{\"stats\":{\"minecraft:mined\":{\"minecraft:deepslate\":5000,\"minecraft:dirt\":10,\"minecraft:grass_block\":5},\"minecraft:custom\":{\"minecraft:play_time\":900000,\"minecraft:deaths\":42}},\"DataVersion\":3955}"); } catch (Exception e) { System.out.println("CTC TAB " + e); }
            for (var r : dev.stentik.ctccore.StatBoard.board(p.server).rows()) System.out.println("CTC TAB " + r);
            TabBoard.always = true; }));
        for (int big = 0; big < 2; big++) { boolean beyond = big == 1; SHOTS.add(new Shot("tab_" + (2 + big), 30, p -> {
            Object[][] q = { { "KingStentik", 16630, 55414, 19238, 2849, 2140, 812_000, 6820, "DEEPSLATE", 19238L, 1, "DIAMOND", 331L, 1 }, { "GigaBuch", 7088, 26500, 1073, 2112, 0, 640_000, 4140, "LOOT", 233L, 1, "SKELETONS", 209L, 1 },
                { "Gabunka", 6129, 10355, 2496, 110, 0, 210_000, 1998, "BOOKS", 132L, 1, "GARDEN", 596L, 1 }, { "Hugh_Jass121", 7139, 5768, 3138, 254, 0, 320_000, 2700, "BRED", 1048L, 1, "BOSSES", 2L, 1 } };
            var rows = new java.util.ArrayList<dev.stentik.ctccore.StatBoard.Row>();
            for (int i = 0; i < q.length; i++) rows.add(new dev.stentik.ctccore.StatBoard.Row(i == 0 ? p.getUUID() : new java.util.UUID(3, i * 77), (String) q[i][0], i < 3, new int[] { (int) q[i][1], (int) q[i][2], (int) q[i][3], (int) q[i][4], (int) q[i][5] }, (int) q[i][6], (int) q[i][7], i == 2 ? 694 : 0, java.util.List.of(
                new dev.stentik.ctccore.StatBoard.Title(dev.stentik.ctccore.StatBoard.Best.valueOf((String) q[i][8]).ordinal(), (long) q[i][9], (int) q[i][10]), new dev.stentik.ctccore.StatBoard.Title(dev.stentik.ctccore.StatBoard.Best.valueOf((String) q[i][11]).ordinal(), (long) q[i][12], (int) q[i][13]))));
            Minecraft.getInstance().execute(() -> { TabBoard.asked = System.currentTimeMillis() + 60000; TabBoard.show(new dev.stentik.ctccore.StatBoard.Board(beyond, rows)); }); })); }
        // the ore scan under a shader pack: old way (sha_a), new way (sha_b), through the real click (sha_c)
        BlockPos mo = new BlockPos(5000, -60, 5000);
        var found = new java.util.concurrent.atomic.AtomicReference<java.util.List<BlockPos>>(java.util.List.of());
        SHOTS.add(new Shot("sha_0", 200, p -> { found.set(dev.stentik.ctccore.OldOres.mine(p.serverLevel(), mo)); p.setGameMode(GameType.CREATIVE); aim(p, mo, 0.5, 6.62, 1.5, 0.5, 6.2, 12); }));
        for (int i = 0; i < 5; i++) { int n = i; SHOTS.add(new Shot("sha_a" + n, n == 0 ? 20 : 13, p -> dev.stentik.ctccore.OldOres.ores = found.get())); }
        SHOTS.add(new Shot("sha_b", 20, p -> dev.stentik.ctccore.OldOres.ores = java.util.List.of()));
        for (int i = 0; i < 5; i++) { int n = i; SHOTS.add(new Shot("sha_b" + n, n == 0 ? 20 : 13, p -> { if (n == 0) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new dev.stentik.ctccore.ChipPanel.OreScan(found.get())); })); }
        SHOTS.add(new Shot("sha_c", 260, p -> { }));
        // without shaders, by the real click: a scan, two seconds later the next one three blocks further in, a look around
        java.util.function.Consumer<ServerPlayer> click = p -> {
            var pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
            pick.set(dev.stentik.ctccore.CtcCore.CHIPS.get(), java.util.List.of(dev.stentik.ctccore.ChipType.IRON.id));
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
            p.setShiftKeyDown(true);
            dev.stentik.ctccore.Chips22.prospect(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem(p, net.minecraft.world.InteractionHand.MAIN_HAND));
            p.setShiftKeyDown(false);
            dev.stentik.ctccore.TreeFarm.say("click at z " + (p.getZ() - mo.getZ()) + ", last scan " + (p.level().getGameTime() - p.getPersistentData().getLong("ctcProspect")) + " ticks ago");
        };
        for (int pass = 0; pass < 2; pass++) {
            boolean shaders = pass == 0;
            String q = shaders ? "shc_" : "shd_";
            SHOTS.add(new Shot(q + "00", 240, p -> {
                if (!shaders) Minecraft.getInstance().execute(() -> { try { Object api = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getInstance").invoke(null); Object c = Class.forName("net.irisshaders.iris.api.v0.IrisApi").getMethod("getConfig").invoke(api); Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(c, false); } catch (Throwable t) { LOG.error("clienttest no iris switch", t); } });
                found.set(dev.stentik.ctccore.OldOres.mine(p.serverLevel(), mo)); p.setGameMode(GameType.CREATIVE); aim(p, mo, 0.5, 6.62, 1.5, 0.5, 6.2, 12);
            }));
            for (int mode = 0; mode < 3; mode++) for (int i = 0; i < 4; i++) for (int o = 0; o < 2; o++) {
                int n = i, md = mode; boolean was = o == 1;
                SHOTS.add(new Shot("tab_" + q + md + n + (was ? "o" : "n"), 45, p -> {
                    aim(p, mo, 0.5, 6.62, 1.5 + 2 * n, 0.5 + (n % 2) * 2, 6.2, 12);
                    dev.stentik.ctccore.client.Through.old = was;
                    var l = p.serverLevel();
                    Vec3 at = new Vec3(mo.getX() + 0.5, mo.getY() + 5, mo.getZ() + 4.5 + 2 * n);
                    if (md == 0) dev.stentik.ctccore.Omen.cast(l, p, null, dev.stentik.ctccore.Omen.Shape.values()[0], at, 1.4, 1.4, 0, 0xFFFF3020, 50, null, x -> { }, null);
                    else if (md == 1) { dev.stentik.ctccore.Fx.at(l, dev.stentik.ctccore.Fx.Shape.SPHERE, at.add(0, 1, 0), 0.9f, 0xFF40A0FF, 80); dev.stentik.ctccore.Fx.at(l, dev.stentik.ctccore.Fx.Shape.PILLAR, at.add(0, 0, 1), 0.5f, 0xFFFFA040, 80); }
                    Minecraft.getInstance().execute(() -> { Zones.here().clear(); if (md == 2) { int z = mo.getZ() + 4 + 2 * n; Zones.here().add(Zones.parse("mark|Test|40ff60|" + mo.getX() + " " + (mo.getY() + 5) + " " + z + "|" + mo.getX() + " " + (mo.getY() + 5) + " " + z)); Zones.here().add(Zones.parse("dig|Dig|ffb040|" + (mo.getX() + 2) + " " + (mo.getY() + 5) + " " + z + "|" + (mo.getX() + 3) + " " + (mo.getY() + 7) + " " + (z + 2))); } });
                }));
            }
            SHOTS.add(new Shot(q + "99", 260, p -> { Minecraft.getInstance().execute(() -> Zones.here().clear()); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        }
        SHOTS.add(new Shot("flo_0", 60, p -> { var l = p.serverLevel(); p.setGameMode(GameType.SPECTATOR); p.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, p.server); l.setDayTime(18000); aim(p, new BlockPos(3000, -60, 3000), -60, 70, -60, 10, 0, 10); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_1", 200, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.place(l, new BlockPos(3000, -60, 3000)); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_2", 400, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.report(l, "after 10 s"); dev.stentik.ctccore.FloodTest.fill(l); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_3", 600, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.report(l, "after 30 s"); dev.stentik.ctccore.FloodTest.fill(l); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_4", 20, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.report(l, "after 60 s"); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_5", 60, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.size(l, p); dev.stentik.ctccore.FloodTest.report(l, "range 32"); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_6", 80, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.size(l, p); dev.stentik.ctccore.FloodTest.size(l, p); dev.stentik.ctccore.FloodTest.off(l); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_7", 20, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.report(l, "4 s without power"); dev.stentik.ctccore.FloodTest.fill(l); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("flo_8", 20, p -> { var l = p.serverLevel(); dev.stentik.ctccore.FloodTest.report(l, "before breaking"); dev.stentik.ctccore.FloodTest.remove(l); dev.stentik.ctccore.FloodTest.report(l, "broken"); dev.stentik.ctccore.TreeFarm.writeLog(java.nio.file.Path.of("screenshots")); }));
        SHOTS.add(new Shot("mbn_1", 100, p -> { p.setGameMode(GameType.SPECTATOR); ponder("research_station", 0); }));
        for (int i = 2; i <= 7; i++) SHOTS.add(new Shot("mbn_" + i, 100, p -> { }));
        SHOTS.add(new Shot("mbo_1", 100, p -> ponder("chip_socket", 0)));
        for (int i = 2; i <= 8; i++) SHOTS.add(new Shot("mbo_" + i, 100, p -> { }));
        SHOTS.add(new Shot("mbp_1", 100, p -> ponder("assembly_bay", 0)));
        for (int i = 2; i <= 6; i++) SHOTS.add(new Shot("mbp_" + i, 100, p -> { }));
        SHOTS.add(new Shot("mbq_1", 100, p -> ponder("seismic_drill", 0)));
        for (int i = 2; i <= 10; i++) SHOTS.add(new Shot("mbq_" + i, 105, p -> { }));
        String[][] bars = { { "Steam Foreman", "Gale Captain", "Gear Warden", "Star Cartographer" }, { "Tide Marshal", "Eclipse Regent", "Tempest Engine", "Grand Horologist" },
                { "Siege Warden", "Lunar Sentinel", "Martian Warden", "Venusian Oracle" }, { "Solar Herald", "Null Strider", "Dune Devourer", "Caustic Brewer" },
                { "Helios Engine", "ctccore.site.wave", "ctccore.endless.wave", "entity.minecraft.wither" } };
        Object[][] ch = { { new dev.stentik.ctccore.Fx.Hud("kinetic", "Momentum", 74, 0, 0x7FD4FF, 0) },
                { new dev.stentik.ctccore.Fx.Hud("ember", "Nova", 4, 6, 0xFF8A3A, 0), new dev.stentik.ctccore.Fx.Hud("copper", "Static", 7, 0, 0xF5C542, 0), new dev.stentik.ctccore.Fx.Hud("kinetic", "Combo", 12, 0, 0x7FD4FF, 0) },
                { new dev.stentik.ctccore.Fx.Hud("kinetic", "Momentum", 640, 0, 0x7FD4FF, 0) }, { new dev.stentik.ctccore.Fx.Hud("lunar", "Moon jump", -2, 0, 0xC9D7FF, 0) }, {} };
        java.util.List<net.minecraft.server.level.ServerBossEvent> shownBars = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            int n = i;
            SHOTS.add(new Shot("hux_" + (char) ('a' + i), 110, p -> {
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.giveExperienceLevels(12);
                p.setHealth(n == 4 ? 9 : 20);
                p.removeAllEffects();
                if (n == 3) p.addEffect(new net.minecraft.world.effect.MobEffectInstance(CtcCore.OVERCLOCK, 130, 0));
                shownBars.forEach(net.minecraft.server.level.ServerBossEvent::removeAllPlayers);
                shownBars.clear();
                for (int k = 0; k < 4; k++) {
                    String name = bars[n][k];
                    var b = new net.minecraft.server.level.ServerBossEvent(name.contains(".") ? net.minecraft.network.chat.Component.translatable(name, 2) : net.minecraft.network.chat.Component.literal(name),
                            k == 1 && n < 2 ? net.minecraft.world.BossEvent.BossBarColor.PURPLE : net.minecraft.world.BossEvent.BossBarColor.RED, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
                    b.setProgress(new float[] { 0.82f, 0.55f, 0.25f, 0.95f }[k]);
                    b.addPlayer(p);
                    shownBars.add(b);
                }
                var mc = Minecraft.getInstance();
                mc.execute(() -> { mc.setScreen(null); mc.options.hideGui = false; });
                hudKeep = ch[n];
                hudRoots = n == 4;
            }));
        }
        String[][] cubes = { { "minecraft:magma_cube", "+KINETIC" }, { "minecraft:magma_cube", "+EMBER" }, { "minecraft:slime", "+LUNAR" }, { "minecraft:spider", "+VOID" }, { "minecraft:zombie", "+KINETIC" }, { "minecraft:hoglin", "+TERRA" } };
        for (int i = 0; i < cubes.length; i++) {
            int n = i;
            SHOTS.add(new Shot("cub_" + (char) ('a' + i), i == 0 ? 160 : 70, p -> { hudKeep = new Object[0]; hudRoots = false; p.setGameMode(GameType.SPECTATOR); Minecraft.getInstance().execute(() -> { Minecraft.getInstance().setScreen(null); Minecraft.getInstance().options.hideGui = true; });
                mob(p, 90 + n, cubes[n][0], cubes[n][1]); }));
        }
        SHOTS.add(new Shot("cub_t", 60, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("tips")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                super.render(g, mx, my, pt);
                String[] ids = { "assembly_bay", "lead_lining", "sky_beacon", "bore_frame" };
                for (int i = 0; i < 4; i++) g.renderComponentTooltip(font, getTooltipFromItem(minecraft, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(CtcCore.id(ids[i])))), 20 + i % 2 * 270, 30 + i / 2 * 90);
            }
        })); }));
        // builds for the base: {template, lowest corner x y z, camera xyz, target xyz}
        Object[][] bu = { { "v_nether", -16, -2, -3, 0, 2.7, 8.5, 0, 6, 31, 0 }, { "", 0, 0, 0, 0, 4.5, 14.5, 0, 9.5, 31, 0 }, { "", 0, 0, 0, 1.5, 3, 12.5, 0, 2.8, 2, 0 }, { "", 0, 0, 0, -6, 8, 9, 5, 6, 31, 0 },
                { "v_nether_cut", -16, -2, -3, 34, 15, 19, 0, 9, 19, 1 }, { "v_farm_a", -9, -1, -7, 24, 9, 32, 8, 1, 10, 2 }, { "", 0, 0, 0, 8.5, 2.2, 30, 8.5, 2.6, 10, 2 }, { "", 0, 0, 0, 20, 2.4, 23, 6, 1, 6, 2 },
                { "v_farm_b", -9, -1, -7, 26, 10, 33, 8, 3, 10, 3 }, { "", 0, 0, 0, 8.5, 1.8, 19, 8.5, 3.5, 0, 3 }, { "", 0, 0, 0, 8.5, 3, 34, 8.5, 4, 10, 3 } };
        for (int i = 0; i < bu.length; i++) {
            Object[] b = bu[i];
            SHOTS.add(new Shot("bui_" + (char) ('a' + i), ((String) b[0]).isEmpty() ? 60 : 240, p -> {
                hudKeep = new Object[0];
                hudRoots = false;
                var l = p.serverLevel();
                l.setDayTime(3000);
                p.setGameMode(GameType.SPECTATOR);
                p.removeAllEffects();
                var mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(null));
                double[] v = new double[10];
                for (int k = 1; k < 11; k++) v[k - 1] = ((Number) b[k]).doubleValue();
                int w = (int) v[9];
                BlockPos o = new BlockPos(8000 + w * 200, w < 2 ? 0 : -60, 0);
                if (!((String) b[0]).isEmpty()) {
                    BlockPos at = o.offset((int) v[0], (int) v[1], (int) v[2]);
                    for (int cx = -3; cx <= 3; cx++) for (int cz = -2; cz <= 5; cz++) l.getChunk(o.offset(cx * 16, 0, cz * 16));
                    l.getStructureManager().get(CtcCore.id((String) b[0])).orElseThrow().placeInWorld(l, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), l.random, 2);
                }
                aim(p, o, v[3], v[4], v[5], v[6], v[7], v[8]);
            }));
        }
        // the farm before and after: {template, lowest corner x y z, camera xyz, target xyz}
        Object[][] fr = { { "v_before", -8, 0, -9, 24, 15, -8, 7, 3, 14, 4 }, { "", 0, 0, 0, 9.9, 6.8, -6.5, 9.9, 5.4, 6, 4 }, { "", 0, 0, 0, -7, 9, 33, 8, 3, 12, 4 }, { "", 0, 0, 0, 17.5, 6.5, -3, 8, 4, 14, 4 }, { "v_after", -8, 0, -9, 24, 15, -8, 7, 3, 14, 5 }, { "", 0, 0, 0, 9.9, 6.8, -6.5, 9.9, 5.4, 6, 5 }, { "", 0, 0, 0, -7, 9, 33, 8, 3, 12, 5 }, { "", 0, 0, 0, 20, 8.5, -7, 8, 6, 12, 5 }, { "", 0, 0, 0, 10.5, 7.2, 24.5, 6, 5, 6, 5 } };
        for (int i = 0; i < fr.length; i++) {
            Object[] b = fr[i];
            SHOTS.add(new Shot("frm_" + (char) ('a' + i), ((String) b[0]).isEmpty() ? 60 : 240, p -> {
                hudKeep = new Object[0];
                hudRoots = false;
                var l = p.serverLevel();
                l.setDayTime(3000);
                p.setGameMode(GameType.SPECTATOR);
                p.removeAllEffects();
                var mc = Minecraft.getInstance();
                mc.execute(() -> mc.setScreen(null));
                double[] v = new double[10];
                for (int k = 1; k < 11; k++) v[k - 1] = ((Number) b[k]).doubleValue();
                int w = (int) v[9];
                BlockPos o = new BlockPos(8000 + w * 200, w < 2 ? 0 : -60, 0);
                if (!((String) b[0]).isEmpty()) {
                    BlockPos at = o.offset((int) v[0], (int) v[1], (int) v[2]);
                    for (int cx = -3; cx <= 3; cx++) for (int cz = -2; cz <= 5; cz++) l.getChunk(o.offset(cx * 16, 0, cz * 16));
                    l.getStructureManager().get(CtcCore.id((String) b[0])).orElseThrow().placeInWorld(l, at, at, new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(), l.random, 2);
                }
                aim(p, o, v[3], v[4], v[5], v[6], v[7], v[8]);
            }));
        }
        // the hall for one base: printed, hooked to a copy of its network, run
        java.nio.file.Path tf = java.nio.file.Path.of("screenshots");
        BlockPos tfo = new BlockPos(12000, -67, 0);
        SHOTS.add(new Shot("tre_00", 160, p -> { hudKeep = new Object[0]; hudRoots = false; p.setGameMode(GameType.SPECTATOR); p.serverLevel().setDayTime(4000); p.server.setDifficulty(Difficulty.PEACEFUL, true);
            p.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, p.server); aim(p, tfo, 13, 34, 40, 13, 9, 8); dev.stentik.ctccore.DavidFarm.place(p.serverLevel(), tfo); }));
        SHOTS.add(new Shot("tre_01", 160, p -> { dev.stentik.ctccore.DavidFarm.ready(); aim(p, tfo, 13, 14, 32, 13, 11, 10); dev.stentik.ctccore.TreeFarm.writeLog(tf); }));
        SHOTS.add(new Shot("dek_0", 120, p -> { dev.stentik.ctccore.DavidFarm.deko(); dev.stentik.ctccore.DavidFarm.remember(); dev.stentik.ctccore.TreeFarm.writeLog(tf); aim(p, tfo, 21, 12, 14, 21, 24, -6); }));
        double[][] dea = { { 21, 11.7, -20, 21.5, 16, 2 }, { 17.5, 26, 2, 23, 27, -20 }, { 26, 38, 2.5, 19, 20, -20 }, { 22, 11, 1.5, 21.5, 34, -14 }, { 12.5, 12.6, 20, 12.5, 12.3, -10 }, { 8, 13, -25, 1, 11.5, 0 } };
        for (int i = 0; i < dea.length; i++) { double[] v = dea[i]; SHOTS.add(new Shot("dea_" + i, 40, p -> aim(p, tfo, v[0], v[1], v[2], v[3], v[4], v[5]))); }
        double[][] look = { { 12.5, 12.6, 33, 12.5, 12.2, 10 }, { 12.5, 12.6, 21, 12.5, 12.2, 0 }, { 12.2, 12.6, 14, 4, 11.5, 6 }, { 12.8, 12.6, 14.5, 21, 11.5, 7 }, { 12.5, 12.6, 1, 22, 13, -6 }, { 12.5, 12.6, -20, 12.5, 12.2, 10 }, { 11.4, 12.6, 15, 22, 12, 21 },
                { 24, 15, 3, 14, 11, 12 }, { 0, 14, 14, 9, 11, 4 }, { 13, 40, 44, 13, 9, 2 }, { 25, 13.5, 16, 19, 12, 21 }, { 1, 14, 21, 9, 11, 14 } };
        for (int i = 0; i < look.length; i++) { double[] v = look[i]; int n = i; SHOTS.add(new Shot(String.format("tre_02_%02d", i), i == 0 ? 200 : 60, p -> { if (n == 0) dev.stentik.ctccore.DavidFarm.speeds(); aim(p, tfo, v[0], v[1], v[2], v[3], v[4], v[5]); })); }
        SHOTS.add(new Shot("tre_05", 100, p -> { dev.stentik.ctccore.DavidFarm.report("20 rpm speed"); dev.stentik.ctccore.DavidFarm.grow(); p.server.tickRateManager().setTickRate(100); aim(p, tfo, 12.5, 12.6, 21, 12.5, 12.2, 0); }));
        double[][] cams = { { 12.2, 12.6, 12, 4, 11.5, 2 }, { 12.8, 12.6, 12, 22, 12, 2 }, { 11.4, 12.6, 15, 22, 12, 21 }, { 13, 42, 40, 13, 9, -2 } };
        for (int i = 0; i < 19; i++) {
            int n = i;
            String q = String.format("%02d_", i);
            SHOTS.add(new Shot("tre_1" + q + "1", 30, p -> { dev.stentik.ctccore.DavidFarm.compare("round " + n); dev.stentik.ctccore.DavidFarm.report("round " + n); dev.stentik.ctccore.DavidFarm.base(n); dev.stentik.ctccore.DavidFarm.clear(); dev.stentik.ctccore.DavidFarm.grow();
                if (n % 5 == 4) dev.stentik.ctccore.DavidFarm.order("minecraft:oak_log", "biomeswevegone:zelkova_log", "minecraft:crimson_stem", "minecraft:warped_stem", "minecraft:oak_sapling");
                aim(p, tfo, cams[3][0], cams[3][1], cams[3][2], cams[3][3], cams[3][4], cams[3][5]); dev.stentik.ctccore.TreeFarm.writeLog(tf); }));
            SHOTS.add(new Shot("tre_1" + q + "2", 240, p -> { double[] v = cams[n % 3]; aim(p, tfo, v[0], v[1], v[2], v[3], v[4], v[5]); }));
            SHOTS.add(new Shot("tre_1" + q + "3", 260, p -> { double[] v = cams[(n + 1) % 3]; aim(p, tfo, v[0], v[1], v[2], v[3], v[4], v[5]); }));
        }
        double[][] dek = { { 21, 11.7, -20, 21.5, 16, 2 }, { 17.5, 26, 2, 23, 27, -20 }, { 26, 38, 2.5, 19, 20, -20 }, { 22, 11, 1.5, 21.5, 34, -14 }, { 12.5, 12.6, 20, 12.5, 12.3, -10 }, { 8, 13, -25, 1, 11.5, 0 }, { 1.5, 12.6, 20, 4, 11.8, -8 } };
        for (int i = 0; i < dek.length; i++) { double[] v = dek[i]; SHOTS.add(new Shot("dek_" + (i + 1), 40, p -> aim(p, tfo, v[0], v[1], v[2], v[3], v[4], v[5]))); }
        SHOTS.add(new Shot("tre_90", 40, p -> { dev.stentik.ctccore.DavidFarm.report("end"); dev.stentik.ctccore.DavidFarm.speeds(); p.server.tickRateManager().setTickRate(20); dev.stentik.ctccore.TreeFarm.writeLog(tf); }));
        BlockPos gp = new BlockPos(14000, -58, 0);
        String[] gui = { "sophisticatedstorage:iron_chest", "sophisticatedstorage:netherite_chest", "sophisticatedstorage:barrel", "sophisticatedbackpacks:backpack", "minecraft:furnace",
                "minecraft:anvil", "minecraft:enchanting_table", "minecraft:smithing_table", "minecraft:brewing_stand", "minecraft:hopper", "minecraft:dispenser", "minecraft:stonecutter", "minecraft:grindstone", "minecraft:loom",
                "minecraft:cartography_table", "minecraft:beacon", "farmersdelight:cooking_pot", "ae2:drive", "ae2:inscriber", "createaddition:portable_energy_interface", "create:stock_ticker", "createoreexcavation:vein_finder", "minecraft:crafting_table", "minecraft:chest", "create:schematicannon", "create:schematic_table" };
        SHOTS.add(new Shot("gui_00", 200, p -> { hudKeep = new Object[0]; p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); p.serverLevel().setDayTime(6000);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id("steel_helmet"))));
            for (int i = 0; i < 9; i++) p.getInventory().setItem(i * 3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, i + 1));
            for (int i = 0; i < gui.length; i++) { var id = net.minecraft.resources.ResourceLocation.parse(gui[i]); if (!BuiltInRegistries.BLOCK.containsKey(id)) { LOG.info("gui: no {}", id); continue; }
                BlockPos b = gp.offset(i * 3, 0, 0); p.serverLevel().setBlock(b.below(), Blocks.STONE.defaultBlockState(), 3); p.serverLevel().setBlock(b, BuiltInRegistries.BLOCK.get(id).defaultBlockState(), 3);
                var h = p.serverLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, b, null); if (h != null && i < 4) for (int q = 0; q < Math.min(30, h.getSlots()); q += 2) h.insertItem(q, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, q + 1), false); }
            p.serverLevel().getBlockEntity(gp.offset(12, 0, 0)).getPersistentData().putInt("ctcPower", 2);
            aim(p, gp, 0.5, 3, -4, 0.5, 0.5, 0); }));
        for (int i = 0; i < gui.length; i++) for (int v = 1; v < 2; v++) {
            int n = i, m = v;
            SHOTS.add(new Shot("gui_" + String.format("%02d", i) + "_" + "ab".charAt(v) + "_" + gui[i].replaceAll(".*:", "").replace('.', '_'), 30, p -> {
                p.closeContainer();
                BlockPos b = gp.offset(n * 3, 0, 0);
                aim(p, b, 0.5, 2.5, -2.5, 0.5, 0.5, 0);
                p.gameMode.useItemOn(p, p.serverLevel(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(b.getCenter(), net.minecraft.core.Direction.NORTH, b, false));
                var mc = Minecraft.getInstance();
                var sx = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos"); var sy = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos"); sx.setAccessible(true); sy.setAccessible(true);
                double gs = mc.getWindow().getGuiScale();
                mc.execute(() -> { try { sx.setDouble(mc.mouseHandler, n == 4 ? (mc.getWindow().getGuiScaledWidth() / 2 - 88 + 92) * gs : 5); sy.setDouble(mc.mouseHandler, n == 4 ? (mc.getWindow().getGuiScaledHeight() / 2 - 83 + 53) * gs : 5); } catch (Exception e) { LOG.error("mouse", e); } });
            }));
        }
        for (int i = 0; i < 2; i++) { int n = i; SHOTS.add(new Shot("gui_8" + i + "_small", 40, p -> { p.closeContainer(); var mc = Minecraft.getInstance(); mc.execute(() -> { mc.options.guiScale().set(4); mc.resizeDisplay(); }); BlockPos b = gp.offset(n * 3, 0, 0);
            aim(p, b, 0.5, 2.5, -2.5, 0.5, 0.5, 0); p.gameMode.useItemOn(p, p.serverLevel(), net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(b.getCenter(), net.minecraft.core.Direction.NORTH, b, false)); })); }
        SHOTS.add(new Shot("gui_82_reset", 20, p -> { p.closeContainer(); var mc = Minecraft.getInstance(); mc.execute(() -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }); }));
        SHOTS.add(new Shot("gui_85_inventory", 30, p -> { p.closeContainer(); int sl = 9; for (String id : new String[] { "selenite_ore", "solarite_ore", "sulfurite_ore", "rubrium_ore", "selenite", "solarite", "sulfurite", "raw_rubrium", "abyssal_gill", "wall_plate", "wall_foundation", "wall_gate", "wall_lamp", "wall_brass_band", "wall_copper_band", "compressed_redstone", "steel_pickaxe", "kinetic_chip" })
            p.getInventory().setItem(sl++, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id(id)))); var mc = Minecraft.getInstance(); mc.execute(() -> { p.setGameMode(GameType.SURVIVAL); mc.tell(() -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player))); }); }));
        SHOTS.add(new Shot("gui_86_creative", 40, p -> p.setGameMode(GameType.CREATIVE)));
        SHOTS.add(new Shot("gui_91_villager_b", 30, p -> { trade(p); }));
        SHOTS.add(new Shot("gux_1", 120, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); p.setGameMode(GameType.SPECTATOR); ServerLevel l = p.serverLevel(); l.setDayTime(3000); BlockPos o = new BlockPos(14400, -58, 0);
            String[] w = { "wall_foundation", "wall_foundation", "wall_plate", "wall_brass_band", "wall_plate", "wall_plate", "wall_copper_band", "wall_plate", "wall_plate" };
            for (int x = 0; x < 16; x++) for (int y = 0; y < 9; y++) { String id = y >= 1 && y <= 5 && x >= 6 && x <= 9 ? "wall_gate" : (y == 5 || y == 7) && x % 5 == 2 ? "wall_lamp" : w[y]; l.setBlock(o.offset(x, y, 0), BuiltInRegistries.BLOCK.get(dev.stentik.ctccore.CtcCore.id(id)).defaultBlockState(), 2); }
            String[] or = { "selenite", "solarite", "sulfurite", "rubrium" };
            for (int i = 0; i < 4; i++) for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) l.setBlock(o.offset(18 + i * 4 + x, y, 0), (x + y) % 2 == 0 ? BuiltInRegistries.BLOCK.get(dev.stentik.ctccore.CtcCore.id(or[i] + "_ore")).defaultBlockState() : BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("northstar:" + new String[] { "moon", "mercury", "venus", "mars" }[i] + "_stone")).defaultBlockState(), 2);
            aim(p, o, 8, 4.6, -8.5, 8, 4.2, 0); }));
        SHOTS.add(new Shot("gux_2", 60, p -> aim(p, new BlockPos(14400, -58, 0), 25.5, 2.2, -6.5, 25.5, 1.4, 0)));
        SHOTS.add(new Shot("gux_3", 60, p -> aim(p, new BlockPos(14400, -58, 0), 2, 7, -26, 9, 4, 0)));
        BlockPos dp = new BlockPos(14200, -58, 0);
        for (int i = 0; i < 12; i++) {
            int n = i;
            SHOTS.add(new Shot("dsh_" + String.format("%02d", i), i % 2 == 0 ? 60 : 5, p -> {
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(null));
                p.setGameMode(GameType.SPECTATOR);
                ServerLevel l = p.serverLevel();
                l.setDayTime(n >= 10 ? 14500 : 5000);
                var st = new net.minecraft.world.phys.Vec3(1, 0, 0);
                BlockPos o = dp.offset(0, 0, 0);
                if (n == 0) { for (int x = -6; x < 16; x++) for (int y = -1; y < 8; y++) l.setBlock(o.offset(x, y, 6), Blocks.DEEPSLATE_TILES.defaultBlockState(), 2);
                    var a = net.minecraft.world.entity.EntityType.ARMOR_STAND.create(l); a.moveTo(o.getX() + 8, o.getY() + 1.2, o.getZ() + 0.5, -90, 0); a.setNoGravity(true); a.setYBodyRot(-90);
                    int q = 0; for (var es : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET })
                        a.setItemSlot(es, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id("steel_" + new String[] { "helmet", "chestplate", "leggings", "boots" }[q++])))); l.addFreshEntity(a); }
                if (n % 2 == 0) { if (n == 10) aim(p, o, 0, 2.5, 0.5, 8, 2, 0.5); else aim(p, o, 5, 2.6, -5.5, 4.5, 1.6, 0); return; }
                int k = n / 2, col = new int[] { dev.stentik.ctccore.DashFx.WIND, dev.stentik.ctccore.DashFx.WIND, dev.stentik.ctccore.DashFx.EMBER, dev.stentik.ctccore.DashFx.SHOCK, dev.stentik.ctccore.DashFx.VOID, dev.stentik.ctccore.DashFx.WIND }[k];
                var f = o.getBottomCenter();
                dev.stentik.ctccore.DashFx.burst(l, f, st, col, k == 1);
                for (int q = 0; q < 8; q++) dev.stentik.ctccore.DashFx.trail(l, f.add(q * 1.05 + 0.6, Math.sin(q / 8.0 * 2.6) * 1.2, 0), st, col, k == 1, q);
            }));
        }
        SHOTS.add(new Shot("mfs_0", 100, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); dev.stentik.ctccore.FoundryPictures.go(p, 3, "build:3 molds fill shaft turn"); aim(p, dev.stentik.ctccore.FoundryPictures.at(3), 6, 5, 12, 0.5, 5, 0); }));
        SHOTS.add(new Shot("mfs_2", 60, p -> { dev.stentik.ctccore.FoundryPictures.at(3); for (var e : dev.stentik.ctccore.FoundryPictures.at(3) == null ? java.util.List.<BlockPos>of() : BlockPos.betweenClosed(dev.stentik.ctccore.FoundryPictures.at(3).offset(-3, 0, -3), dev.stentik.ctccore.FoundryPictures.at(3).offset(3, 1, 3))) if (p.serverLevel().getBlockEntity(e) instanceof dev.stentik.ctccore.FoundryBE be) be.skin(6); }));
        SHOTS.add(new Shot("mfs_1", 60, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> FoundryScreen.nextSkin = 6); p.setGameMode(GameType.CREATIVE); dev.stentik.ctccore.FoundryPictures.go(p, 3, "build:3 molds fill shaft turn open"); aim(p, dev.stentik.ctccore.FoundryPictures.at(3), 4, 3, 6, 0.5, 3, 0); }));
        SHOTS.add(new Shot("pwf_1_near", 200, p -> furnaces(p, 0)));
        SHOTS.add(new Shot("pwf_2_far", 500, p -> furnaces(p, 1)));
        SHOTS.add(new Shot("pwf_3_back", 8, p -> furnaces(p, 2)));
        SHOTS.add(new Shot("pwf_4_screen", 3, p -> furnaces(p, 3)));
        SHOTS.add(new Shot("pwf_5_sockets", 30, p -> furnaces(p, 4)));
        BlockPos N3 = new BlockPos(4000, -58, 0);
        SHOTS.add(new Shot("mine_0", 200, p -> { p.setGameMode(GameType.CREATIVE); p.serverLevel().setDayTime(6000); aim(p, N3, 5.5, 3, -5, 0.5, 3, 4); dev.stentik.ctccore.PlanetPictures.mine35(p, N3, false); }));
        SHOTS.add(new Shot("mine_1", 100, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); p.setGameMode(GameType.SPECTATOR); aim(p, N3, 7.5, 6, -8, 0.5, 3, 4); }));
        SHOTS.add(new Shot("mine_2", 200, p -> { p.setGameMode(GameType.CREATIVE); dev.stentik.ctccore.PlanetPictures.mine35(p, N3.offset(60, 0, 0), true); var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); p.setGameMode(GameType.SPECTATOR); aim(p, N3.offset(60, 0, 0), 10.5, 9, -10, 0.5, 5, 4); }));
        SHOTS.add(new Shot("n35_30_screen", 160, p -> { p.setGameMode(GameType.CREATIVE); BlockPos b = N.offset(-40, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.screen35(p, b); }));
        SHOTS.add(new Shot("press_0", 160, p -> { p.setGameMode(GameType.SPECTATOR); BlockPos b = N.offset(-46, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.press35(p, b, 0, 0); }));
        SHOTS.add(new Shot("press_1", 160, p -> { p.setGameMode(GameType.SPECTATOR); BlockPos b = N.offset(-52, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.press35(p, b, 3, 1); }));
        SHOTS.add(new Shot("press_2", 160, p -> { p.setGameMode(GameType.SPECTATOR); BlockPos b = N.offset(-58, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.press35(p, b, 1, 2); }));
        SHOTS.add(new Shot("press_3", 160, p -> { p.setGameMode(GameType.SPECTATOR); BlockPos b = N.offset(-64, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.press35(p, b, 0, 3); }));
        SHOTS.add(new Shot("press_4", 160, p -> { p.setGameMode(GameType.SPECTATOR); BlockPos b = N.offset(-70, 0, 0); p.serverLevel().setBlock(b.offset(0, -1, 3), Blocks.STONE.defaultBlockState(), 2); aim(p, b, 0.5, 1.6, 3.5, 0.5, 0.5, 0.5); dev.stentik.ctccore.PlanetPictures.press35(p, b, 2, 4); }));
        for (int i = 0; i < 6; i++) {
            int n = i;
            SHOTS.add(new Shot("ec_" + i, i < 2 ? 500 : i == 5 ? 160 : 110, p -> dev.stentik.ctccore.PlanetPictures.crown(p, n)));
        }
        SHOTS.add(new Shot("worn_0", 60, p -> { p.setGameMode(GameType.CREATIVE); dev.stentik.ctccore.PlanetPictures.wear(p); }));
        SHOTS.add(new Shot("worn_1", 60, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(new ChipPanelScreen())); }));
        SHOTS.add(new Shot("worn_2", 60, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> {
            try {
                var f = ChipPanelScreen.class.getDeclaredField("tab");
                f.setAccessible(true);
                f.setInt(null, 1);
            } catch (Exception e) {
                LOG.info("clienttest no tab", e);
            }
        }); }));
        String[] fp = { "steel_saber", "voidsteel_sword", "martian_glaive", "tungsten_hammer" };
        SHOTS.add(new Shot("fp_000", 200, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); pose(p, null); hand = true; p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD)); mc.execute(() -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON)); }));
        for (int i = 0; i < 4; i++) for (int c = 0; c < 4; c++) {
            int n = i;
            SHOTS.add(new Shot("fp_" + (i + 1) + (c + 1) + "a", 3, p -> { WeaponSwings.test = fp[n]; Minecraft.getInstance().execute(() -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND)); }));
            SHOTS.add(new Shot("fp_" + (i + 1) + (c + 1) + "b", 1, p -> { }));
        }
        SHOTS.add(new Shot("weap_000", 200, p -> { var mc = Minecraft.getInstance(); mc.execute(() -> mc.setScreen(null)); pose(p, null); }));
        String[] arms = { "steel_saber", "titanium_blade", "voidsteel_sword", "voidsteel_battle_axe", "witherite_cleaver", "martian_glaive", "tungsten_hammer" };
        for (int i = 0; i < 7; i++) for (int c = 0; c < 4; c++) {
            int n = i, k = c;
            SHOTS.add(new Shot("weap_" + (i + 1) + (c + 1) + "a", 4, p -> {
                if (k == 0) {
                    var it = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("ctc:" + arms[n]));
                    if (it != net.minecraft.world.item.Items.AIR) p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(it));
                    else LOG.info("clienttest no item {}", arms[n]);
                    WeaponSwings.test = arms[n];
                }
                Minecraft.getInstance().execute(() -> Minecraft.getInstance().player.swing(net.minecraft.world.InteractionHand.MAIN_HAND));
            }));
            SHOTS.add(new Shot("weap_" + (i + 1) + (c + 1) + "b", 1, p -> { }));
        }
        SHOTS.add(new Shot("small_1", 160, p -> small(p, 0)));
        SHOTS.add(new Shot("small_2", 160, p -> small(p, 1)));
        SHOTS.add(new Shot("new_arena", 700, ClientSelfTest::arena));
        SHOTS.add(new Shot("sky_00_hub", 700, p -> { dev.stentik.ctccore.sky.SkyWorld.send(p); site(p, "hub", 40, 30); }));
        double[][] at = { { 22, 150, 14, 0, 120, -40 }, { 1.5, 128, -10, 4, 122, -60 }, { 14, 150, -96, 6, 130, -140 }, { 0, 152, -352, 0, 142, -400 },
                { 170, 150, 160, 215, 138, 140 }, { 322, 156, 275, 364, 142, 236 }, { -170, 150, 160, -215, 138, 140 }, { -322, 156, 277, -364, 142, 238 } };
        for (int i = 0; i < at.length; i++) {
            double[] a = at[i];
            SHOTS.add(new Shot("path_" + i, 600, p -> {
                ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
                p.server.overworld().setDayTime(5000);
                dev.stentik.ctccore.sky.SkySites.ensure(l, "hub");
                double dx = a[3] - a[0], dy = a[4] - a[1], dz = a[5] - a[2];
                p.teleportTo(l, a[0], a[1] - p.getEyeHeight(), a[2], (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            }));
        }
        String[] keys = { "t1_0", "t1_1", "t1_2", "t2_0", "t3_0", "t4_0", "t5_", "islet_1", "islet_2", "islet_3", "sloop", "frigate", "balloon", "buoy" };
        int[] far = { 62, 62, 62, 36, 42, 48, 80, 17, 18, 15, 24, 36, 12, 12 };
        for (int i = 0; i < keys.length; i++) {
            int n = i;
            SHOTS.add(new Shot("sky_" + (i < 9 ? "0" : "") + (i + 1) + "_" + keys[i], 560, p -> site(p, keys[n], far[n], n < 7 ? 22 : 12)));
        }
    }

    private ClientSelfTest() {
    }

    private static boolean hudRoots;

    @SubscribeEvent
    public static void roots(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) throws Exception {
        if (!ON || !hudRoots) return;
        var f = dev.stentik.ctccore.ChipHud.class.getDeclaredField("rootTicks");
        f.setAccessible(true);
        f.setInt(null, 40);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        for (Object h : hudKeep) ChipHud.add((dev.stentik.ctccore.Fx.Hud) h);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            if (++waiting % 60 != 0 || mc.screen == null) return;
            LOG.info("waiting on {}", mc.screen.getClass().getName());
            if (mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen ds) {
                try {
                    for (var fl : ds.getClass().getDeclaredFields()) { fl.setAccessible(true); LOG.info("clienttest disconnected: {} = {}", fl.getName(), fl.get(ds)); }
                } catch (Exception e) { LOG.error("clienttest", e); }
                mc.stop();
                return;
            }
            if (mc.screen instanceof TitleScreen && !made) {
                made = true;
                mc.createWorldOpenFlows().createFreshLevel("metro", new LevelSettings("metro", GameType.CREATIVE, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1L, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            } else for (var c : mc.screen.children()) if (c instanceof Button b && b.active && b.getMessage().getString().toLowerCase().matches(".*(know what|proceed|yes|continue|skip).*")) {
                b.onPress();
                break;
            }
            return;
        }
        if (mc.screen != null && !(shot < SHOTS.size() && SHOTS.get(shot).name.matches("pwf_[45].*|cub_t|gui_.*")) && !(mc.screen instanceof ZoneScreen || mc.screen instanceof BoreScreen || mc.screen instanceof FoundryScreen || mc.screen instanceof BayScreen || mc.screen instanceof CogScreen || mc.screen instanceof dev.stentik.ctccore.StationScreen || mc.screen instanceof ChipPanelScreen || mc.screen instanceof net.createmod.ponder.foundation.ui.PonderUI)) mc.setScreen(null);
        mc.options.hideGui = !DrillHud.hold && !hand && !(shot < SHOTS.size() && SHOTS.get(shot).name.matches("(hux|tab_).*"));
        var server = mc.getSingleplayerServer();
        if (server == null || ConceptView.filming()) return;
        SHOTS.removeIf(q -> !q.name.matches(System.getenv("CTC_SHOTS")));
        if (t == 0) {
            if (shot >= SHOTS.size()) {
                LOG.info("CTC CLIENT OK ({} pictures)", shot);
                mc.stop();
                return;
            }
            int n = shot;
            server.execute(() -> {
                try {
                    SHOTS.get(n).act.go(server.getPlayerList().getPlayers().get(0));
                } catch (Throwable e) {
                    LOG.error("clienttest FAILED {}", SHOTS.get(n).name, e);
                }
            });
        }
        int wait = SHOTS.get(shot).ticks;
        if (++t == wait) {
            ConceptView.roll();
            LOG.info("clienttest {} at {} in {}", SHOTS.get(shot).name, mc.player.blockPosition(), mc.level.dimension().location());
            Screenshot.grab(mc.gameDirectory, SHOTS.get(shot).name + ".png", mc.getMainRenderTarget(), c -> { });
        }
        if (t > wait + 4) {
            t = 0;
            shot++;
        }
    }

    /** 3.6: powered furnaces keep their look after nobody was near them for 25 s (too far to tick, still loaded). */
    private static void furnaces(ServerPlayer p, int n) {
        ServerLevel l = p.serverLevel();
        BlockPos o = new BlockPos(5200, -58, 0);
        var mc = Minecraft.getInstance();
        var bl = new net.minecraft.world.level.block.Block[] { Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.FURNACE };
        int[] power = { 1, 4, 2, 0 };
        if (n == 0) {
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            l.setDayTime(6000);
            for (int i = 0; i < 4; i++) {
                BlockPos b = o.offset(i * 2, 0, 0);
                l.setBlock(b.below(), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                l.setBlock(b, bl[i].defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, net.minecraft.core.Direction.NORTH), 3);
                if (power[i] > 0) l.getBlockEntity(b).getPersistentData().putInt("ctcPower", power[i]);
            }
        }
        if (n == 0 || n == 2) aim(p, o, 3.5, 1.5, -4, 3.5, 0.6, 0);
        if (n == 1) aim(p, o, 3.5, 6, -115, 3.5, 0.6, 0);
        if (n == 2) p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id(SteamScreens.HELMETS.iterator().next()))));
        if (n == 1 || n == 2) mc.execute(() -> mc.options.fov().set(n == 1 ? 30 : 70));
        if (n == 2) for (int i = 0; i < 4; i++)
            LOG.info("furnace {} after 25 s away: look {} (server {})", i, dev.stentik.ctccore.PowerLook.power(mc.level, o.offset(i * 2, 0, 0)), l.getBlockEntity(o.offset(i * 2, 0, 0)).getPersistentData().getInt("ctcPower"));
        if (n == 3) p.gameMode.useItemOn(p, l, net.minecraft.world.item.ItemStack.EMPTY, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(o.offset(2, 0, 0).getCenter(), net.minecraft.core.Direction.NORTH, o.offset(2, 0, 0), false));
        if (n == 4) mc.execute(() -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("sockets")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                super.render(g, mx, my, pt);
                String[] ids = { "chip_socket", "chip_socket_ii", "chip_socket_iii", "chip_socket_iv" };
                for (int i = 0; i < 4; i++) g.renderComponentTooltip(font, getTooltipFromItem(minecraft, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id(ids[i])))), 20, 30 + i * 48);
            }
        }));
    }

    private static void trade(ServerPlayer p) {
        p.closeContainer();
        var v = net.minecraft.world.entity.EntityType.VILLAGER.create(p.serverLevel());
        v.moveTo(p.getX(), p.getY(), p.getZ() + 2, 180, 0);
        v.setNoAi(true);
        v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.ARMORER).setLevel(3));
        p.serverLevel().addFreshEntity(v);
        v.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    private static void mob(ServerPlayer p, int n, String id, String name) {
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(n * 24, 0, 0);
        for (int x = -9; x <= 9; x++) for (int z = -14; z <= 14; z++) {
            l.setBlock(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            if (z == (id.endsWith("dragon") ? 14 : -14)) for (int y = 0; y < 14; y++) l.setBlock(o.offset(x, y, z), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), 2);
        }
        if (!name.contains("@")) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) l.setBlock(o.offset(x, 12, z), Blocks.STONE.defaultBlockState(), 2);
        var e = BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse(id)).create(l);
        if (!(e instanceof net.minecraft.world.entity.Mob m)) return;
        float yaw = id.endsWith("dragon") ? -30 : name.contains("@") ? Float.parseFloat(name.split("@")[1]) : -20;   // the dragon model looks the other way
        if (m instanceof net.minecraft.world.entity.monster.Slime sl) sl.setSize(3, true);
        m.moveTo(o.getX() + 0.5, o.getY() + (id.endsWith("dragon") ? 1.5 : 0), o.getZ() + 0.5, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.setPersistenceRequired();
        m.setSilent(true);
        if (name.startsWith("+")) dev.stentik.ctccore.Elites.equip(m, java.util.List.of(dev.stentik.ctccore.ChipType.valueOf(name.substring(1))), true);
        else if (!name.isEmpty()) m.setCustomName(net.minecraft.network.chat.Component.literal(name.split("@")[0]));
        if (name.startsWith("Sail")) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
        if (id.endsWith("skeleton")) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
        if (id.endsWith("vindicator")) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(name.startsWith("Gear") ? net.minecraft.world.item.Items.IRON_AXE : net.minecraft.world.item.Items.IRON_SWORD));
        if (id.endsWith("husk") || id.endsWith("vindicator") || id.endsWith("skeleton") || id.endsWith("zombie")) m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 99999, 0, false, false));
        l.addFreshEntity(m);
        double h = Math.min(m.getBbHeight(), 5), d = id.endsWith("dragon") ? 13 : h * 1.0 + m.getBbWidth() * 0.5 + 0.7;
        if (id.endsWith("dragon")) aim(p, o, 4.5, 5, -10.5, 0.5, 3, 0.5);
        else aim(p, o, 0.5, h * 0.62 + 0.2, 0.5 + d, 0.5, h * 0.52, 0.5);
    }

    /** A champion between two of its mobs, in its own arena. */
    private static void drillMobs(ServerPlayer p, String place, int n, int turn) {
        GeoMobRenderer.show = place;
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(n * 24, 0, turn == 0 ? 80 : 120);
        net.minecraft.world.level.block.Block floor = switch (place) {
            case "moon" -> Blocks.LIGHT_GRAY_CONCRETE_POWDER; case "mars" -> Blocks.RED_SANDSTONE; case "venus" -> Blocks.SMOOTH_SANDSTONE;
            case "mercury" -> Blocks.SMOOTH_BASALT; case "end" -> Blocks.END_STONE; default -> Blocks.MOSS_BLOCK; };
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            l.setBlock(o.offset(x, -1, z), floor.defaultBlockState(), 2);
            if (z == -10) for (int y = 0; y < 14; y++) l.setBlock(o.offset(x, y, z), Blocks.GRAY_CONCRETE.defaultBlockState(), 2);
        }
        var kinds = new dev.stentik.ctccore.CtcGeoMob.Kind[] { dev.stentik.ctccore.CtcGeoMob.Kind.SIEGE_WARDEN, dev.stentik.ctccore.CtcGeoMob.Kind.DRILL_BREAKER, dev.stentik.ctccore.CtcGeoMob.Kind.RIFT_DISRUPTOR };
        double[][] at = { { 0.5, -1 }, { -2.4, 0.8 }, { 3.1, 0.8 } };
        for (int i = 0; i < 3; i++) {
            net.minecraft.world.entity.Mob m = (net.minecraft.world.entity.Mob) dev.stentik.ctccore.GeoMobs.TYPES.get(kinds[i]).get().create(l);
            float yaw = turn + (i == 0 ? -10 : i == 1 ? -25 : 22);
            m.moveTo(o.getX() + at[i][0], o.getY(), o.getZ() + at[i][1], yaw, 0);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setPersistenceRequired();
            m.setSilent(true);
            m.addTag("ctc_rift_champion");
            l.addFreshEntity(m);
        }
        aim(p, o, 0.5, 2.3, 5.4, 0.4, 1.7, 0);
    }

    /** The own player from the front, in the middle of a move. */
    private static void pose(ServerPlayer p, dev.stentik.ctccore.PlayerMoves.Move m) {
        if (m != null) {
            dev.stentik.ctccore.PlayerMoves.play(p, m);
            return;
        }
        ServerLevel l = p.serverLevel();
        LOG.info("clienttest punchy moves {} packs {}", net.neoforged.fml.ModList.get().isLoaded("punchy_moves"), Minecraft.getInstance().getResourcePackRepository().getSelectedIds());
        BlockPos o = M.offset(0, 0, 400);
        ground(l, o, "moon");
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
        p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_LEGGINGS));
        p.teleportTo(l, o.getX() + 0.5, o.getY(), o.getZ() + 2.5, 20, 6);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
    }

    /** The bore goes on behind the four pieces of the metro. */
    private static void bore(ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        ServerLevel l = p.serverLevel();
        for (int x = -10; x <= 22; x++) for (int y = -3; y <= 9; y++) for (int z = 68; z <= 100; z++)
            l.setBlock(T.offset(x, y, z), ((x * 31 + y * 17 + z * 7) % 11 == 0 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState(), 18);
        dev.stentik.ctccore.TunnelBore.demo(l, T.offset(-8, 10, 70), T.offset(0, 0, 51), T.offset(12, 7, 67), net.minecraft.core.Direction.SOUTH, T.offset(12, 0, 68), 0);
        aim(p, T, 6.5, 3.4, 54, 6.5, 4.0, 69);
    }

    /** 3.3: the bore "stretched": three pieces of tunnel already built, one long side cut open. */
    private static void boreLong(ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        ServerLevel l = p.serverLevel();
        for (int x = -34; x <= 20; x++) for (int y = -3; y <= 11; y++) for (int z = 66; z <= 136; z++) {
            boolean rock = y < 0 || z >= 68 && x >= 0 && y <= 9 || z > 122 && x >= -6 && y <= 9;
            l.setBlock(T.offset(x, y, z), !rock ? Blocks.AIR.defaultBlockState() : y == -1 && x < 0 ? Blocks.GRASS_BLOCK.defaultBlockState()
                    : ((x * 31 + y * 17 + z * 7) % 11 == 0 ? Blocks.TUFF : Blocks.DEEPSLATE).defaultBlockState(), 18);
        }
        for (int k = 1; k <= 3; k++) for (int z = 51; z <= 67; z++) for (int x = 0; x <= 12; x++) for (int y = 0; y <= 7; y++)
            l.setBlock(T.offset(x, y, z + 17 * k), x <= 4 && y > 0 ? Blocks.AIR.defaultBlockState() : l.getBlockState(T.offset(x, y, z)), 18);
        for (int z = 72; z <= 118; z += 6) l.setBlock(T.offset(4, 5, z), Blocks.LIGHT.defaultBlockState(), 18);
        dev.stentik.ctccore.TunnelBore.demo(l, T.offset(1, 1, 71), T.offset(0, 0, 51), T.offset(12, 7, 67), net.minecraft.core.Direction.SOUTH, T.offset(12, 0, 68), 51);
        aim(p, T, -21, 6.2, 94, 5, 2.6, 94.5);
    }

    /** The parts of the bore in item frames, and the steps of its assembly. */
    private static void parts(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        BlockPos w = T.offset(-20, 40, 60);
        String[] ids = { "cutter_head", "void_chamber", "placer_array", "plan_reader", "drive_unit", "bore_frame", "tunnel_bore" };
        for (int x = -1; x <= 7; x++) for (int y = -1; y <= 1; y++) l.setBlock(w.offset(x, y, 0), Blocks.POLISHED_ANDESITE.defaultBlockState(), 18);
        for (int i = 0; i < 7; i++) {
            var f = new net.minecraft.world.entity.decoration.GlowItemFrame(l, w.offset(i, 0, -1), net.minecraft.core.Direction.NORTH);
            f.setItem(new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id(ids[i]))), false);
            l.addFreshEntity(f);
        }
        p.connection.teleport(w.getX() + 3.5, w.getY() - 1.1, w.getZ() - 5.2, 0, 0);
    }


    /** A bore on open ground that shows what it would build. */
    private static void ghost(ServerPlayer p, boolean first) {
        ServerLevel l = p.serverLevel();
        if (first) {
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(5000);
            Minecraft.getInstance().execute(() -> {
                Minecraft.getInstance().setCameraEntity(Minecraft.getInstance().player);
                Minecraft.getInstance().options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            });
            for (int x = -30; x <= 30; x++) for (int z = -30; z <= 40; z++) l.setBlock(G.offset(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState(), 18);
            l.setBlock(G.above(), dev.stentik.ctccore.CreateMachines.BORE.get().defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.SOUTH), 3);
            l.setBlock(G.above(2), Blocks.BARREL.defaultBlockState(), 3);
            aim(p, G, -16, 9, -6, 2, 3, 9);
            return;
        }
        BoreGhost.show(G.above(), new BoreGhost.Spot(-1, G.above().offset(6, 0, 1), net.minecraft.core.Direction.SOUTH));
        aim(p, G, -16, 9, -6, 2, 3, 9);
    }

    /** The ten combos, seen from a corner; the player stands in the middle of a crowd. */
    private static void duo(ServerPlayer p, dev.stentik.ctccore.sky.GadgetDuo d) {
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(0, 0, 520);
        Vec3 mid = Vec3.atBottomCenterOf(o);
        if (d == null) {
            ground(l, o, "moon");
            l.setDayTime(13400);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD));
            p.teleportTo(l, mid.x, mid.y, mid.z, 0, 0);
            var cam = new net.minecraft.world.entity.decoration.ArmorStand(l, mid.x - 8, mid.y + 6.2, mid.z - 9);
            cam.setInvisible(true);
            cam.setNoGravity(true);
            cam.setYRot(-41);
            cam.setYHeadRot(-41);
            cam.setXRot(24);
            cam.addTag("cam");
            l.addFreshEntity(cam);
            return;
        }
        for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, new net.minecraft.world.phys.AABB(o).inflate(40))) e.discard();
        dev.stentik.ctccore.Omen.cancel(p);
        p.removeAllEffects();
        p.teleportTo(l, mid.x, mid.y, mid.z, 0, 0);
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9 + 0.3, r = 4.5 + i % 3 * 1.6;
            var z = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
            z.moveTo(mid.x + Math.cos(a) * r, mid.y, mid.z + Math.sin(a) * r, l.random.nextFloat() * 360, 0);
            z.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(140);
            z.setHealth(140);
            z.setBaby(false);
            z.setPersistenceRequired();
            z.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
            l.addFreshEntity(z);
        }
        Vec3 from = mid;
        if (d == dev.stentik.ctccore.sky.GadgetDuo.SHOOTING_STAR) from = mid.add(8, 0, 6);
        d.show(p, from, mid.add(2.5, 0, 3));
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.decoration.ArmorStand && e.distanceToSqr(mid) < 400) mc.setCameraEntity(e);
        });
    }

    private static void ponder(String id, int scene) {
        var mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(dev.stentik.ctccore.CtcCore.id(id))))));
    }

    private static void boreScreen(ServerPlayer p) {
        java.util.List<net.minecraft.world.item.ItemStack> need = new java.util.ArrayList<>(), voids = new java.util.ArrayList<>();
        java.util.List<Integer> have = new java.util.ArrayList<>();
        String[] ids = { "deepslate_tiles", "stone_bricks", "polished_deepslate", "smooth_stone_slab", "iron_bars", "lantern", "waxed_copper_grate", "yellow_concrete", "deepslate_brick_stairs", "gray_concrete" };
        int[] n = { 412, 230, 120, 96, 34, 17, 34, 52, 68, 17 };
        for (int i = 0; i < ids.length; i++) {
            need.add(new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(ids[i]))));
            have.add(n[i]);
            have.add(i == 5 ? 9 : n[i] * 3);
        }
        need.add(new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("create:track"))));
        have.add(17);
        have.add(64);
        for (String id : new String[] { "cobblestone", "cobbled_deepslate", "tuff", "gravel" }) voids.add(new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(id))));
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new dev.stentik.ctccore.TunnelBore.View(p.blockPosition(), true, true, true, 34, 256, 62, "Missing: 1x Lantern.", "13 x 8, pieces of 17, going south", need, have, voids, java.util.List.of(1, 1, 0, 0), false, -1, T.offset(12, 0, 68), 0, 17, 0, "", false, java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of()));
    }

    private static dev.stentik.ctccore.CtcGeoMob geo(ServerLevel l, dev.stentik.ctccore.CtcGeoMob.Kind k, double x, double y, double z, float yaw) {
        var m = dev.stentik.ctccore.GeoMobs.TYPES.get(k).get().create(l);
        m.moveTo(x, y, z, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.setNoAi(true);
        m.setNoGravity(true);
        m.setInvulnerable(true);
        m.setPersistenceRequired();
        m.setSilent(true);
        l.addFreshEntity(m);
        return m;
    }

    private static void ground(ServerLevel l, BlockPos o, String place) {
        net.minecraft.world.level.block.Block floor = switch (place) {
            case "moon" -> Blocks.LIGHT_GRAY_CONCRETE_POWDER; case "mars" -> Blocks.RED_SANDSTONE; case "venus" -> Blocks.SMOOTH_SANDSTONE;
            case "mercury" -> Blocks.SMOOTH_BASALT; case "end" -> Blocks.END_STONE; default -> Blocks.MOSS_BLOCK; };
        for (int x = -16; x <= 16; x++) for (int z = -10; z <= 14; z++) {
            l.setBlock(o.offset(x, -1, z), floor.defaultBlockState(), 2);
            if (z == -10) for (int y = 0; y < 14; y++) l.setBlock(o.offset(x, y, z), Blocks.GRAY_CONCRETE.defaultBlockState(), 2);
        }
    }

    /** All six new kinds of one place. */
    private static void deep(ServerPlayer p, String place, int n) {
        GeoMobRenderer.show = place;
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(n * 40, 0, 280);
        ground(l, o, place);
        var K = dev.stentik.ctccore.CtcGeoMob.Kind.values();
        double[][] at = { { -3.4, 2.6, -14 }, { 2.9, 1.4, 20 }, { -0.3, 3.0, -4 }, { -4.6, -2.4, -22 }, { 0.2, -1.6, 0 }, { 5.0, -2.8, 18 } };
        for (int i = 0; i < 6; i++) geo(l, K[7 + i], o.getX() + 0.5 + at[i][0], o.getY() + (i == 2 ? 1 : 0), o.getZ() + 0.5 + at[i][1], (float) at[i][2]);
        aim(p, o, 0.5, 2.7, 6.6, 0.5, 1.5, 0);
    }

    private static void mini(ServerPlayer p, int n) {
        ServerLevel l = p.serverLevel();
        String place = new String[] { "mars", "end", "wilds" }[n];
        GeoMobRenderer.show = place;
        BlockPos o = M.offset(n * 40, 0, 330);
        ground(l, o, place);
        var K = dev.stentik.ctccore.CtcGeoMob.Kind.values();
        var m = geo(l, K[10 + n], o.getX() + 0.5, o.getY(), o.getZ() - 5.5, 0);
        m.playSpecial();
        var mid = m.position();
        var D = dev.stentik.ctccore.Omen.DANGER;
        var S = dev.stentik.ctccore.Omen.Shape.values();
        if (n == 0) dev.stentik.ctccore.Omen.cast(l, p, null, S[3], mid, 17, 3.4, 0, D, 110, null, q -> { }, null);
        if (n == 1) {
            dev.stentik.ctccore.Omen.cast(l, p, null, S[0], mid, 4, 0, 0, dev.stentik.ctccore.Omen.SAFE, 110, null, q -> { }, null);
            dev.stentik.ctccore.Omen.cast(l, p, null, S[1], mid, 4, 13, 0, D, 110, null, q -> { }, null);
        }
        if (n == 2) dev.stentik.ctccore.Omen.cast(l, p, null, S[2], mid, 9, 42, 0, D, 110, null, q -> { }, null);
        aim(p, o, 4.2, 4.0, 1.6, 0.5, 1.3, -4.6);
    }

    private static void rift(ServerPlayer p, int n, boolean first) {
        GeoMobRenderer.show = null;
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(n * 90, 0, 460);
        if (first) {
            for (int x = -40; x <= 40; x++) for (int z = -40; z <= 40; z++) {
                int up = (int) Math.round(1.6 * Math.sin(x * 0.17 + n) + 1.6 * Math.cos(z * 0.15 + n * 2) + Math.max(0, Math.hypot(x, z) - 24) * 0.12);
                for (int y = 8; y <= 12 + up; y++) l.setBlock(o.offset(x, y, z), (y == 12 + up ? (Math.floorMod(x * 7 + z * 13, 9) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK) : Blocks.STONE).defaultBlockState(), 2);
            }
            var r = new dev.stentik.ctccore.Rifts.Rift();
            r.x = o.getX();
            r.z = o.getZ();
            r.runs = 3;
            r.kind = dev.stentik.ctccore.RiftKind.values()[n];
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) l.getChunk((r.x >> 4) + x, (r.z >> 4) + z);
            var data = dev.stentik.ctccore.Rifts.get(l);
            data.list.add(r);
            dev.stentik.ctccore.Rifts.build(l, data, r);
            l.setBlock(r.core().above(), BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("ctccore:seismic_drill")).defaultBlockState(), 3);
            look(p, l, o.above(12), new double[] { 19, 14, 18 }, 2);
        } else look(p, l, o.above(12), n == 1 ? new double[] { 13, 7, 0.5 } : new double[] { 9, 4, 12 }, n == 1 ? 1 : 3);
    }

    private static net.minecraft.server.level.ServerBossEvent hudBar;

    private static void hud(ServerPlayer p, int state, int wave, int integrity, int next, int enemies, float champ, boolean hit, String line, int color) {
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(0, 0, 80);
        var drill = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("ctccore:seismic_drill")).defaultBlockState();
        l.setBlock(o.offset(6, 0, -3), drill, 2);
        aim(p, o, 0.5, 2.3, 6.4, 1.4, 2.4, 0);
        DrillHud.hold = true;
        if (hudBar == null) hudBar = new net.minecraft.server.level.ServerBossEvent(net.minecraft.network.chat.Component.literal("Seismic Drill"),
                net.minecraft.world.BossEvent.BossBarColor.YELLOW, net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
        if (state == 0) hudBar.addPlayer(p);
        else hudBar.removePlayer(p);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new dev.stentik.ctccore.DrillInfo(state, enemies == 6 ? o.offset(40, 0, -30) : o.offset(6, 0, -3), wave, 6, integrity, next, enemies, champ, hit, line, color));
    }

    private static void endPortal(ServerPlayer p, boolean go) {
        DrillHud.hold = false;
        ServerLevel l = p.serverLevel();
        BlockPos o = M.offset(0, 0, 160);
        if (go) {
            var e = new net.minecraft.world.entity.item.ItemEntity(l, o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5, new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("ctccore:astral_key"))));
            e.setDeltaMovement(0, 0, 0);
            l.addFreshEntity(e);
            return;
        }
        l.setDayTime(18000);
        for (int x = -9; x <= 9; x++) for (int z = -9; z <= 9; z++) {
            l.setBlock(o.offset(x, -1, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            if (z == -9 || x == -9 || x == 9) for (int y = 0; y < 9; y++) l.setBlock(o.offset(x, y, z), ((x * 7 + y * 5 + z * 3) % 4 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState(), 2);
        }
        for (int[] t : new int[][] { { -6, -6 }, { 6, -6 }, { -6, 4 }, { 6, 4 } }) l.setBlock(o.offset(t[0], 0, t[1]), Blocks.SOUL_LANTERN.defaultBlockState(), 2);
        var frame = Blocks.END_PORTAL_FRAME.defaultBlockState().setValue(net.minecraft.world.level.block.EndPortalFrameBlock.HAS_EYE, true);
        for (int i = -1; i <= 1; i++) {
            l.setBlock(o.offset(i, 0, -2), frame, 2);
            l.setBlock(o.offset(i, 0, 2), frame, 2);
            l.setBlock(o.offset(-2, 0, i), frame, 2);
            l.setBlock(o.offset(2, 0, i), frame, 2);
            for (int k = -1; k <= 1; k++) l.setBlock(o.offset(i, 0, k), Blocks.END_PORTAL.defaultBlockState(), 2);
        }
        aim(p, o, 1.2, 3.4, 7.2, 0.4, 2.0, 0);
    }

    private static final dev.stentik.ctccore.sky.SkyBoss.Trial[] TRIALS = dev.stentik.ctccore.sky.SkyBoss.Trial.values();

    /** From outside, over the way in. */
    private static void high(ServerPlayer p, int n) {
        ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        dev.stentik.ctccore.sky.SkySites.ensure(l, n == 5 ? "harbour" : TRIALS[n].site);
        BlockPos c = n == 5 ? new BlockPos(0, 186, 0) : TRIALS[n].centre();
        double[][] from = { { -62, 24, 30 }, { 32, 28, -62 }, { 62, 22, 34 }, { -84, 30, 38 }, { 78, 26, 34 }, { 30, 20, 40 } };
        double up = n == 3 ? 34 : n == 4 ? 20 : n == 5 ? 6 : 12;
        look(p, l, c, from[n], up);
    }

    private static void look(ServerPlayer p, ServerLevel l, BlockPos c, double[] f, double up) {
        double dx = -f[0], dy = up - f[1], dz = -f[2];
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(l, c.getX() + f[0], c.getY() + f[1] - p.getEyeHeight(), c.getZ() + f[2], (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static net.minecraft.world.entity.Mob actor;

    private static void highBoss(ServerPlayer p, int n, int k) {
        ServerLevel l = p.serverLevel();
        BlockPos c = TRIALS[n].centre();
        var mid = net.minecraft.world.phys.Vec3.atBottomCenterOf(c.above());
        double[][] dir = { { -1, 0 }, { 0, -1 }, { 1, 0 }, { -1, 0 }, { 1, 0 } };
        double[] d = dir[n];
        float face = (float) Math.toDegrees(Math.atan2(-d[0], d[1]));
        if (k == 0) {
            if (actor != null) actor.discard();
            var m = net.minecraft.world.entity.EntityType.VINDICATOR.create(l);
            actor = m;
            m.moveTo(mid.x, mid.y, mid.z, face, 0);
            m.setYHeadRot(face);
            m.setYBodyRot(face);
            m.setNoAi(true);
            m.setInvulnerable(true);
            m.setPersistenceRequired();
            m.setSilent(true);
            m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(TRIALS[n].tier == 3 ? 1.45 : 1.2);
            m.setCustomName(net.minecraft.network.chat.Component.literal(TRIALS[n].boss));
            m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            l.addFreshEntity(m);
            double s = TRIALS[n].tier == 3 ? 5.4 : 4.4;
            look(p, l, c, new double[] { d[0] * s + d[1] * 1.6, 2.7, d[1] * s - d[0] * 1.6 }, TRIALS[n].tier == 3 ? 2.6 : 2.2);
            return;
        }
        look(p, l, c, new double[] { d[0] * 17 + d[1] * 5, 11, d[1] * 17 - d[0] * 5 }, 1);
        var DANGER = dev.stentik.ctccore.Omen.DANGER;
        var C = dev.stentik.ctccore.Omen.Shape.CIRCLE;
        var L = dev.stentik.ctccore.Omen.Shape.LINE;
        java.util.function.BiConsumer<Object[], Integer> cast = (o, w) -> dev.stentik.ctccore.Omen.cast(l, p, null, (dev.stentik.ctccore.Omen.Shape) o[0], mid.add((double) o[1], 0, (double) o[2]), (double) o[3], (double) o[4], (double) o[5], (int) o[6], w, null, q -> { }, null);
        dev.stentik.ctccore.Omen.play(actor, new dev.stentik.ctccore.Omen.Move[] { dev.stentik.ctccore.Omen.Move.CAST, dev.stentik.ctccore.Omen.Move.SLAM, dev.stentik.ctccore.Omen.Move.POINT, dev.stentik.ctccore.Omen.Move.SPIN, dev.stentik.ctccore.Omen.Move.SWEEP }[n], 75);
        switch (n) {
            case 0 -> {
                double[][] st = { { -12, -9 }, { -4, 10 }, { 6, -11 }, { 12, 7 }, { -15, 5 } };
                for (int i = 0; i < 4; i++) {
                    double ax = st[i][0], az = st[i][1], bx = st[i + 1][0], bz = st[i + 1][1];
                    cast.accept(new Object[] { L, ax, az, Math.hypot(bx - ax, bz - az), 2.2, Math.toDegrees(Math.atan2(-(bx - ax), bz - az)), DANGER }, 80);
                }
                for (double[] q : st) cast.accept(new Object[] { C, q[0], q[1], 2.8, 0.0, 0.0, DANGER }, 90);
            }
            case 1 -> {
                cast.accept(new Object[] { dev.stentik.ctccore.Omen.Shape.WAVE, 0.0, 0.0, 26.0, 46.0, 0.0, 0xFF6FE8FF }, 40);
                for (double[] q : new double[][] { { -13, -6 }, { 10, -12 }, { 14, 6 }, { -9, 12 } }) cast.accept(new Object[] { C, q[0], q[1], 2.4, 0.0, 0.0, DANGER }, 80);
            }
            case 2 -> cast.accept(new Object[] { dev.stentik.ctccore.Omen.Shape.CONE, 0.0, 0.0, 23.5, 90.0, 180.0, DANGER }, 85);
            case 3 -> {
                for (int a = 0; a < 4; a++) cast.accept(new Object[] { L, 0.0, 0.0, 22.0, 1.8, a * 90 + 30.0, DANGER }, 80);
                cast.accept(new Object[] { C, -13.0, 9.0, 4.5, 0.0, 0.0, 0xFF6FD8FF }, 85);
            }
            default -> {
                for (int a : new int[] { 0, 2, 5, 6, 9 }) cast.accept(new Object[] { dev.stentik.ctccore.Omen.Shape.CONE, 0.0, 0.0, 22.5, 15.0, a * 30.0, DANGER }, 70 + a * 6);
            }
        }
    }

    private static void small(ServerPlayer p, int row) {
        ServerLevel l = p.server.overworld();
        BlockPos o = M.offset(row * 40, 0, 220);
        for (int x = -12; x <= 12; x++) for (int z = -10; z <= 10; z++) {
            l.setBlock(o.offset(x, -1, z), (row == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.SMOOTH_QUARTZ).defaultBlockState(), 2);
            if (z == -10) for (int y = 0; y < 12; y++) l.setBlock(o.offset(x, y, z), Blocks.GRAY_CONCRETE.defaultBlockState(), 2);
        }
        String[][] names = { { "Star Gazer", "Orbit Drone", "Pressure Diver", "Harpooner", "Umbral Acolyte" }, { "Solar Sentry", "Volt Hound", "Coil Trooper", "Hour Hand", "Broken Minute" } };
        String[][] ids = { { "skeleton", "vex", "husk", "skeleton", "husk" }, { "skeleton", "spider", "husk", "husk", "vex" } };
        for (int i = 0; i < 5; i++) {
            var m = (net.minecraft.world.entity.Mob) BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.withDefaultNamespace(ids[row][i])).create(l);
            float yaw = (i - 2) * -9f;
            m.moveTo(o.getX() + 0.5 + (i - 2) * 1.9, o.getY() + (ids[row][i].equals("vex") ? 1 : 0), o.getZ() + 0.5 + Math.abs(i - 2) * 0.4, yaw, 0);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
            m.setNoAi(true);
            m.setNoGravity(true);
            m.setInvulnerable(true);
            m.setPersistenceRequired();
            m.setSilent(true);
            m.setCustomName(net.minecraft.network.chat.Component.literal(names[row][i]));
            if (ids[row][i].equals("skeleton")) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
            l.addFreshEntity(m);
        }
        p.teleportTo(l, o.getX(), o.getY() + 2, o.getZ() + 6, 180, 0);
        aim(p, o, 0.5, 2.0, 6.6, 0.5, 1.1, 0);
    }

    private static void team(ServerPlayer p, String site, String minion, String boss) {
        ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        dev.stentik.ctccore.sky.SkySites.ensure(l, site);
        BlockPos c = null;
        for (var s : dev.stentik.ctccore.sky.SkySites.near(0, 0, 600)) if (s.key().equals(site)) c = new BlockPos(s.x(), s.y() + 30, s.z());
        while (l.getBlockState(c.below()).isAir() && c.getY() > 100) c = c.below();
        Object[][] at = { { 0.5, -0.5, 0f, boss }, { -2.6, 0.8, -20f, minion }, { 3.6, 0.8, 20f, minion } };
        for (Object[] a : at) {
            String name = (String) a[3];
            net.minecraft.world.entity.Mob m = (name == boss ? net.minecraft.world.entity.EntityType.VINDICATOR : name.startsWith("Cog") ? net.minecraft.world.entity.EntityType.SPIDER
                    : name.startsWith("Sail") ? net.minecraft.world.entity.EntityType.SKELETON : net.minecraft.world.entity.EntityType.HUSK).create(l);
            float yaw = (float) a[2];
            m.moveTo(c.getX() + (double) a[0], c.getY(), c.getZ() + (double) a[1], yaw, 0);
            m.setYHeadRot(yaw);
            m.setYBodyRot(yaw);
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.setCustomName(net.minecraft.network.chat.Component.literal(name));
            if (name.startsWith("Sail")) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
            l.addFreshEntity(m);
        }
        double x = c.getX() + 1.4, y = c.getY() + 1.9, z = c.getZ() + 4.6, dx = c.getX() + 0.5 - x, dy = c.getY() + 1.4 - y, dz = c.getZ() - z;
        p.teleportTo(l, x, y - p.getEyeHeight(), z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    /** Three Boiler Stokers in the Brass Foundry. */
    private static void arena(ServerPlayer p) {
        ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        dev.stentik.ctccore.sky.SkySites.ensure(l, "t1_0");
        BlockPos c = null;
        for (var s : dev.stentik.ctccore.sky.SkySites.near(0, -420, 60)) if (s.key().equals("t1_0")) c = new BlockPos(s.x(), s.y() + 30, s.z());
        while (l.getBlockState(c.below()).isAir() && c.getY() > 100) c = c.below();
        double[][] at = { { 0.5, 0.5, -15 }, { -3.5, -2, 10 }, { 4, -3, -40 } };
        for (double[] a : at) {
            var m = net.minecraft.world.entity.EntityType.HUSK.create(l);
            m.moveTo(c.getX() + a[0], c.getY(), c.getZ() + a[1], (float) a[2], 0);
            m.setYHeadRot((float) a[2]);
            m.setYBodyRot((float) a[2]);
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.setCustomName(net.minecraft.network.chat.Component.literal("Boiler Stoker"));
            l.addFreshEntity(m);
            LOG.info("clienttest arena mob at {}", m.position());
        }
        double x = c.getX() + 2.2, y = c.getY() + 2.4, z = c.getZ() + 5.2, dx = c.getX() + 0.3 - x, dy = c.getY() + 1.5 - y, dz = c.getZ() - 1 - z;
        p.teleportTo(l, x, y - p.getEyeHeight(), z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void site(ServerPlayer p, String key, int far, int pitch) {
        ServerLevel l = p.server.getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        dev.stentik.ctccore.sky.SkySites.Site s = null;
        for (var c : dev.stentik.ctccore.sky.SkySites.near(0, 0, 3000)) {
            boolean fixed = c.key().equals(key) || key.equals("t5_") && c.key().startsWith("t5_");
            if (fixed) dev.stentik.ctccore.sky.SkySites.ensure(l, c.key());
            if (s == null && (fixed || c.template().endsWith(key))) s = c;
        }
        if (s == null) {
            LOG.info("clienttest no site {}", key);
            return;
        }
        double x = s.x(), z = s.z(), h = l.getStructureManager().get(CtcCore.id(s.template())).map(q -> q.getSize().getY()).orElse(20);
        if (key.equals("t5_")) {
            x = 0;
            z = -2500;
        }
        double y = s.y() + h * 0.45, a = Math.toRadians(35), up = Math.toRadians(pitch);
        double cx = x + Math.sin(a) * far * Math.cos(up), cz = z + Math.cos(a) * far * Math.cos(up), cy = y + far * Math.sin(up);
        double dx = x - cx, dy = y - cy, dz = z - cz;
        p.teleportTo(l, cx, cy - p.getEyeHeight(), cz, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }

    private static void metro(ServerPlayer p) throws Exception {
        ServerLevel l = p.serverLevel();
        {
            p.setGameMode(GameType.SPECTATOR);
            l.setDayTime(5000);
            l.setWeatherParameters(99999, 0, false, false);
            l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.server);
            l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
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
            for (var e : l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(T).inflate(100))) e.discard();
        }
    }

    /** The given height is that of the eyes. */
    private static void aim(ServerPlayer p, BlockPos o, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        p.teleportTo(p.serverLevel(), o.getX() + x, o.getY() + y - p.getEyeHeight(), o.getZ() + z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }
}
