package gg.resona.zone.build.sculpt;

/**
 * An oriented local frame for authoring a sculpture: {@code u} forward (the statue's facing), {@code v} up, {@code w}
 * to the statue's right. Facing uses docs/WORLD.md degrees (0 = east, 90 = south). Optional pitch tilts u/v (nose up);
 * optional scale makes one local unit {@code scale} blocks, so a figure authored at one size can be built larger.
 */
public final class Frame {
    public final double ox, oy, oz;
    private final double fx, fy, fz;   // u axis in world
    private final double ux, uy, uz;   // v axis in world
    private final double rx, ry, rz;   // w axis in world
    private final double k;            // blocks per local unit

    public Frame(double ox, double oy, double oz, double facingDeg) {
        this(ox, oy, oz, facingDeg, 0);
    }

    public Frame(double ox, double oy, double oz, double facingDeg, double pitchDeg) {
        this(ox, oy, oz, facingDeg, pitchDeg, 1);
    }

    public Frame(double ox, double oy, double oz, double facingDeg, double pitchDeg, double scale) {
        this.k = scale;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        double t = Math.toRadians(facingDeg), p = Math.toRadians(pitchDeg);
        double hx = Math.cos(t), hz = Math.sin(t);
        fx = hx * Math.cos(p);
        fy = Math.sin(p);
        fz = hz * Math.cos(p);
        ux = -hx * Math.sin(p);
        uy = Math.cos(p);
        uz = -hz * Math.sin(p);
        rx = -hz;
        ry = 0;
        rz = hx;
    }

    /** World → local {u, v, w}. */
    public double[] local(double x, double y, double z) {
        double dx = (x - ox) / k, dy = (y - oy) / k, dz = (z - oz) / k;
        return new double[]{dx * fx + dy * fy + dz * fz, dx * ux + dy * uy + dz * uz, dx * rx + dy * ry + dz * rz};
    }

    /** Local {u, v, w} → world {x, y, z}. */
    public double[] world(double u, double v, double w) {
        return new double[]{ox + k * (u * fx + v * ux + w * rx), oy + k * (u * fy + v * uy + w * ry), oz + k * (u * fz + v * uz + w * rz)};
    }

    /** Wraps a field authored in local coordinates. */
    public Sdf wrap(Sdf local) {
        if (k == 1) {
            return (x, y, z) -> {
                double dx = x - ox, dy = y - oy, dz = z - oz;
                return local.d(dx * fx + dy * fy + dz * fz, dx * ux + dy * uy + dz * uz, dx * rx + dy * ry + dz * rz);
            };
        }
        return (x, y, z) -> {
            double dx = (x - ox) / k, dy = (y - oy) / k, dz = (z - oz) / k;
            return k * local.d(dx * fx + dy * fy + dz * fz, dx * ux + dy * uy + dz * uz, dx * rx + dy * ry + dz * rz);
        };
    }

    /** World-space bounding box {x0, y0, z0, x1, y1, z1} of a local box. */
    public double[] bounds(double u0, double v0, double w0, double u1, double v1, double w1) {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < 8; i++) {
            double[] p = world((i & 1) == 0 ? u0 : u1, (i & 2) == 0 ? v0 : v1, (i & 4) == 0 ? w0 : w1);
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], p[a]);
                b[a + 3] = Math.max(b[a + 3], p[a]);
            }
        }
        return b;
    }

    /** Blocks per local unit. */
    public double scale() {
        return k;
    }

    /** Horizontal unit vector of the facing {x, z}. */
    public double[] heading() {
        double len = Math.hypot(fx, fz);
        return new double[]{fx / len, fz / len};
    }
}
