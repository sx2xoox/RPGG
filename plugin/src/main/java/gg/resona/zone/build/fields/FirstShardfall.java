package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 첫 공명편 낙하지 (First Shardfall, docs/WORLD.md §3.2): a small impact bowl (r 12, 4–5 deep) whose floor is fused
 * stone streaked outward from the strike, with the first resonance shard still standing in it — a tilted cluster of
 * teal crystal (stained-glass skin over prismarine, a sea-lantern heart that glows at night). Ejecta boulders and
 * upturned turf ring the rim; beyond it the grass has gone silver (pale moss) in a ragged halo. Small splinters of
 * shard stick out of the rim, all leaning away from the centre.
 */
public final class FirstShardfall implements SitePlanner {

    @Override
    public String site() {
        return "first_shardfall";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 30;
    }

    private static final Mat GLASS = Mat.of("CYAN_STAINED_GLASS", null, null, null);
    private static final Mat GLASS_LIGHT = Mat.of("LIGHT_BLUE_STAINED_GLASS", null, null, null);
    private static final Mat PRISM = Mat.of("PRISMARINE_BRICKS", null, null, null);
    private static final Mat PRISM_DARK = Mat.of("DARK_PRISMARINE", null, null, null);
    private static final Mat HEART = Mat.of("SEA_LANTERN", null, null, null);

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 22, G - 8, G + 14, 6));

        // ---- the bowl: carve, floor streaked outward from the strike, raised ragged rim
        double R = 12;
        for (int x = (int) cx - 24; x <= cx + 24; x++) {
            for (int z = (int) cz - 24; z <= cz + 24; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz, d = Math.hypot(dx, dz);
                double ang = Math.atan2(dz, dx);
                double rr = R * (1 + 0.12 * Rand.patch(salt, Math.cos(ang) * 4, 0, Math.sin(ang) * 4, 1.3));
                int top = g.top(x, z);
                if (d < rr) {
                    double k = d / rr;
                    int floor = (int) Math.round(G - 4.6 * (1 - k * k) + 0.4 * Rand.patch(salt + 1, x, z, 2.5));
                    for (int y = floor + 1; y <= top + 2; y++) plan.set(x, y, z, BlockSpec.AIR);
                    // radial streaks: fused tuff and basalt along rays, calcite glints, scorched coarse dirt at the edge
                    double ray = Math.sin(ang * 11 + 2 * Rand.patch(salt + 2, d, 0, 0, 4));
                    String m;
                    if (k > 0.82) m = Rand.patch(salt + 3, x, z, 2) > 0 ? "COARSE_DIRT" : "ROOTED_DIRT";
                    else if (ray > 0.55) m = "SMOOTH_BASALT";
                    else if (ray < -0.6 && k < 0.6) m = "CALCITE";
                    else m = k < 0.35 ? "TUFF" : (Rand.patch(salt + 4, x, z, 3) > 0.1 ? "TUFF" : "GRAVEL");
                    plan.set(x, floor, z, BlockSpec.of(m));
                    plan.set(x, floor - 1, z, BlockSpec.of(m.equals("GRAVEL") ? "TUFF" : "STONE"));
                } else if (d < rr + 3.5) {
                    // the rim: turf pushed up 1-2 blocks, torn edge of coarse dirt on the inside
                    double k = (d - rr) / 3.5;
                    int lift = (int) Math.round((1 - k) * 2.2 + 0.6 * Rand.patch(salt + 5, x, z, 2));
                    for (int i = 1; i <= lift; i++) plan.set(x, top + i, z, BlockSpec.of(i == lift && k > 0.25 ? "GRASS_BLOCK" : "DIRT"));
                    if (lift >= 1 && k <= 0.25) plan.set(x, top + lift, z, BlockSpec.of(Rand.patch(salt + 6, x, z, 1.5) > 0 ? "COARSE_DIRT" : "ROOTED_DIRT"));
                }
            }
        }

        // ---- the shard: a big tilted prism and a crown of smaller ones, plus ejecta boulders
        Sculpture s = new Sculpture();
        int fy = (int) Math.round(G - 4.6) + 1;
        crystal(s, cx, fy - 1, cz, 200, 24, 10.5, 1.9, salt + 10);
        crystal(s, cx + 1.5, fy - 1, cz - 1.2, 290, 38, 6.0, 1.2, salt + 11);
        crystal(s, cx - 1.6, fy - 1, cz + 0.6, 110, 44, 5.0, 1.0, salt + 12);
        crystal(s, cx + 0.4, fy - 1, cz + 1.8, 40, 52, 4.2, 0.9, salt + 13);
        crystal(s, cx - 0.8, fy - 1, cz - 2.0, 250, 58, 3.6, 0.8, salt + 14);
        // splinters thrown into the rim, leaning outward
        for (int i = 0; i < 7; i++) {
            double a = Math.toRadians(i * 51 + Rand.u(salt + 15, i) * 30);
            double r = R + 1.5 + Rand.u(salt + 16, i) * 2;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            crystal(s, x, g.top((int) Math.floor(x), (int) Math.floor(z)) + 0.5, z, Math.toDegrees(a), 50 + Rand.u(salt + 17, i) * 20,
                    1.6 + Rand.u(salt + 18, i) * 1.6, 0.45, salt + 20 + i);
        }
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(30 + i * 60 + Rand.u(salt + 30, i) * 25);
            double r = R + 2.5 + Rand.u(salt + 31, i) * 4;
            double x = cx + Math.cos(a) * r, z = cz + Math.sin(a) * r;
            double sz = 0.9 + Rand.u(salt + 32, i) * 1.1;
            Rocks.add(s, "rock", x, g.top((int) Math.floor(x), (int) Math.floor(z)) + 1.2, z, sz * 1.3, sz, sz * 1.1, salt + 33 + i, 0);
        }
        Skin rock = Rocks.skin(BellowingRam.FIELD_ROCK, G - 20, salt + 40, null, "rock");
        Skin skin = c -> {
            if (!c.part.equals("shard")) return rock.pick(c);
            if (c.depth > 1.6) return HEART;
            if (c.depth > 0.75) return c.ny < -0.2 ? PRISM_DARK : PRISM;
            return c.ny > 0.3 || Rand.patch(salt + 41, c.x, c.y, c.z, 2) > 0.3 ? GLASS_LIGHT : GLASS;
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(99, Set.of(), fy - 3));
        // hidden light round the shard (it reads at night) and amethyst growths at its feet
        plan.setIfAbsent((int) cx + 3, fy + 1, (int) cz + 3, BlockSpec.of("LIGHT", "level=10"));
        plan.setIfAbsent((int) cx - 3, fy + 1, (int) cz - 3, BlockSpec.of("LIGHT", "level=10"));
        for (int i = 0; i < 9; i++) {
            double a = Rand.u(salt + 50, i) * Math.PI * 2, r = 2.5 + Rand.u(salt + 51, i) * 5;
            int x = (int) Math.floor(cx + Math.cos(a) * r), z = (int) Math.floor(cz + Math.sin(a) * r);
            for (int y = fy + 3; y >= fy - 3; y--) {
                BlockSpec b = plan.get(x, y, z);
                if (b != null && !b.isAir()) {
                    if (plan.get(x, y + 1, z) == null || plan.get(x, y + 1, z).isAir()) {
                        plan.set(x, y + 1, z, BlockSpec.of(i % 3 == 0 ? "AMETHYST_CLUSTER" : "SMALL_AMETHYST_BUD", "facing=up"));
                    }
                    break;
                }
            }
        }

        // ---- the silver halo: pale moss creeping out of the rim in a ragged ring, ordinary meadow beyond
        for (int x = (int) cx - 26; x <= cx + 26; x++) {
            for (int z = (int) cz - 26; z <= cz + 26; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                if (d < R + 2.5 || d > 26) continue;
                int y = g.top(x, z);
                while (plan.get(x, y + 1, z) != null && !plan.get(x, y + 1, z).isAir() && plan.get(x, y + 1, z).material().endsWith("DIRT")) y++;
                BlockSpec at = plan.get(x, y, z);
                if (at != null && !(at.material().equals("GRASS_BLOCK") || at.material().equals("DIRT"))) continue;
                if (plan.get(x, y + 1, z) != null) continue;
                double halo = (d - R) / 12 + 0.35 * Rand.patch(salt + 60, x, z, 3.5);
                if (halo < 0.55) {
                    plan.set(x, y, z, BlockSpec.of("PALE_MOSS_BLOCK"));
                    double r = Rand.u(salt + 61, x, z);
                    if (r < 0.35) plan.set(x, y + 1, z, BlockSpec.of("PALE_MOSS_CARPET", "bottom=true,north=none,east=none,south=none,west=none"));
                    else if (r < 0.42) plan.set(x, y + 1, z, BlockSpec.of("SHORT_GRASS"));
                } else {
                    Cover.column(plan, g, x, z, Cover.FIELDS, salt + 62);
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 22, g.top((int) cx - 22, (int) cz + 10) + 2, cz + 10,
                BellowingRam.yawToward(cx - 22, cz + 10, cx, cz), -8));
        return plan;
    }

    /**
     * A crystal: a hexagonal-ish prism with a pyramidal point, rooted at (x, y, z), tilted {@code tilt} degrees from
     * vertical toward compass angle {@code dirDeg}, {@code len} long and {@code r} in radius.
     */
    private static void crystal(Sculpture s, double x, double y, double z, double dirDeg, double tilt, double len, double r, long salt) {
        Frame f = new Frame(x, y, z, dirDeg, 90 - tilt);   // u axis points along the crystal
        double tip = len * 0.78;
        gg.resona.zone.build.sculpt.Sdf local = (u, v, w) -> {
            // hexagon in the (v, w) cross section
            double av = Math.abs(v), aw = Math.abs(w);
            double hex = Math.max(aw * 0.866 + av * 0.5, av) - r * (u > tip ? Math.max(0, 1 - (u - tip) / (len - tip)) : 1);
            double cap = Math.max(-u, u - len);
            return Math.max(hex, cap);
        };
        double pad = len + r + 1;
        s.add("shard", f.wrap(local), new double[]{x - pad, y - 1.5, z - pad, x + pad, y + pad, z + pad}, 0.3);
    }
}
