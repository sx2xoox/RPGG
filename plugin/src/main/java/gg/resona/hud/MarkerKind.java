package gg.resona.hud;

/** Compass marker styles (art {@code hud.compass.<id>}). Later kinds draw on top of earlier ones. */
public enum MarkerKind {
    /** Party member: green round bead. */
    PARTY,
    /** Waypoint, waystone, generic destination: cyan diamond. */
    WAYPOINT,
    /** Danger or boss: violet diamond. */
    DANGER,
    /** World boss, or the place where one is about to appear: horned crimson skull. */
    WORLD_BOSS,
    /** Buried treasure of a decoded treasure map: brown-gold cross (adventure module). */
    TREASURE,
    /** Open-world event (shard fall, invasion, caravan, rare monster, merchant): gold bell (adventure module). */
    EVENT,
    /** Tracked quest objective: large orange gem. */
    QUEST,
    /** Tracked main-story quest objective: gold gem with an ink star, drawn over {@link #QUEST}. */
    QUEST_MAIN;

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
