package gg.resona.mob.hook;

import org.bukkit.World;

import java.util.random.RandomGenerator;

/** A zone's spawnable area in one world. */
public interface ZoneArea {

    World world();

    boolean contains(double x, double z);

    /** A random point inside the area as {x, z}; callers re-check {@link #contains}. */
    double[] sample(RandomGenerator rng);

    /**
     * Height difference of the natural ground within {@code radius}, or infinity when the circle holds water or
     * leaves the known terrain. Reads no chunks. Areas without terrain data call everything flat.
     */
    default double relief(double x, double z, double radius) {
        return 0;
    }

    /** Whether a floor at {@code y} is the natural ground of the column, not a roof, a branch or a bridge above it. */
    default boolean onGround(double x, double y, double z) {
        return true;
    }
}
