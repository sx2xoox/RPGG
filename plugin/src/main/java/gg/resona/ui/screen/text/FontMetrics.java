package gg.resona.ui.screen.text;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.key.Key;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.NavigableSet;
import java.util.TreeMap;

/**
 * Advance widths and line fonts of the screen text faces, read from {@code screen_fonts.json} (written by
 * {@code tools/pack/build.py} from {@code resourcepack/fonts/screen/fonts.yml} and the TTF files).
 *
 * <p>Every face is a pixel font loaded by several TTF providers, one per text line; {@link Face#font(int)}
 * returns the font whose glyph tops (Hangul cap height) sit at a GUI y. Widths are exact client advances
 * in GUI pixels. Immutable and thread-safe.
 */
public final class FontMetrics {

    /** Title y the line fonts were built for (chest and anvil titles are drawn at y 6). */
    private final int originY;
    private final Map<String, Face> faces;

    private static volatile FontMetrics bundled;

    private FontMetrics(int originY, Map<String, Face> faces) {
        this.originY = originY;
        this.faces = Map.copyOf(faces);
    }

    /** One pixel-font face: advance table + line fonts. */
    public static final class Face {
        private final String id;
        private final int size;
        private final int cap;
        private final int lineHeight;
        private final NavigableMap<Integer, Key> fonts;
        private final int[] starts;
        private final int[] ends;
        private final int[] widths;

        Face(String id, int size, int cap, int lineHeight, NavigableMap<Integer, Key> fonts, int[] starts, int[] ends, int[] widths) {
            this.id = id;
            this.size = size;
            this.cap = cap;
            this.lineHeight = lineHeight;
            this.fonts = Collections.unmodifiableNavigableMap(fonts);
            this.starts = starts;
            this.ends = ends;
            this.widths = widths;
        }

        public String id() {
            return id;
        }

        /** Pixels per em. */
        public int size() {
            return size;
        }

        /** Height of a Hangul syllable above the baseline, in pixels. */
        public int cap() {
            return cap;
        }

        /** Recommended line pitch. */
        public int lineHeight() {
            return lineHeight;
        }

        /** GUI y values (glyph tops) that have a line font. */
        public NavigableSet<Integer> tops() {
            return fonts.navigableKeySet();
        }

        public boolean hasLine(int top) {
            return fonts.containsKey(top);
        }

        /** The line font whose glyph tops sit at GUI y {@code top}. */
        public Key font(int top) {
            Key k = fonts.get(top);
            if (k == null) throw new IllegalArgumentException("face '" + id + "' has no line font at y " + top + " (have " + fonts.keySet() + ")");
            return k;
        }

        /** Advance of a code point in pixels, or -1 when the font has no glyph for it. */
        public int advance(int codePoint) {
            int i = Arrays.binarySearch(starts, codePoint);
            if (i < 0) i = -i - 2;
            if (i < 0 || codePoint > ends[i]) return -1;
            return widths[i];
        }

        public boolean supports(int codePoint) {
            return advance(codePoint) >= 0;
        }

        /** Advance including the client's 1 px bold offset. Unsupported code points measure as '?'. */
        public int advance(int codePoint, boolean bold) {
            int a = advance(codePoint);
            if (a < 0) a = advance('?');
            return Math.max(0, a) + (bold ? 1 : 0);
        }

        /** Width of plain text (no styles). */
        public int width(String text) {
            return width(text, false);
        }

        public int width(String text, boolean bold) {
            int w = 0;
            for (int i = 0; i < text.length(); ) {
                int cp = text.codePointAt(i);
                w += advance(cp, bold);
                i += Character.charCount(cp);
            }
            return w;
        }
    }

    public int originY() {
        return originY;
    }

    public Face face(String id) {
        Face f = faces.get(id);
        if (f == null) throw new IllegalArgumentException("unknown screen font face '" + id + "'");
        return f;
    }

    public Face body() {
        return face("body");
    }

    public Face heading() {
        return face("heading");
    }

    /** Parses the build output format. */
    public static FontMetrics read(InputStream in) {
        try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            int origin = root.get("origin_y").getAsInt();
            Map<String, Face> faces = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("faces").entrySet()) {
                JsonObject f = e.getValue().getAsJsonObject();
                NavigableMap<Integer, Key> fonts = new TreeMap<>();
                for (Map.Entry<String, JsonElement> l : f.getAsJsonObject("fonts").entrySet()) {
                    fonts.put(Integer.parseInt(l.getKey()), Key.key(l.getValue().getAsString()));
                }
                JsonArray runs = f.getAsJsonArray("widths");
                int n = runs.size();
                int[] s = new int[n], en = new int[n], w = new int[n];
                for (int i = 0; i < n; i++) {
                    JsonArray run = runs.get(i).getAsJsonArray();
                    s[i] = run.get(0).getAsInt();
                    en[i] = run.get(1).getAsInt();
                    w[i] = run.get(2).getAsInt();
                }
                faces.put(e.getKey(), new Face(e.getKey(), f.get("size").getAsInt(), f.get("cap").getAsInt(),
                        f.get("line_height").getAsInt(), fonts, s, en, w));
            }
            return new FontMetrics(origin, faces);
        } catch (Exception ex) {
            throw new IllegalStateException("screen_fonts.json is invalid: " + ex, ex);
        }
    }

    /** The table bundled in the plugin jar (loaded once). */
    public static FontMetrics bundled() {
        FontMetrics m = bundled;
        if (m == null) {
            synchronized (FontMetrics.class) {
                m = bundled;
                if (m == null) {
                    InputStream in = FontMetrics.class.getClassLoader().getResourceAsStream("screen_fonts.json");
                    if (in == null) throw new IllegalStateException("screen_fonts.json missing from the plugin jar (run tools/pack/build.py)");
                    m = read(in);
                    bundled = m;
                }
            }
        }
        return m;
    }
}
