package gg.resona.zone.build.hub;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.CityFill;
import gg.resona.zone.worldgen.Dir;
import gg.resona.zone.worldgen.HubPlanner;
import gg.resona.zone.worldgen.States;

import java.util.ArrayList;
import java.util.List;

/**
 * Lumen Harbor inside its walls (docs/WORLD.md §3.1): the land between the hub disc and a curtain wall that runs from
 * beach to beach. The ground is levelled to the plaza's height, a ring street joins the three main roads, and
 * {@link CityFill} packs it with the same townhouses and gardens as the disc. The wall is a walkable rampart with round
 * towers under teal cones and a twin-towered gatehouse on every road.
 */
final class LumenCity {

    /** Hub ground level (block y of the plaza surface). */
    static final int BASE = 66;
    /** Wall centre line: a circle round (0, CZ). */
    static final double CZ = 6, R = 90;
    private static final double HALF = 1.8;
    /** Beaches begin south of this; the wall ends here in bastions standing on the sand. */
    static final int SOUTH = 42;
    private static final int DECK = BASE + 8;
    private static final double EDGE = HubPlanner.RADIUS + 0.5;

    private final Ground g;
    private final BlockPlan plan;
    private final long salt;
    private final List<double[]> gates = new ArrayList<>();   // bearing, road half width

    private LumenCity(SiteContext ctx, BlockPlan plan) {
        this.g = ctx.ground;
        this.plan = plan;
        this.salt = ctx.seed + 9000;
        for (WorldLayout.Road r : ctx.layout.roads) {
            double[] p = r.points();
            if (Math.hypot(p[0], p[1]) > HubPlanner.RADIUS + 4) continue;
            for (int i = 2; i < p.length; i += 2) {
                double a = d(p[i - 2], p[i - 1]) - R, b = d(p[i], p[i + 1]) - R;
                if (a > 0 || b < 0) continue;
                double t = a / (a - b), x = p[i - 2] + (p[i] - p[i - 2]) * t, z = p[i - 1] + (p[i + 1] - p[i - 1]) * t;
                gates.add(new double[]{Math.atan2(z - CZ, x), 2.6});
                break;
            }
        }
    }

    private static double d(double x, double z) {
        return Math.hypot(x, z - CZ);
    }

    /** Whether the town or its wall owns the column (nothing of the countryside goes here). */
    static boolean contains(double x, double z) {
        return Math.hypot(x, z) > EDGE && d(x, z) <= R + 5.5 && z <= SOUTH + 5;
    }

    static void build(SiteContext ctx, BlockPlan plan) {
        LumenCity c = new LumenCity(ctx, plan);
        c.clear();
        c.level();
        c.town();
        c.wall();
    }

    // ------------------------------------------------------------------ ground

    /** Town level inside the wall, easing down to the beach in the south and up to any hill outside the wall. */
    private int level(int x, int z) {
        int top = g.top(x, z);
        double out = d(x + 0.5, z + 0.5) - (R + HALF);
        if (out > 0) return Math.min(top, (int) (BASE + out * 1.2));   // a hill against the wall is cut back to a slope
        if (z <= 32) return BASE;
        double t = Math.clamp((z - 32) / 12.0, 0, 1);
        return (int) Math.round(BASE + (Math.min(BASE, top) - BASE) * t);
    }

    /** Clears wild trees off the ring in tiles, so the sweep never reaches into the hub disc. */
    private void clear() {
        int n = (int) R + 8;
        for (int x = -n; x <= n; x += 6) {
            for (int z = -n; z <= SOUTH; z += 6) {
                double hub = Math.hypot(x + 3, z + 3);
                if (hub < EDGE + 5 || d(x + 3, z + 3) > R + 8) continue;
                plan.sweep(BlockPlan.SweepOp.rect(x, z, x + 5, z + 5, BASE - 6, BASE + 30, (int) Math.min(5, hub - EDGE - 5)));
            }
        }
    }

