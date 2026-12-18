package gg.resona.progression.achievement;

import java.util.Locale;

/** Tier medal. Lang {@code progression.medal.<id>}, icon {@code gui/achievement/<id>}. */
public enum Medal {
    BRONZE("warning", 5, 0), SILVER("text", 10, 1), GOLD("gold", 20, 3);

    private final String palette;
    private final int defaultPoints;
    private final int defaultTokens;
    private final String id = name().toLowerCase(Locale.ROOT);

    Medal(String palette, int defaultPoints, int defaultTokens) {
        this.palette = palette;
        this.defaultPoints = defaultPoints;
        this.defaultTokens = defaultTokens;
    }

    /** Cosmetic tokens (꾸밈 증표) of a tier with this medal unless content sets {@code tokens}. */
    public int defaultTokens() {
        return defaultTokens;
    }

    /** Achievement points of a tier with this medal unless content sets {@code points}. */
    public int defaultPoints() {
        return defaultPoints;
    }

    public String id() {
        return id;
    }

    /** Palette tag for the medal name. */
    public String palette() {
        return palette;
    }

    public static Medal parse(String raw) {
        if (raw == null) return null;
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
