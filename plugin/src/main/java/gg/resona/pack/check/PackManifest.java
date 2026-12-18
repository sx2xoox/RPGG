package gg.resona.pack.check;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * What a pack archive actually contains, read from its entry list: item model definitions
 * ({@code assets/<ns>/items/<path>.json}), equipment assets ({@code assets/<ns>/equipment/<path>.json}), fonts
 * ({@code assets/<ns>/font/<path>.json}) and tooltip styles (both {@code <style>_background.png} and
 * {@code <style>_frame.png} under {@code assets/<ns>/textures/gui/sprites/tooltip/}). Ids are {@code ns:path}.
 *
 * <p>Built from the archive that players download, so a check against it describes what they will see.
 */
public record PackManifest(Set<String> itemModels, Set<String> equipment, Set<String> fonts, Set<String> tooltipStyles,
                           boolean hasMcmeta, int minFormat, int maxFormat, int entries) {

    public static final PackManifest EMPTY = new PackManifest(Set.of(), Set.of(), Set.of(), Set.of(), false, -1, -1, 0);

    private static final String TOOLTIP_DIR = "textures/gui/sprites/tooltip/";

    public static PackManifest read(byte[] zip) throws IOException {
        Set<String> models = new TreeSet<>();
        Set<String> equipment = new TreeSet<>();
        Set<String> fonts = new TreeSet<>();
        Set<String> backgrounds = new TreeSet<>();
        Set<String> frames = new TreeSet<>();
        boolean mcmeta = false;
        int min = -1;
        int max = -1;
        int entries = 0;
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e;
            while ((e = in.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                entries++;
                String n = e.getName();
                if (n.equals("pack.mcmeta")) {
                    mcmeta = true;
                    int[] f = formats(in.readAllBytes());
                    min = f[0];
                    max = f[1];
                    continue;
                }
                if (!n.startsWith("assets/")) continue;
                int slash = n.indexOf('/', 7);
                if (slash < 0) continue;
                String ns = n.substring(7, slash);
                String rest = n.substring(slash + 1);
                if (rest.endsWith(".json")) {
                    String noExt = rest.substring(0, rest.length() - 5);
                    if (noExt.startsWith("items/")) models.add(ns + ":" + noExt.substring(6));
                    else if (noExt.startsWith("equipment/")) equipment.add(ns + ":" + noExt.substring(10));
                    else if (noExt.startsWith("font/")) fonts.add(ns + ":" + noExt.substring(5));
                } else if (rest.startsWith(TOOLTIP_DIR) && rest.endsWith(".png")) {
                    String file = rest.substring(TOOLTIP_DIR.length(), rest.length() - 4);
                    if (file.endsWith("_background")) backgrounds.add(ns + ":" + file.substring(0, file.length() - 11));
                    else if (file.endsWith("_frame")) frames.add(ns + ":" + file.substring(0, file.length() - 6));
                }
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("malformed zip entry name: " + e.getMessage(), e);
        }
        backgrounds.retainAll(frames);
        return new PackManifest(Set.copyOf(models), Set.copyOf(equipment), Set.copyOf(fonts), Set.copyOf(backgrounds),
                mcmeta, min, max, entries);
    }

    /** {@code pack.formats} / {@code min_format}+{@code max_format} / {@code pack_format}; -1 when absent. */
    static int[] formats(byte[] json) {
        try {
            JsonObject pack = JsonParser.parseString(new String(json, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("pack");
            if (pack == null) return new int[]{-1, -1};
            int min = major(pack.get("min_format"));
            int max = major(pack.get("max_format"));
            if (min < 0 && pack.has("pack_format")) min = max = major(pack.get("pack_format"));
            if (max < 0) max = min;
            return new int[]{min, max};
        } catch (RuntimeException e) {
            return new int[]{-1, -1};
        }
    }

    /** A format is a number or {@code [major, minor]}. */
    private static int major(JsonElement e) {
        if (e == null || e.isJsonNull()) return -1;
        if (e.isJsonArray()) return e.getAsJsonArray().isEmpty() ? -1 : e.getAsJsonArray().get(0).getAsInt();
        return e.getAsInt();
    }

    public boolean has(PackReference.Kind kind, String id) {
        return switch (kind) {
            case ITEM_MODEL -> itemModels.contains(id);
            case EQUIPMENT -> equipment.contains(id);
            case FONT -> fonts.contains(id);
            case TOOLTIP_STYLE -> tooltipStyles.contains(id);
            case GLYPH -> throw new IllegalArgumentException("glyphs are checked against glyphs.json");
        };
    }
}
