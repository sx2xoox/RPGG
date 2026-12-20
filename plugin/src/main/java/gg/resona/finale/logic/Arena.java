package gg.resona.finale.logic;

/**
 * The stage on the spire's crown as a cylinder round the {@code velkar_spire.boss} anchor: the round floor is 33
 * across (radius 16) with the parapet on its rim, the bell frame's headstock 16 up.
 */
public final class Arena {

    /** Horizontal radius that counts as being on the stage. */
    public static final double RADIUS = 17.5;
    /** Below the floor (a step down the stair head still counts). */
    public static final double BELOW = 4;
    /** Above the floor (up to the headstock). */
    public static final double ABOVE = 20;
    /** Where an eligible player is asked whether to start. */
    public static final double PROMPT_RADIUS = 14;

    private Arena() {
    }

    public static boolean inside(double dx, double dy, double dz) {
        return dx * dx + dz * dz <= RADIUS * RADIUS && dy >= -BELOW && dy <= ABOVE;
    }

    public static boolean nearCentre(double dx, double dy, double dz) {
        return dx * dx + dz * dz <= PROMPT_RADIUS * PROMPT_RADIUS && dy >= -1.5 && dy <= 6;
    }

    /**
     * The two bell-rope spots: {@code ROPE} out from the centre, across the line from the centre to the stair head
     * (the frame's posts stand across that line). Returns {x0, z0, x1, z1} as offsets from the centre.
     */
    public static double[] ropes(double toEntryX, double toEntryZ) {
        double len = Math.hypot(toEntryX, toEntryZ);
        double ux = len < 1e-6 ? 1 : toEntryX / len, uz = len < 1e-6 ? 0 : toEntryZ / len;
        double px = -uz, pz = ux;
        return new double[]{px * ROPE, pz * ROPE, -px * ROPE, -pz * ROPE};
    }

    /** Distance of the rope spots from the centre (the frame's posts are at 7). */
    public static final double ROPE = 5.5;
}
