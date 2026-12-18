package gg.resona.mob.hook;

import org.bukkit.Location;

/**
 * Zone geometry supplied by the zone module ({@code MobService.zoneLookup}). Until one is registered the mob module
 * uses the ring layout of {@code modules/mob.yml}.
 */
public interface ZoneLookup {

    /** Zone id at a location, or null (hub, wilderness, other worlds). */
    String zoneAt(Location location);

    /** Area of a zone for random spawn positions, or null if this lookup does not know the zone. */
    ZoneArea area(String zoneId);

    /**
     * Suggested monster level at a location (the zone's level gradient), or 0 when the zone has none. Spawn groups
     * without their own {@code level} follow it.
     */
    default int levelAt(Location location) {
        return 0;
    }
}
