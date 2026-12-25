package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * 여분의 다리의 선반: a round shelf with a chasm all about it. One plank bridge leads over; where a second one should be there
 * are only its posts. What usually hangs between them is the beast (RegionBossService lays it there).
 */
final class SpareShelf extends Lair {
    static final double SHELF = 18, OUT = 27;
    static final int DEEP = 13;
    /** Bearings of the bridge that is one, and of the one that is not (degrees, 0 east, -90 north). */
    static final double REAL = -114, FALSE = -66;

    SpareShelf() {
        super("spare_shelf", "hollow_deep", 80, -952);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 34, G - 4, G + 30, 4));
        for (int x = cx - 36; x <= cx + 36; x++) {
            for (int z = cz - 36; z <= cz + 36; z++) {
                double a = Math.atan2(z - cz, x - cx), r = Math.hypot(x - cx, z - cz);
                double shelf = SHELF + 1.1 * Rand.patch(salt, Math.cos(a) * 9, Math.sin(a) * 9, 3), out = OUT + 1.6 * Rand.patch(salt + 1, Math.cos(a) * 12, Math.sin(a) * 12, 4);
                int t = g.top(x, z);
                if (r < shelf) {
                    // undercut: the shelf stands on a narrower foot
                    for (int y = G - DEEP; y < G; y++) if (r < shelf - 1.5 - 2.5 * Math.sin(Math.PI * (G - y) / (DEEP + 2.0))) plan.set(x, y, z, rock(x, y, z, salt));
                            else plan.set(x, y, z, y > G - 3 ? rock(x, y, z, salt) : BlockSpec.AIR);
                    for (int y = G + 1; y <= Math.max(t, G) + 8; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, G, z, BlockSpec.of(Den.blend(salt + 2, x, 0, z, 5, "DEEPSLATE_TILES", "COBBLED_DEEPSLATE", "TUFF", "POLISHED_DEEPSLATE", "DEEPSLATE")));
                } else if (r < out) {
                    for (int y = G - DEEP + 1; y <= Math.max(t, G) + 8; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, G - DEEP, z, BlockSpec.of(Rand.patch(salt + 3, x, z, 4) > 0 ? "TUFF" : "GRAVEL"));
                    plan.set(x, G - DEEP - 1, z, BlockSpec.of("DEEPSLATE"));
                } else if (r < out + 7) {
                    for (int y = G - DEEP; y <= t; y++) if (r < out + 2) plan.set(x, y, z, rock(x, y, z, salt));
                    // the cliff behind: high to the south, away from the way in
                    double back = Math.sin(a);
                    double e = r - out;
                    int h = (int) Math.round((back + 0.25) * 13 * Math.sin(Math.PI * Math.min(1, (e + 1.6) / 7)) + 2.5 * Rand.patch(salt + 4, x, z, 3));
                    for (int y = t + 1; y <= t + h; y++) plan.set(x, y, z, rock(x, y, z, salt));
                }
            }
        }
        climb(plan, cx, cz, G, salt);
        bridge(plan, g, cx, cz, G, REAL, true, salt);
        bridge(plan, g, cx, cz, G, FALSE, false, salt);
        for (int i = 0; i < 6; i++) {                                       // soul light round the edge
            double a = Math.toRadians(-20 + 50 * i);
            int x = (int) Math.round(cx + Math.cos(a) * 16), z = (int) Math.round(cz + Math.sin(a) * 16);
            plan.set(x, G + 1, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
            plan.set(x, G + 2, z, BlockSpec.of("SOUL_LANTERN", "hanging=false"));
        }
        for (int x = cx - 12; x <= cx + 12; x += 8) for (int z = cz - 12; z <= cz + 12; z += 8) plan.set(x, G + 5, z, BlockSpec.of("LIGHT", "level=9"));
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, G + 1, cz + 0.5, 180, 0));
        at(plan, "entry", cx, cz, G + 1, REAL, SHELF - 3, true);
        at(plan, "decoy", cx, cz, G + 1, FALSE, SHELF - 1, false);
        double a = Math.toRadians(-90);
        int dx = (int) Math.floor(cx + Math.cos(a) * 37), dz = (int) Math.floor(cz + Math.sin(a) * 37);
        plan.anchor(new BlockPlan.Anchor("door", dx + 0.5, g.top(dx, dz) + 1, dz + 0.5, 0, 0));
        return plan;
    }

    private static void at(BlockPlan plan, String name, int cx, int cz, int y, double deg, double r, boolean in) {
        double a = Math.toRadians(deg), x = Math.cos(a), z = Math.sin(a);
        plan.anchor(new BlockPlan.Anchor(name, cx + 0.5 + x * r, y, cz + 0.5 + z * r, Props.yaw(in ? -x : x, in ? -z : z), 0));
    }

    private static BlockSpec rock(int x, int y, int z, long salt) {
        return BlockSpec.of(Den.blend(salt + 5, x, y * 2.2, z, 5, "DEEPSLATE", "COBBLED_DEEPSLATE", "TUFF", "DEEPSLATE", "SMOOTH_BASALT"));
    }

    /** Whoever falls walks out again: a ledge up along the outer wall. */
    private static void climb(BlockPlan plan, int cx, int cz, int G, long salt) {
        for (double deg = -30; deg <= 170; deg += 0.6) {
            double h = G - DEEP + 0.5 + (deg + 30) / 200 * DEEP;
            int y = (int) Math.floor(h);
            for (double r = 24.4; r <= 28.6; r += 0.4) {
                int x = (int) Math.floor(cx + 0.5 + Math.cos(Math.toRadians(deg)) * r), z = (int) Math.floor(cz + 0.5 + Math.sin(Math.toRadians(deg)) * r);
                for (int k = G - DEEP; k <= y; k++) plan.set(x, k, z, rock(x, k, z, salt));
                for (int k = y + 1; k <= y + 4; k++) plan.set(x, k, z, BlockSpec.AIR);
                if (h - y >= 0.5) plan.set(x, y + 1, z, BlockSpec.of("COBBLED_DEEPSLATE_SLAB", "type=bottom"));
            }
        }
        for (double r = 26; r < 40; r += 0.4) {                            // out through the cliff at the top
            for (double w = -1.6; w <= 1.6; w += 0.4) {
                double a = Math.toRadians(170);
                int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * r - Math.sin(a) * w), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * r + Math.cos(a) * w);
                BlockSpec b = plan.get(x, G + 1, z);
                if (b == null) continue;
                for (int k = G + 1; k <= G + 4; k++) plan.set(x, k, z, BlockSpec.AIR);
                plan.set(x, G, z, rock(x, G, z, salt));
            }
        }
    }

    /** Posts at both ends, chains, and planks between them; the second one is only posts. */
    private static void bridge(BlockPlan plan, Ground g, int cx, int cz, int G, double deg, boolean deck, long salt) {
        double a = Math.toRadians(deg), dx = Math.cos(a), dz = Math.sin(a);
        for (double r = SHELF - 2; r <= OUT + 3; r += 0.35) {
            for (double w = -2; w <= 2; w += 0.35) {
                int x = (int) Math.floor(cx + 0.5 + dx * r - dz * w), z = (int) Math.floor(cz + 0.5 + dz * r + dx * w);
                boolean over = r > SHELF - 1 && r < OUT + 2;
                if (!deck || !over) continue;
                double sag = Math.sin(Math.PI * (r - SHELF + 1) / (OUT - SHELF + 3)) * 0.9;
                BlockSpec b = Math.abs(w) > 1.7 ? BlockSpec.of("STRIPPED_DARK_OAK_LOG", Math.abs(dx) > Math.abs(dz) ? "axis=x" : "axis=z")
                        : BlockSpec.of(Rand.u(salt + 6, x, z) < 0.3 ? "SPRUCE_SLAB" : "DARK_OAK_SLAB", sag > 0.5 ? "type=bottom" : "type=top");
                BlockSpec was = plan.get(x, G, z);
                if (was == null || was.isAir()) plan.set(x, G, z, b);
            }
        }
        for (double r : new double[]{SHELF - 1.6, OUT + 2.4}) {
            for (double w : new double[]{-2.6, 2.6}) {
                int x = (int) Math.floor(cx + 0.5 + dx * r - dz * w), z = (int) Math.floor(cz + 0.5 + dz * r + dx * w);
                int y = r < SHELF ? G : g.top(x, z);
                for (int k = 1; k <= 3; k++) plan.set(x, y + k, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
                plan.set(x, y + 4, z, BlockSpec.of(deck ? "SOUL_LANTERN" : "DARK_OAK_SLAB", deck ? "hanging=false" : "type=bottom"));
            }
        }
    }
}
