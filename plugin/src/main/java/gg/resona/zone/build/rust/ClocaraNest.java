package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * 톱니 여왕의 둥지 (Clocara's Nest, boss arena of Cog Queen Clocara, docs/WORLD.md §3.3): a sunken hollow in the
 * high wood, its floor six blocks down and flat enough to fight on, its sides a ragged slope of torn roots, granite and
 * spilled scrap. Seven iron trees stand round the lip and the queen has strung chains between them and across the sky
 * into a sagging web with a hub over the middle. Egg sacs — clusters of lit copper bulbs wrapped in web — hang from the
 * strands and sit in pockets on the slope, so at night the hollow glows amber from above and below. One ramp comes
 * down from the east, where the trail from the north road arrives.
 */
public final class ClocaraNest implements SitePlanner {

    @Override
    public String site() {
        return "clocara_nest";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 40;
    }

    static final double FLOOR_R = 16.5, RIM_R = 24.5;
    static final int DEPTH = 6;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = g.top(cx, cz), F = G - DEPTH;
        double ox = cx + 0.5, oz = cz + 0.5;
        plan.sweep(BlockPlan.SweepOp.circle(ox, oz, 34, F - 2, G + 40, 8));
        // ------------------------------------------------ the hollow
        for (int x = cx - 28; x <= cx + 28; x++) {
            for (int z = cz - 28; z <= cz + 28; z++) {
                double a = Math.atan2(z + 0.5 - oz, x + 0.5 - ox);
                double d = Math.hypot(x + 0.5 - ox, z + 0.5 - oz) + 1.6 * Rand.patch(salt, Math.cos(a) * 3, 0, Math.sin(a) * 3, 1.2);
                if (d > RIM_R + 1) continue;
                int top = g.top(x, z);
                double t = Math.max(0, Math.min(1, (d - FLOOR_R) / (RIM_R - FLOOR_R)));
                int y = F + (int) Math.round(DEPTH * (t * t * (3 - 2 * t)));
                if (y >= top) continue;
                for (int k = y + 1; k <= top + 2; k++) plan.set(x, k, z, BlockSpec.AIR);
                double u = Rand.patch(salt + 1, x, z, 2.6), w = Rand.u(salt + 2, x, z);
                String m;
                if (t <= 0) m = u > 0.35 ? "COARSE_DIRT" : u > -0.1 ? "PACKED_MUD" : u > -0.45 ? "ROOTED_DIRT" : "GRAVEL";
                else if (t < 0.5) m = w < 0.35 ? "ROOTED_DIRT" : w < 0.6 ? "COARSE_DIRT" : w < 0.8 ? "GRANITE" : "TUFF";
                else m = w < 0.4 ? "GRANITE" : w < 0.6 ? "ROOTED_DIRT" : w < 0.8 ? "TUFF" : "RAW_IRON_BLOCK";
                plan.set(x, y, z, BlockSpec.of(m));
                plan.set(x, y - 1, z, BlockSpec.of(t > 0.3 ? "TUFF" : "DIRT"));
                // hanging roots under the torn lip, scrap on the floor
                if (t > 0.6 && w > 0.93) plan.set(x, y + 1, z, BlockSpec.of("HANGING_ROOTS"));
                if (t <= 0 && w > 0.985) plan.set(x, y + 1, z, Patina.CUT[3].slab(false));
                if (t <= 0 && w < 0.012) plan.set(x, y + 1, z, BlockSpec.of("BONE_BLOCK", "axis=" + (w < 0.006 ? "x" : "z")));
            }
        }
        // the ramp down from the east
        for (int i = 0; i <= 10; i++) {
            int x = (int) Math.floor(ox + RIM_R + 1 - i);
            double tt = Math.max(0, Math.min(1, (RIM_R + 1 - i - FLOOR_R) / (RIM_R + 1 - FLOOR_R)));
            int y = F + (int) Math.round(DEPTH * tt);
            for (int dz = -2; dz <= 2; dz++) {
                int z = cz + dz;
                for (int k = y + 1; k <= G + 3; k++) plan.set(x, k, z, BlockSpec.AIR);
                for (int k = F; k < y; k++) plan.set(x, k, z, BlockSpec.of("TUFF"));
                boolean edge = Math.abs(dz) == 2;
                plan.set(x, y, z, BlockSpec.of(edge ? "GRANITE" : (i + dz) % 3 == 0 ? "COARSE_DIRT" : "PACKED_MUD"));
                if (i < 10 && y > F) plan.set(x, y, z, Mat.of(edge ? "GRANITE" : "MUD_BRICKS").stairs(Dir.EAST, false));
            }
        }
        // ------------------------------------------------ the ring of iron trees and the web between them
        int n = 7;
        List<double[]> anchors = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + 0.35 + (Rand.u(salt + 3, i) - 0.5) * 0.3;
            if (Math.abs(Math.cos(a) - 1) < 0.08) a += 0.4;   // keep the ramp mouth open
            double r = RIM_R + 2.5 + Rand.u(salt + 4, i) * 2;
            int x = (int) Math.floor(ox + Math.cos(a) * r), z = (int) Math.floor(oz + Math.sin(a) * r);
            IronTrees.Spec sp = new IronTrees.Spec(19 + (int) (Rand.u(salt + 5, i) * 6), 1.5, 0.45, 4, 8, IronTrees.EMBER, 0.7, 0.55, 0.45, 0.9, salt + 10 + i);
            IronTrees.Result tr = IronTrees.grow(plan, x, g.top(x, z), z, sp);
            // the limb end facing the hollow carries the web
            double[] best = null;
            double bd = 1e9;
            for (double[] e : tr.limbEnds) {
                double d = Math.hypot(e[0] - ox, e[2] - oz);
                if (d < bd) { bd = d; best = e; }
            }
            if (best == null) best = new double[]{x + 0.5, g.top(x, z) + 14, z + 0.5};
            anchors.add(best);
        }
        double[] hub = {ox, F + 21, oz};
        List<double[]> strands = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double[] a = anchors.get(i), b = anchors.get((i + 1) % n);
            strands.add(chain(plan, a, b, 2.2));
            strands.add(chain(plan, a, hub, 3.0));
        }
        // a ring of web halfway out
        double[] prev = null, first = null;
        for (int i = 0; i <= n; i++) {
            double[] a = anchors.get(i % n);
            double[] p = {hub[0] + (a[0] - hub[0]) * 0.5, hub[1] + (a[1] - hub[1]) * 0.5 - 1.8, hub[2] + (a[2] - hub[2]) * 0.5};
            if (prev != null) chain(plan, prev, p, 1.0);
            if (first == null) first = p;
            prev = p;
        }
        // the hub: a knot of chain, grate and a big egg sac
        int hx = (int) Math.floor(hub[0]), hy = (int) Math.floor(hub[1]), hz = (int) Math.floor(hub[2]);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(hx + dx, hy, hz + dz, BlockSpec.of("WAXED_WEATHERED_COPPER_GRATE"));
        sac(plan, hx, hy - 1, hz, 3, true, salt + 30);
        // ------------------------------------------------ egg sacs hanging from the strands and on the slope
        int hung = 0;
        for (int i = 0; i < n && hung < 9; i++) {
            double[] a = anchors.get(i);
            for (double t : new double[]{0.35, 0.62}) {
                double[] p = {a[0] + (hub[0] - a[0]) * t, a[1] + (hub[1] - a[1]) * t - 3.0 * Math.sin(Math.PI * t), a[2] + (hub[2] - a[2]) * t};
                int len = 2 + (int) (Rand.u(salt + 40, i, (int) (t * 10)) * 4);
                int x = (int) Math.floor(p[0]), y = (int) Math.floor(p[1]) - 1, z = (int) Math.floor(p[2]);
                for (int k = 0; k < len; k++) plan.set(x, y - k, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
                sac(plan, x, y - len, z, 1 + (int) (Rand.u(salt + 41, i) * 2), true, salt + 42 + i);
                hung++;
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI * 2 / 8 + 0.2 + Rand.u(salt + 50, i) * 0.4;
            if (Math.cos(a) > 0.88) continue;   // not on the ramp
            double r = FLOOR_R + 3.5 + Rand.u(salt + 51, i) * 2.5;
            int x = (int) Math.floor(ox + Math.cos(a) * r), z = (int) Math.floor(oz + Math.sin(a) * r);
            int y = topOf(plan, g, x, z);
            sac(plan, x, y + 1, z, 2, false, salt + 52 + i);
        }
        // a trail from the north road to the ramp mouth
        Paths.lay(plan, g, new double[]{ox + RIM_R + 2, oz, ox + RIM_R + 14, oz + 4, -691.5, -1425.5}, 2.4, RustKit.TRAIL, salt + 60);
        RustKit.warningCairn(plan, g, (int) Math.floor(ox + RIM_R + 6), cz - 4, salt + 61);
        Cover.paint(plan, g, ctx.layout, ox, oz, 34, Cover.RUST, salt + 70, (x, z) -> Math.hypot(x + 0.5 - ox, z + 0.5 - oz) > RIM_R + 1.5);
        plan.anchor(new BlockPlan.Anchor("boss", ox - 4, F + 1, oz, -90, 0));
        plan.anchor(new BlockPlan.Anchor("entry", ox + FLOOR_R - 1, F + 1, oz, 90, 0));
        plan.anchor(new BlockPlan.Anchor("view", ox + RIM_R + 4, G + 2, oz + 0.5, 90, 12));
        return plan;
    }

    private static int topOf(BlockPlan plan, Ground g, int x, int z) {
        int top = g.top(x, z);
        for (int y = top; y > top - 12; y--) {
            BlockSpec b = plan.get(x, y, z);
            if (b == null) return y;
            if (!b.isAir()) return y;
        }
        return top;
    }

    /** A sagging chain from a to b; returns its midpoint. */
    private static double[] chain(BlockPlan plan, double[] a, double[] b, double sag) {
        double len = Math.hypot(Math.hypot(b[0] - a[0], b[2] - a[2]), b[1] - a[1]);
        int steps = (int) Math.ceil(len * 2.2);
        double adx = Math.abs(b[0] - a[0]), adz = Math.abs(b[2] - a[2]);
        String axis = adx > adz ? "x" : "z";
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = a[0] + (b[0] - a[0]) * t, z = a[2] + (b[2] - a[2]) * t;
            double y = a[1] + (b[1] - a[1]) * t - sag * Math.sin(Math.PI * t);
            int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
            BlockSpec cur = plan.get(bx, by, bz);
            if (cur != null && !cur.isAir() && !cur.material().endsWith("_LEAVES")) continue;
            plan.set(bx, by, bz, BlockSpec.of("IRON_CHAIN", "axis=" + axis));
        }
        double t = 0.5;
        return new double[]{(a[0] + b[0]) / 2, (a[1] + b[1]) / 2 - sag, (a[2] + b[2]) / 2};
    }

    /** An egg sac: lit copper bulbs in a knot of web and chain; {@code hanging} sacs grow downward. */
    private static void sac(BlockPlan plan, int x, int y, int z, int size, boolean hanging, long salt) {
        int dir = hanging ? -1 : 1;
        String[] bulbs = {"WAXED_COPPER_BULB", "WAXED_EXPOSED_COPPER_BULB", "WAXED_COPPER_BULB"};
        for (int k = 0; k < size; k++) {
            int yy = y + dir * k;
            plan.set(x, yy, z, BlockSpec.of(bulbs[(int) (Rand.u(salt, k) * 3)], "lit=true,powered=false"));
            for (Dir d : Dir.values()) {
                double u = Rand.u(salt + 1, k, d.ordinal());
                if (u < 0.35) plan.setIfAbsent(x + d.dx, yy, z + d.dz, BlockSpec.of("COBWEB"));
                else if (u < 0.5 && k < size - 1) plan.setIfAbsent(x + d.dx, yy, z + d.dz, BlockSpec.of(bulbs[k % 3], "lit=true,powered=false"));
            }
        }
        plan.setIfAbsent(x, y + dir * size, z, BlockSpec.of("COBWEB"));
        if (!hanging) {
            plan.setIfAbsent(x + 1, y - 1, z, BlockSpec.of("ROOTED_DIRT"));
        }
    }
}
