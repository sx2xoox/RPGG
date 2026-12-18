package gg.resona.pack.check;

import java.util.Locale;
import java.util.Objects;

/**
 * Something the server will ask the client to render from the pack.
 *
 * @param kind   what kind of asset
 * @param id     {@code ns:path} for pack assets (no namespace means {@code resona:}), the glyph name for glyphs
 * @param origin where the reference comes from, for the report ({@code items:iron_sword}, {@code content/…yml})
 */
public record PackReference(Kind kind, String id, String origin) {

    public enum Kind {
        ITEM_MODEL, EQUIPMENT, TOOLTIP_STYLE, FONT, GLYPH;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public PackReference {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(origin);
        id = normalize(kind, Objects.requireNonNull(id));
    }

    public static PackReference model(String id, String origin) {
        return new PackReference(Kind.ITEM_MODEL, id, origin);
    }

    static String normalize(Kind kind, String id) {
        String t = id.trim();
        if (kind == Kind.GLYPH) return t;
        t = t.toLowerCase(Locale.ROOT);
        return t.indexOf(':') >= 0 ? t : "resona:" + t;
    }
}
