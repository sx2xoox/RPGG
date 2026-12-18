package gg.resona.adventure.model;

import java.util.Locale;

/** Environment puzzle mechanics (docs/modules/diversity_world.md §4). */
public enum PuzzleType {
    BELL_SEQUENCE, LIGHT_BEAM, PRESSURE_PLATES;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
