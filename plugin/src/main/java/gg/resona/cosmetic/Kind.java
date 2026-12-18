package gg.resona.cosmetic;

import java.util.Locale;

/** The collectable kinds of the cosmetic module. Titles stay in progression and are only counted here. */
public enum Kind {
    APPEARANCE, DYE, PET, MOUNT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Kind parse(String s) {
        if (s == null) return null;
        String k = s.trim().toLowerCase(Locale.ROOT);
        for (Kind v : values()) if (v.id().equals(k) || (v.id() + "s").equals(k)) return v;
        return null;
    }
}
