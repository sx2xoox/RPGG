package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Timber;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Map;

/**
 * Road works of the Rustwood north road that belong to no site (planned with {@link Rustfall}): every bridge span the
 * terrain model leaves on {@code rust_north} inside the region becomes a timber trestle — the long one along the tarn
 * shore stays open with lamps, short river spans get a covered bridge with a copper roof — and a trail leads off the
 * road to the edge of the stag's cliff (the statue owns its own 32-block clearing).
 */
final class RustRoads {
    private RustRoads() {
    }

    static final int[] REGION = {-1200, -1550, -550, -450};
    /** Where the stag trail leaves the road, and where it stops (outside the statue's r 32). */
    static final double[] STAG_TRAIL = {-892.5, -1009.5, -903.5, -1013.5, -916.5, -1011.5, -926.5, -1010.5};

    static void build(BlockPlan plan, SiteContext ctx, long salt) {
        TerrainModel m = ctx.model;
        Ground g = ctx.ground;
        for (int i = 0; i < m.roadCount(); i++) {
            if (!"rust_north".equals(m.roadId(i))) continue;
            int n = 0;
            for (double[] sp : m.roadSpans(i)) {
                double[] mid = m.roadPoint(i, (sp[0] + sp[1]) / 2);
                if (mid[0] < REGION[0] || mid[0] > REGION[2] || mid[1] < REGION[1] || mid[1] > REGION[3]) continue;
                span(plan, g, m, i, sp[0] - 6, sp[1] + 6, salt + 100L * n++);
            }
        }
        // the stag trail: a narrow mossy track with a waymark at the road
        Paths.lay(plan, g, STAG_TRAIL, 2.0, RustKit.TRAIL, salt + 7);
        int wx = -894, wz = -1012, wy = g.top(wx, wz);
        plan.set(wx, wy, wz, BlockSpec.of("GRANITE"));
        for (int y = wy + 1; y <= wy + 3; y++) plan.set(wx, y, wz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        // antlers of copper rods on the waymark: the loggers' sign that the stag watches this way
        plan.set(wx, wy + 4, wz, BlockSpec.of("WAXED_WEATHERED_LIGHTNING_ROD", "facing=up"));
        plan.set(wx + 1, wy + 3, wz, BlockSpec.of("WAXED_EXPOSED_LIGHTNING_ROD", "facing=east"));
        plan.set(wx - 1, wy + 3, wz, BlockSpec.of("WAXED_EXPOSED_LIGHTNING_ROD", "facing=west"));
        plan.set(wx, wy + 2, wz - 1, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=false").with("hanging", "false"));
        plan.set(wx, wy + 1, wz - 1, BlockSpec.of("DARK_OAK_FENCE"));
    }

    /** One bridge: deck from the road profile (ends meet the ground), covered if short. */
    private static void span(BlockPlan plan, Ground g, TerrainModel m, int road, double s0, double s1, long salt) {
        int steps = Math.max(2, (int) Math.ceil((s1 - s0) / 3));
        double[] pts = new double[(steps + 1) * 2];
        double[] surf = new double[steps + 1];
        double[] a = m.roadPoint(road, s0), b = m.roadPoint(road, s1);
        double ya = g.top((int) Math.floor(a[0]), (int) Math.floor(a[1])) + 1, yb = g.top((int) Math.floor(b[0]), (int) Math.floor(b[1])) + 1;
        for (int k = 0; k <= steps; k++) {
            double s = s0 + (s1 - s0) * k / steps;
            double[] p = m.roadPoint(road, s);
            pts[k * 2] = p[0];
            pts[k * 2 + 1] = p[1];
            double t = k / (double) steps;
            double lin = ya + (yb - ya) * t;
            double hump = Math.min(1.5, (s1 - s0) / 30.0) * Math.sin(Math.PI * t);
            double prof = m.roadProfile(road, s) + 1;
            surf[k] = Math.max(lin + hump, Math.min(prof, lin + 3));
        }
        boolean covered = s1 - s0 < 50;
        Map<Long, Integer> deck = Timber.trestle(plan, g, pts, surf, 5, RustKit.BRIDGE, salt);
        if (!covered) return;
        // covered bridge: posts on the rail line every 4 blocks, tie beams, a copper gable over the deck
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE, top = 0;
        for (Map.Entry<Long, Integer> e : deck.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            x0 = Math.min(x0, x); x1 = Math.max(x1, x); z0 = Math.min(z0, z); z1 = Math.max(z1, z);
            top = Math.max(top, (e.getValue() + 1) / 2);
        }
        boolean alongX = (x1 - x0) > (z1 - z0);
        // trim the open ends so the roof only covers the water part
        int pad = 5;
        if (alongX) { x0 += pad; x1 -= pad; } else { z0 += pad; z1 -= pad; }
        int eave = top + 4;
        for (Map.Entry<Long, Integer> e : deck.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            if (x < x0 || x > x1 || z < z0 || z > z1) continue;
            boolean edge = alongX ? !deck.containsKey(key(x, z - 1)) || !deck.containsKey(key(x, z + 1))
                    : !deck.containsKey(key(x - 1, z)) || !deck.containsKey(key(x + 1, z));
            if (!edge) continue;
            int along = alongX ? x : z;
            int y0 = (e.getValue() + 1) / 2;
            if (Math.floorMod(along, 4) == 0) {
                for (int y = y0; y < eave; y++) plan.set(x, y, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            } else {
                plan.set(x, eave - 1, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", alongX ? "axis=x" : "axis=z"));
                if (Math.floorMod(along, 4) == 2) plan.set(x, eave - 2, z, BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
        // the roof rectangle spans the outermost deck columns
        int[] r = alongX ? new int[]{x0, z0, x1, z1} : new int[]{x0, z0, x1, z1};
        Roofs.gable(plan, r[0], r[1], r[2], r[3], eave, alongX, 1, Roofs.copper(Mat.of("DARK_OAK_PLANKS"), salt + 1), salt + 2);
        // lanterns under the ridge
        for (int k = alongX ? x0 + 2 : z0 + 2; k <= (alongX ? x1 - 2 : z1 - 2); k += 6) {
            int x = alongX ? k : (x0 + x1) / 2, z = alongX ? (z0 + z1) / 2 : k;
            // the chain runs up to the roof boards under the ridge
            for (int y = eave; y <= eave + 8; y++) {
                BlockSpec at = plan.get(x, y, z);
                if (at != null && !at.isAir()) break;
                plan.set(x, y, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
            }
            plan.set(x, eave - 1, z, BlockSpec.of("WAXED_EXPOSED_COPPER_LANTERN", "hanging=true"));
        }
        // a name board over each portal (a gear on the gable end)
        if (Rand.u(salt, 3) >= 0) {
            int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
            int[] ax = alongX ? new int[]{0, 0, 1} : new int[]{1, 0, 0};
            int pz0 = alongX ? mz : z0 - 1, px0 = alongX ? x0 - 1 : mx;
            int pz1 = alongX ? mz : z1 + 1, px1 = alongX ? x1 + 1 : mx;
            gg.resona.zone.build.kit.Gears.flat(plan, px0, eave + 1, pz0, ax, new int[]{0, 1, 0}, 1.2, 6, 0,
                    new Mat[]{Patina.CUT[2], Patina.CUT[2], Patina.CUT[1]}, Patina.CUT[1], salt + 4);
            gg.resona.zone.build.kit.Gears.flat(plan, px1, eave + 1, pz1, ax, new int[]{0, 1, 0}, 1.2, 6, 0,
                    new Mat[]{Patina.CUT[2], Patina.CUT[2], Patina.CUT[1]}, Patina.CUT[1], salt + 5);
        }
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }
}
