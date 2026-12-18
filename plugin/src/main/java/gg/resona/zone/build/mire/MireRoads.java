package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.build.kit.Timber;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Map;

/**
 * Road works of the mire that belong to no site (docs/WORLD.md §2.5 "물 위는 판자 길"): every bridge span the terrain
 * model leaves on {@code thaw_descent} becomes a plank boardwalk on piles (low over the bog pools, a tall trestle
 * viaduct where the road comes down off the tundra cliff). Each landmark planner builds the spans in its own band of
 * the road so every structure stays small; Ember Ferry builds its two lagoon causeways itself.
 */
final class MireRoads {
    private MireRoads() {
    }

    static final Timber.Style BOARDWALK = new Timber.Style(Mat.of("MANGROVE_PLANKS"), "DARK_OAK_LOG", "STRIPPED_MANGROVE_LOG",
            "MANGROVE_FENCE", "LANTERN", 4, 16, "MUD_BRICKS");
    /** The tall viaduct off the tundra: spruce from the north woods, lamps closer together (it is the way in). */
    static final Timber.Style VIADUCT = new Timber.Style(Mat.of("SPRUCE_PLANKS"), "DARK_OAK_LOG", "STRIPPED_SPRUCE_LOG",
            "SPRUCE_FENCE", "LANTERN", 4, 12, "COBBLED_DEEPSLATE");

    /**
     * Builds every {@code thaw_descent} span whose midpoint z is in (zMin, zMax]; returns the number built.
     */
    static int thawSpans(BlockPlan plan, SiteContext ctx, double zMin, double zMax, long salt) {
        TerrainModel m = ctx.model;
        int n = 0;
        for (int i = 0; i < m.roadCount(); i++) {
            if (!"thaw_descent".equals(m.roadId(i))) continue;
            for (double[] sp : m.roadSpans(i)) {
                if (sp[0] > m.roadLength(i) - 140) continue;          // the ferry causeway: Ember Ferry builds it
                double[] mid = m.roadPoint(i, (sp[0] + sp[1]) / 2);
                if (mid[1] <= zMin || mid[1] > zMax) continue;
                span(plan, ctx.ground, m, i, sp[0] - 6, sp[1] + 6, salt + 100L * n++);
            }
        }
        return n;
    }

    /** One span: ends meet the ground, the middle follows the road profile but never dips under the waterline. */
    static Map<Long, Integer> span(BlockPlan plan, Ground g, TerrainModel m, int road, double s0, double s1, long salt) {
        s0 = Math.max(0, s0);
        s1 = Math.min(m.roadLength(road), s1);
        int steps = Math.max(2, (int) Math.ceil((s1 - s0) / 3));
        double[] pts = new double[(steps + 1) * 2];
        double[] surf = new double[steps + 1];
        double[] a = m.roadPoint(road, s0), b = m.roadPoint(road, s1);
        double ya = g.top((int) Math.floor(a[0]), (int) Math.floor(a[1])) + 1, yb = g.top((int) Math.floor(b[0]), (int) Math.floor(b[1])) + 1;
        double maxProf = 0;
        for (int k = 0; k <= steps; k++) {
            double s = s0 + (s1 - s0) * k / steps;
            double[] p = m.roadPoint(road, s);
            pts[k * 2] = p[0];
            pts[k * 2 + 1] = p[1];
            double t = k / (double) steps;
            double lin = ya + (yb - ya) * t;
            double prof = m.roadProfile(road, s) + 1;
            maxProf = Math.max(maxProf, prof - lin);
            double hump = Math.min(1.0, (s1 - s0) / 30.0) * Math.sin(Math.PI * t);
            double low = MireKit.WATER_TOP + 2.5;   // deck block above the water, a half step of air
            double ends = Math.min(t, 1 - t) * (s1 - s0);
            double rise = Math.min(1, ends / 5.0);  // reach the low deck within five blocks of each end
            surf[k] = Math.max(prof, lin + (Math.max(low, lin) - lin) * rise + hump * rise);
        }
        boolean tall = maxProf > 6;
        return Timber.trestle(plan, g, pts, surf, tall ? 5 : 4, tall ? VIADUCT : BOARDWALK, salt);
    }

    /**
     * A causeway along explicit points with walking surface {@code surf} per point (plank trestle). Pile feet in the
     * bed get a muddy root flare so the posts grow out of the lagoon instead of standing on it.
     */
    static Map<Long, Integer> causeway(BlockPlan plan, Ground g, double[] pts, double[] surf, double width, long salt) {
        Map<Long, Integer> deck = Timber.trestle(plan, g, pts, surf, width, BOARDWALK, salt);
        // root flares at the post feet (columns where the trestle drove a post down)
        for (Map.Entry<Long, Integer> e : deck.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            int t = g.top(x, z);
            BlockSpec above = plan.get(x, t + 1, z);
            if (above == null || !above.material().equals("DARK_OAK_LOG")) continue;
            if (Rand.u(salt + 9, x, z) < 0.5) continue;
            Stilts.pile(plan, g, x, z, t + 1, "DARK_OAK_LOG", true, salt + 11);
        }
        return deck;
    }
}
