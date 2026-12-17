package gg.resona.combat.hook;

import org.bukkit.Location;

/** Level of the area at a location (zone module). Used for unmanaged vanilla mobs. Return 0 if unknown. */
@FunctionalInterface
public interface ZoneLevelHook {
    int levelAt(Location location);
}
