package gg.resona.hud;

/** Compass marker styles (art {@code hud.compass.<id>}). Later kinds draw on top of earlier ones. */
public enum MarkerKind {
    /** Party member: green round bead. */
    PARTY,
    /** Waypoint, waystone, generic destination: cyan diamond. */
    WAYPOINT,
    /** Danger or boss: violet diamond. */
    DANGER,
    /** Tracked quest objective: large orange gem. */
    QUEST;

    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Kind by id (case-insensitive), or null. */
    public static MarkerKind parse(String raw) {
        if (raw == null) return null;
        for (MarkerKind k : values()) if (k.id().equalsIgnoreCase(raw.trim())) return k;
        return null;
    }
}
