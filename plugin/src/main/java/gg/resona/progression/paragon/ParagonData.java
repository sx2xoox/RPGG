package gg.resona.progression.paragon;

import java.util.HashMap;
import java.util.Map;

/** Per-character constellation allocation: board id → node id → rank. The start node is never stored. */
public final class ParagonData {
    public Map<String, Map<String, Integer>> boards = new HashMap<>();
    public int version = 1;
}
