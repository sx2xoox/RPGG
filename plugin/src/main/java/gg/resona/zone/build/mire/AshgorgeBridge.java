package gg.resona.zone.build.mire;

import gg.resona.zone.build.kit.Waysides;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.HashMap;
import java.util.Map;

/**
 * 잿빛 협곡 다리 (Ash Gorge bridge) (docs/WORLD.md §3.6): where the west road comes off the Whispering Fields into the
 * mire it crosses the Ash Gorge — and the gorge road running along its floor — on a long stone bridge. Arches on
 * square piers carry a setts deck between parapets chest-high and doubled (§3.6: the first high-level ground a fields
 * player sees, so nobody falls off). Over the middle, where the gorge road passes underneath, the deck is roofed: timber
 * posts on the parapets carry a stepped slate roof, lanterns hang under it, and a squat toll tower stands at each end
 * of the covered way with an ember lamp. The deck follows the road, never less than four clear over the gorge road.
 */
public final class AshgorgeBridge implements SitePlanner {

    @Override
    public String site() {
        return "ashgorge_bridge";
    }

    @Override
    public int version() {
        return 4;
    }

    static final double S0 = 784, S1 = 880, CROSS = 845, HALF = 2.6, WALL = 4.1, ROOF = 5.0;
    static final double COVER0 = 812, COVER1 = 866;

