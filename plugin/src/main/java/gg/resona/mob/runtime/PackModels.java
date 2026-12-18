package gg.resona.mob.runtime;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Item model ids present in the bundled resource pack ({@code pack/resona-pack.zip} in the plugin jar). Mob
 * equipment and projectiles only apply a {@code resona:} item model the pack really contains, so mobs never show the
 * missing-model cube before their art ships; they fall back to the vanilla carrier item instead. Equipment assets
 * ({@code assets/resona/equipment/*.json}, mob shells) are listed the same way.
 */
public final class PackModels {

    private static final String PREFIX = "assets/resona/items/";
    private static final String EQUIPMENT = "assets/resona/equipment/";
    private volatile Set<String> models = Set.of();
    private volatile Set<String> equipment = Set.of();

    public void load(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        Set<String> eq = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) out.add(n.substring(PREFIX.length(), n.length() - 5));
                    else if (n.startsWith(EQUIPMENT) && n.endsWith(".json")) eq.add(n.substring(EQUIPMENT.length(), n.length() - 5));
                }
            } catch (Exception ex) {
                log.warning("Cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        equipment = Set.copyOf(eq);
    }

    /** Whether the bundled pack has the equipment asset {@code resona:<asset>} (worn layers, mob shells). */
    public boolean hasEquipment(String asset) {
        return asset != null && equipment.contains(asset);
    }

    public boolean has(String model) {
        return model != null && models.contains(model);
    }

    public int size() {
        return models.size();
    }
}
