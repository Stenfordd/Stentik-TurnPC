package dev.stentik.ctccore.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.neoforged.fml.loading.FMLPaths;

/** 2.9: small client settings kept in config/ctccore-client.properties (only what the H panel switches). */
public final class ClientPrefs {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("ctccore-client.properties");
    private static Properties props;

    private ClientPrefs() {
    }

    private static Properties props() {
        if (props == null) {
            props = new Properties();
            if (Files.exists(FILE)) {
                try (Reader r = Files.newBufferedReader(FILE)) {
                    props.load(r);
                } catch (Exception ignored) {
                }
            }
        }
        return props;
    }

    public static boolean get(String key, boolean def) {
        String v = props().getProperty(key);
        return v == null ? def : Boolean.parseBoolean(v);
    }

    public static void set(String key, boolean value) {
        props().setProperty(key, Boolean.toString(value));
        try (Writer w = Files.newBufferedWriter(FILE)) {
            props.store(w, "CtC Core client settings");
        } catch (Exception ignored) {
        }
    }

    /** Brass look for crafting, furnaces and chests (needs a Steel helmet or better). */
    public static boolean steamUi() {
        return get("steam_ui", true);
    }
}