    record Col(double s, double side, double surf) {
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        TerrainModel m = ctx.model;
        long salt = ctx.seed ^ 0xB41D;
        int road = -1;
        for (int i = 0; i < m.roadCount(); i++) if ("west_road".equals(m.roadId(i))) road = i;
        if (road < 0) return plan;
        double[] mid = m.roadPoint(road, CROSS);
        plan.sweep(BlockPlan.SweepOp.circle(mid[0], mid[1], 60, 66, 110, 4));
        double ya = m.roadProfile(road, S0) + 1, yb = m.roadProfile(road, S1) + 1;
        Map<Long, Col> cols = new HashMap<>();
        for (double s = S0; s <= S1; s += 0.25) {
            double[] p = m.roadPoint(road, s), q = m.roadPoint(road, Math.min(S1 + 1, s + 0.5));
            double dx = q[0] - p[0], dz = q[1] - p[1], len = Math.hypot(dx, dz);
            if (len < 1e-6) continue;
            double nx = -dz / len, nz = dx / len;
            double t = (s - S0) / (S1 - S0);
            double lin = ya + (yb - ya) * t;
            double hump = 80 - Math.abs(s - CROSS) * 0.12;
            double surf = Math.max(lin, hump);
            for (double v = -ROOF; v <= ROOF; v += 0.35) {
                int x = (int) Math.floor(p[0] + nx * v), z = (int) Math.floor(p[1] + nz * v);
                long k = BlockPlan.key(x, 0, z);
                Col old = cols.get(k);
                if (old == null || Math.abs(v) < Math.abs(old.side())) cols.put(k, new Col(s, v, surf));
            }
        }
        for (Map.Entry<Long, Col> e : cols.entrySet()) {
            int x = BlockPlan.keyX(e.getKey()), z = BlockPlan.keyZ(e.getKey());
            Col c = e.getValue();
            double av = Math.abs(c.side());
            int surf2 = (int) Math.round(c.surf() * 2);
            int top = surf2 / 2;
            boolean half = (surf2 & 1) == 1;
            int deck = half ? top : top - 1;   // highest full block
            boolean covered = c.s() >= COVER0 && c.s() <= COVER1;
            if (av <= WALL) {
                double q = Rand.patch(salt, x, z, 2.5);
                // deck
                if (av <= HALF) {
                    String setts = q > 0.4 ? "POLISHED_TUFF" : q > -0.2 ? "TUFF_BRICKS" : q > -0.55 ? "STONE_BRICKS" : "MOSSY_STONE_BRICKS";
                    plan.set(x, deck, z, BlockSpec.of(setts));
                    if (half) plan.set(x, deck + 1, z, Mat.of("TUFF_BRICKS").slab(false));
                    for (int y = deck + (half ? 2 : 1); y <= deck + 5; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                } else {
                    // parapet: two solid courses, a wall-block coping
                    for (int y = deck; y <= deck + 1; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 1, x, y, z, 70, 200)));
                    plan.set(x, deck + 2, z, BlockSpec.of(covered ? "POLISHED_TUFF_WALL" : "TUFF_BRICK_WALL"));
                }
                // under the deck: piers every nine, arches between, solid where the ground is close
                int gt = g.top(x, z);
                double along = c.s() - S0;
                double ph = ((along + 4.5) % 9 + 9) % 9 - 4.5;      // -4.5..4.5, 0 at the pier
                boolean pier = Math.abs(ph) < 1.4;
                double gap = deck - gt - 1;
                int under;
                if (pier || gap <= 3) under = gt + 1;
                else {
                    double e2 = Math.min(1, Math.abs(Math.abs(ph) - 4.5) / 3.1);
                    double rise = Math.min(gap - 1.5, 4.5);
                    under = (int) Math.round(deck - 1 - rise * Math.sqrt(Math.max(0, 1 - e2 * e2)) + 0.4);
                    under = Math.max(gt + 1, Math.min(deck - 1, under));
                }
                // keep the gorge road clear: at least four of headroom over it
                if (g.col(x, z).onRoad() && Math.abs(c.s() - CROSS) < 12) under = Math.max(under, Math.min(deck - 1, gt + 5));
                for (int y = under; y < deck; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 2, x, y, z, gt + 2, 200)));
                if (under > gt + 1) {
                    plan.set(x, under, z, Gothic.HEAD.slab(true));
                    for (int y = gt + 1; y < under; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                }
                if (pier && gap > 3) {
                    // a cutwater skirt at the pier foot
                    plan.set(x, gt + 1, z, BlockSpec.of("MOSSY_STONE_BRICKS"));
                    plan.set(x, gt, z, BlockSpec.of("COBBLED_DEEPSLATE"));
                }
            }
            // the roof over the covered middle: stepped slate on posts
            if (covered) {
                int ridge = deck + 7;
                double hgt = ridge - av * 0.75;
                int y2 = (int) Math.round(hgt * 2);
                int ry = y2 / 2;
                boolean rs = (y2 & 1) == 1;
                if (av > WALL - 0.6 || av <= ROOF) {
                    String tile = av < 0.6 ? "POLISHED_BLACKSTONE_BRICKS" : Rand.patch(salt + 3, x, z, 3) > 0.45 ? "COBBLED_DEEPSLATE" : "DEEPSLATE_TILES";
                    if (rs) {
                        plan.set(x, ry, z, Mat.of(tile.equals("POLISHED_BLACKSTONE_BRICKS") ? "POLISHED_BLACKSTONE_BRICKS" : tile).slab(false));
                    } else {
                        plan.set(x, ry - 1, z, BlockSpec.of(tile));
                    }
                }
                // posts on the parapet every five along, lantern hung between
                double along = c.s() - COVER0;
                int slot = (int) Math.floor(along);
                if (av > HALF && av <= WALL && Math.abs(along % 5) < 0.3) {
                    for (int y = deck + 2; y < (int) Math.floor(ridge - av * 0.75) - 1; y++) plan.set(x, y, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
                }
                if (av < 0.5 && slot % 6 == 3) plan.set(x, ry - (rs ? 1 : 2), z, BlockSpec.of("LANTERN", "hanging=true"));
            }
        }
        // toll towers at each end of the covered way, beside the parapet on the downstream (east) side
        for (double s : new double[]{COVER0 - 3, COVER1 + 3}) {
            double[] p = m.roadPoint(road, s), q = m.roadPoint(road, s + 0.5);
            double dx = q[0] - p[0], dz = q[1] - p[1], len = Math.hypot(dx, dz);
            double nx = -dz / len, nz = dx / len;
            int tx = (int) Math.floor(p[0] + nx * 7.5), tz = (int) Math.floor(p[1] + nz * 7.5);
            tower(plan, g, tx, tz, (int) Math.round(Math.max(ya + (yb - ya) * (s - S0) / (S1 - S0), 80 - Math.abs(s - CROSS) * 0.12)), salt + (long) s);
        }
        plan.anchor(new BlockPlan.Anchor("view", mid[0] + 40, 92, mid[1] - 30, Props.yaw(-40, 30), 16));
        plan.anchor(new BlockPlan.Anchor("deck", mid[0] + 0.5, 81, mid[1] + 0.5, Props.yaw(-0.55, -0.83), 0));
        double[] under = m.roadPoint(road, CROSS);
        plan.anchor(new BlockPlan.Anchor("underpass", under[0] - 10, g.top((int) under[0] - 10, (int) under[1] + 10) + 1, under[1] + 10, Props.yaw(10, -10), -10));
        Waysides.build(plan, ctx, Waysides.MIRE, salt + 7000);
        return plan;
    }

    /** A squat 5×5 toll tower from the ground to above the deck, a slate pyramid cap and an ember lamp. */
    private void tower(BlockPlan plan, Ground g, int x, int z, int deckY, long salt) {
        int gt = Integer.MAX_VALUE;
        for (int bx = x - 2; bx <= x + 2; bx++) for (int bz = z - 2; bz <= z + 2; bz++) gt = Math.min(gt, g.top(bx, bz));
        int top = deckY + 7;
        for (int y = gt; y <= top; y++) {
            for (int bx = x - 2; bx <= x + 2; bx++) {
                for (int bz = z - 2; bz <= z + 2; bz++) {
                    boolean edge = Math.abs(bx - x) == 2 || Math.abs(bz - z) == 2;
                    boolean corner = Math.abs(bx - x) == 2 && Math.abs(bz - z) == 2;
                    if (!edge) {
                        plan.set(bx, y, bz, y == deckY ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.AIR);
                        continue;
                    }
                    String m = corner ? "POLISHED_TUFF" : Gothic.stone(salt, bx, y, bz, gt + 2, top - 2);
                    boolean slit = !corner && (bx == x || bz == z) && y > gt + 2 && (y - gt) % 4 == 1;
                    plan.set(bx, y, bz, BlockSpec.of(slit ? "IRON_BARS" : m));
                }
            }
        }
        for (int k = 0; k <= 2; k++) {
            int r = 3 - k;
            for (int bx = x - r; bx <= x + r; bx++) {
                for (int bz = z - r; bz <= z + r; bz++) {
                    if (Math.max(Math.abs(bx - x), Math.abs(bz - z)) != r) continue;
                    plan.set(bx, top + 1 + k, bz, BlockSpec.of("DEEPSLATE_TILES"));
                }
            }
        }
        plan.set(x, top + 4, z, BlockSpec.of("DEEPSLATE_TILE_WALL"));
        plan.set(x, top + 5, z, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
        plan.set(x, top + 6, z, Mat.of("DEEPSLATE_TILES").slab(false));
        // a door at the foot facing away from the bridge, a banner over it
        plan.set(x, gt + 1, z + 2, BlockSpec.AIR);
        plan.set(x, gt + 2, z + 2, BlockSpec.AIR);
        plan.set(x, gt + 4, z + 3, BlockSpec.of("ORANGE_WALL_BANNER", "facing=south"));
        plan.set(x, gt, z + 3, BlockSpec.of("POLISHED_TUFF"));
        Props.wallLantern(plan, x + 1, gt + 3, z + 2, Dir.SOUTH, "DARK_OAK");
    }
}
