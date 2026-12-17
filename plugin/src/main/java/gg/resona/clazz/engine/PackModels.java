package gg.resona.clazz.engine;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Item model ids present in the bundled resource pack ({@code pack/resona-pack.zip}). Skill icons, skill
 * effect displays and the class module's menu buttons only point at a {@code resona:} model the pack really
 * contains; until the art ships they show their vanilla carrier item instead of the missing-model cube.
 */
public final class PackModels {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private PackModels() {
    }

    /** Reads the model list from the pack zip. A null or unreadable stream leaves the index empty. */
    public static int load(InputStream pack, Logger log) {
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
        return models.size();
    }

    public static void clear() {
        models = Set.of();
    }

    public static boolean has(String model) {
        return model != null && models.contains(model);
    }

    /** {@code preferred} when the pack has it, else {@code fallback} when the pack has that, else null. */
    public static String pick(String preferred, String fallback) {
        if (has(preferred)) return preferred;
        return has(fallback) ? fallback : null;
    }
}
