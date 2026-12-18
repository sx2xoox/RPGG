package gg.resona.progression.codex;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Account-wide codex: kills per mob, discovered items/zones/POIs, unlocked and read lore. */
public final class CodexData {
    public Map<String, Long> kills = new HashMap<>();
    public Set<String> items = new HashSet<>();
    public Set<String> zones = new HashSet<>();
    public Set<String> pois = new HashSet<>();
    public Set<String> lore = new HashSet<>();
    /** Lore entries opened at least once (others show as new). */
    public Set<String> read = new HashSet<>();
    public int version = 1;
}
