package dev.stentik.ctccore.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.SelfTest31;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** CI only (CTC_CI_CLIENT): opens the world of the ship test in the real game, looks at the 3.1 things and takes pictures. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class ClientSelfTest {
    private static final boolean ON = System.getenv("CTC_CI_CLIENT") != null;
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/clienttest");
    private static final int WAIT = 100;
    private static int waiting, shot, t;

    private ClientSelfTest() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            if (++waiting % 60 != 0 || mc.screen == null) return;
            LOG.info("waiting on {}", mc.screen.getClass().getName());
            if (mc.screen instanceof TitleScreen) mc.createWorldOpenFlows().openWorld("shiptest", () -> LOG.info("world not opened"));
            else for (var c : mc.screen.children()) if (c instanceof Button b && b.active && b.getMessage().getString().toLowerCase().matches(".*(know what|proceed|yes|continue|skip).*")) {
                LOG.info("pressing {}", b.getMessage().getString());
                b.onPress();
                break;
            }
            return;
        }
        if (mc.screen != null) mc.setScreen(null);
        var server = mc.getSingleplayerServer();
        if (server == null) return;
        if (t == 0) {
            String name = SelfTest31.view(shot);
            if (name == null) {
                LOG.info("CTC CLIENT OK ({} pictures)", shot);
                mc.stop();
                return;
            }
            int n = shot;
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                try {
                    SelfTest31.look(p, n);
                } catch (Throwable e) {
                    LOG.error("CTC CLIENT FAILED", e);
                }
            });
        }
        if (++t == WAIT) {
            String name = SelfTest31.view(shot);
            Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> LOG.info("picture {}", name));
        }
        if (t > WAIT + 5) {
            t = 0;
            shot++;
        }
    }
}