    private void level() {
        int r = (int) R + 14;
        for (int x = -r; x <= r; x++) {
            for (int z = (int) CZ - r; z <= SOUTH + 6; z++) {
                double dd = d(x + 0.5, z + 0.5);
                if (Math.hypot(x + 0.5, z + 0.5) <= EDGE || dd > R + 12) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet()) continue;
                int top = c.top(), y = level(x, z);
                boolean out = dd > R + HALF;
                if (out && y == top) continue;
                boolean sand = z > 38 && y <= BASE - 1;
                String skin = sand ? "SAND" : "GRASS_BLOCK";
                for (int yy = Math.min(top, y); yy < y; yy++) plan.set(x, yy, z, BlockSpec.of(sand ? "SANDSTONE" : "DIRT"));
                if (y < top || y > top || !out) plan.set(x, y, z, BlockSpec.of(skin));
                if (y < top) plan.set(x, y - 1, z, BlockSpec.of(sand ? "SANDSTONE" : "DIRT"));
                for (int yy = y + 1; yy <= Math.max(top, y) + 3; yy++) plan.set(x, yy, z, BlockSpec.AIR);
                g.carve(x, z, y, c.water());
            }
        }
    }

    // ------------------------------------------------------------------ streets and houses

    private boolean road(int x, int z) {
        Ground.Col c = g.col(x, z);
        return c.roadClass() > 0 && c.roadD() < Math.max(2.6, c.roadHalf());
    }

    private void town() {
        CityFill f = new CityFill(plan, 0, BASE, 0, 2);
        int r = (int) R;
        for (int x = -r; x <= r; x++) {
            for (int z = (int) CZ - r; z <= CityFill.RING_SOUTH + 2; z++) {
                double hub = Math.hypot(x, z), in = R - HALF - d(x + 0.5, z + 0.5);
                if (hub <= HubPlanner.RADIUS || in < 0) continue;
                boolean main = road(x, z);
                boolean lane = in >= 1.2 && in < 3.6 || CityFill.ring(x, z)          // under the wall, round the disc
                        || hub > 66 && crossLane(x, z);
                if (main || lane) {
                    f.street(x, z);
                    if (main) mainPaving(x, z);
                    else f.pave(x, z);
                } else if (in >= 3.6 && z <= CityFill.RING_SOUTH) f.open(x, z);
            }
        }
        for (double[] a : gates) {        // the squares inside the gatehouses stay open
            for (double q = R - 16; q < R; q += 2) f.use((int) (Math.cos(a[0]) * q), (int) (CZ + Math.sin(a[0]) * q), 4);
        }
        f.houses();
        f.lamps(11);
        f.gardens();
    }

    /** Short lanes that carry the disc's lanes on from the ring street to the wall. */
    private static boolean crossLane(int x, int z) {
        double a = Math.toDegrees(Math.atan2(z, x));
        for (double b : new double[]{-140, -115, -62, -38, 14, 166}) {
            double diff = Math.toRadians(a - b);
            if (Math.abs(Math.sin(diff)) * Math.hypot(x, z) < 1.3 && Math.cos(diff) > 0) return true;
        }
        return false;
    }

    private void mainPaving(int x, int z) {
        Ground.Col c = g.col(x, z);
        String m;
        if (c.roadD() > 1.9) m = "POLISHED_ANDESITE";
        else {
            double u = Rand.u(salt, x, z);
            m = u < 0.10 ? "CRACKED_STONE_BRICKS" : u < 0.17 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS";
        }
        plan.set(x, BASE, z, BlockSpec.of(m));
    }

    // ------------------------------------------------------------------ the wall

    private String stone(int x, int y, int z, int foot) {
        double p = Rand.patch(salt + 1, x, y, z, 3.2);
        if (y <= foot + 2 && p > -0.35) return p > 0.25 ? "MOSSY_COBBLESTONE" : "COBBLESTONE";
        if (p > 0.55) return "MOSSY_STONE_BRICKS";
        if (p < -0.6) return "CRACKED_STONE_BRICKS";
        return p < -0.35 ? "ANDESITE" : "STONE_BRICKS";
    }

    /** Signed bearing difference in blocks of arc along the wall. */
    private static double arc(double a, double b) {
        double v = a - b;
        while (v > Math.PI) v -= 2 * Math.PI;
        while (v < -Math.PI) v += 2 * Math.PI;
        return v * R;
    }

    private void wall() {
        double east = Math.asin((SOUTH - CZ) / R), west = Math.PI - east;
        for (int x = -(int) R - 3; x <= R + 3; x++) {
            for (int z = (int) (CZ - R) - 3; z <= SOUTH; z++) {
                double off = d(x + 0.5, z + 0.5) - R;
                if (Math.abs(off) > HALF) continue;
                double a = Math.atan2(z + 0.5 - CZ, x + 0.5);
                double gate = Double.MAX_VALUE;
                for (double[] q : gates) gate = Math.min(gate, Math.abs(arc(a, q[0])));
                int foot = Math.min(g.top(x, z), BASE);
                int s = (int) Math.floor((a + Math.PI) * R);
                if (gate < 3.4) {        // the passage: arch, murder-hole beams, raised portcullis
                    int crown = BASE + (gate < 1.2 ? 6 : gate < 2.3 ? 6 : 5);
                    for (int y = BASE + 1; y <= crown; y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (Math.abs(off) < 0.6) plan.set(x, crown, z, BlockSpec.of("IRON_BARS"));
                    for (int y = crown + 1; y <= DECK; y++) plan.set(x, y, z, BlockSpec.of(y == DECK ? "POLISHED_ANDESITE" : stone(x, y, z, foot)));
                } else {
                    for (int y = foot - 1; y < DECK; y++) {
                        boolean band = y == DECK - 1 && Math.abs(off) > HALF - 1;
                        plan.set(x, y, z, BlockSpec.of(band ? "POLISHED_ANDESITE" : stone(x, y, z, foot)));
                    }
                    plan.set(x, DECK, z, BlockSpec.of(Rand.u(salt, x, z) < 0.3 ? "ANDESITE" : "STONE_BRICKS"));
                }
                for (int y = DECK + 1; y <= DECK + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                if (off > HALF - 1.05) {                       // battlements outside, a low kerb inside
                    plan.set(x, DECK + 1, z, BlockSpec.of(stone(x, DECK + 1, z, foot)));
                    if (Math.floorMod(s, 4) < 2) plan.set(x, DECK + 2, z, BlockSpec.of("STONE_BRICK_WALL"));
                } else if (off < -HALF + 1.05) plan.set(x, DECK + 1, z, BlockSpec.of("STONE_BRICK_WALL"));
            }
        }
        // towers: both ends, both sides of each gate, and the curtain between at even spacing
        List<double[]> marks = new ArrayList<>();
        marks.add(new double[]{west - 2 * Math.PI, 0});
        for (double[] q : gates) marks.add(new double[]{q[0], 1});
        marks.add(new double[]{east, 0});
        for (double[] m : marks) {
            while (m[0] > east + 0.01) m[0] -= 2 * Math.PI;
        }
        marks.sort(java.util.Comparator.comparingDouble(m -> m[0]));
        for (double[] m : marks) {
            if (m[1] == 0) tower(m[0], 4.6, 13, false);
            else {
                for (int s : new int[]{-1, 1}) tower(m[0] + s * 7.6 / R, 4.3, 15, true);
                gateFront(m[0]);
            }
        }
        for (int i = 1; i < marks.size(); i++) {
            double span = (marks.get(i)[0] - marks.get(i - 1)[0]) * R;
            int n = Math.max(1, (int) Math.round(span / 34)) ;
            for (int j = 1; j < n; j++) {
                tower(marks.get(i - 1)[0] + (marks.get(i)[0] - marks.get(i - 1)[0]) * j / n, 3.9, 12, false);
            }
        }
    }

    /** Round tower on the wall: a drum with arrow slits, a machicolated crown and a teal cone. */
    private void tower(double a, double r, int h, boolean gate) {
        double tx = Math.cos(a) * R, tz = CZ + Math.sin(a) * R;
        int top = BASE + h, ri = (int) Math.ceil(r + 2);
        int cx = (int) Math.floor(tx), cz = (int) Math.floor(tz);
        tx = cx + 0.5;
        tz = cz + 0.5;
        for (int x = cx - ri; x <= cx + ri; x++) {
            for (int z = cz - ri; z <= cz + ri; z++) {
                double dx = x + 0.5 - tx, dz = z + 0.5 - tz, q = Math.hypot(dx, dz);
                if (q > r + 1.1) continue;
                double off = d(x + 0.5, z + 0.5) - R;
                int foot = Math.min(g.top(x, z), BASE);
                boolean shell = q > r - 1.1;
                if (q <= r) {
                    for (int y = foot - 1; y <= top; y++) {
                        BlockSpec b;
                        if (shell) {
                            boolean slit = (Math.abs(dx) < 0.6 || Math.abs(dz) < 0.6) && off > 0.5 && (y - BASE) % 6 >= 3 && (y - BASE) % 6 <= 4 && y > BASE + 2;
                            // the rampart walk passes through the tower
                            boolean walk = y > DECK && y <= DECK + 2 && Math.abs(off) < 0.9;
                            boolean door = y > BASE && y <= BASE + 2 && off < 0 && doorway(a, dx, dz);
                            b = walk || door ? BlockSpec.AIR : slit ? BlockSpec.of("IRON_BARS")
                                    : BlockSpec.of(y == DECK || y == top ? "POLISHED_ANDESITE" : stone(x, y, z, foot));
                        } else {
                            boolean floor = y == BASE || y == DECK || y == top;
                            b = y < BASE ? BlockSpec.of("COBBLESTONE") : floor ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.AIR;
                        }
                        plan.set(x, y, z, b);
                    }
                }
                // crown: a corbelled ring one block out, battlements on it
                if (q > r - 0.1) {
                    plan.set(x, top - 1, z, States.stairs("STONE_BRICK_STAIRS", Dir.of(-dx, -dz), "top"));
                    plan.set(x, top, z, BlockSpec.of("STONE_BRICKS"));
                    plan.set(x, top + 1, z, BlockSpec.of(stone(x, top + 1, z, foot)));
                    if (((int) Math.floor(Math.atan2(dz, dx) * (r + 1) + 100)) % 3 != 0) plan.set(x, top + 2, z, BlockSpec.of("STONE_BRICK_WALL"));
                } else if (q > r - 1.1) for (int y = top + 1; y <= top + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                // lantern room under a cone with a flared foot
                double room = r - 1.2;
                if (q <= room) {
                    boolean post = q > room - 1 && (Math.abs(Math.abs(dx) - Math.abs(dz)) < 0.6);
                    for (int y = top + 1; y <= top + 3; y++) {
                        plan.set(x, y, z, post ? States.axis("DARK_OAK_LOG", 'y') : BlockSpec.AIR);
                    }
                }
                int cone = gate ? 9 : 8;
                double foota = r + 0.3;
                for (int k = 0; k < cone; k++) {
                    double rr = foota * Math.pow(1 - k / (double) cone, 0.85), next = foota * Math.pow(1 - (k + 1) / (double) cone, 0.85);
                    if (q > rr) break;
                    if (q <= next - 1.0) continue;           // hollow
                    boolean edge = q > rr - 0.9 && k % 2 == 0 && k > 0;
                    plan.set(x, top + 4 + k, z, edge ? States.stairs("DARK_PRISMARINE_STAIRS", Dir.of(-dx, -dz))
                            : BlockSpec.of(Rand.patch(salt + 3, x, top + k, z, 2.5) > 0.7 ? "PRISMARINE_BRICKS" : "DARK_PRISMARINE"));
                }
            }
        }
        int tip = top + 4 + (gate ? 9 : 8);
        plan.set(cx, tip - 1, cz, BlockSpec.of("DARK_PRISMARINE"));
        plan.set(cx, tip, cz, BlockSpec.of("WAXED_OXIDIZED_CUT_COPPER"));
        plan.set(cx, tip + 1, cz, States.upright("WAXED_OXIDIZED_LIGHTNING_ROD"));
        plan.set(cx, top + 3, cz, States.hanging("LANTERN"));
        plan.set(cx, top + 4, cz, States.axis("DARK_OAK_LOG", 'y'));
        plan.set(cx, DECK - 1, cz + 1, States.hanging("LANTERN"));
        // ladder from the ground room to the rampart and on to the crown, against a solid post
        int px = cx, pz = cz;
        for (int y = BASE + 1; y <= top; y++) {
            plan.set(px, y, pz, States.axis("DARK_OAK_LOG", 'y'));
            plan.set(px, y, pz - 1, BlockSpec.of("LADDER", "facing=north"));
        }
    }

    /** The tower's town-side door: the shell cells on the axis that points most directly at the plaza. */
    private static boolean doorway(double a, double dx, double dz) {
        double ix = -Math.cos(a), iz = -Math.sin(a);
        return Math.abs(ix) >= Math.abs(iz) ? Math.abs(dz) < 0.6 && dx * ix > 0 : Math.abs(dx) < 0.6 && dz * iz > 0;
    }

    /** Banners and lanterns on the gate's outer and inner faces. */
    private void gateFront(double a) {
        double ux = Math.cos(a), uz = Math.sin(a);
        Dir out = Dir.of(ux, uz);
        for (int s : new int[]{-1, 1}) {
            for (int side : new int[]{-1, 1}) {
                double q = R + side * 1.2;
                double b = a + s * 2.2 / R;
                Dir face = side > 0 ? out : out.opposite();
                int x = (int) Math.floor(Math.cos(b) * q), z = (int) Math.floor(CZ + Math.sin(b) * q);
                // step outward until the wall face is behind us
                for (int k = 0; k < 4; k++) {
                    BlockSpec here = plan.get(x, BASE + 7, z);
                    if (here == null || here.isAir()) break;
                    x += face.dx;
                    z += face.dz;
                }
                BlockSpec back = plan.get(x - face.dx, BASE + 7, z - face.dz);
                if (back == null || !back.isFullSolid()) continue;
                plan.set(x, BASE + 7, z, BlockSpec.of("CYAN_WALL_BANNER", "facing=" + face.id()));
            }
        }
    }
}
