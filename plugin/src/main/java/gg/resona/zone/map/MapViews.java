package gg.resona.zone.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pages of the world map: the projections of {@code world/map_views.yml} (shared with the painter, so pins and drawn
 * ground agree) and the placed art of {@code world/map_art.json} (written by tools/pack/gen/mapbook.py).
 * Immutable. Panel pixels, origin top-left of the 304 x 192 panel.
 */
public final class MapViews {

    /** The page of the whole continent. */
    public static final String WORLD = "world";

    /** One page: panel x = {@code midX + (x - centerX) / scale}. */
    public record View(String id, double centerX, double centerZ, double scale, double midX, double midY) {
        public double px(double x) {
            return midX + (x - centerX) / scale;
        }

        public double py(double z) {
            return midY + (z - centerZ) / scale;
        }
    }

    /** A glyph with a fixed place on its page. */
    public record Placed(String glyph, int x, int y) {
    }

    /** A written name: its glyphs from left to right and the panel area they cover. */
    public record Label(int x, int y, int width, int height, List<Placed> parts) {
    }

    /** A town: the page that writes its name, its centre and the name plate. */
    public record Town(String id, String view, double x, double z, Label name) {
    }

    public final int panelWidth, panelHeight;
    public final int winX, winY, winW, winH;
    public final int tabX, tabTop, tabPitch;
    public final int titleX;
    private final Map<String, View> views = new LinkedHashMap<>();
    private final Map<String, Town> towns = new LinkedHashMap<>();
    private final Map<String, String> lairs = new LinkedHashMap<>();
    private final Map<String, Map<String, List<Placed>>> fog = new LinkedHashMap<>();
    private final Map<String, Label> names = new LinkedHashMap<>();
    private final Map<String, List<Placed>> titles = new LinkedHashMap<>();

    private MapViews(ConfigurationSection y, JsonObject art) {
        panelWidth = y.getInt("panel.w");
        panelHeight = y.getInt("panel.h");
        winX = y.getInt("window.x");
        winY = y.getInt("window.y");
        winW = y.getInt("window.w");
        winH = y.getInt("window.h");
        JsonObject tabs = art.getAsJsonObject("tabs");
        tabX = tabs.get("x").getAsInt();
        tabTop = tabs.get("top").getAsInt();
        tabPitch = tabs.get("pitch").getAsInt();
        titleX = art.get("title_x").getAsInt();
        ConfigurationSection v = y.getConfigurationSection("views");
        for (String id : v.getKeys(false)) {
            List<Double> c = v.getDoubleList(id + ".center");
            views.put(id, new View(id, c.get(0), c.get(1), v.getDouble(id + ".scale"), winX + winW / 2.0, winY + winH / 2.0));
        }
        ConfigurationSection l = y.getConfigurationSection("lairs");
        for (String id : l.getKeys(false)) lairs.put(id, l.getString(id));
        for (Map.Entry<String, JsonElement> e : art.getAsJsonObject("town").entrySet()) {
            JsonObject t = e.getValue().getAsJsonObject();
            JsonArray at = t.getAsJsonArray("at");
            towns.put(e.getKey(), new Town(e.getKey(), t.get("view").getAsString(), at.get(0).getAsDouble(),
                    at.get(1).getAsDouble(), label(t)));
        }
        for (Map.Entry<String, JsonElement> e : art.getAsJsonObject("name").entrySet()) {
            names.put(e.getKey(), label(e.getValue().getAsJsonObject()));
        }
        for (Map.Entry<String, JsonElement> e : art.getAsJsonObject("title").entrySet()) {
            titles.put(e.getKey(), parts(e.getValue().getAsJsonArray()));
        }
        for (Map.Entry<String, JsonElement> e : art.getAsJsonObject("fog").entrySet()) {
            Map<String, List<Placed>> regions = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> r : e.getValue().getAsJsonObject().entrySet()) {
                regions.put(r.getKey(), parts(r.getValue().getAsJsonArray()));
            }
            fog.put(e.getKey(), regions);
        }
    }

    private static Placed placed(JsonObject o) {
        return new Placed(o.get("glyph").getAsString(), o.get("x").getAsInt(), o.get("y").getAsInt());
    }

    private static List<Placed> parts(JsonArray a) {
        List<Placed> out = new ArrayList<>();
        a.forEach(p -> out.add(placed(p.getAsJsonObject())));
        return List.copyOf(out);
    }

    private static Label label(JsonObject o) {
        return new Label(o.get("x").getAsInt(), o.get("y").getAsInt(), o.get("w").getAsInt(), o.get("h").getAsInt(),
                parts(o.getAsJsonArray("parts")));
    }

    public static MapViews load(Reader views, Reader art) {
        return new MapViews(YamlConfiguration.loadConfiguration(views), JsonParser.parseReader(art).getAsJsonObject());
    }

    /** Pages in tab order (the world page first). */
    public List<View> views() {
        return List.copyOf(views.values());
    }

    public View view(String id) {
        return views.get(id);
    }

    public Map<String, Town> towns() {
        return java.util.Collections.unmodifiableMap(towns);
    }

    /** Boss lairs: zone id to page id. */
    public Map<String, String> lairs() {
        return java.util.Collections.unmodifiableMap(lairs);
    }

    /** Fog pieces of a page by region. */
    public Map<String, List<Placed>> fog(String view) {
        return fog.getOrDefault(view, Map.of());
    }

    /** Region name on the world page, or null. */
    public Label regionName(String region) {
        return names.get(region);
    }

    /** The lettering on a page's title plate. */
    public List<Placed> title(String view) {
        return titles.getOrDefault(view, List.of());
    }

    /** The page showing a zone in detail: its own, its town's or lair's, the fields for the harbor's sub-zones. */
    public String pageOf(String zone) {
        if (zone == null) return WORLD;
        if (views.containsKey(zone)) return zone;
        Town t = towns.get(zone);
        if (t != null) return t.view();
        String lair = lairs.get(zone);
        if (lair != null) return lair;
        return zone.startsWith("lumen_") ? towns.get("lumen_harbor").view() : WORLD;
    }

    /** Whether a pin centred here lies inside the chart window, with room for its icon. */
    public boolean visible(double px, double py) {
        return px >= winX + 6 && px <= winX + winW - 6 && py >= winY + 6 && py <= winY + winH - 6;
    }
}
