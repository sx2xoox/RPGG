package gg.resona.adventure.model;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A zone's twist on a world event ({@code twist:} in {@code content/world_events}, docs/modules/diversity_world.md
 * §2.5). The same shard fall plays differently in a sandstorm, on a windy sky island or in a cold that bites anyone
 * who strays from the warmth.
 *
 * @param kind   flavour of the mechanic (visuals, sounds, text): see {@link #KINDS}
 * @param every  seconds between occurrences (storm gusts, hazard volleys, blossoms, breakdowns)
 * @param lasts  seconds one storm lasts; for chill, seconds away from warmth before the cold bites
 * @param count  hazard circles per volley, braziers for chill
 * @param power  hazard damage as a share of max health; storm push strength
 * @param shelter radius around the event's heart (crystal, tear, cart) that shelters from storms and warms
 */
public record EventTwist(Type type, String kind, int every, int lasts, int count, double power, double shelter) {

    public enum Type {
        /** Gusts that sweep the area: sand (weakens anyone outside the shelter) or wind (pushes players and monsters). */
        STORM,
        /** Cold that builds up away from the heart and the braziers, then slows and freezes. */
        CHILL,
        /** Marked circles that hit whatever stands in them when they land, monsters included. */
        HAZARD,
        /** Blossoms that open near the event; the first to reach one gets a short blessing for their group. */
        BOON,
        /** Caravan only: the cart breaks down now and then and waits for someone to fix it. */
        BREAKDOWN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Allowed kinds per type. */
    public static final Map<Type, Set<String>> KINDS = Map.of(
            Type.STORM, Set.of("sand", "wind"),
            Type.CHILL, Set.of("frost"),
            Type.HAZARD, Set.of("gear", "spore", "stalactite", "bell"),
            Type.BOON, Set.of("blossom"),
            Type.BREAKDOWN, Set.of("axle"));
}
