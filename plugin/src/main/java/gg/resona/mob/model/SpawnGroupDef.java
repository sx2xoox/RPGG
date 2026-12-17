package gg.resona.mob.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A spawn group ({@code content/spawn_groups/*.yml}): which mobs appear where, how many and how often.
 *
 * @param zone          zone id (resolved by the zone module, else the ring layout in {@code modules/mob.yml}); may be null
 *                      when {@code region} or {@code anchors} are given
 * @param world         world name, null = main world
 * @param region        rectangular area overriding the zone area, or null
 * @param anchors       fixed spawn points; when present mobs spawn within {@code radius} of one of them
 * @param radius        spread around anchors
 * @param mobs          mob id → weight
 * @param level         level range (clamped to each mob's own range is NOT applied: the group decides)
 * @param maxAlive      alive cap of the whole group
 * @param perPlayer     alive cap of this group within 48 blocks of any single player
 * @param respawnTicks  a dead/despawned slot reopens after this delay
 * @param eliteChance   chance a normal mob spawns as elite
 * @param championChance chance a normal mob spawns as champion
 * @param time          day/night filter
 * @param biomes        biome keys allowed (empty = any)
 * @param maxBlockLight spawn rejected above this block light (-1 = ignore)
 * @param minY          lowest allowed spawn Y
 * @param maxY          highest allowed spawn Y
 * @param announce      spawn may happen in view (bosses at a fixed arena) and is announced with particles/sound
 */
public record SpawnGroupDef(String id, String zone, String world, Region region, List<Anchor> anchors, double radius,
                            Map<String, Double> mobs, LevelRange level, int maxAlive, int perPlayer, int respawnTicks,
                            double eliteChance, double championChance, TimeWindow time, Set<String> biomes,
                            int maxBlockLight, int minY, int maxY, boolean announce) {

    public SpawnGroupDef {
        anchors = List.copyOf(anchors);
        mobs = Map.copyOf(mobs);
        biomes = Set.copyOf(biomes);
    }

    /** Axis-aligned XZ rectangle (inclusive). */
    public record Region(int minX, int minZ, int maxX, int maxZ) {
        public boolean contains(double x, double z) {
            return x >= minX && x <= maxX + 1 && z >= minZ && z <= maxZ + 1;
        }
    }

    /** Fixed spawn point; {@code y} is NaN when the ground height should be searched. */
    public record Anchor(double x, double y, double z) {
        public boolean hasY() {
            return !Double.isNaN(y);
        }
    }
}
