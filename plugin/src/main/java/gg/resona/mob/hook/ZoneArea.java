package gg.resona.mob.hook;

import org.bukkit.World;

import java.util.random.RandomGenerator;

/** A zone's spawnable area in one world. */
public interface ZoneArea {

    World world();

    boolean contains(double x, double z);

    /** A random point inside the area as {x, z}; callers re-check {@link #contains}. */
    double[] sample(RandomGenerator rng);
}
