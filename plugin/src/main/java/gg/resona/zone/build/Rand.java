package gg.resona.zone.build;

/**
 * Deterministic hashing for plans: every "random" choice in a structure is a pure function of coordinates and a salt,
 * so a plan is identical on every server start (rebuilds skip unchanged blocks) and never uses per-block coin flips
 * for palettes (docs/WORLD.md §2.2 — use {@link #patch} for 4–8 block patches instead).
 */
public final class Rand {
    private Rand() {
    }

    public static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return h;
    }

    public static long seed(String s) {
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) h = 31 * h + s.charAt(i);
        return mix(h);
    }

    /** Uniform [0, 1) from integer coordinates and a salt. */
    public static double u(long salt, int x, int y, int z) {
        long h = mix(salt ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L));
        return (h >>> 11) * 0x1.0p-53;
    }

    public static double u(long salt, int a, int b) {
        return u(salt, a, 0, b);
    }

    public static double u(long salt, int a) {
        return u(salt, a, 0, 0);
    }

    /** Integer in [lo, hi]. */
    public static int range(long salt, int a, int lo, int hi) {
        return lo + (int) Math.floor(u(salt, a) * (hi - lo + 1));
    }

    public static <T> T pick(long salt, int a, T[] options) {
        return options[(int) Math.floor(u(salt, a) * options.length)];
    }

    /**
     * Smooth value noise in about [-1, 1] with features {@code scale} blocks wide: trilinear interpolation of hashed
     * lattice values. Used for material patches (weathering, moss) so neighbours agree instead of checkering.
     */
    public static double patch(long salt, double x, double y, double z, double scale) {
        double fx = x / scale, fy = y / scale, fz = z / scale;
        int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
        double tx = smooth(fx - ix), ty = smooth(fy - iy), tz = smooth(fz - iz);
        double c000 = u(salt, ix, iy, iz), c100 = u(salt, ix + 1, iy, iz), c010 = u(salt, ix, iy + 1, iz), c110 = u(salt, ix + 1, iy + 1, iz);
        double c001 = u(salt, ix, iy, iz + 1), c101 = u(salt, ix + 1, iy, iz + 1), c011 = u(salt, ix, iy + 1, iz + 1), c111 = u(salt, ix + 1, iy + 1, iz + 1);
        double a = lerp(lerp(c000, c100, tx), lerp(c010, c110, tx), ty);
        double b = lerp(lerp(c001, c101, tx), lerp(c011, c111, tx), ty);
        return lerp(a, b, tz) * 2 - 1;
    }

    public static double patch(long salt, double x, double z, double scale) {
        return patch(salt, x, 0.5, z, scale);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
