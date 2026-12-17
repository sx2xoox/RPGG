package gg.resona.mob.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Concentric zone rings around a center (default world spawn 0,0). Fallback zone geometry until the zone module
 * publishes canonical zone areas.
 */
public final class RingLayout {

    public record Ring(String zone, double inner, double outer) {
        public boolean contains(double r) {
            return r >= inner && r < outer;
        }
    }

    private final double cx;
    private final double cz;
    private final List<Ring> rings;

    public RingLayout(double cx, double cz, List<Ring> rings) {
        this.cx = cx;
        this.cz = cz;
        this.rings = List.copyOf(rings);
    }

    public List<Ring> rings() {
        return rings;
    }

    public Ring ring(String zone) {
        for (Ring r : rings) if (r.zone().equals(zone)) return r;
        return null;
    }

    /** Zone id at (x, z), or null outside every ring. */
    public String zoneAt(double x, double z) {
        double r = Math.hypot(x - cx, z - cz);
        for (Ring ring : rings) if (ring.contains(r)) return ring.zone();
        return null;
    }

    public boolean contains(String zone, double x, double z) {
        Ring ring = ring(zone);
        return ring != null && ring.contains(Math.hypot(x - cx, z - cz));
    }

    /** Uniform-area random point in a ring: {x, z}. */
    public double[] sample(Ring ring, RandomGenerator rng) {
        double a = rng.nextDouble() * Math.PI * 2;
        double i2 = ring.inner() * ring.inner(), o2 = ring.outer() * ring.outer();
        double r = Math.sqrt(i2 + rng.nextDouble() * (o2 - i2));
        return new double[]{cx + Math.cos(a) * r, cz + Math.sin(a) * r};
    }

    public static List<Ring> sorted(List<Ring> rings) {
        List<Ring> l = new ArrayList<>(rings);
        l.sort((a, b) -> Double.compare(a.inner(), b.inner()));
        return l;
    }
}
