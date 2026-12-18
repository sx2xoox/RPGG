package gg.resona.adventure.model;

import java.util.List;

/**
 * A treasure map ({@code content/treasure_maps/*.yml}): the item that carries it, the zone, where it can point and
 * what the dig gives.
 *
 * @param randomSites extra random dig sites sampled from the zone shape when the map is read
 */
public record TreasureMapDef(String id, String item, String zone, int levelMin, int levelMax, String loot,
                             List<DigSite> sites, int randomSites, Guardians guardians, Chain chain) {

    public TreasureMapDef {
        sites = List.copyOf(sites);
    }

    /** @param hint hand-written clue (plain text), or null for a generated one */
    public record DigSite(String id, SiteRef ref, String hint) {
    }

    /** Guardians that rise from the dig before the chest (mob ids, count). */
    public record Guardians(double chance, List<String> mobs, int count) {
        public static final Guardians NONE = new Guardians(0, List.of(), 0);

        public Guardians {
            mobs = List.copyOf(mobs);
        }
    }

    /** A clue to a hidden place in the chest instead of a second roll (hidden POI ids). */
    public record Chain(double chance, List<String> hidden) {
        public static final Chain NONE = new Chain(0, List.of());

        public Chain {
            hidden = List.copyOf(hidden);
        }
    }
}
