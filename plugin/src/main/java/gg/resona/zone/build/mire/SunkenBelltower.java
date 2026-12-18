package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.build.kit.Wharf;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * 가라앉은 종루 (sunken belltower) (docs/WORLD.md §3.6): a lone bell tower that sank on one side into its own pool
 * and leans hard to the south-west, its belfry still hung with a bell that rings when the wind finds it. A plank
 * landing on piles reaches its foot. East of it, on the dry rise, the {@code mire_sunken_belltower} waystone stands on
 * a ring of tuff setts, and the herbalist Bori keeps a raised hut there with drying racks and a mushroom bed. A
 * mud-brick lane runs from the thaw road to the shrine and on to the pool; this planner also lays the thaw road's
 * boardwalks through the middle of the mire (z -1250 .. -800).
 */
public final class SunkenBelltower implements SitePlanner {

    @Override
    public String site() {
        return "sunken_belltower";
    }

    @Override
    public int version() {
        return 3;
    }

    static final int W = MireKit.WATER_TOP;
    static final int BASE = 55, HEIGHT = 34, SPIRE = 13;
    static final double LEAN = Math.toRadians(16);

    private int[] way;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0x5B7;
        way = ctx.waystone("mire_sunken_belltower");
        if (way == null) way = new int[]{-1420, -1060};
        int cx = ctx.cx(), cz = ctx.cz();
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 22, 50, 110, 4));
        plan.sweep(BlockPlan.SweepOp.circle(way[0] + 0.5, way[1] + 0.5, 22, 55, 100, 4));
        pool(plan, g, cx, cz, salt);
        int[] bell = tower(plan, cx, cz, salt + 10);
        landing(plan, g, cx, cz, salt + 20);
        shrine(plan, g, salt + 30);
        hut(plan, g, salt + 40);
        lanes(plan, g, cx, cz, salt + 50);
        MireRoads.thawSpans(plan, ctx, -1250, -800, salt + 60);
        MireKit.snags(plan, g, cx - 18, cz - 14, 4, 6, salt + 70);
        MireKit.snags(plan, g, way[0] + 19, way[1] + 16, 3, 4, salt + 71);
        MireKit.mangrove(plan, g, cx + 13, cz - 12, 8, salt + 72);
        MireKit.mangrove(plan, g, cx - 9, cz + 16, 7, salt + 73);
        MireKit.dress(plan, g, cx - 24, cz - 24, way[0] + 22, way[1] + 22, 0.45, salt + 80,
                (x, z) -> Math.hypot(x - way[0], z - way[1]) > 13);
        plan.anchor(new BlockPlan.Anchor("bell", bell[0] + 0.5, bell[1], bell[2] + 0.5, 0, -30));
        plan.anchor(new BlockPlan.Anchor("view", cx + 28.5, 72, cz - 22.5, Props.yaw(-28, 22), 12));
        plan.anchor(new BlockPlan.Anchor("landing", cx + 9.5, W + 2, cz + 0.5, 90, -40));
        plan.anchor(new BlockPlan.Anchor("square", way[0] + 0.5, g.top(way[0], way[1] - 4) + 1, way[1] - 4.5, 0, 0));

        // the waystone owns its clearing
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            double dx = x + 0.5 - (way[0] + 0.5), dz = z + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5 && y > g.top(x, z) && !plan.cells().get(k).isAir()) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        return plan;
    }

    private void pool(BlockPlan plan, Ground g, int cx, int cz, long salt) {
        for (int x = cx - 23; x <= cx + 23; x++) {
            for (int z = cz - 23; z <= cz + 23; z++) {
                double a = Math.atan2(z - cz, x - cx);
                double R = 17 + 2.5 * Math.sin(a * 2 + 0.7) + 1.8 * Rand.patch(salt, x, z, 7);
                double d = Math.hypot(x + 0.5 - cx - 0.5, z + 0.5 - cz - 0.5);
                if (d > R) continue;
                int top = g.top(x, z);
                double t = 1 - d / R;
                int bed = W - (int) Math.round(Math.min(7, 1 + 8 * Math.pow(t, 0.7)));
                for (int y = bed + 1; y <= W; y++) plan.set(x, y, z, BlockSpec.of("WATER"));
                for (int y = W + 1; y <= Math.max(top, W + 1); y++) plan.set(x, y, z, BlockSpec.AIR);
                double q = Rand.patch(salt + 1, x, z, 3);
                plan.set(x, bed, z, BlockSpec.of(q > 0.3 ? "MUD" : q > -0.3 ? "CLAY" : "GRAVEL"));
                g.carve(x, z, bed, W + 1);
                if (W - bed >= 3 && Rand.u(salt + 2, x, z) < 0.1) {
                    plan.set(x, bed + 1, z, BlockSpec.of("TALL_SEAGRASS", "half=lower"));
                    plan.set(x, bed + 2, z, BlockSpec.of("TALL_SEAGRASS", "half=upper"));
                }
                if (t < 0.5 && Rand.patch(salt + 3, x, z, 4) > 0.3 && Rand.u(salt + 4, x, z) < 0.5) plan.set(x, W + 1, z, BlockSpec.of("LILY_PAD"));
            }
        }
    }

    /**
     * The leaning tower: a 7×7 shaft from the pool bed sheared toward the south-west a block every four, buttressed at
     * the corners near the foot, an open belfry with the bell, a parapet and a broken slate cap. Returns the bell cell.
     */
    private int[] tower(BlockPlan plan, int cx, int cz, long salt) {
        double t = Math.tan(LEAN);
        double lx = -0.70710678, lz = 0.70710678;   // lean toward the south-west
        int[] bell = null;
        int top = BASE + HEIGHT;
        int belfry = top - 9;
        for (int y = BASE; y <= top + SPIRE; y++) {
            double off = (y - BASE) * t;
            int ox = (int) Math.round(off * lx), oz = (int) Math.round(off * lz);
            int x0 = cx - 3 + ox, z0 = cz - 3 + oz, x1 = cx + 3 + ox, z1 = cz + 3 + oz;
            int mx = cx + ox, mz = cz + oz;
            if (y <= top) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                        boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                        if (!edge) {
                            plan.set(x, y, z, y <= W ? BlockSpec.of("WATER") : BlockSpec.AIR);
                            continue;
                        }
                        String m = corner && y % 3 == 0 ? "CHISELED_TUFF_BRICKS" : Gothic.stone(salt, x, y, z, W + 1, top - 4);
                        // belfry openings: pointed, three wide in the middle of each face
                        int along = (x == x0 || x == x1) ? z - mz : x - mx;
                        if (!corner && y > belfry && y <= belfry + 5 && Math.abs(along) <= 1) {
                            int rise = y - belfry;
                            if (rise <= 4 || (rise == 5 && along == 0)) m = rise == 1 ? "POLISHED_TUFF_WALL" : null;
                        }
                        // narrow slits up the shaft
                        if (!corner && along == 0 && y > W + 4 && y < belfry - 2 && (y - BASE) % 7 < 2) m = "IRON_BARS";
                        plan.set(x, y, z, m == null ? BlockSpec.AIR : BlockSpec.of(m));
                    }
                }
                if (y == belfry) for (int x = x0 + 1; x < x1; x++) for (int z = z0 + 1; z < z1; z++) plan.set(x, y, z, BlockSpec.of("SPRUCE_PLANKS"));
                if (y == belfry + 6) {
                    for (int x = x0 + 1; x < x1; x++) plan.set(x, y, mz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
                    plan.set(mx, y - 1, mz, BlockSpec.of("BELL", "attachment=ceiling,facing=north,powered=false"));
                    bell = new int[]{mx, y - 1, mz};
                }
                // string courses
                if ((y - BASE) % 10 == 9 && y < belfry) {
                    for (int x = x0 - 1; x <= x1 + 1; x++) {
                        for (int z = z0 - 1; z <= z1 + 1; z++) {
                            boolean ring = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
                            if (!ring || (x == x0 - 1 || x == x1 + 1) && (z == z0 - 1 || z == z1 + 1)) continue;
                            Dir out = x == x0 - 1 ? Dir.WEST : x == x1 + 1 ? Dir.EAST : z == z0 - 1 ? Dir.NORTH : Dir.SOUTH;
                            if (plan.get(x, y, z) == null || plan.get(x, y, z).isAir()) plan.set(x, y, z, Gothic.TRIM.stairs(out.opposite(), true));
                        }
                    }
                }
            } else {
                // the spire: a tall slate needle (it is what the bog people see from the thaw road, a black pin leaning
                // over the reeds), eaves flared one block past the parapet, a hole torn in its north-east face, a
                // weather-vane rod at the tip
                int k = y - top - 1;
                double rr = k == 0 ? 4.6 : 3.9 * Math.pow(1 - k / (double) SPIRE, 1.25);
                for (int x = mx - 5; x <= mx + 5; x++) {
                    for (int z = mz - 5; z <= mz + 5; z++) {
                        double d = Math.max(Math.abs(x - mx), Math.abs(z - mz)) * 0.72 + Math.hypot(x - mx, z - mz) * 0.28;
                        if (d > rr + 0.35) continue;
                        boolean shell = d > rr - 1.05 || k == 0;
                        if (!shell) {
                            plan.set(x, y, z, BlockSpec.AIR);
                            continue;
                        }
                        if (k > 1 && k < SPIRE - 4 && x > mx && z < mz && Rand.u(salt + 9, x, y, z) < 0.55) continue;   // torn face
                        String m = k == 0 ? "POLISHED_DEEPSLATE" : Rand.u(salt + 10, x, y, z) < 0.12 ? "COBBLED_DEEPSLATE" : "DEEPSLATE_TILES";
                        plan.set(x, y, z, BlockSpec.of(m));
                    }
                }
                if (rr < 0.9) plan.set(mx, y, mz, BlockSpec.of(k >= SPIRE - 1 ? "LIGHTNING_ROD" : "DEEPSLATE_TILE_WALL"));
            }
        }
        // corner buttresses at the foot, the downhill (south-west) pair heavier: the tower is falling onto them
        int[][] corners = {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}};
        for (int[] c : corners) {
            boolean heavy = c[0] < 0 && c[1] > 0;
            int h = heavy ? 14 : 8;
            for (int y = BASE; y <= BASE + h; y++) {
                double off = (y - BASE) * t;
                int ox = (int) Math.round(off * lx), oz = (int) Math.round(off * lz);
                int bx = cx + c[0] + ox + Integer.signum(c[0]), bz = cz + c[1] + oz + Integer.signum(c[1]);
                plan.set(bx, y, bz, BlockSpec.of(Gothic.stone(salt + 3, bx, y, bz, W + 1, 999)));
                if (heavy && y < BASE + h - 4) {
                    plan.set(bx + Integer.signum(c[0]), y, bz, BlockSpec.of(Gothic.stone(salt + 4, bx, y, bz, W + 1, 999)));
                    plan.set(bx, y, bz + Integer.signum(c[1]), BlockSpec.of(Gothic.stone(salt + 4, bx, y, bz, W + 1, 999)));
                }
            }
        }
        // fallen blocks of the cap in the pool on the downhill side
        for (int i = 0; i < 7; i++) {
            int bx = cx - 6 - (int) (Rand.u(salt + 5, i) * 6), bz = cz + 5 + (int) (Rand.u(salt + 6, i) * 6);
            plan.set(bx, W, bz, BlockSpec.of(i % 2 == 0 ? "DEEPSLATE_TILES" : "TUFF_BRICKS"));
            if (i % 3 == 0) plan.set(bx, W + 1, bz, Mat.of("DEEPSLATE_TILES").slab(false));
        }
        return bell == null ? new int[]{cx, top, cz} : bell;
    }

    /** A plank landing on piles from the east bank to the tower's foot. */
    private void landing(BlockPlan plan, Ground g, int cx, int cz, long salt) {
        Stilts.Deck d = new Stilts.Deck();
        int bank = cx + 6;
        for (int x = cx + 6; x <= cx + 24; x++) if (!g.wet(x, cz) && plan.get(x, W, cz) == null) { bank = x; break; }
        d.walk(new double[]{bank + 1.5, cz + 0.5, cx + 5.5, cz + 0.5}, 3.2, W + 1);
        d.rect(cx + 5, cz - 2, cx + 8, cz + 2, W + 1);
        d.lamp(cx + 5, cz - 2);
        d.lamp(cx + 5, cz + 2);
        d.build(plan, g, MireKit.DECKS, salt);
        Wharf.punt(plan, g, cx + 7, cz + 4, Dir.EAST, 5, "DARK_OAK", salt + 1);
        Wharf.mooring(plan, g, cx + 9, cz + 3, W + 2, "DARK_OAK_LOG");
    }

    /** The shrine square: tuff setts in a ring round the waystone, lamps just outside, a bench. */
    private void shrine(BlockPlan plan, Ground g, long salt) {
        double cx = way[0] + 0.5, cz = way[1] + 0.5;
        for (int x = way[0] - 13; x <= way[0] + 13; x++) {
            for (int z = way[1] - 13; z <= way[1] + 13; z++) {
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                double edge = 10.5 + 1.5 * Rand.patch(salt, x, z, 5);
                if (d > edge) continue;
                Ground.Col c = g.col(x, z);
                int y = c.top();
                // the shrine owns its pad and clearing: inside r 10.5 the ground is re-surfaced in place, never raised
                boolean clearing = Math.hypot(x - way[0], z - way[1]) <= 10.5;
                if (clearing && (Math.abs(x - way[0]) <= 4 && Math.abs(z - way[1]) <= 4 || c.wet())) continue;
                if (c.wet()) for (int yy = y; yy < c.water(); yy++) plan.set(x, yy, z, BlockSpec.of("PACKED_MUD"));
                if (c.wet()) y = c.water() - 1;
                double t = Rand.patch(salt + 2, x, z, 3.5);
                String m = d < 5.6 ? "CHISELED_TUFF" : d > 6.6 && d < 7.5 ? "TUFF_BRICKS"
                        : edge - d < 1.2 ? (Rand.u(salt + 3, x, z) < 0.5 ? "MUD" : "MOSS_BLOCK") : t > 0.35 ? "PACKED_MUD" : t > -0.4 ? "POLISHED_TUFF" : "MUD_BRICKS";
                plan.set(x, y, z, BlockSpec.of(m));
                plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
            }
        }
        int[][] l = {{-12, -5}, {12, -6}, {-11, 8}, {11, 7}};
        for (int i = 0; i < l.length; i++) MireKit.lamp(plan, g, way[0] + l[i][0], way[1] + l[i][1], salt + 10 + i);
    }

    /** Bori's raised hut west of the shrine, with drying racks, a mushroom bed and a water cauldron. */
    private void hut(BlockPlan plan, Ground g, long salt) {
        int x0 = way[0] - 21, z0 = way[1] - 3, w = 7, d = 7;
        int floor = MireKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1) + 3;
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, floor, 1, Dir.EAST, MireKit.mangrove(salt), Mat.of("PACKED_MUD", "MUD_BRICK_STAIRS",
                "MUD_BRICK_SLAB", null), MireKit.POST, MireKit.BEAM, "MANGROVE_PLANKS", false, 0, House.Fit.SHOP, salt, MireKit.TRIM));
        Stilts.raise(plan, g, x0, z0, x0 + w - 1, z0 + d - 1, floor, "DARK_OAK_LOG", "STRIPPED_MANGROVE_LOG", MireKit.WOOD, true, salt + 1);
        Stilts.Deck deck = new Stilts.Deck();
        deck.rect(b.frontX(), z0 - 1, b.frontX() + 2, z0 + d, floor);
        for (int x = b.frontX(); x <= b.frontX() + 2; x++) deck.open(x, z0 - 1);
        deck.lamp(b.frontX() + 2, z0 + d);
        deck.build(plan, g, MireKit.DECKS, salt + 2);
        Stilts.steps(plan, g, b.frontX(), z0 - 1, floor, Dir.NORTH, 3, "MANGROVE_STAIRS", "MANGROVE_FENCE", salt + 3);
        plan.anchor(new BlockPlan.Anchor("bori", b.inner()[0] + 1.5, floor + 1, b.frontZ() + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("door.bori", b.frontX() + 0.5, floor + 1, b.frontZ() + 0.5, -90, 0));
        // the herb yard south of the hut
        int gy = MireKit.median(g, x0, z0 + d + 1, x0 + w, z0 + d + 6);
        for (int x = x0; x <= x0 + w; x++) {
            for (int z = z0 + d + 2; z <= z0 + d + 6; z++) {
                boolean rim = x == x0 || x == x0 + w || z == z0 + d + 2 || z == z0 + d + 6;
                plan.set(x, gy, z, BlockSpec.of(rim ? "MUD_BRICKS" : "MYCELIUM"));
                for (int y = g.top(x, z) + 1; y < gy; y++) plan.set(x, y, z, BlockSpec.of("PACKED_MUD"));
                if (!rim) {
                    double u = Rand.u(salt + 4, x, z);
                    plan.set(x, gy + 1, z, BlockSpec.of(u < 0.3 ? "BROWN_MUSHROOM" : u < 0.55 ? "RED_MUSHROOM" : u < 0.8 ? "FERN" : "SHORT_GRASS"));
                }
            }
        }
        Wharf.rack(plan, x0 - 2, gy, z0 + 1, Dir.SOUTH, 4, MireKit.WOOD, salt + 5);
        plan.set(x0 + w + 1, gy + 1, z0 + d + 3, BlockSpec.of("WATER_CAULDRON", "level=3"));
        Props.barrel(plan, x0 + w + 1, gy + 1, z0 + d + 4, true, Dir.NORTH);
    }

    private void lanes(BlockPlan plan, Ground g, int cx, int cz, long salt) {
        // from the thaw road to the shrine, and from the shrine to the tower landing
        Paths.lay(plan, g, new double[]{-1371, way[1] + 1.5, -1392, way[1] - 1, way[0] + 11, way[1] + 0.5}, 2.6, MireKit.LANE, salt);
        Paths.lay(plan, g, new double[]{way[0] - 11, way[1] + 6, way[0] - 26, way[1] + 12, cx + 26, cz - 2, cx + 21, cz + 0.5}, 2.4, MireKit.LANE, salt + 1);
        MireKit.lamp(plan, g, -1390, way[1] - 4, salt + 2);
        MireKit.lamp(plan, g, way[0] - 28, way[1] + 9, salt + 3);
    }
}
