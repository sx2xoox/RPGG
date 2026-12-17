package gg.resona.zone.model;

import java.util.Locale;

/** Zone category. Each type supplies default {@link ZoneRules}; YAML {@code rules} override them. */
public enum ZoneType {
    /** Town or hub: no PvP, no natural spawning, no fall damage. */
    SAFE_TOWN,
    /** Open hunting ground. */
    FIELD,
    /** Area around a dungeon or rift entrance: safe like a town, presented subtly. */
    DUNGEON_ENTRY,
    /** Opt-in PvP area. */
    PVP,
    /** Off-limits area beyond the playable world: a soft border pushes players back. */
    UNCHARTED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public ZoneRules defaults() {
        return switch (this) {
            case SAFE_TOWN, DUNGEON_ENTRY -> new ZoneRules(false, false, false, 0, false, true, ZoneRules.Weather.NONE, -1, null);
            case FIELD -> ZoneRules.DEFAULT;
            case PVP -> new ZoneRules(true, true, false, 1, false, true, ZoneRules.Weather.NONE, -1, null);
            case UNCHARTED -> new ZoneRules(false, false, false, 1, false, false, ZoneRules.Weather.NONE, -1, null);
        };
    }
}
