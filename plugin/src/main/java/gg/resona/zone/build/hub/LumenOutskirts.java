package gg.resona.zone.build.hub;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.terrain.WorldLayout;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;
import gg.resona.zone.worldgen.HubPlanner;
import gg.resona.zone.worldgen.States;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Lumen Harbor's outskirts (docs/WORLD.md §3.1): what sits between the hub town (r <= 62, built by {@link HubPlanner})
 * and the generated coast, so the town reads as a harbour settled into its land instead of a disc pressed into grass.
 *
 * <ul>
 *   <li>the edge: shrub thickets (azalea, berry and firefly bushes), then a coastal meadow painted over the
 *       decoration-free ring the generator leaves round the hub, thinning outward into the natural flora</li>
 *   <li>allotments in the land between the roads: crop strips in hedged plots with a water channel, hay and barrels</li>
 *   <li>fishermen's huts on stilts on the beaches either side of the harbour, with drying racks and a beached boat</li>
 *   <li>the shore: half-drowned boulders along the waterline west and east of the sea wall</li>
 *   <li>the approach roads: lantern posts on alternating sides for the first stretch out of each gate, and a milestone
 *       cairn where the town's lamps end</li>
 * </ul>
 *
 * <p>Never writes inside the hub radius, never on a road surface, never on water except the hut stilts and the boat.
 */
public final class LumenOutskirts {

    public static final int VERSION = 7;

    /** Coastal meadow: short grass, dune-edge daisies and bluets, few tall stems (the sea wind keeps it low). */
    static final Cover.Style MEADOW = new Cover.Style(0.50, 0.14, 0.12,
            new String[]{"OXEYE_DAISY", "AZURE_BLUET", "DANDELION", "WILDFLOWERS", "CORNFLOWER"},
            new String[]{"AZURE_BLUET", "DANDELION", "OXEYE_DAISY"});

    private static final double EDGE = HubPlanner.RADIUS + 1.5;
    /** Statue sites are the statue work's (docs/WORLD.md §3.10): nothing of the outskirts within this radius. */
    static final double STATUE_CLEAR = 32;

    private final SiteContext ctx;
    private final Ground g;
    private final int sea;
    private final long salt;
    private final BlockPlan plan = new BlockPlan();
    private final List<double[]> roads = new ArrayList<>();   // sampled road centre points x, z

