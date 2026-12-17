package gg.resona.profession.model;

import java.util.Locale;

/** One active buff of each kind at a time. */
public enum BuffKind {
    FOOD, ELIXIR;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
