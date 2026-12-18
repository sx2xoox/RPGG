package gg.resona.activity.model;

import java.util.Locale;

/**
 * An exploration milestone ({@code content/explore_milestones/*.yml}).
 *
 * @param region  zone id whose points of interest count; empty for server-wide kinds (zones, lore)
 * @param count   how many; 0 = all of them
 * @param xpBonus account experience bonus granted once (fraction, e.g. 0.01)
 */
public record MilestoneDef(String id, String name, String region, Kind kind, int count, ActReward rewards,
                           double xpBonus, int order) {

    public enum Kind {
        /** Points of interest of the region discovered (hidden ones included). */
        POIS,
        /** Zones discovered, server-wide. */
        ZONES,
        /** Codex lore entries unlocked, server-wide. */
        LORE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
