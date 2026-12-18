package gg.resona.zone.build.deep;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Scaffold;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 사슬 곁 계단 (The Chainside Stair) (docs/WORLD.md §3.7, §8): beside the Clapper's chain, a spiral stair tower climbs
 * from the crater floor to the rim of the first sky island (clapper_landing) — the way up to the Fallen Belfry.
 *
 * <p>A solid deepslate core (r 3.5) with a helical ribbon of deepslate-tile stairs round it (walk r 4–7, about 23
 * blocks of rise a turn), an iron-bar rail at the outer edge, six deepslate-brick pillars outside the rail tied by a
 * polished ring beam every turn and timber radial beams under the ribbon (the scaffold the builders left in), a rest
 * balcony with a bench and soul lantern every 40 blocks of climb, a gate at the foot facing the arena, and at the top
 * a half-round landing and a short bridge onto the island. The tower stands a few blocks out from the site point,
 * away from the island, so its shaft clears the island's rim.
 */
public final class ChainsideStair implements SitePlanner {

    public static final String SITE = "chainside_stair";
    public static final int VERSION = 1;

    static final double CORE = 3.5, WALK_IN = 3.6, WALK_OUT = 7.0, PILLAR_R = 8.2;
    static final int TOP = 178;   // feet on the top landing (island top ~177 at the rim)

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return VERSION;
    }

    @Override
    public int priority() {
        return 45;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xC5A1;
        // shift the tower out from the island so the shaft clears its rim
        double ix = 215, iz = -1250;
        double sx = ctx.site.x(), sz = ctx.site.z();
        double ox0 = sx - ix, oz0 = sz - iz, ol = Math.hypot(ox0, oz0);
        int cx = (int) Math.floor(sx + ox0 / ol * 6.5), cz = (int) Math.floor(sz + oz0 / ol * 6.5);
        double ox = cx + 0.5, oz = cz + 0.5;
        int base = g.top(cx, cz);
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) if (dx * dx + dz * dz <= 81) base = Math.min(base, g.top(cx + dx, cz + dz));
        int y0 = base + 2;                       // feet at the foot of the helix (on the plinth)

        // orientation: the helix starts facing the arena; the bridge leaves toward the island
        double origin = Math.toDegrees(Math.atan2(-1180 - oz, 150 - ox));
        double bridgeA = Math.toDegrees(Math.atan2(iz - oz, ix - ox));
        double bridgePhi = Math.floorMod((long) Math.round(bridgeA - origin), 360L);
        double arrive = Math.floorMod((long) Math.round(bridgePhi - 100), 360L);   // arrive 100° before the bridge
        double turns = Math.round((TOP - y0) / 23.0 - arrive / 360.0) + arrive / 360.0;
        double rise = (TOP - y0) / turns;

        plinth(plan, g, cx, cz, base, origin, salt);
        helix(plan, g, ox, oz, y0, rise, turns, origin, salt);
        frame(plan, g, ox, oz, base, rise, y0, origin, salt);
        landings(plan, ox, oz, y0, rise, turns, origin, salt);
        top(plan, g, ox, oz, rise, turns, origin, bridgeA, salt);

        double ea = Math.toRadians(origin);
        plan.anchor(new BlockPlan.Anchor("foot", ox + Math.cos(ea) * 11, base + 1, oz + Math.sin(ea) * 11,
                TheClapper.yaw(-Math.cos(ea), -Math.sin(ea)), -20));
        double ba = Math.toRadians(bridgeA);
        plan.anchor(new BlockPlan.Anchor("top", ox + Math.cos(ba) * 4, TOP, oz + Math.sin(ba) * 4, TheClapper.yaw(Math.cos(ba), Math.sin(ba)), 0));
        return plan;
    }

    /** Feet height on the helix at local angle phi (degrees from the origin) on turn k. */
    static double feet(int y0, double rise, double phi, int k) {
        return y0 + rise * (phi / 360.0 + k);
    }

    // ------------------------------------------------------------------ plinth and gate

    /** An octagonal deepslate plinth two courses high (r 9.5) with three steps and a gate on the arena side. */
    private void plinth(BlockPlan plan, Ground g, int cx, int cz, int base, double origin, long salt) {
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                double oct = Math.max(Math.abs(dx) + 0.0, Math.abs(dz)) * 0.62 + (Math.abs(dx) + Math.abs(dz)) * 0.38;
                if (oct > 10.6) continue;
                int x = cx + dx, z = cz + dz, gy = g.top(x, z);
                int top = oct > 9.4 ? base : base + 1;
                for (int y = Math.min(gy, base) - 1; y <= top; y++) {
                    plan.set(x, y, z, BlockSpec.of(y == top ? (oct > 9.4 ? "POLISHED_DEEPSLATE" : DeepKit.masonry(salt, x, y, z, base, top))
                            : DeepKit.masonry(salt, x, y, z, base, top)));
                }
                for (int y = top + 1; y <= Math.max(gy, top) + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                if (oct > 9.4 && oct <= 10.6) plan.set(x, base + 1, z, DeepKit.POLISHED.slab(false));
            }
        }
        // the gate: two pillars and a lintel at r 9 on the arena side, a hanging soul lantern and a hush mark
        double a = Math.toRadians(origin);
        double tx = -Math.sin(a), tz = Math.cos(a);
        for (int s = -1; s <= 1; s += 2) {
            int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * 9 + tx * 3 * s), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * 9 + tz * 3 * s);
            for (int y = base + 2; y <= base + 7; y++) plan.set(x, y, z, BlockSpec.of(y == base + 7 ? "CHISELED_DEEPSLATE" : "DEEPSLATE_BRICKS"));
        }
        for (double s = -3; s <= 3.01; s += 0.5) {
            int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * 9 + tx * s), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * 9 + tz * s);
            plan.set(x, base + 8, z, BlockSpec.of(Math.abs(s) < 0.6 ? "CHISELED_DEEPSLATE" : "POLISHED_DEEPSLATE"));
        }
        int lx = (int) Math.floor(cx + 0.5 + Math.cos(a) * 9), lz = (int) Math.floor(cz + 0.5 + Math.sin(a) * 9);
        Scaffold.hangLantern(plan, lx, base + 8, lz, 1, DeepKit.SOUL_LANTERN);
    }

    // ------------------------------------------------------------------ the helix

    /**
     * Treads on every turn: a tile ribbon two blocks thick (tread + polished underside), stairs where the next cell
     * along is a block higher, headroom cleared (it cuts through the island's rim near the top), the iron-bar rail.
     */
    private void helix(BlockPlan plan, Ground g, double ox, double oz, int y0, double rise, double turns, double origin, long salt) {
        int R = (int) Math.ceil(PILLAR_R + 2);
        int kMax = (int) Math.ceil(turns) + 1;
        double endFeet = feet(y0, rise, 0, 0) + rise * turns;
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                double x = ox + dx, z = oz + dz;
                int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
                double r = Math.hypot(dx, dz);
                if (r < WALK_IN || r > WALK_OUT + 0.35) continue;
                double wa = Math.toDegrees(Math.atan2(dz, dx));
                double phi = Math.floorMod((long) Math.round((wa - origin) * 1000), 360000L) / 1000.0;
                double step = Math.toDegrees(1.0 / r);
                Dir travel = Dir.of(-Math.sin(Math.toRadians(wa)), Math.cos(Math.toRadians(wa)));
                for (int k = 0; k <= kMax; k++) {
                    double f = feet(y0, rise, phi, k);
                    if (f > endFeet + 0.01) break;
                    int yt = (int) Math.floor(f) - 1;
                    int prev = (int) Math.floor(feet(y0, rise, phi - step, k)) - 1;
                    boolean stairs = prev < yt;
                    for (int y = yt + 1; y <= yt + 4; y++) {
                        BlockSpec cur = plan.get(bx, y, bz);
                        if (cur == null) plan.set(bx, y, bz, BlockSpec.AIR);
                    }
                    double p = Rand.patch(salt, bx, yt, bz, 2.2);
                    Mat m = p > 0.45 ? DeepKit.DEEP_BRICK : p < -0.5 ? Mat.of("CRACKED_DEEPSLATE_TILES", null, null, null) : DeepKit.DEEP_TILE;
                    plan.set(bx, yt, bz, stairs ? DeepKit.DEEP_TILE.stairs(travel, false) : m.block());
                    BlockSpec under = plan.get(bx, yt - 1, bz);
                    if (under == null || under.isAir()) plan.set(bx, yt - 1, bz, DeepKit.POLISHED.slab(true));
                    if (r > WALK_OUT - 0.45) plan.set(bx, yt + 1, bz, BlockSpec.of("IRON_BARS"));
                }
            }
        }
    }

    // ------------------------------------------------------------------ core, pillars, beams

    /**
     * The core (deepslate courses with a carved band each turn and soul lanterns in niches), six pillars with ring
     * beams once a turn, and radial timber beams under the ribbon every 45°.
     */
    private void frame(BlockPlan plan, Ground g, double ox, double oz, int base, double rise, int y0, double origin, long salt) {
        int R = (int) Math.ceil(PILLAR_R + 2);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = (int) Math.floor(ox + dx), z = (int) Math.floor(oz + dz);
                double r = Math.hypot(dx, dz);
                if (r < CORE) {
                    for (int y = base + 2; y <= TOP - 1; y++) {
                        int band = Math.floorMod(y - y0, (int) Math.round(rise));
                        String m = band == 0 ? "POLISHED_DEEPSLATE" : band == 1 && r > CORE - 1.2 ? "CHISELED_DEEPSLATE"
                                : DeepKit.masonry(salt, x, y, z, base + 4, TOP);
                        plan.set(x, y, z, BlockSpec.of(m));
                    }
                }
            }
        }
        // six pillars (2×2) and ring beams
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(origin + 30 + i * 60);
            int px = (int) Math.floor(ox + Math.cos(a) * PILLAR_R - 0.5), pz = (int) Math.floor(oz + Math.sin(a) * PILLAR_R - 0.5);
            for (int y = base + 2; y <= TOP + 1; y++) {
                for (int q = 0; q < 4; q++) {
                    int bx = px + (q & 1), bz = pz + (q >> 1);
                    String m = y == TOP + 1 ? "CHISELED_DEEPSLATE" : Math.floorMod(y - y0, 23) == 0 ? "POLISHED_DEEPSLATE"
                            : Rand.patch(salt + 3, bx, y, bz, 2) > 0.5 ? "CRACKED_DEEPSLATE_BRICKS" : "DEEPSLATE_BRICKS";
                    plan.set(bx, y, bz, BlockSpec.of(m));
                }
            }
            // soul lanterns on the outer face once a turn
            int lx = (int) Math.floor(ox + Math.cos(a) * (PILLAR_R + 1.6)), lz = (int) Math.floor(oz + Math.sin(a) * (PILLAR_R + 1.6));
            for (int y = y0 + 6 + i * 4; y < TOP; y += 23) {
                plan.set(lx, y, lz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
                plan.set(lx, y + 1, lz, BlockSpec.of(DeepKit.SOUL_LANTERN));
            }
        }
        for (int y = y0 + 11; y < TOP; y += (int) Math.round(rise)) {
            for (int dx = -R; dx <= R; dx++) {
                for (int dz = -R; dz <= R; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r < PILLAR_R - 0.3 || r > PILLAR_R + 0.7) continue;
                    int x = (int) Math.floor(ox + dx), z = (int) Math.floor(oz + dz);
                    plan.setIfAbsent(x, y, z, DeepKit.POLISHED.slab(true));
                }
            }
        }
        // radial timber beams under the ribbon every 45°, on every turn
        int kMax = (int) Math.ceil((TOP - y0) / rise) + 1;
        for (int k = 0; k <= kMax; k++) {
            for (int j = 0; j < 8; j++) {
                double phi = j * 45 + 22.5;
                double f = feet(y0, rise, phi, k);
                if (f > TOP - 2) break;
                int yb = (int) Math.floor(f) - 3;
                if (yb < base + 2) continue;
                double a = Math.toRadians(origin + phi);
                for (double r = CORE; r <= PILLAR_R; r += 0.5) {
                    int x = (int) Math.floor(ox + Math.cos(a) * r), z = (int) Math.floor(oz + Math.sin(a) * r);
                    String axis = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? "x" : "z";
                    plan.setIfAbsent(x, yb, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + axis));
                }
            }
        }
    }

    // ------------------------------------------------------------------ rest balconies

    /** A balcony out over the floor every 40 blocks of climb: rail, bench, soul lantern on a post. */
    private void landings(BlockPlan plan, double ox, double oz, int y0, double rise, double turns, double origin, long salt) {
        double total = rise * turns;
        for (int m = 1; m * 40 < total - 10; m++) {
            double climb = m * 40;
            int k = (int) Math.floor(climb / rise);
            double phi = (climb - k * rise) / rise * 360;
            int yt = (int) Math.floor(y0 + climb) - 1;
            double a = Math.toRadians(origin + phi);
            for (double da = -14; da <= 14; da += 1.5) {
                double aa = a + Math.toRadians(da);
                for (double r = WALK_OUT - 0.5; r <= 11; r += 0.5) {
                    int x = (int) Math.floor(ox + Math.cos(aa) * r), z = (int) Math.floor(oz + Math.sin(aa) * r);
                    BlockSpec cur = plan.get(x, yt, z);
                    if (cur != null && cur.material().startsWith("DEEPSLATE_BRICKS")) continue;   // a pillar
                    plan.set(x, yt, z, BlockSpec.of(r > 10.4 || Math.abs(da) > 13 ? "POLISHED_DEEPSLATE" : "DEEPSLATE_TILES"));
                    plan.setIfAbsent(x, yt - 1, z, DeepKit.POLISHED.slab(true));
                    for (int y = yt + 1; y <= yt + 3; y++) {
                        BlockSpec c = plan.get(x, y, z);
                        if (c == null || c.material().equals("IRON_BARS")) plan.set(x, y, z, BlockSpec.AIR);
                    }
                    if (r > 10.4 || Math.abs(da) > 13) plan.set(x, yt + 1, z, BlockSpec.of("IRON_BARS"));
                }
            }
            // knee braces under the balcony and the bench / lamp
            int bx = (int) Math.floor(ox + Math.cos(a) * 9.5), bz = (int) Math.floor(oz + Math.sin(a) * 9.5);
            Dir out = Dir.of(Math.cos(a), Math.sin(a));
            Props.bench(plan, bx + out.dx, yt + 1, bz + out.dz, out.opposite(), out.cw(1), 2, "DARK_OAK");
            int lx = (int) Math.floor(ox + Math.cos(a + 0.2) * 10), lz = (int) Math.floor(oz + Math.sin(a + 0.2) * 10);
            plan.set(lx, yt + 1, lz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            plan.set(lx, yt + 2, lz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            plan.set(lx, yt + 3, lz, BlockSpec.of(DeepKit.SOUL_LANTERN));
            for (double da = -10; da <= 10; da += 10) {
                double aa = a + Math.toRadians(da);
                for (int i = 1; i <= 3; i++) {
                    int x = (int) Math.floor(ox + Math.cos(aa) * (10.5 - i)), z = (int) Math.floor(oz + Math.sin(aa) * (10.5 - i));
                    plan.setIfAbsent(x, yt - i, z, DeepKit.DEEP_BRICK.stairs(out.opposite(), true));
                }
            }
        }
    }

    // ------------------------------------------------------------------ the top

    /**
     * The top: a half-round landing (over the next 200° of the helix, so the last flight keeps its headroom), a
     * chiselled parapet, and a bridge of planks on beams toward the island until it meets the island's top.
     */
    private void top(BlockPlan plan, Ground g, double ox, double oz, double rise, double turns, double origin, double bridgeA, long salt) {
        double arrivePhi = (turns - Math.floor(turns)) * 360;
        int yt = TOP - 1;
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > PILLAR_R + 1.2) continue;
                double wa = Math.toDegrees(Math.atan2(dz, dx));
                double rel = Math.floorMod((long) Math.round(wa - origin - arrivePhi), 360L);
                if (r > CORE && (rel > 200 && rel < 358)) continue;
                int x = (int) Math.floor(ox + dx), z = (int) Math.floor(oz + dz);
                plan.set(x, yt, z, BlockSpec.of(r < 2 ? "CHISELED_DEEPSLATE" : r > PILLAR_R ? "POLISHED_DEEPSLATE" : "DEEPSLATE_TILES"));
                plan.setIfAbsent(x, yt - 1, z, DeepKit.POLISHED.slab(true));
                for (int y = yt + 1; y <= yt + 4; y++) plan.set(x, y, z, BlockSpec.AIR);
                if (r > PILLAR_R + 0.4) plan.set(x, yt + 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            }
        }
        // the bridge toward the island
        TerrainModel.Column c = new TerrainModel.Column();
        double a = Math.toRadians(bridgeA);
        double ca = Math.cos(a), sa = Math.sin(a);
        for (double r = PILLAR_R; r < 40; r += 0.5) {
            double x = ox + ca * r, z = oz + sa * r;
            g.model().sample(x, z, c);
            boolean land = !Double.isNaN(c.skyTop) && Math.floor(c.skyTop) >= yt - 1;
            for (double s = -1.2; s <= 1.2; s += 0.6) {
                int bx = (int) Math.floor(x - sa * s), bz = (int) Math.floor(z + ca * s);
                plan.set(bx, yt, bz, Scaffold.plank(DeepKit.TIMBER, salt, bx, yt, bz));
                for (int y = yt + 1; y <= yt + 3; y++) plan.set(bx, y, bz, BlockSpec.AIR);
                if (Math.abs(s) > 1.1) {
                    plan.set(bx, yt - 1, bz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (Math.abs(ca) > Math.abs(sa) ? "x" : "z")));
                    if (!land) plan.set(bx, yt + 1, bz, BlockSpec.of("DARK_OAK_FENCE"));
                }
            }
            if (land && r > PILLAR_R + 4) break;
        }
    }
}
