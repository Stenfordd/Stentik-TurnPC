package dev.stentik.ctccore;

import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * 3.5.4: after a crash, or a start that failed, threads of other mods keep the dead server process alive. It holds the world locked, so the
 * next start fails, and the one after it. Once the server is gone without a normal stop, the process ends itself. The world is saved by then:
 * the server thread saves it before it ends.
 */
final class ServerExit {
    private static final int SECONDS = 10;
    private static volatile boolean stopped;

    private ServerExit() {}

    static void watch() {
        if (!FMLEnvironment.dist.isDedicatedServer()) return;
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> stopped = true); // a normal stop ends as always
        Thread t = new Thread(ServerExit::run, "CtC exit watch");
        t.setDaemon(true);
        t.start();
    }

    private static void run() {
        try {
            for (int gone = 0; !stopped; Thread.sleep(1000)) {
                gone = alive(Thread.getAllStackTraces().keySet().stream().map(Thread::getName).toList()) ? 0 : gone + 1;
                if (gone < SECONDS) continue;
                org.slf4j.LoggerFactory.getLogger(CtcCore.MODID).error("[CtC] The server is gone but its process is still running. Ending it, so the next start works.");
                Thread end = new Thread(() -> System.exit(1), "CtC exit");
                end.setDaemon(true);
                end.start();
                Thread.sleep(10000);
                Runtime.getRuntime().halt(1);
            }
        } catch (InterruptedException e) {
            // the process ends anyway
        }
    }

    /** "main" loads the game and starts the "Server thread"; with both of them gone nothing is left to run. */
    static boolean alive(java.util.Collection<String> threads) {
        return threads.contains("main") || threads.contains("Server thread");
    }
}
