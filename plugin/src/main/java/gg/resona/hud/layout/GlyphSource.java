package gg.resona.hud.layout;

import gg.resona.core.text.Glyphs;

/**
 * Where the HUD looks up glyphs. The runtime source reads {@code glyphs.json} ({@link Glyphs}); tests use a map.
 * Missing glyphs resolve to {@code null} (never logged here: the HUD decides per part whether to fall back).
 */
@FunctionalInterface
public interface GlyphSource {

    /** The glyph, or null when the pack has none of that name. */
    Glyphs.Glyph find(String name);

    default boolean has(String name) {
        return find(name) != null;
    }

    /** Runtime source backed by the bundled {@code glyphs.json}. */
    static GlyphSource bundled() {
        return name -> Glyphs.has(name) ? Glyphs.get(name) : null;
    }
}
