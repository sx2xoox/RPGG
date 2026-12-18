package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.SkyBridges;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * The island links of docs/WORLD.md §3.8 as built bridges: a link runs island → generated debris islets → island
 * (layout {@code links}), one span per hop, so no crossing is longer than about 48 blocks. Chain links become hanging
 * chain bridges, stone links broken stone bridges; every islet a link touches gets a lantern post at the middle of its
 * walk. Each site plan builds the links that lead to it.
 */
final class Links {
    private Links() {
    }

    /** What a link built: its spans in order and the islets crossed. */
    record Built(List<SkyBridges.Span> spans, List<Sky.Isle> route) {
    }

    /**
     * Builds the link {@code a → b} of layout type {@code type} ("chain" or "stone"); {@code width} of the deck.
     * Islands (not islets) get the bridge foot {@code inset} blocks in from their rim.
     */
    static Built link(BlockPlan plan, Sky sky, Ground g, String a, String b, String type, double width, double inset, long salt) {
        List<Sky.Isle> route = sky.route(a, b);
        List<SkyBridges.Span> spans = new ArrayList<>();
        for (int i = 0; i + 1 < route.size(); i++) {
            Sky.Isle p = route.get(i), q = route.get(i + 1);
            double ip = p.debris() ? 1.5 : inset, iq = q.debris() ? 1.5 : inset;
            double[] fa = BelfryKit.foot(sky, p, q.x(), q.z(), ip);
            double[] fb = BelfryKit.foot(sky, q, p.x(), p.z(), iq);
            long s = salt + i * 131L;
            SkyBridges.Span span = "stone".equals(type)
                    ? SkyBridges.stone(plan, fa, fb, width, SkyBridges.TUFF, s)
                    : SkyBridges.chain(plan, fa, fb, width, Math.min(4.5, Math.hypot(fb[0] - fa[0], fb[2] - fa[2]) / 11), SkyBridges.IRON, s);
            BelfryKit.abut(plan, sky, span, s + 7);
            spans.add(span);
        }
        // islet walks: a lamp post off the line between the two feet, a few stepping flags on the islet top
        for (int i = 1; i + 1 < route.size(); i++) {
            Sky.Isle is = route.get(i);
            double[] in = spans.get(i - 1).b, out = spans.get(i).a;
            double mx = (in[0] + out[0]) / 2, mz = (in[2] + out[2]) / 2;
            double dx = out[0] - in[0], dz = out[2] - in[2], l = Math.max(1, Math.hypot(dx, dz));
            int lx = (int) Math.floor(mx - dz / l * 2.5), lz = (int) Math.floor(mz + dx / l * 2.5);
            int ly = sky.top(lx, lz);
            if (ly != Sky.NONE && plan.get(lx, ly + 1, lz) == null) {
                Props.lampPost(plan, lx, ly, lz, Dir.of(dz / l, -dx / l).opposite(), BelfryKit.WOOD);
            }
            int n = (int) Math.ceil(l);
            for (int k = 0; k <= n; k++) {
                double t = k / (double) n;
                int x = (int) Math.floor(in[0] + dx * t), z = (int) Math.floor(in[2] + dz * t);
                int y = sky.top(x, z);
                if (y == Sky.NONE || plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                if (Rand.patch(salt + 50 + i, x, z, 1.8) > -0.2) {
                    plan.set(x, y, z, BlockSpec.of(Rand.u(salt + 51, x, z) < 0.5 ? "TUFF_BRICKS" : "MOSSY_COBBLESTONE"));
                }
            }
            // the islet's own feature: a fallen drum or a cairn by the path
            int cx = (int) Math.floor(is.x() + dz / l * 3), cz = (int) Math.floor(is.z() - dx / l * 3);
            int cy = sky.top(cx, cz);
            if (cy != Sky.NONE && plan.get(cx, cy + 1, cz) == null && is.r() > 5) {
                BelfryKit.drum(plan, cx, cy + 1, cz, Dir.of(dx, dz).cw(Rand.u(salt + 60, i) < 0.5 ? 1 : 0), 3, null);
            }
        }
        return new Built(spans, route);
    }

    /** Hidden floating stepping stones from one island to another (no islets), tops at most one block apart. */
    static List<int[]> steps(BlockPlan plan, Sky sky, String a, String b, double spacing, long salt) {
        Sky.Isle p = sky.isle(a), q = sky.isle(b);
        double[] fa = BelfryKit.foot(sky, p, q.x(), q.z(), 1.0);
        double[] fb = BelfryKit.foot(sky, q, p.x(), p.z(), 1.0);
        return SkyBridges.steps(plan, fa, fb, spacing, BelfryKit.STEP_TOP, BelfryKit.STEP_BODY, salt);
    }
}
