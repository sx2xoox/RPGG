package gg.resona.zone.data;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** {@code zone.progress} character data: exploration and waystones. */
public final class ZoneCharacterData {
    /** Discovered zone ids. */
    public Set<String> zones = new LinkedHashSet<>();
    /** Discovered point-of-interest ids. */
    public Set<String> pois = new LinkedHashSet<>();
    /** Activated waystone ids in activation order. */
    public List<String> waystones = new ArrayList<>();
    /** Waystone the character respawns at, or null. */
    public String respawn;
    /** Epoch millis of the last completed waystone travel (cooldown). */
    public long lastTravel;
}
