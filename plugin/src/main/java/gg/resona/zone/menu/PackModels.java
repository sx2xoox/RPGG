package gg.resona.zone.menu;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Item model ids present in the bundled resource pack ({@code pack/resona-pack.zip}). Waystone menu icons only point at
 * a {@code resona:} model the pack really contains and otherwise show a vanilla carrier item, so menus never show the
 * missing-model cube before the art ships.
 */
public final class PackModels {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private PackModels() {
    }

    public static void load(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) out.add(n.substring(PREFIX.length(), n.length() - 5));
                }
            } catch (Exception ex) {
                log.warning("Cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
    }

    public static boolean has(String model) {
        return model != null && models.contains(model);
    }
}
