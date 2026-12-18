package gg.resona.ui.tab;

/** Pure helpers of the tab list: sort order and ping colour. */
public final class TabFormat {

    private TabFormat() {
    }

    /**
     * Player list order (higher sorts first on the client): characters by level, then resonance level; players still
     * choosing a character last.
     */
    public static int order(boolean hasCharacter, int level, int paragon) {
        if (!hasCharacter) return 0;
        return Math.clamp(level, 1, 100) * 10_000 + Math.clamp(paragon, 0, 9_999) + 1;
    }

    /** Palette name for a round-trip latency in milliseconds. */
    public static String pingPalette(int ping) {
        if (ping < 0) return "muted";
        if (ping < 100) return "success";
        if (ping < 200) return "warning";
        return "error";
    }
}
