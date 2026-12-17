package gg.resona.core.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextColor;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Runtime lookup of resource-pack glyphs.
 *
 * <p>The pack build ({@code tools/pack}) assigns every glyph a code point and writes
 * {@code glyphs.json} into the plugin resources:
 * <pre>{"font": {"hud.hp_frame": {"font":"resona:hud","char":"\uE000","width":81}, ...}}</pre>
 * Code never hard-codes code points. Unknown names resolve to an empty component and are logged once,
 * and {@code /rpgadmin validate} lists them.
 */
public final class Glyphs {

    public record Glyph(String name, Key font, String chars, int width) {
        /** Renders the glyph in white with no shadow so texture colors are preserved. */
        public Component component() {
            return Component.text(chars).font(font).color(NamedTextColor.WHITE).shadowColor(ShadowColor.none());
        }

        /** Tinted variant (texture is multiplied by the color). */
        public Component component(TextColor tint) {
            return Component.text(chars).font(font).color(tint).shadowColor(ShadowColor.none());
        }
    }

    private static volatile Map<String, Glyph> glyphs = Map.of();
    private static final Set<String> missingLogged = Collections.synchronizedSet(new java.util.HashSet<>());
    private static Logger logger = Logger.getLogger("Resona");

    private Glyphs() {
    }

    public static void load(InputStream in, Logger log) {
        logger = log;
        Map<String, Glyph> map = new HashMap<>();
        if (in != null) {
            try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
                JsonObject all = root.getAsJsonObject("glyphs");
                if (all != null) {
                    for (Map.Entry<String, JsonElement> e : all.entrySet()) {
                        JsonObject g = e.getValue().getAsJsonObject();
                        map.put(e.getKey(), new Glyph(e.getKey(), Key.key(g.get("font").getAsString()),
                                g.get("char").getAsString(), g.has("width") ? g.get("width").getAsInt() : 8));
                    }
                }
            } catch (Exception ex) {
                log.severe("Failed to read glyphs.json: " + ex);
            }
        } else {
            log.warning("glyphs.json not found in plugin jar; HUD/menus will render without textures");
        }
        glyphs = Map.copyOf(map);
        missingLogged.clear();
    }

    public static boolean has(String name) {
        return glyphs.containsKey(name);
    }

    public static Glyph get(String name) {
        Glyph g = glyphs.get(name);
        if (g == null) {
            if (missingLogged.add(name)) logger.warning("Missing glyph '" + name + "'");
            return new Glyph(name, Key.key("minecraft:default"), "", 0);
        }
        return g;
    }

    public static Component of(String name) {
        return get(name).component();
    }

    public static Set<String> names() {
        return glyphs.keySet();
    }

    public static Set<String> missing() {
        synchronized (missingLogged) {
            return Set.copyOf(missingLogged);
        }
    }
}
