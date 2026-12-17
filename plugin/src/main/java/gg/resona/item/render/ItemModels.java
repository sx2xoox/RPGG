package gg.resona.item.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
 *
 * <p>The index also drives armor appearance (docs/ART.md armor design language): helmets whose item definition
 * selects on the display context are 3D head items ({@link #isHeadModel}), and {@code <model>__<class>} /
 * {@code <asset>__<class>} entries are class variants picked for the stack's holder ({@link #classModel},
 * {@link #classAsset}). Both are pure lookups in sets built once at load.
 */
public final class ItemModels {

    private static final String PREFIX = "assets/resona/items/";
    private static final String EQUIPMENT = "assets/resona/equipment/";
    /** Separator of class variants: {@code <model>__<class>} / {@code <asset>__<class>} (docs/ART.md armor section). */
    public static final String CLASS_SEPARATOR = "__";
    private static volatile Set<String> models = Set.of();
    private static volatile Set<String> equipment = Set.of();
    private static volatile Set<String> headModels = Set.of();

    private static volatile boolean loaded;

    private ItemModels() {
    }

    public static int load(InputStream pack, Logger log) {
        Set<String> out = new HashSet<>();
        Set<String> eq = new HashSet<>();
        Set<String> heads = new HashSet<>();
        if (pack != null) {
            try (ZipInputStream zin = new ZipInputStream(pack)) {
                ZipEntry e;
                while ((e = zin.getNextEntry()) != null) {
                    String n = e.getName();
                    if (n.startsWith(PREFIX) && n.endsWith(".json")) {
                        String id = n.substring(PREFIX.length(), n.length() - 5);
                        out.add(id);
                        if (id.startsWith("armor") && selectsOnDisplayContext(zin.readAllBytes())) heads.add(id);
                    } else if (n.startsWith(EQUIPMENT) && n.endsWith(".json")) {
                        eq.add(n.substring(EQUIPMENT.length(), n.length() - 5));
                    }
                }
            } catch (Exception ex) {
                log.warning("Cannot read item models from the bundled resource pack: " + ex);
            }
        }
        models = Set.copyOf(out);
        equipment = Set.copyOf(eq);
        headModels = Set.copyOf(heads);
        loaded = !models.isEmpty();
        return models.size();
    }

    /** Item definition whose root model is a {@code minecraft:select} on {@code minecraft:display_context}. */
    static boolean selectsOnDisplayContext(byte[] json) {
        try {
            JsonObject root = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject model = root.getAsJsonObject("model");
            if (model == null) return false;
            String type = model.has("type") ? model.get("type").getAsString() : "";
            String prop = model.has("property") ? model.get("property").getAsString() : "";
            return type.endsWith("select") && prop.endsWith("display_context");
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /**
     * Whether a helmet with item model {@code model} is a 3D head item: its item definition draws a different
     * model in the {@code head} display context. Such helmets are equipped without an equipment asset so the
     * client's CustomHeadLayer renders the item model on the head. False when no pack index is available.
     */
    public static boolean isHeadModel(String model) {
        return model != null && headModels.contains(model);
    }

    /** {@code <model>__<classId>} when the bundled pack has that class variant, else {@code model}. */
    public static String classModel(String model, String classId) {
        if (model == null || classId == null || classId.isEmpty()) return model;
        String v = model + CLASS_SEPARATOR + classId;
        return models.contains(v) ? v : model;
    }

    /** {@code <asset>__<classId>} when the bundled pack has that equipment asset, else {@code asset}. */
    public static String classAsset(String asset, String classId) {
        if (asset == null || classId == null || classId.isEmpty()) return asset;
        String v = asset + CLASS_SEPARATOR + classId;
        return equipment.contains(v) ? v : asset;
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
