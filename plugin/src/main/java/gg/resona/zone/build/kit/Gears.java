package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * Cog wheels (docs/WORLD.md §3.3 — Rustwood's clockwork leftovers): a toothed rim, spokes with open windows between
 * them and a raised hub around an axle hole, as a signed distance piece for sculptures at any tilt (half-buried gears,
 * the colossus' joints), plus a flat one-block-thick raster for wall emblems and gate crests.
 */
public final class Gears {
    private Gears() {
    }

    /** Part tags of a sculpted gear. */
    public static final String RIM = "gear", HUB = "gear_hub";

    /**
     * Gear field centred at c with unit axle {@code n}: pitch radius {@code R} (to the tooth roots), {@code teeth}
     * teeth {@code depth} deep, face {@code thick} wide, {@code spokes} spokes (0 = solid disc), rim width {@code rim},
     * turned {@code rot} degrees about the axle.
     */
    public static Sdf gear(double[] c, double[] n, double R, int teeth, double depth, double thick, int spokes, double rim,
                           double rot) {
        double[] e1 = perp(n), e2 = cross(n, e1);
        double hub = Math.max(1.2, R * 0.24);
        double spokeHalf = Math.max(0.55, R * 0.075);
        double period = Math.PI * 2 / teeth;
        double rr = Math.toRadians(rot);
        return (x, y, z) -> {
            double vx = x - c[0], vy = y - c[1], vz = z - c[2];
            double ax = vx * n[0] + vy * n[1] + vz * n[2];
            double px = vx * e1[0] + vy * e1[1] + vz * e1[2], py = vx * e2[0] + vy * e2[1] + vz * e2[2];
            double r = Math.hypot(px, py);
            double th = Math.atan2(py, px) - rr;
            double ph = th / period - Math.floor(th / period);           // 0..1 across one tooth period
            double tooth = Math.max(0, Math.min(1, (0.27 - Math.abs(ph - 0.5)) * 7));
            double outer = R + depth * tooth;
            double disc = Math.max(Math.abs(ax) - thick / 2, r - outer);
            if (spokes > 0) {
                double sp = Math.PI * 2 / spokes;
                double sa = th - Math.round(th / sp) * sp;
                double hole = Math.max(Math.max(hub + 0.3 - r, r - (R - rim)), spokeHalf - r * Math.abs(Math.sin(sa)));
                disc = Math.max(disc, -hole);
            }
            return disc;
        };
    }

    /** Raised hub with an axle hole (paint as {@link #HUB}). */
    public static Sdf hub(double[] c, double[] n, double R, double thick) {
        double hub = Math.max(1.2, R * 0.24), axle = Math.max(0.45, hub * 0.38);
        return (x, y, z) -> {
            double vx = x - c[0], vy = y - c[1], vz = z - c[2];
            double ax = vx * n[0] + vy * n[1] + vz * n[2];
            double qx = vx - ax * n[0], qy = vy - ax * n[1], qz = vz - ax * n[2];
            double r = Math.sqrt(qx * qx + qy * qy + qz * qz);
            return Math.max(Math.max(Math.abs(ax) - thick * 0.8, r - hub), axle - r);
        };
    }

    /** Adds a full gear (rim + hub) to a sculpture. */
    public static void add(Sculpture s, double[] c, double[] n, double R, int teeth, double depth, double thick, int spokes,
                           double rim, double rot) {
        double pad = R + depth + thick + 1;
        double[] box = {c[0] - pad, c[1] - pad, c[2] - pad, c[0] + pad, c[1] + pad, c[2] + pad};
        s.add(RIM, gear(c, n, R, teeth, depth, thick, spokes, rim, rot), box, 0);
        s.add(HUB, hub(c, n, R, thick), box, 0);
    }

    /** Copper patina on rims (cut copper), chiseled hubs; other parts go to {@code other}. */
    public static Skin skin(long salt, double bias, int groundY, Skin other) {
        return c -> {
            if (RIM.equals(c.part)) return Patina.CUT[Patina.age(c, salt, bias, groundY)];
            if (HUB.equals(c.part)) return Patina.CHISELED[Math.min(3, Patina.age(c, salt + 1, bias - 0.4, groundY))];
            return other == null ? null : other.pick(c);
        };
    }

    /**
     * A flat gear one block thick in the plane spanned by unit block axes {@code a} and {@code b} (e.g. east and up for a
     * wall facing south) around (cx, cy, cz): rim and teeth in {@code rim} (dark → light by height), spokes, hub in
     * {@code hub}; window cells left empty. Returns the number of cells placed.
     */
    public static int flat(BlockPlan plan, int cx, int cy, int cz, int[] a, int[] b, double R, int teeth, int spokes,
                           Mat[] rim, Mat hub, long salt) {
        int n = 0;
        int ext = (int) Math.ceil(R + 1.5);
        double period = Math.PI * 2 / teeth, sp = spokes > 0 ? Math.PI * 2 / spokes : 0;
        double hubR = Math.max(1.0, R * 0.28);
        for (int i = -ext; i <= ext; i++) {
            for (int j = -ext; j <= ext; j++) {
                double r = Math.hypot(i, j);
                double th = Math.atan2(j, i) + 0.5 * period;
                double ph = th / period - Math.floor(th / period);
                boolean tooth = Math.abs(ph - 0.5) < 0.26;
                if (r > R + (tooth ? 1.15 : 0.15)) continue;
                boolean inRim = r > R - 1.35;
                boolean spoke = sp > 0 && r * Math.abs(Math.sin(th - Math.round(th / sp) * sp)) < 0.62;
                if (!inRim && r > hubR + 0.3 && !spoke) continue;
                int x = cx + a[0] * i + b[0] * j, y = cy + a[1] * i + b[1] * j, z = cz + a[2] * i + b[2] * j;
                BlockSpec spec;
                if (r <= hubR + 0.3) spec = r < 0.6 ? BlockSpec.of("IRON_BLOCK") : hub.block();
                else {
                    double t = 0.5 + 0.5 * j / (R + 1) + 0.25 * Rand.patch(salt, x, y, z, 2.5);
                    spec = rim[Math.max(0, Math.min(rim.length - 1, (int) ((1 - t) * rim.length)))].block();
                }
                plan.set(x, y, z, spec);
                n++;
            }
        }
        return n;
    }

    static double[] perp(double[] n) {
        double[] t = Math.abs(n[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
        double[] p = cross(t, n);
        double l = Math.sqrt(p[0] * p[0] + p[1] * p[1] + p[2] * p[2]);
        return new double[]{p[0] / l, p[1] / l, p[2] / l};
    }

    static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }
}
