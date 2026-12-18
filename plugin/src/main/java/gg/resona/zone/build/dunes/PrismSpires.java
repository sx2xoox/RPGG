package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 프리즘 첨탑 (Prism Spires), the end of the well trail (docs/WORLD.md §3.4): a grove of hexagonal glass spires 15–28
 * blocks tall bursting out of a red sandstone outcrop, each spire one colour of the spectrum banded paler toward its
 * point, a glowing core (sea lantern) seen through the glass at night, splinters strewn in the sand round them and a
 * fused-glass crust where they broke through. The trail ends in a clearing on their south side.
 */
public final class PrismSpires implements SitePlanner {

    @Override
    public String site() {
        return "prism_spires";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 30;
    }

    /** Spectrum families: deep → pale. */
    static final String[][] HUES = {
            {"MAGENTA", "PINK", "WHITE"}, {"PURPLE", "MAGENTA", "PINK"}, {"BLUE", "LIGHT_BLUE", "WHITE"},
            {"CYAN", "LIGHT_BLUE", "WHITE"}, {"LIME", "YELLOW", "WHITE"}, {"ORANGE", "YELLOW", "WHITE"}, {"LIGHT_BLUE", "WHITE", "WHITE"}};

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() - 6.5;   // the cluster stands north of the trail end
        int G = g.top((int) cx, (int) cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 26, G - 6, G + 34, 4));
        Sculpture s = new Sculpture();
        // the outcrop the spires burst from
        Rocks.add(s, "rock", cx, G - 0.5, cz, 7.5, 3.2, 6.5, salt + 1, 0);
        Rocks.add(s, "rock", cx - 6, G - 0.8, cz + 3, 4.0, 2.2, 3.5, salt + 2, 0);
        Rocks.add(s, "rock", cx + 6.5, G - 0.6, cz - 2, 4.5, 2.6, 4.0, salt + 3, 0);
        // spires: (angle from centre, distance, height, radius, lean)
        double[][] sp = {{0, 0, 28, 2.6, 4}, {70, 3.5, 22, 2.0, 12}, {150, 4.0, 19, 1.9, 16}, {220, 3.2, 24, 2.2, 10},
                {300, 4.2, 17, 1.7, 18}, {20, 7.5, 15, 1.5, 24}, {110, 8.0, 13, 1.3, 28}, {190, 8.5, 16, 1.5, 22},
                {260, 7.8, 12, 1.2, 30}, {340, 8.2, 14, 1.4, 26}, {40, 12, 8, 1.0, 34}, {240, 12.5, 7, 0.9, 38}};
        for (int i = 0; i < sp.length; i++) {
            double a = Math.toRadians(sp[i][0] + Rand.u(salt + 4, i) * 14);
            double x = cx + Math.cos(a) * sp[i][1], z = cz + Math.sin(a) * sp[i][1];
            double lean = Math.toRadians(sp[i][4] + Rand.u(salt + 5, i) * 6);
            double h = sp[i][2];
            double tx = x + Math.cos(a) * Math.sin(lean) * h, tz = z + Math.sin(a) * Math.sin(lean) * h, ty = G - 2 + Math.cos(lean) * h;
            if (i == 0) {
                tx = x + 1.2;
                tz = z - 0.8;
            }
            double[] p0 = {x, G - 3, z}, p1 = {tx, ty, tz};
            s.add("spire" + i, Forms.crystal(p0, p1, sp[i][3], 0.72, Rand.u(salt + 6, i) * Math.PI),
                    new double[]{Math.min(x, tx) - 4, G - 4, Math.min(z, tz) - 4, Math.max(x, tx) + 4, ty + 2, Math.max(z, tz) + 4}, 0);
        }
        // splinters strewn round the outcrop
        for (int i = 0; i < 16; i++) {
            double a = Rand.u(salt + 7, i) * Math.PI * 2, r = 11 + Rand.u(salt + 8, i) * 11;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            int y = g.top((int) Math.floor(x), (int) Math.floor(z));
            double len = 1.8 + Rand.u(salt + 9, i) * 3.2;
            double lean = Math.toRadians(30 + Rand.u(salt + 10, i) * 50), b = Rand.u(salt + 11, i) * Math.PI * 2;
            double[] p0 = {x, y - 0.5, z}, p1 = {x + Math.cos(b) * Math.sin(lean) * len, y - 0.5 + Math.cos(lean) * len, z + Math.sin(b) * Math.sin(lean) * len};
            s.add("spire" + (100 + i), Forms.crystal(p0, p1, 0.55 + Rand.u(salt + 12, i) * 0.4, 0.6, b),
                    new double[]{x - 6, y - 2, z - 6, x + 6, y + 6, z + 6}, 0);
        }
        Mat[] rockRamp = {Mat.of("RED_SANDSTONE"), Mat.of("CUT_RED_SANDSTONE"), Mat.of("SMOOTH_RED_SANDSTONE"), Mat.of("SMOOTH_SANDSTONE")};
        Skin skin = c -> {
            if (c.part.equals("rock")) {
                if (c.ny > 0.5 && Rand.patch(salt + 13, c.x, c.z, 2.5) > 0.2) return Mat.of("RED_SAND", null, null, null);
                double band = Math.sin(c.y * 0.9 + Rand.patch(salt + 14, c.x, c.y, c.z, 4) * 1.5);
                if (band > 0.75) return Mat.of("ORANGE_TERRACOTTA", null, null, null);
                if (band < -0.8) return Mat.of("WHITE_TERRACOTTA", null, null, null);
                return Skin.ramp(rockRamp, Skin.light(c, Rand.patch(salt + 15, c.x, c.y, c.z, 3)));
            }
            int id = Integer.parseInt(c.part.substring(5));
            String[] hue = HUES[(int) (Rand.u(salt + 16, id) * HUES.length)];
            if (c.depth > 1.8 && id < 100) return Mat.of("SEA_LANTERN", null, null, null);
            if (c.depth > 1.0 && id < 100) return Mat.of(hue[0] + "_STAINED_GLASS", null, null, null);
            double t = (c.y - G) / 26.0 + 0.25 * Rand.patch(salt + 17, c.x, c.y, c.z, 3);
            int k = t < 0.3 ? 0 : t < 0.65 ? 1 : 2;
            return Mat.of(hue[k] + "_STAINED_GLASS", null, null, null);
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(99, Set.of(), G - 4));
        // fused-glass crust where the spires broke the sand, and the clearing at the trail's end
        for (int x = (int) cx - 24; x <= cx + 24; x++) {
            for (int z = (int) cz - 24; z <= cz + 28; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (d > 24) continue;
                int y = g.top(x, z);
                if (plan.get(x, y, z) != null || plan.get(x, y + 1, z) != null) continue;
                double crust = (d - 9) / 10 + 0.45 * Rand.patch(salt + 18, x, z, 3);
                double r = Rand.u(salt + 19, x, z);
                if (crust < 0.25) plan.set(x, y, z, BlockSpec.of(r < 0.75 ? "RED_SAND" : r < 0.92 ? "SMOOTH_RED_SANDSTONE" : "TINTED_GLASS"));
                else if (crust < 0.55 && r < 0.3) plan.set(x, y, z, BlockSpec.of("RED_SAND"));
                if (crust < 0.8 && r > 0.94) {
                    plan.set(x, y + 1, z, BlockSpec.of(r > 0.985 ? "AMETHYST_CLUSTER" : "SMALL_AMETHYST_BUD", "facing=up,waterlogged=false"));
                } else if (r > 0.9 && crust > 0.8) {
                    plan.set(x, y + 1, z, BlockSpec.of("DEAD_BUSH"));
                }
            }
        }
        // the trail's end: a ring of sandstone flags and a cairn with a pointing slab
        int tx = ctx.cx(), tz = ctx.cz() + 8;
        for (int x = tx - 4; x <= tx + 4; x++) {
            for (int z = tz - 4; z <= tz + 4; z++) {
                double d = Math.hypot(x - tx, z - tz);
                if (d > 4.3) continue;
                int y = g.top(x, z);
                if (plan.get(x, y + 1, z) != null) continue;
                plan.set(x, y, z, BlockSpec.of(d > 3.4 ? "CUT_SANDSTONE" : Rand.patch(salt + 20, x, z, 2) > 0 ? "SMOOTH_SANDSTONE" : "SANDSTONE"));
                plan.set(x, y + 1, z, BlockSpec.AIR);
            }
        }
        int ky = g.top(tx + 3, tz + 3);
        plan.set(tx + 3, ky + 1, tz + 3, BlockSpec.of("SANDSTONE"));
        plan.set(tx + 3, ky + 2, tz + 3, BlockSpec.of("SANDSTONE_WALL"));
        plan.set(tx + 3, ky + 3, tz + 3, BlockSpec.of("LIGHT_BLUE_STAINED_GLASS"));
        plan.anchor(new BlockPlan.Anchor("view", tx + 0.5, g.top(tx, tz + 18) + 2, tz + 18.5, 180, -20));
        return plan;
    }
}
