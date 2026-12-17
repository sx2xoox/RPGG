package gg.resona.quest.model;

import java.util.Locale;

/**
 * Where the compass points for an objective: an NPC, a point of interest, a waystone or fixed coordinates in the
 * main world ({@code location: [x, z]}).
 */
public record Target(Kind kind, String id, double x, double z) {

    public enum Kind {
        NPC, POI, WAYSTONE, LOCATION;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static Target npc(String id) {
        return new Target(Kind.NPC, id, 0, 0);
    }

    public static Target poi(String id) {
        return new Target(Kind.POI, id, 0, 0);
    }

    public static Target waystone(String id) {
        return new Target(Kind.WAYSTONE, id, 0, 0);
    }

    public static Target at(double x, double z) {
        return new Target(Kind.LOCATION, null, x, z);
    }
}
