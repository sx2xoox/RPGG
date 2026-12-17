package gg.resona.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.resona.core.text.Glyphs;
import gg.resona.core.text.Space;
import gg.resona.hud.layout.GlyphSource;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;

/**
 * Test fixture: the real bundled {@code glyphs.json} (the pack's metrics) as a {@link GlyphSource}, and a walker that
 * replays a built HUD line like the client does (pen advance per character) to report where each glyph lands.
 */
final class PackGlyphs implements GlyphSource {

    record Placed(String name, int x, int width) {
        int right() {
            return x + Math.max(0, width - 1) - 1;
        }
    }

    record Walk(List<Placed> placed, int pen, int textChars) {
        Placed first(String name) {
            for (Placed p : placed) if (p.name().equals(name)) return p;
            throw new AssertionError("glyph " + name + " not placed; placed: " + names());
        }

        List<Placed> all(String name) {
            return placed.stream().filter(p -> p.name().equals(name)).toList();
        }

        List<Placed> prefixed(String prefix) {
            return placed.stream().filter(p -> p.name().startsWith(prefix)).toList();
        }

        boolean has(String name) {
            return placed.stream().anyMatch(p -> p.name().equals(name));
        }

        List<String> names() {
            return placed.stream().map(Placed::name).toList();
        }
    }

    static final PackGlyphs INSTANCE = load();

    private final Map<String, Glyphs.Glyph> byName;
    private final Map<String, String> byChar;
    private final Set<String> hidden;

    private PackGlyphs(Map<String, Glyphs.Glyph> byName, Set<String> hidden) {
        this.byName = byName;
        this.hidden = hidden;
        this.byChar = new HashMap<>();
        for (Glyphs.Glyph g : byName.values()) byChar.putIfAbsent(g.font().asString() + "|" + g.chars(), g.name());
    }

    /** The same metrics with some glyphs removed (to test fallbacks). */
    PackGlyphs without(String... names) {
        return new PackGlyphs(byName, Set.of(names));
    }

    /**
     * The same metrics plus synthetic glyph variants {@code <name>@<variant>} (font {@code resona:hud_<variant>}, same
     * code point and advance) for every glyph whose name starts with one of {@code prefixes} — what the pack build
     * produces for a declared variant. Used for art the pack does not ship yet.
     */
    PackGlyphs withVariants(List<String> variants, String... prefixes) {
        Map<String, Glyphs.Glyph> map = new HashMap<>(byName);
        for (Glyphs.Glyph g : byName.values()) {
            if (g.name().contains("@")) continue;
            boolean match = false;
            for (String p : prefixes) match |= g.name().startsWith(p);
            if (!match) continue;
            for (String v : variants) {
                String n = g.name() + "@" + v;
                map.put(n, new Glyphs.Glyph(n, Key.key("resona", "hud_" + v), g.chars(), g.width()));
            }
        }
        return new PackGlyphs(map, hidden);
    }

    private static PackGlyphs load() {
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/glyphs.json"), StandardCharsets.UTF_8)) {
            JsonObject all = JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("glyphs");
            Map<String, Glyphs.Glyph> map = new HashMap<>();
            for (Map.Entry<String, JsonElement> e : all.entrySet()) {
                JsonObject g = e.getValue().getAsJsonObject();
                map.put(e.getKey(), new Glyphs.Glyph(e.getKey(), Key.key(g.get("font").getAsString()),
                        g.get("char").getAsString(), g.has("width") ? g.get("width").getAsInt() : 8));
            }
            return new PackGlyphs(map, Set.of());
        } catch (Exception ex) {
            throw new IllegalStateException("cannot read glyphs.json", ex);
        }
    }

    @Override
    public Glyphs.Glyph find(String name) {
        if (hidden.contains(name)) return null;
        for (String h : hidden) if (h.endsWith("*") && name.startsWith(h.substring(0, h.length() - 1))) return null;
        return byName.get(name);
    }

    Glyphs.Glyph get(String name) {
        Glyphs.Glyph g = find(name);
        if (g == null) throw new AssertionError("no glyph " + name);
        return g;
    }

    /** Replays a line; characters of non-glyph fonts advance by {@code textAdvance} (code point → px). */
    Walk walk(Component c, ToIntFunction<Integer> textAdvance) {
        List<Placed> out = new ArrayList<>();
        int[] pen = {0};
        int[] text = {0};
        walk(c, Key.key("minecraft", "default"), out, pen, text, textAdvance);
        return new Walk(out, pen[0], text[0]);
    }

    Walk walk(Component c) {
        return walk(c, cp -> {
            throw new AssertionError("unexpected text character U+" + Integer.toHexString(cp));
        });
    }

    private void walk(Component c, Key inherited, List<Placed> out, int[] pen, int[] text, ToIntFunction<Integer> adv) {
        Key font = c.font() != null ? c.font() : inherited;
        if (c instanceof TextComponent t) {
            String s = t.content();
            for (int i = 0; i < s.length(); ) {
                int cp = s.codePointAt(i);
                i += Character.charCount(cp);
                if (font.equals(Space.FONT)) {
                    if (cp >= 0xF800 && cp <= 0xF800 + 1024) pen[0] -= cp - 0xF800;
                    else if (cp >= 0xF000 && cp <= 0xF000 + 1024) pen[0] += cp - 0xF000;
                    else throw new AssertionError("bad space char U+" + Integer.toHexString(cp));
                    continue;
                }
                String name = byChar.get(font.asString() + "|" + new String(Character.toChars(cp)));
                if (name != null) {
                    Glyphs.Glyph g = byName.get(name);
                    out.add(new Placed(name, pen[0], g.width()));
                    pen[0] += g.width();
                } else {
                    text[0]++;
                    pen[0] += adv.applyAsInt(cp);
                }
            }
        }
        for (Component child : c.children()) walk(child, font, out, pen, text, adv);
    }
}
