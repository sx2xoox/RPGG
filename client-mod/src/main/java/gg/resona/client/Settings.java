package gg.resona.client;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** What the player last chose for the minimap (config/resona_client.properties). */
final class Settings {

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("resona_client.properties");

    boolean minimap = true;
    int zoom = 1;

    static Settings load() {
        Settings s = new Settings();
        if (Files.exists(FILE)) {
            Properties p = new Properties();
            try (Reader r = Files.newBufferedReader(FILE)) {
                p.load(r);
                s.minimap = !"false".equals(p.getProperty("minimap"));
                s.zoom = Math.clamp(Integer.parseInt(p.getProperty("zoom", "1").trim()), 0, Minimap.ZOOMS.length - 1);
            } catch (IOException | IllegalArgumentException e) {
                ResonaClient.LOG.warn("Unreadable {}, using defaults", FILE, e);
            }
        }
        return s;
    }

    void save() {
        Properties p = new Properties();
        p.setProperty("minimap", Boolean.toString(minimap));
        p.setProperty("zoom", Integer.toString(zoom));
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                p.store(w, null);
            }
        } catch (IOException e) {
            ResonaClient.LOG.warn("Could not save {}", FILE, e);
        }
    }
}
