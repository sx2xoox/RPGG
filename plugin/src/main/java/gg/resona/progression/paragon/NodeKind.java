package gg.resona.progression.paragon;

import java.util.Locale;

/** Constellation node kinds. Layout token of each kind: {@code S}, {@code n:<tpl>}, {@code m:<tpl>}, {@code r:<id>}, {@code K}. */
public enum NodeKind {
    /** Free entry point of a board; always lit, costs nothing. */
    START(0),
    /** Small stat node. */
    NORMAL(3),
    /** Larger single-stat node. */
    MAGIC(2),
    /** Named node with a stat bundle. */
    RARE(1),
    /** Build-defining effect, one per board. */
    KEYSTONE(1);

    private final int defaultRanks;
    private final String id = name().toLowerCase(Locale.ROOT);

    NodeKind(int defaultRanks) {
        this.defaultRanks = defaultRanks;
    }

    public int defaultRanks() {
        return defaultRanks;
    }

    public String id() {
        return id;
    }
}
