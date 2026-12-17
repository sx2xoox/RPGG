package gg.resona.item.render;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Item model ids present in the bundled resource pack ({@code pack/resona-pack.zip}). Item stacks and forge buttons
 * point at a {@code resona:} model only when the pack has it; until the art ships they show their vanilla carrier
 * instead of the missing-model cube. When no pack is bundled (unit tests, stripped jars) every model counts as
 * present so stacks keep their model ids.
 */
public final class ItemModels {

    private static final String PREFIX = "assets/resona/items/";
    private static volatile Set<String> models = Set.of();

    private static volatile boolean loaded;

    private ItemModels() {
    }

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
        loaded = !models.isEmpty();
        return models.size();
    }

    /** Whether the bundled pack has {@code model} ({@code resona:} namespace, without it). */
    public static boolean has(String model) {
        return model != null && models.contains(model);
    }

    /** Whether a stack should carry {@code resona:<model>}: the pack has it, or no pack index is available. */
    public static boolean usable(String model) {
        return model != null && (!loaded || models.contains(model));
    }
}
