package gg.resona.profession.model;

/**
 * A fishing table line: an item, or (treasure only) a loot table id rolled at the zone level.
 *
 * @param level minimum fishing level for the line to be in the pool
 */
public record FishEntry(String item, String table, int min, int max, double weight, int level, int xp) {
}