    private LumenOutskirts(SiteContext ctx) {
        this.ctx = ctx;
        this.g = ctx.ground;
        this.sea = ctx.layout.seaLevel;
        this.salt = ctx.seed;
        for (WorldLayout.Road r : ctx.layout.roads) {
            double[] p = r.points();
            for (int i = 2; i < p.length; i += 2) {
                double l = Math.hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]);
                for (double d = 0; d < l; d += 4) {
                    double t = d / l;
                    roads.add(new double[]{p[i - 2] + (p[i] - p[i - 2]) * t, p[i - 1] + (p[i + 1] - p[i - 1]) * t});
                }
            }
        }
    }

    public static BlockPlan plan(SiteContext ctx) {
        LumenOutskirts o = new LumenOutskirts(ctx);
        LumenCity.build(ctx, o.plan);
        o.moles();
        o.boats();
        o.lamps();
        o.huts();
        o.allotments();
        o.shore();
        o.thickets();
        o.dunes();
        Cover.paint(o.plan, o.g, ctx.layout, 0, 0, 118, MEADOW, o.salt + 1,
                (x, z) -> Math.hypot(x + 0.5, z + 0.5) > EDGE && !LumenCity.contains(x + 0.5, z + 0.5) && o.g.top(x, z) >= o.sea + 2);
        // the town owns everything inside its radius, and the statue work owns r 32 round every statue site
        // (docs/WORLD.md §3.10): trim the odd rock skin or dune cell that reaches over either line
        List<double[]> statues = new ArrayList<>();
        for (WorldLayout.Site s : ctx.layout.sites) if ("statue".equals(s.kind())) statues.add(new double[]{s.x(), s.z()});
        List<Long> inside = new ArrayList<>();
        for (long k : o.plan.cells().keySet()) {
            double x = BlockPlan.keyX(k) + 0.5, z = BlockPlan.keyZ(k) + 0.5;
            boolean out = Math.hypot(x, z) <= HubPlanner.RADIUS + 0.5;
            for (double[] st : statues) out |= Math.hypot(x - st[0], z - st[1]) <= STATUE_CLEAR;
            if (out) inside.add(k);
        }
        for (long k : inside) o.plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        return o.plan;
    }

    // ------------------------------------------------------------------ queries

    private double hubD(double x, double z) {
        return Math.hypot(x, z);
    }

    /** Distance to the nearest road centre sample (coarse: 4-block samples). */
    private double roadD(double x, double z) {
        double best = Double.MAX_VALUE;
        for (double[] p : roads) {
            double d = (p[0] - x) * (p[0] - x) + (p[1] - z) * (p[1] - z);
            if (d < best) best = d;
        }
        return Math.sqrt(best);
    }

    private boolean dry(int x, int z) {
        Ground.Col c = g.col(x, z);
        return !LumenCity.contains(x + 0.5, z + 0.5) && !c.wet() && c.top() >= sea + 1 && !(c.river() && c.riverD() < c.riverHalf() + 2) && !c.lake();
    }

    /** Walkable shore: not under water (the beaches here lie a block or two under sea level behind the swash). */
    private boolean beach(int x, int z) {
        Ground.Col c = g.col(x, z);
        return !LumenCity.contains(x + 0.5, z + 0.5) && !c.wet() && c.top() >= sea - 2 && !c.river() && !c.lake() && !(c.roadClass() > 0 && c.roadD() < c.roadHalf() + 1)
                && hubD(x + 0.5, z + 0.5) > EDGE + 0.5;
    }

    private boolean free(int x, int z, int clearance) {
        if (hubD(x + 0.5, z + 0.5) <= EDGE + 0.5) return false;
        Ground.Col c = g.col(x, z);
        if (c.roadClass() > 0 && c.roadD() < c.roadHalf() + clearance) return false;
        return dry(x, z);
    }

    // ------------------------------------------------------------------ road lamps + milestones

    /**
     * Lantern posts along each road leaving the hub: every 19 blocks from the gate out to r 150, alternating sides,
     * set a block and a half off the paving; a milestone cairn where they end.
     */
    private void lamps() {
        for (WorldLayout.Road r : ctx.layout.roads) {
            double[] p = r.points();
            if (Math.hypot(p[0], p[1]) > HubPlanner.RADIUS + 4) continue;   // only roads that start at a hub gate
            double travelled = 0;
            int n = 0;
            double next = 12;
            for (int i = 2; i < p.length && next < 160; i += 2) {
                double ax = p[i - 2], az = p[i - 1], bx = p[i], bz = p[i + 1];
                double l = Math.hypot(bx - ax, bz - az);
                double ux = (bx - ax) / l, uz = (bz - az) / l;
                while (next <= travelled + l && next < 160) {
                    double t = next - travelled;
                    double cx = ax + ux * t, cz = az + uz * t;
                    if (hubD(cx, cz) > EDGE + 3) {
                        int side = n % 2 == 0 ? 1 : -1;
                        Ground.Col cc = g.col((int) Math.floor(cx), (int) Math.floor(cz));
                        double off = (cc.roadClass() > 0 ? cc.roadHalf() : 2.5) + 1.6;
                        int lx = (int) Math.floor(cx - uz * off * side), lz = (int) Math.floor(cz + ux * off * side);
                        if (free(lx, lz, 1)) {
                            boolean last = next + 19 >= 150;
                            if (last) milestone(lx, lz);
                            else lamp(lx, lz, Dir.of(-uz * -side, ux * -side));
                        }
                        n++;
                    }
                    next += 19;
                }
                travelled += l;
            }
        }
    }

    /** Mossy wall foot, dark oak post (the hub's street-lamp language), an arm over the road with a hanging lantern. */
    private void lamp(int x, int z, Dir arm) {
        int y = g.top(x, z) + 1;
        plan.set(x, y, z, BlockSpec.of(Rand.u(salt, x, z) < 0.5 ? "MOSSY_STONE_BRICK_WALL" : "STONE_BRICK_WALL"));
        for (int k = 1; k <= 3; k++) plan.set(x, y + k, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + arm.dx, y + 3, z + arm.dz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + arm.dx, y + 2, z + arm.dz, States.hanging("LANTERN"));
        plan.set(x, y + 4, z, States.slab("DARK_OAK_SLAB", "bottom"));
    }

    /** Where the town's lamps end: a waist-high cairn of fitted stones with a candle niche. */
    private void milestone(int x, int z) {
        Sculpture s = new Sculpture();
        int y = g.top(x, z) + 1;
        Rocks.add(s, Rocks.ROCK, x + 0.5, y + 0.3, z + 0.5, 1.6, 1.3, 1.4, salt + x * 31L + z, 0.6);
        Rocks.add(s, Rocks.ROCK, x + 0.6, y + 1.7, z + 0.4, 1.0, 0.9, 1.0, salt + x * 31L + z + 1, 0.4);
        Voxelizer.Result r = Voxelizer.voxelize(s, Rocks.skin(Rocks.COAST, sea, salt + 7, null, Rocks.ROCK), plan,
                new Voxelizer.Options(2.2, Set.of(), y - 1));
        for (int yy = r.y0 + r.ny - 1; yy >= r.y0; yy--) {
            if (r.solid(x, yy, z)) {
                plan.set(x, yy + 1, z, BlockSpec.of("CANDLE", "candles=3,lit=true"));
                break;
            }
        }
    }

    // ------------------------------------------------------------------ fishermen's huts

    private void huts() {
        // one hut on each beach flanking the harbour, one further west toward the cape; the plot is found by walking
        // the shore. The lean-to and the yard swap sides so neighbouring huts never mirror each other.
        hutNear(-86, 70, 0);
        hutNear(88, 72, 1);
        hutNear(-128, 82, 2);
    }

    /** Finds a beach spot near (x, z) with water a few blocks to the south and builds a hut facing the sea. */
    private void hutNear(int x0, int z0, int idx) {
        for (int rad = 0; rad <= 14; rad += 2) {
            for (int dx = -rad; dx <= rad; dx += 2) {
                int x = x0 + dx, z = z0 - rad / 2;
                int shore = shoreZ(x, z - 10, z + 20);
                if (shore == Integer.MIN_VALUE) continue;
                int bz = shore - 3;   // hut back on the sand, front over the water's edge
                if (!beach(x, bz - 6) || !beach(x - 4, bz - 3) || !beach(x + 4, bz - 3) || hubD(x, bz) < EDGE + 8) continue;
                hut(x, bz, idx);
                return;
            }
        }
    }

    /** First z (scanning south) where the column is sea water, or MIN_VALUE. */
    private int shoreZ(int x, int z0, int z1) {
        for (int z = z0; z <= z1; z++) {
            if (g.wet(x, z) && g.top(x, z) < sea - 1) return z;
        }
        return Integer.MIN_VALUE;
    }

    private static final String[] BOARDS = {"SPRUCE_PLANKS", "SPRUCE_PLANKS", "SPRUCE_PLANKS", "STRIPPED_SPRUCE_LOG",
            "DARK_OAK_PLANKS"};

    /**
     * A fisherman's hut on stilts: bark-log posts down to the sand and the seabed, a board-and-batten room (spruce
     * boards, a few stripped and a few dark-oak replacements where the sea wind got at it) under a dark-oak gable whose
     * ends face the sea and the lane, a net-shed lean-to under the eave on one side, a stone chimney rising from the sand
     * on the other, a deck over the water with a rail, a lamp and a ladder down to the boats, and steps to the lane.
     * Yard: a drying frame hung with nets, pots and barrels, a rowboat pulled up on the sand.
     */
    private void hut(int cx, int bz, int idx) {
        boolean wide = Rand.u(salt, idx, 1) < 0.5;
        int w = wide ? 7 : 5, d = 6;
        int side = idx % 2 == 0 ? 1 : -1;                       // lean-to side (+x or -x)
        int floor = Math.max(sea + 3, g.top(cx, bz - 2) + 2);   // walking level; the floor boards are at floor - 1
        int x0 = cx - w / 2, x1 = x0 + w - 1, z0 = bz - d + 1, z1 = bz;
        int plate = floor + 3;
        int deck = z1 + 3;
        long hs = salt + idx * 7919L;
        // stilts under the corners, the middle of each long side and the deck end
        for (int x : new int[]{x0, cx, x1}) {
            for (int z : new int[]{z0, (z0 + z1) / 2, z1, deck}) {
                if (x == cx && z != deck && z != z0) continue;
                for (int y = g.top(x, z) + 1; y <= floor - 2; y++) plan.set(x, y, z, States.axis("SPRUCE_LOG", 'y'));
            }
        }
        // floor + deck (top slabs: the deck reads lighter than the room floor) + rail + lamp + ladder
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= deck; z++) {
                boolean onDeck = z > z1;
                plan.set(x, floor - 1, z, onDeck ? States.slab("SPRUCE_SLAB", "top") : BlockSpec.of("SPRUCE_PLANKS"));
                if (onDeck && (x == x0 || x == x1 || (z == deck && x != cx))) plan.set(x, floor, z, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        plan.set(x0, floor + 1, deck, States.upright("LANTERN"));
        for (int y = floor - 1; y >= g.top(cx, deck + 1) + 1 && y >= sea - 2; y--) {
            plan.set(cx, y, deck + 1, BlockSpec.of("LADDER", "facing=south,waterlogged=" + (y < sea)));
        }
        // walls: log corners, boards, a dark-oak wall plate; the room is cleared to the plate
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean ex = x == x0 || x == x1, ez = z == z0 || z == z1;
                if (!ex && !ez) {
                    for (int y = floor; y <= plate; y++) plan.set(x, y, z, BlockSpec.AIR);
                    continue;
                }
                for (int y = floor; y <= plate; y++) {
                    BlockSpec b;
                    if (ex && ez) b = States.axis("SPRUCE_LOG", 'y');
                    else if (y == plate) b = States.axis("STRIPPED_DARK_OAK_LOG", ex ? 'z' : 'x');
                    else {
                        String m = BOARDS[(int) (Rand.u(hs, x * 3 + z, y) * BOARDS.length)];
                        b = m.endsWith("_LOG") ? States.axis(m, 'y') : BlockSpec.of(m);
                    }
                    plan.set(x, y, z, b);
                }
            }
        }
        int zm = (z0 + z1) / 2;
        // doors: lane side (north) and deck side (south); windows with open shutters either side of the sea door
        plan.set(cx, floor, z0, BlockSpec.of("SPRUCE_DOOR", "facing=north,half=lower,hinge=left,open=false"));
        plan.set(cx, floor + 1, z0, BlockSpec.of("SPRUCE_DOOR", "facing=north,half=upper,hinge=left,open=false"));
        plan.set(cx, floor, z1, BlockSpec.of("SPRUCE_DOOR", "facing=south,half=lower,hinge=right,open=false"));
        plan.set(cx, floor + 1, z1, BlockSpec.of("SPRUCE_DOOR", "facing=south,half=upper,hinge=right,open=false"));
        for (int s : new int[]{-1, 1}) {
            int wx = cx + s * (wide ? 2 : 1);
            if (wx > x0 && wx < x1) {
                plan.set(wx, floor + 1, z1, BlockSpec.of("GLASS_PANE"));
                plan.set(wx, floor + 2, z1 + 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=south,half=top,open=false"));
            }
        }
        int wallX = side > 0 ? x0 : x1;   // the window wall away from the lean-to
        plan.set(wallX, floor + 1, zm, BlockSpec.of("GLASS_PANE"));
        Dir out = side > 0 ? Dir.WEST : Dir.EAST;
        plan.set(wallX + out.dx, floor + 1, zm - 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
        plan.set(wallX + out.dx, floor + 1, zm + 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
        // steep gable, ridge running to the sea; a vent in the seaward gable, a lantern over the sea door
        Roofs.Result roof = Roofs.gable(plan, x0, z0, x1, z1, plate, false, 1, Roofs.shingle("DARK_OAK", Mat.of("SPRUCE_PLANKS")), hs + 3);
        if (roof.ridgeY() - plate >= 3) {
            plan.set(cx, plate + 2, z1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=south,half=bottom,open=true"));
            plan.set(cx, plate + 2, z0, BlockSpec.of("GLASS_PANE"));
        }
        Props.wallLantern(plan, cx, plate, z1, Dir.SOUTH, "SPRUCE");
        // lean-to net shed under the eave: two posts, a stair roof falling away from the wall, barrels and kelp inside
        int lx = side > 0 ? x1 + 1 : x0 - 1, lo = lx + side;
        for (int z = z0; z <= z1; z++) {
            plan.set(lx, floor - 1, z, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(lo, floor - 1, z, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(lo, plate - 1, z, States.stairs("DARK_OAK_STAIRS", side > 0 ? Dir.WEST : Dir.EAST));
            plan.set(lo + side, plate - 2, z, States.slab("DARK_OAK_SLAB", "top"));
        }
        for (int z : new int[]{z0, z1}) {
            for (int y = g.top(lo, z) + 1; y <= floor - 2; y++) plan.set(lo, y, z, States.axis("SPRUCE_LOG", 'y'));
            for (int y = floor; y <= plate - 2; y++) plan.set(lo, y, z, BlockSpec.of("SPRUCE_FENCE"));
        }
        Props.barrel(plan, lx, floor, z0 + 1, true, Dir.NORTH);
        Props.barrel(plan, lx, floor + 1, z0 + 1, false, Dir.SOUTH);
        plan.set(lx, floor, z0 + 2, BlockSpec.of("DRIED_KELP_BLOCK"));
        plan.set(lo, floor, z0 + 2, BlockSpec.of("COBWEB"));                 // a net heaped over the rail
        plan.set(lx, floor, z1 - 1, BlockSpec.of("CAULDRON"));
        plan.set(lo, floor + 1, zm, BlockSpec.of("COBWEB"));
        // chimney stack from the sand beside the window wall
        int chx = wallX - side, chz = z1 - 1;
        if (beach(chx, chz)) Roofs.chimney(plan, chx, chz, g.top(chx, chz) + 1, roof.ridgeY() + 1, hs + 5);
        // steps down to the lane
        int ground = g.top(cx, z0 - 1);
        for (int k = 1; floor - k > ground; k++) {
            int sz = z0 - k;
            plan.set(cx, floor - k, sz, States.stairs("SPRUCE_STAIRS", Dir.SOUTH));
            for (int y = g.top(cx, sz) + 1; y < floor - k; y++) plan.set(cx, y, sz, BlockSpec.of("SPRUCE_PLANKS"));
            if (k > 6) break;
        }
        // inside: a smoker for the catch, a chest, a bunk of nets, a hanging lantern from the ridge beam
        plan.set(x0 + 1, floor, z0 + 1, BlockSpec.of("SMOKER", "facing=east,lit=true"));
        plan.set(x1 - 1, floor, z0 + 1, BlockSpec.of("CHEST", "facing=west"));
        plan.set(x1 - 1, floor, z1 - 1, BlockSpec.of("WHITE_CARPET"));
        plan.set(x0 + 1, floor, z1 - 1, BlockSpec.of("BARREL", "facing=up"));
        plan.set(cx, plate, zm, States.hanging("LANTERN"));
        for (int x = x0 + 1; x < x1; x++) plan.set(x, plate + 1, zm, States.axis("STRIPPED_DARK_OAK_LOG", 'x'));
        // yard on the chimney side: a drying frame with nets, lobster pots, a rowboat pulled up on the sand
        int rx = wallX - side * 4, rz = z0 - 1;
        if (beach(rx, rz) && beach(rx, rz - 4)) {
            int y = g.top(rx, rz) + 1;
            for (int k = 0; k <= 4; k++) {
                boolean post = k == 0 || k == 4;
                plan.set(rx, y + 2, rz - k, BlockSpec.of("SPRUCE_FENCE"));
                if (post) {
                    plan.set(rx, y, rz - k, BlockSpec.of("SPRUCE_FENCE"));
                    plan.set(rx, y + 1, rz - k, BlockSpec.of("SPRUCE_FENCE"));
                } else {
                    plan.set(rx, y + 1, rz - k, BlockSpec.of("COBWEB"));
                    if (k != 2) plan.set(rx, y, rz - k, BlockSpec.of("COBWEB"));
                }
            }
            int px = rx - side;
            if (beach(px, rz - 1)) {
                plan.set(px, g.top(px, rz - 1) + 1, rz - 1, BlockSpec.of("BARREL", "facing=up"));
                plan.set(px, g.top(px, rz - 1) + 2, rz - 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=bottom,open=false"));
            }
            if (beach(px, rz - 3)) plan.set(px, g.top(px, rz - 3) + 1, rz - 3, BlockSpec.of("DECORATED_POT", "facing=north"));
        }
        int bx = lo + side * 3;
        if (beach(bx, bz - 1) && beach(bx + 1, bz - 4) && beach(bx, bz - 4)) {
            int y = g.top(bx, bz - 2) + 1;
            for (int dx = 0; dx <= 1; dx++) {
                plan.set(bx + dx, y, bz, BlockSpec.of("SPRUCE_STAIRS", "facing=north,half=bottom,shape=straight"));
                plan.set(bx + dx, y, bz - 4, BlockSpec.of("SPRUCE_STAIRS", "facing=south,half=bottom,shape=straight"));
                for (int dz = 1; dz <= 3; dz++) plan.set(bx + dx, y, bz - dz, BlockSpec.of("SPRUCE_SLAB", "type=" + (dz == 2 ? "top" : "bottom")));
            }
        }
    }

    // ------------------------------------------------------------------ the outer harbour: moles, pier lights, boats

    /** West mole centre line from the beach beside the sea gate out to its pier head (the east mole mirrors it). */
    private static final double[][] MOLE = {{8.5, 64}, {12.5, 70}, {16, 77}, {16.8, 84}, {13.5, 90.5}};
    private static final int WALK = 65;   // walkway block y (players walk at 66, level with the beach)

    /**
     * Two curved rubble moles embracing an outer harbour in front of the sea gate: a core of tumbled, weed-dark rocks
     * from the seabed, a dressed-stone walk on top, a wave wall on the seaward side with stone lantern posts, iron-dark
     * bollards on the harbour side, and a round pier-head light at each tip: red on the west arm, green on the east,
     * the way a boat entering from the south expects them. Low on the water so the town still reads over them.
     */
    private void moles() {
        Sculpture rocks = new Sculpture();
        int n = 0;
        for (int s : new int[]{-1, 1}) {
            double[] px = new double[MOLE.length], pz = new double[MOLE.length];
            for (int i = 0; i < MOLE.length; i++) {
                px[i] = MOLE[i][0] * s;
                pz[i] = MOLE[i][1];
            }
            double tipX = px[px.length - 1], tipZ = pz[pz.length - 1];
            // armour rocks along both flanks, bigger and higher on the sea side, every ~2.2 blocks of arc
            double total = 0;
            for (int i = 1; i < px.length; i++) total += Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
            for (double a = 1.0; a < total + 2.5; a += 2.2) {
                double[] p = along(px, pz, Math.min(a, total));
                double tx = p[2], tz = p[3], nx = -tz * s, nz = tx * s;   // (nx, nz) points into the harbour
                for (int f = -1; f <= 1; f += 2) {
                    boolean seaSide = f < 0;
                    double off = (seaSide ? 3.4 : 3.0) + Rand.u(salt, n, 1) * 0.9;
                    double bx = p[0] + nx * off * f + tx * (Rand.u(salt, n, 2) - 0.5) * 1.6;
                    double bz = p[1] + nz * off * f + tz * (Rand.u(salt, n, 2) - 0.5) * 1.6;
                    int ix = (int) Math.floor(bx), iz = (int) Math.floor(bz);
                    if (hubD(bx, bz) < EDGE + 2) continue;
                    double bed = g.top(ix, iz);
                    double r = (seaSide ? 2.0 : 1.5) + Rand.u(salt, n, 3) * 1.1;
                    double top = seaSide ? WALK - 0.2 + Rand.u(salt, n, 4) * 1.2 : WALK - 1.6;
                    // a foot rock on the bed and a cap rock leaning on the walk
                    Rocks.add(rocks, Rocks.ROCK, bx + nx * f * 0.8, Math.max(bed + 0.5, top - r - 2.4), bz + nz * f * 0.8,
                            r * 1.25, r, r * 1.1, salt + 3000 + n * 2L, 0.7);
                    Rocks.add(rocks, Rocks.ROCK, bx, top - r * 0.6, bz, r * 1.15, r * 0.7, r, salt + 3001 + n * 2L, 0.7);
                    n++;
                }
            }
            // armour round the pier head
            for (int k = 0; k < 9; k++) {
                double ang = k / 9.0 * Math.PI * 2 + s;
                double rr = 4.6 + Rand.u(salt, k, 40 + s) * 0.8;
                double bx = tipX + Math.cos(ang) * rr, bz = tipZ + Math.sin(ang) * rr;
                double r = 1.8 + Rand.u(salt, k, 41 + s) * 1.0;
                double bed = g.top((int) Math.floor(bx), (int) Math.floor(bz));
                Rocks.add(rocks, Rocks.ROCK, bx, Math.max(bed + 0.5, WALK - 3.2), bz, r * 1.2, r * 0.9, r * 1.1, salt + 4000 + n++, 0.7);
                Rocks.add(rocks, Rocks.ROCK, bx, WALK - 1.4 - Rand.u(salt, k, 42) * 0.8, bz, r, r * 0.65, r * 0.9, salt + 4000 + n++, 0.7);
            }
        }
        Voxelizer.voxelize(rocks, Rocks.skin(Rocks.TIDAL, sea, salt + 13, null, Rocks.ROCK), plan,
                new Voxelizer.Options(2.2, Set.of(), sea - 10, true));
        // the dressed stone over the rocks: walk, wave wall, posts, bollards
        for (int s : new int[]{-1, 1}) {
            double[] px = new double[MOLE.length], pz = new double[MOLE.length];
            for (int i = 0; i < MOLE.length; i++) {
                px[i] = MOLE[i][0] * s;
                pz[i] = MOLE[i][1];
            }
            double tipX = px[px.length - 1], tipZ = pz[pz.length - 1];
            for (int x = -24; x <= 24; x++) {
                if (x * s < 4 || x * s > 22) continue;
                for (int z = 62; z <= 96; z++) {
                    double cx = x + 0.5, cz = z + 0.5;
                    if (hubD(cx, cz) <= EDGE + 0.5) continue;
                    double[] q = nearest(px, pz, cx, cz);            // dist, arc, side (+ = harbour side)
                    double dTip = Math.hypot(cx - tipX, cz - tipZ);
                    if (dTip < 4.4) {
                        pierHead(x, z, cx - tipX, cz - tipZ, s, q);
                        continue;
                    }
                    double side = q[2] * s;
                    if (side < -2.6 || side > 2.3 || q[0] > 2.7) continue;
                    int bed = g.top(x, z);
                    int walk = q[1] < 3 ? Math.max(WALK, bed) : WALK;
                    for (int y = Math.min(bed + 1, WALK - 1); y < walk; y++) {
                        String m = y >= walk - 2 ? (Rand.u(salt, x, y, z) < 0.3 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS")
                                : Rand.u(salt, x, y, z) < 0.5 ? "MOSSY_COBBLESTONE" : "COBBLESTONE";
                        plan.set(x, y, z, BlockSpec.of(m));
                    }
                    for (int y = walk + 1; y <= walk + 4; y++) plan.set(x, y, z, BlockSpec.AIR);
                    if (side < -1.5) {
                        // wave wall: a course of stone with a wall cap; lantern posts every ~11 blocks of arc
                        plan.set(x, walk, z, BlockSpec.of(Rand.u(salt, x, z) < 0.35 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS"));
                        boolean lampHere = ((int) Math.floor(q[1])) % 11 == 6 && Math.abs(side + 2.05) < 0.5;
                        plan.set(x, walk + 1, z, BlockSpec.of(Rand.u(salt + 1, x, z) < 0.3 ? "MOSSY_STONE_BRICK_WALL" : "STONE_BRICK_WALL"));
                        if (lampHere) {
                            plan.set(x, walk + 2, z, BlockSpec.of("STONE_BRICK_WALL"));
                            plan.set(x, walk + 3, z, States.upright("LANTERN"));
                        }
                    } else {
                        double r = Rand.u(salt + 2, x, z);
                        String m = side > 1.6 ? "POLISHED_ANDESITE" : r < 0.18 ? "ANDESITE" : r < 0.3 ? "CRACKED_STONE_BRICKS"
                                : r < 0.75 ? "STONE_BRICKS" : "POLISHED_ANDESITE";
                        plan.set(x, walk, z, BlockSpec.of(m));
                        boolean bollard = side > 1.6 && ((int) Math.floor(q[1])) % 8 == 3;
                        if (bollard) plan.set(x, walk + 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
                    }
                }
            }
        }
    }

    /** One column of a pier head: a round stone platform with a parapet and a squat banded light tower. */
    private void pierHead(int x, int z, double dx, double dz, int s, double[] q) {
        double r = Math.hypot(dx, dz);
        int bed = g.top(x, z);
        for (int y = Math.min(bed + 1, WALK - 1); y < WALK; y++) {
            plan.set(x, y, z, BlockSpec.of(y >= WALK - 2 ? "STONE_BRICKS" : Rand.u(salt, x, y, z) < 0.5 ? "MOSSY_COBBLESTONE" : "COBBLESTONE"));
        }
        for (int y = WALK + 1; y <= WALK + 12; y++) plan.set(x, y, z, BlockSpec.AIR);
        boolean landward = q[2] * s > -2.6 && q[2] * s < 2.3 && q[0] < 2.6 && q[1] < 30;   // where the walk comes in
        if (r >= 3.5) {
            plan.set(x, WALK, z, BlockSpec.of("STONE_BRICKS"));
            if (!landward || r > 4.0) {
                plan.set(x, WALK + 1, z, BlockSpec.of(Rand.u(salt, x, z) < 0.3 ? "MOSSY_STONE_BRICK_WALL" : "STONE_BRICK_WALL"));
            }
            return;
        }
        plan.set(x, WALK, z, BlockSpec.of(r > 2.6 ? "POLISHED_ANDESITE" : "STONE_BRICKS"));
        if (r >= 2.4) return;
        // the tower drum: stone foot, calcite shaft with a dark prismarine band (the lighthouse's colours, small)
        int base = WALK + 1;
        for (int y = base; y <= base + 6; y++) {
            String m = y <= base + 1 ? (Rand.u(salt, x, y, z) < 0.4 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS")
                    : y == base + 4 ? "DARK_PRISMARINE" : "CALCITE";
            plan.set(x, y, z, BlockSpec.of(m));
        }
        int ix = (int) Math.round(dx), iz = (int) Math.round(dz);
        int top = base + 7;
        plan.set(x, top, z, BlockSpec.of("POLISHED_ANDESITE"));
        // lantern room on the 3x3 centre; a corbel of upturned stairs round it
        int ax = Math.abs(ix), az = Math.abs(iz);
        if (ax <= 1 && az <= 1) {
            String glass = s < 0 ? "RED_STAINED_GLASS" : "LIME_STAINED_GLASS";   // full blocks: the colour reads at night
            for (int y = top + 1; y <= top + 2; y++) {
                BlockSpec b = ax == 0 && az == 0 ? BlockSpec.of("SEA_LANTERN")
                        : ax == 1 && az == 1 ? BlockSpec.of("POLISHED_DEEPSLATE_WALL") : BlockSpec.of(glass);
                plan.set(x, y, z, b);
            }
            plan.set(x, top + 3, z, ax == 0 && az == 0 ? BlockSpec.of("DARK_PRISMARINE") : States.slab("DARK_PRISMARINE_SLAB", "bottom"));
            if (ax == 0 && az == 0) plan.set(x, top + 4, z, BlockSpec.of("LIGHTNING_ROD", "facing=up"));
        } else {
            Dir toward = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Dir.WEST : Dir.EAST) : (dz > 0 ? Dir.NORTH : Dir.SOUTH);
            plan.set(x, top, z, States.stairs("STONE_BRICK_STAIRS", toward, "top"));
            plan.set(x, top + 1, z, BlockSpec.of("STONE_BRICK_WALL"));
        }
    }

    /** Point at arc length {@code a} along the polyline: x, z, unit tangent x, z. */
    private static double[] along(double[] px, double[] pz, double a) {
        for (int i = 1; i < px.length; i++) {
            double l = Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
            if (a <= l || i == px.length - 1) {
                double t = Math.min(1, a / l);
                return new double[]{px[i - 1] + (px[i] - px[i - 1]) * t, pz[i - 1] + (pz[i] - pz[i - 1]) * t,
                        (px[i] - px[i - 1]) / l, (pz[i] - pz[i - 1]) / l};
            }
            a -= l;
        }
        throw new IllegalStateException();
    }

    /** Distance to the polyline, arc length of the nearest point, signed side (+ = left of travel). */
    private static double[] nearest(double[] px, double[] pz, double x, double z) {
        double best = Double.MAX_VALUE, arc = 0, side = 0, run = 0;
        for (int i = 1; i < px.length; i++) {
            double ex = px[i] - px[i - 1], ez = pz[i] - pz[i - 1];
            double l = Math.hypot(ex, ez);
            double t = Math.max(0, Math.min(1, ((x - px[i - 1]) * ex + (z - pz[i - 1]) * ez) / (l * l)));
            double qx = px[i - 1] + ex * t, qz = pz[i - 1] + ez * t;
            double dd = Math.hypot(x - qx, z - qz);
            if (dd < best) {
                best = dd;
                arc = run + t * l;
                side = ((x - px[i - 1]) * ez - (z - pz[i - 1]) * ex) / l * -1;
            }
            run += l;
        }
        return new double[]{best, arc, side};
    }

    /**
     * Boats in the outer harbour: a fishing smack at anchor with its sail furled and a riding light on the mast, and
     * two rowboats, all floating with their hulls in the surface water.
     */
    private void boats() {
        smack(-3, 74);
        rowboat(6, 71, false);
        rowboat(4, 83, true);
    }

    private void smack(int x, int zs) {
        int wl = sea - 1;   // the surface water block
        for (int i = 0; i <= 8; i++) {
            int z = zs + i;
            if (i == 8) {
                plan.set(x, wl, z, BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(x, wl + 1, z, BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(x, wl + 2, z, BlockSpec.of("SPRUCE_FENCE"));
                continue;
            }
            if (i >= 1) plan.set(x, wl - 1, z, BlockSpec.of("DARK_OAK_PLANKS"));   // keel
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0) {
                    plan.set(x, wl, z + 0, States.slab("SPRUCE_SLAB", "top"));
                    if (i == 0) plan.set(x, wl + 1, z, States.slab("DARK_OAK_SLAB", "bottom"));
                    else plan.set(x, wl + 1, z, BlockSpec.AIR);
                    continue;
                }
                if (i == 7) {
                    plan.set(x + dx, wl, z, BlockSpec.of("DARK_OAK_STAIRS", "facing=south,half=bottom,shape=" + (dx < 0 ? "outer_left" : "outer_right") + ",waterlogged=true"));
                    continue;
                }
                plan.set(x + dx, wl, z, BlockSpec.of("DARK_OAK_PLANKS"));
                plan.set(x + dx, wl + 1, z, States.slab("DARK_OAK_SLAB", "bottom"));
            }
        }
        // mast with a yard, a furled sail on it, a riding light; nets and a barrel in the waist
        int mz = zs + 5;
        for (int y = wl + 1; y <= wl + 8; y++) plan.set(x, y, mz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - 1, wl + 7, mz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + 1, wl + 7, mz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - 1, wl + 6, mz, BlockSpec.of("WHITE_WOOL"));
        plan.set(x + 1, wl + 6, mz, BlockSpec.of("WHITE_WOOL"));
        plan.set(x, wl + 9, mz, States.upright("LANTERN"));
        plan.set(x, wl + 1, zs + 2, BlockSpec.of("COBWEB"));
        plan.set(x, wl + 1, zs + 3, BlockSpec.of("BARREL", "facing=up"));
    }

    /** Small rowboat in the surface water, two wide and five long, along z (or x when {@code alongX}). */
    private void rowboat(int x, int z, boolean alongX) {
        int wl = sea - 1;
        for (int a = 0; a <= 4; a++) {
            for (int c = 0; c <= 1; c++) {
                int bx = alongX ? x + a : x + c, bz = alongX ? z + c : z + a;
                Dir bow = alongX ? (a == 0 ? Dir.WEST : Dir.EAST) : (a == 0 ? Dir.NORTH : Dir.SOUTH);
                if (a == 0 || a == 4) {
                    plan.set(bx, wl, bz, BlockSpec.of("SPRUCE_STAIRS", "facing=" + bow.id() + ",half=bottom,shape=straight,waterlogged=true"));
                } else {
                    plan.set(bx, wl, bz, BlockSpec.of("SPRUCE_SLAB", "type=" + (a == 2 ? "top" : "bottom") + ",waterlogged=" + (a != 2)));
                }
            }
        }
    }

    // ------------------------------------------------------------------ dunes

    /**
     * Dune grass on the dry upper beach either side of the harbour: dry grass in clumps, thicker toward the land,
     * a few dead bushes; never on the paths, never on the wet sand.
     */
    private void dunes() {
        for (int x = -170; x <= 170; x++) {
            if (Math.abs(x) < 24) continue;
            int shore = shoreZ(x, 40, 150);
            if (shore == Integer.MIN_VALUE) continue;
            for (int z = shore - 16; z <= shore - 3; z++) {
                if (!beach(x, z) || g.top(x, z) < sea || g.top(x, z) > sea + 4 || roadD(x, z) < 4) continue;
                int y = g.top(x, z) + 1;
                if (plan.get(x, y, z) != null || plan.get(x, y - 1, z) != null) continue;
                double land = (shore - 3 - z) / 13.0;     // 0 at the wet line, 1 inland
                double clump = Rand.patch(salt + 21, x, z, 5.0);
                double k = Rand.u(salt + 22, x, z);
                if (clump < 0.55 - 0.25 * land || k > 0.55) continue;
                String m = k < 0.06 ? "DEAD_BUSH" : k < 0.22 ? "TALL_DRY_GRASS" : "SHORT_DRY_GRASS";
                plan.set(x, y, z, BlockSpec.of(m));
            }
        }
    }

    // ------------------------------------------------------------------ allotments

    /** Plot centres in polar form (angle deg 0 = east, 90 = south; radius from the hub), between the roads. */
    private static final double[][] PLOTS = {{216, 112}, {234, 104}, {250, 108}, {294, 104}, {318, 112}, {200, 114}};
    private static final String[][] CROPS = {{"WHEAT", "age=7"}, {"CARROTS", "age=7"}, {"POTATOES", "age=7"},
            {"BEETROOTS", "age=3"}, {"WHEAT", "age=6"}};

    private void allotments() {
        int idx = 0;
        for (double[] p : PLOTS) {
            double a = Math.toRadians(p[0]);
            double cx = Math.cos(a) * p[1], cz = Math.sin(a) * p[1];
            plot(cx, cz, a, idx++);
        }
    }

    /**
     * A hedged plot: crop strips along the radial direction with a sunken water channel down the middle, hedge of
     * leaves round it (broken by a gate on the town side), hay bales and a composter by the gate. Skipped where the
     * ground is uneven, wet or crossed by a road.
     */
    private void plot(double cx, double cz, double a, int idx) {
        int len = 11 + (int) (Rand.u(salt, idx, 3) * 3) * 2, wid = 7 + (int) (Rand.u(salt, idx, 4) * 2) * 2;
        double ux = Math.cos(a), uz = Math.sin(a), vx = -uz, vz = ux;
        // collect cells and check the ground
        List<int[]> cells = new ArrayList<>();
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (double i = -len / 2.0 - 1; i <= len / 2.0 + 1; i += 0.5) {
            for (double j = -wid / 2.0 - 1; j <= wid / 2.0 + 1; j += 0.5) {
                int x = (int) Math.floor(cx + ux * i + vx * j), z = (int) Math.floor(cz + uz * i + vz * j);
                if (!free(x, z, 3) || roadD(x, z) < 6) return;
                int t = g.top(x, z);
                lo = Math.min(lo, t);
                hi = Math.max(hi, t);
                cells.add(new int[]{x, z, (int) Math.round(i * 2), (int) Math.round(j * 2)});
            }
        }
        if (hi - lo > 2) return;
        String[] crop = CROPS[idx % CROPS.length];
        String[] crop2 = CROPS[(idx + 2) % CROPS.length];
        java.util.Set<Long> done = new java.util.HashSet<>();
        for (int[] c : cells) {
            int x = c[0], z = c[1];
            if (!done.add(BlockPlan.key(x, 0, z))) continue;
            double i = c[2] / 2.0, j = c[3] / 2.0;
            int y = g.top(x, z);
            boolean border = Math.abs(i) > len / 2.0 || Math.abs(j) > wid / 2.0;
            if (border) {
                boolean gate = Math.abs(j) < 1.0 && i < 0;
                if (gate) {
                    plan.set(x, y, z, BlockSpec.of("COARSE_DIRT"));
                    continue;
                }
                String leaves = Rand.u(salt, x, z) < 0.25 ? "FLOWERING_AZALEA_LEAVES" : Rand.u(salt + 1, x, z) < 0.4 ? "AZALEA_LEAVES" : "OAK_LEAVES";
                plan.set(x, y + 1, z, BlockSpec.of(leaves, "persistent=true"));
                if (Rand.u(salt + 2, x, z) < 0.3) plan.set(x, y + 2, z, BlockSpec.of(leaves, "persistent=true"));
                continue;
            }
            if (Math.abs(j) < 0.5) {
                plan.set(x, y, z, BlockSpec.of("WATER"));
                if (Rand.u(salt + 3, x, z) < 0.3) plan.set(x, y + 1, z, BlockSpec.of("LILY_PAD"));
                continue;
            }
            plan.set(x, y, z, BlockSpec.of("FARMLAND", "moisture=7"));
            String[] cr = j < 0 ? crop : crop2;
            plan.set(x, y + 1, z, BlockSpec.of(cr[0], cr[1]));
        }
        // hay + composter beside the gate (outside the hedge)
        double gi = -len / 2.0 - 2.5;
        int hx = (int) Math.floor(cx + ux * gi + vx * 2.0), hz = (int) Math.floor(cz + uz * gi + vz * 2.0);
        if (free(hx, hz, 2)) {
            int y = g.top(hx, hz) + 1;
            plan.set(hx, y, hz, States.axis("HAY_BLOCK", Math.abs(ux) > Math.abs(uz) ? 'x' : 'z'));
            if (Rand.u(salt, idx, 9) < 0.6) plan.set(hx, y + 1, hz, States.axis("HAY_BLOCK", 'y'));
        }
        int kx = (int) Math.floor(cx + ux * gi - vx * 2.0), kz = (int) Math.floor(cz + uz * gi - vz * 2.0);
        if (free(kx, kz, 2)) plan.set(kx, g.top(kx, kz) + 1, kz, BlockSpec.of("COMPOSTER", "level=" + (3 + idx % 4)));
    }

    // ------------------------------------------------------------------ shoreline boulders

    /** Half-drowned boulders strung along the waterline west and east of the harbour wall, in loose groups. */
    private void shore() {
        // rocks gather in a few rocky stretches (a slow noise along the coast) and leave long runs of clean sand;
        // inside a stretch they cluster: mostly small, a few big, some up the wet sand, some breaking the surface out
        // in the water, some drowned — never one evenly spaced row along the waterline
        Sculpture s = new Sculpture();
        int n = 0;
        for (int x = -170; x <= 170; x += 3) {
            if (Math.abs(x) < 66) continue;
            double rocky = Rand.patch(salt + 5, x, 0, 0, 34);
            if (rocky < 0.12 || Rand.u(salt, x, 77) > 0.25 + rocky) continue;
            int z = shoreZ(x, 40, 140);
            if (z == Integer.MIN_VALUE || hubD(x, z) < EDGE + 4) continue;
            int k = 1 + (int) (Rand.u(salt, x, 78) * (1 + 4 * rocky));
            for (int i = 0; i < k; i++) {
                double bx = x + (Rand.u(salt, x, 80 + i) - 0.5) * 7;
                double bz = z + (Math.pow(Rand.u(salt, x, 90 + i), 1.6) * 9 - 3);
                int ix = (int) Math.floor(bx), iz = (int) Math.floor(bz);
                if (!g.wet(ix, iz) && !(g.top(ix, iz) <= sea + 1)) continue;   // on the wet sand or in the water only
                double r = 0.8 + 2.6 * Math.pow(Rand.u(salt, x, 100 + i), 2.2);
                double bed = g.top(ix, iz);
                double cy = bed + r * (0.15 + 0.35 * Rand.u(salt, x, 110 + i));
                Rocks.add(s, Rocks.ROCK, bx, cy, bz, r * (1.0 + 0.4 * Rand.u(salt, x, 120 + i)), r * 0.75,
                        r * (0.8 + 0.3 * Rand.u(salt, x, 130 + i)), salt + 1000 + n++, 0.7);
            }
        }
        if (!s.pieces().isEmpty()) {
            Voxelizer.voxelize(s, Rocks.skin(Rocks.TIDAL, sea, salt + 11, null, Rocks.ROCK), plan,
                    new Voxelizer.Options(2.2, Set.of(), sea - 8));
        }
    }

    // ------------------------------------------------------------------ thickets at the town edge

    private static final String[] BUSH_LEAVES = {"AZALEA_LEAVES", "FLOWERING_AZALEA_LEAVES", "OAK_LEAVES"};

    /**
     * Shrub thickets just outside the town edge that break the disc's outline: low leaf mounds with berry, firefly
     * and plain bushes and large ferns round their feet, densest where the ring meets open land, never on the roads
     * or the gate approaches.
     */
    private void thickets() {
        for (int i = 0; i < 64; i++) {
            double a = (i + 0.6 * Rand.u(salt, i, 1)) / 64.0 * Math.PI * 2;
            double r = EDGE + 1.5 + 10 * Math.pow(Rand.u(salt, i, 2), 1.4);
            double cx = Math.cos(a) * r, cz = Math.sin(a) * r;
            int x = (int) Math.floor(cx), z = (int) Math.floor(cz);
            if (!free(x, z, 4) || roadD(cx, cz) < 7 || g.top(x, z) < sea + 2) continue;
            if (Rand.u(salt, i, 3) < 0.25) continue;
            int size = 2 + (int) (Rand.u(salt, i, 4) * 3);
            String leaf = BUSH_LEAVES[(int) (Rand.u(salt, i, 5) * BUSH_LEAVES.length)];
            for (int dx = -size; dx <= size; dx++) {
                for (int dz = -size; dz <= size; dz++) {
                    double dd = Math.hypot(dx, dz) / size + 0.35 * Rand.patch(salt + i, x + dx, z + dz, 2.0);
                    int bx = x + dx, bz = z + dz;
                    if (dd > 1.15 || !free(bx, bz, 3)) continue;
                    int y = g.top(bx, bz) + 1;
                    if (plan.get(bx, y, bz) != null) continue;
                    if (dd < 0.75) {
                        plan.set(bx, y, bz, BlockSpec.of(leaf, "persistent=true"));
                        if (dd < 0.35 && size > 2) plan.set(bx, y + 1, bz, BlockSpec.of(leaf, "persistent=true"));
                    } else {
                        double k = Rand.u(salt + 4, bx, bz);
                        if (k < 0.25) plan.set(bx, y, bz, BlockSpec.of("SWEET_BERRY_BUSH", "age=3"));
                        else if (k < 0.45) plan.set(bx, y, bz, BlockSpec.of("FIREFLY_BUSH"));
                        else if (k < 0.65) plan.set(bx, y, bz, BlockSpec.of("BUSH"));
                        else if (k < 0.75) {
                            plan.set(bx, y, bz, BlockSpec.of("LARGE_FERN", "half=lower"));
                            plan.set(bx, y + 1, bz, BlockSpec.of("LARGE_FERN", "half=upper"));
                        }
                    }
                }
            }
        }
    }
}
