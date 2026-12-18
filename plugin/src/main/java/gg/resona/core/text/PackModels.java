package gg.resona.core.text;

import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Index of the item model definitions ({@code assets/resona/items/<id>.json}) in the resource pack bundled with the
 * plugin ({@code pack/resona-pack.zip}). GUI code asks {@link #has(String)} before pointing an icon at a
 * {@code resona:} model so a client never sees the missing-model cube; the vanilla fallback material is shown until
 * the art exists. Every name asked for but absent is remembered for {@code /rpgadmin validate}.
 *
 * <p>When the pack cannot be read the index is "unknown" and every model is reported present (the pack module
 * then decides what clients receive). Thread-safe.
 */
public final class PackModels {

    public static final String PACK_RESOURCE = "pack/resona-pack.zip";
    private static final String PREFIX = "assets/resona/items/";

    private static volatile Set<String> models = Set.of();
    private static volatile boolean indexed;
    private static final Set<String> missing = Collections.synchronizedSet(new HashSet<>());

    private PackModels() {
    }

    /** Reads the model ids from a pack zip stream (closed by this method). Replaces the previous index. */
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
                if (log != null) log.warning("Cannot index item models of the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        indexed = !out.isEmpty();
        missing.clear();
    }

    /** True once a non-empty pack was indexed. */
    public static boolean indexed() {
        return indexed;
    }

    /** Whether the bundled pack defines {@code resona:<model>} (true for every name while not indexed). */
    public static boolean has(String model) {
        if (model == null || model.isEmpty()) return false;
        if (!indexed) return true;
        String id = model.startsWith("resona:") ? model.substring(7) : model;
        if (models.contains(id)) return true;
        missing.add(id);
        return false;
    }

    /** Presence check that does not record the name as missing (validators, scanners). */
    public static boolean contains(String model) {
        if (model == null || model.isEmpty()) return false;
        String id = model.startsWith("resona:") ? model.substring(7) : model;
        return !indexed || models.contains(id);
    }

    public static Set<String> names() {
        return models;
    }

    /** Model names that GUI code asked for since the last load and that the pack lacks. */
    public static Set<String> missing() {
        synchronized (missing) {
            return Set.copyOf(missing);
        }
    }
}
