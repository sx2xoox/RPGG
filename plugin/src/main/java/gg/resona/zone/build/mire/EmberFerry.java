package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.build.kit.Wharf;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * Ember Ferry (docs/WORLD.md §3.6): the ferrymen's stilt village on the south shore of the ash lagoon. Everything off
 * the knoll stands on dark oak piles: plank walks at deck height 67 tie the houses to a quay where both roads arrive
 * (the thaw road's boardwalk from the north-west, the long gorge causeway that bends east round the heron's bell),
 * a jetty runs out to the ferry raft, punts are tied up along it and nets and herb racks dry on the rails. The
 * waystone stands on a mud-brick square on the knoll, between Mor's house and the ash hunters' lookout, with the
 * training yard beside the barracks. Ochre froglights are the village's embers: every lamp glows orange in the fog.
 */
public final class EmberFerry implements SitePlanner {

    @Override
    public String site() {
        return "ember_ferry";
    }

    @Override
    public int version() {
        return 4;
    }

    @Override
    public int priority() {
        return 10;
    }

    static final int D = MireKit.DECK;
    static final String W = MireKit.WOOD;

    private int[] way;
    private int plazaY;
    private Stilts.Deck deck;
    private final List<double[]> walks = new ArrayList<>();

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        walks.clear();
        deck = new Stilts.Deck();
        way = ctx.waystone("mire_ember_ferry");
        if (way == null) way = new int[]{-1040, -100};
        plan.sweep(BlockPlan.SweepOp.circle(-1050.5, -130.5, 72, 60, 100, 4));

        inlet(plan, g, salt + 50);
        houses(plan, g, salt + 100);
        int lookY = MireKit.lookout(plan, g, -1016, -133, 19, salt + 200);
        plan.anchor(new BlockPlan.Anchor("lookout", -1013.5, lookY + 1, -130.5, Props.yaw(-30, 25), 10));
        causeways(plan, ctx, salt + 300);
        walks(plan, g, salt + 400);
        waterfront(plan, g, salt + 500);
        square(plan, g, salt + 600);
        yard(plan, g, salt + 700);
        lanes(plan, g, salt + 800);
        lamps(plan, g, salt + 900);
        infill(plan, g, salt + 1100);
        greenery(plan, g, salt + 1000);

        plan.anchor(new BlockPlan.Anchor("square", way[0] + 0.5, plazaY + 1, way[1] - 4.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("landing", -1050.5, D + 1, -157.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("jetty_end", -1040.5, D + 1, -214.5, Props.yaw(50, -65), 0));
        plan.anchor(new BlockPlan.Anchor("gate_causeway", -933.5, g.top(-933, -313) + 1, -313.5, 160, 0));
        plan.anchor(new BlockPlan.Anchor("view", -980.5, 110, -40.5, Props.yaw(-70, -90), 25));
        plan.anchor(new BlockPlan.Anchor("view_lagoon", -1060.5, 90, -215.5, Props.yaw(5, 90), 18));

        // the waystone owns its clearing: nothing above the square within r 10.5
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            double dx = x + 0.5 - (way[0] + 0.5), dz = z + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5 && y > g.top(x, z)) drop.add(k);
        }
        for (long k : drop) {
            BlockSpec s = plan.get(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
            if (s != null && !s.isAir()) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        }
        return plan;
    }

    // ------------------------------------------------------------------ the inlet

    /**
     * The lagoon reaches into the village: the flat shore north of the knoll (ground 62-63, barely above the water) is
     * dug out to a shelving mud bed so the stilt houses, the quay and the walks stand over open water and the village
     * reads as a ferry town from every side. The knoll (square, barracks, yard, smokehouse, the lanes) stays dry behind
     * a ragged mud bank; a few islets of reeds are left standing. Runs first: {@link Ground#carve} makes every later
     * helper (piles, waterlogging, punts, reeds) see the new water.
     */
    private void inlet(BlockPlan plan, Ground g, long salt) {
        int x0 = -1092, x1 = -1006, z0 = -170, z1 = -118;
        int wTop = MireKit.WATER_TOP;
        java.util.Map<Long, Integer> beds = new java.util.HashMap<>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double shore = -126.5 - 2.2 * Rand.patch(salt, x, 0, 9) - 1.0 * Rand.patch(salt + 1, x, 0, 3);
                // keep the knoll's grounded buildings on a bank: barracks + lookout foot, smokehouse, the west lane
                if (x >= -1032 && x <= -1014) shore = Math.min(shore, -129.5 - Rand.patch(salt + 2, x, 0, 4));
                double west = (z < -151 ? -1089.5 : -1079.5) + 1.5 * Rand.patch(salt + 3, 0, z, 6);
                double d = Math.min(shore - z, x - west);
                if (d <= 0) continue;
                Ground.Col c = g.col(x, z);
                if (c.top() > 64 || c.onRoad()) continue;
                if (Rand.patch(salt + 4, x, z, 4.5) > 0.78 && d > 5) continue;   // reed islets
                int bed = d < 2.0 ? wTop - 1 : d < 5.5 ? wTop - 2 : wTop - 3;
                if (c.wet() && c.top() <= bed) continue;
                beds.put(Stilts.key(x, z), bed);
            }
        }
        for (java.util.Map.Entry<Long, Integer> e : beds.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            int bed = e.getValue(), top = g.top(x, z);
            plan.set(x, bed, z, BlockSpec.of(Rand.u(salt + 5, x, z) < 0.18 ? "CLAY" : "MUD"));
            for (int y = Math.min(top, bed) + 1; y < bed; y++) plan.set(x, y, z, BlockSpec.of("MUD"));
            for (int y = bed + 1; y <= wTop; y++) plan.set(x, y, z, BlockSpec.of("WATER"));
            for (int y = wTop + 1; y <= Math.max(top, wTop) + 2; y++) plan.set(x, y, z, BlockSpec.AIR);
        }
        // a muddy rim where the bank meets the new water
        for (long k : beds.keySet()) {
            int x = (int) (k >> 32), z = (int) k;
            for (Dir dir : Dir.values()) {
                int bx = x + dir.dx, bz = z + dir.dz;
                if (beds.containsKey(Stilts.key(bx, bz)) || g.wet(bx, bz)) continue;
                int t = g.top(bx, bz);
                if (t > 64 || plan.get(bx, t, bz) != null) continue;
                plan.set(bx, t, bz, BlockSpec.of(Rand.u(salt + 6, bx, bz) < 0.6 ? "MUD" : "PACKED_MUD"));
            }
        }
        for (java.util.Map.Entry<Long, Integer> e : beds.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            g.carve(x, z, e.getValue(), wTop + 1);
        }
    }

    // ------------------------------------------------------------------ houses

    private static Mat plaster(int i) {
        return switch (i % 3) {
            case 0 -> Mat.of("PACKED_MUD", "MUD_BRICK_STAIRS", "MUD_BRICK_SLAB", null);
            case 1 -> Mat.of("MUD_BRICKS");
            default -> Mat.of("STRIPPED_DARK_OAK_WOOD", "DARK_OAK_STAIRS", "DARK_OAK_SLAB", null);
        };
    }

    /**
     * A house: raised ones stand at deck height on piles (their footing hollowed into joists), grounded ones sit on a
     * mud-brick plinth one above the knoll with a step at the door.
     */
    private House.Built house(BlockPlan plan, Ground g, String id, int x0, int z0, int w, int d, int stories, Dir door,
                              Roofs.Cover roof, int plaster, House.Fit fit, boolean raised, int chimney, long salt) {
        int x1 = x0 + w - 1, z1 = z0 + d - 1;
        int G = raised ? D : MireKit.median(g, x0, z0, x1, z1) + 1;
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, stories, door, roof, plaster(plaster), MireKit.POST,
                MireKit.BEAM, "SPRUCE_PLANKS", stories == 2 && w >= 7, chimney, fit, salt, MireKit.TRIM));
        if (raised) {
            Stilts.raise(plan, g, x0, z0, x1, z1, G, "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", W, true, salt + 1);
            // chimney stacks and porch stones outside the footprint get a mud-brick pier down to the bed
            for (int x = x0 - 2; x <= x1 + 2; x++) {
                for (int z = z0 - 2; z <= z1 + 2; z++) {
                    if (x >= x0 && x <= x1 && z >= z0 && z <= z1) continue;
                    BlockSpec at = plan.get(x, G, z);
                    if (at == null || !at.isFullSolid() || plan.get(x, G - 1, z) != null) continue;
                    for (int y = g.top(x, z) + 1; y < G; y++) Stilts.put(plan, g, x, y, z, BlockSpec.of("MUD_BRICKS"));
                }
            }
            deck.rect(b.frontX(), b.frontZ(), b.frontX(), b.frontZ(), D);
        } else {
            plan.set(b.frontX(), G, b.frontZ(), BlockSpec.of("MUD_BRICK_STAIRS", "facing=" + door.opposite().id() + ",half=bottom,shape=straight"));
            for (int y = g.top(b.frontX(), b.frontZ()) + 1; y < G; y++) plan.set(b.frontX(), y, b.frontZ(), BlockSpec.of("PACKED_MUD"));
            plan.setIfAbsent(b.frontX(), G + 1, b.frontZ(), BlockSpec.AIR);
            plan.setIfAbsent(b.frontX(), G + 2, b.frontZ(), BlockSpec.AIR);
        }
        plan.anchor(new BlockPlan.Anchor("door." + id, b.frontX() + 0.5, (raised ? D : G) + 1, b.frontZ() + 0.5,
                Props.yaw(-door.dx, -door.dz), 0));
        return b;
    }

    private void houses(BlockPlan plan, Ground g, long salt) {
        // Mor the ferryman: the big two-storey house at the head of the quay, door to the landing
        House.Built mor = house(plan, g, "mor", -1083, -163, 9, 9, 2, Dir.EAST, MireKit.shingle(salt), 0, House.Fit.CHIEF, true, 0, salt);
        plan.anchor(new BlockPlan.Anchor("mor", mor.inner()[0] + 1.5, D + 1, (mor.inner()[1] + mor.inner()[3]) / 2.0 + 0.5, -90, 0));
        walks.add(new double[]{mor.frontX() + 0.5, mor.frontZ() + 0.5, -1059.5, mor.frontZ() + 0.5});
        // herbalist's shop on the east walk
        House.Built herb = house(plan, g, "herbalist", -1036, -142, 8, 7, 1, Dir.NORTH, MireKit.mangrove(salt + 1), 2, House.Fit.SHOP, true, 1, salt + 10);
        plan.anchor(new BlockPlan.Anchor("herbalist", herb.frontX() + 0.5, D + 1, herb.frontZ() + 3.5, 180, 0));
        walks.add(new double[]{herb.frontX() + 0.5, herb.frontZ() + 0.5, herb.frontX() + 0.5, -149.5});
        // the barracks of the ash hunters on the knoll (grounded), door to the training yard
        House.Built bar = house(plan, g, "barracks", -1029, -125, 11, 8, 2, Dir.SOUTH, MireKit.mudTile(salt + 2), 1, House.Fit.SHELTER, false, 0, salt + 20);
        plan.anchor(new BlockPlan.Anchor("captain", bar.frontX() + 0.5, bar.floorY(), bar.frontZ() - 3.5, 0, 0));
        // cottages
        House.Built h1 = house(plan, g, "h1", -1072, -146, 7, 7, 1, Dir.EAST, MireKit.shingle(salt + 3), 1, House.Fit.HOME, true, 0, salt + 30);
        walks.add(new double[]{h1.frontX() + 0.5, h1.frontZ() + 0.5, -1051.5, h1.frontZ() + 0.5});
        House.Built h2 = house(plan, g, "h2", -1081, -134, 8, 7, 2, Dir.EAST, MireKit.mudTile(salt + 4), 2, House.Fit.HOME, true, 1, salt + 40);
        walks.add(new double[]{h2.frontX() + 0.5, h2.frontZ() + 0.5, -1067.5, h2.frontZ() + 0.5});
        House.Built h3 = house(plan, g, "h3", -1068, -128, 7, 8, 1, Dir.EAST, MireKit.mangrove(salt + 5), 0, House.Fit.HOME, true, 0, salt + 50);
        walks.add(new double[]{h3.frontX() + 0.5, h3.frontZ() + 0.5, -1046.5, h3.frontZ() + 0.5});
        house(plan, g, "h4", -1075, -112, 7, 7, 1, Dir.NORTH, MireKit.shingle(salt + 6), 2, House.Fit.HOME, false, 1, salt + 60);
        house(plan, g, "h5", -1061, -100, 7, 7, 1, Dir.EAST, MireKit.mudTile(salt + 7), 0, House.Fit.HOME, false, 0, salt + 70);
        House.Built h6 = house(plan, g, "h6", -1026, -148, 7, 6, 1, Dir.NORTH, MireKit.shingle(salt + 8), 1, House.Fit.HOME, true, -1, salt + 80);
        walks.add(new double[]{h6.frontX() + 0.5, h6.frontZ() + 0.5, h6.frontX() + 0.5, -150.5});
        House.Built h7 = house(plan, g, "h7", -1012, -141, 7, 7, 2, Dir.WEST, MireKit.mangrove(salt + 9), 1, House.Fit.HOME, true, 0, salt + 90);
        walks.add(new double[]{h7.frontX() + 0.5, h7.frontZ() + 0.5, -1014.5, -143.5});
        // the smokehouse on the west shore (grounded, a mud-tile roof and a big stack)
        house(plan, g, "smokehouse", -1092, -147, 6, 6, 1, Dir.EAST, MireKit.mudTile(salt + 11), 1, House.Fit.BAKERY, false, 0, salt + 110);
    }

    // ------------------------------------------------------------------ road causeways

    private void causeways(BlockPlan plan, SiteContext ctx, long salt) {
        Ground g = ctx.ground;
        TerrainModel m = ctx.model;
        // the thaw road's last span: from the north-west shallows straight onto the quay
        for (int i = 0; i < m.roadCount(); i++) {
            if (!"thaw_descent".equals(m.roadId(i))) continue;
            double len = m.roadLength(i);
            for (double[] sp : m.roadSpans(i)) {
                if (sp[0] <= len - 140) continue;
                double s0 = Math.max(0, sp[0] - 6), s1 = s0;
                while (s1 < len && m.roadPoint(i, s1)[0] < -1060.5) s1 += 1;
                int steps = Math.max(2, (int) Math.ceil((s1 - s0) / 3));
                double[] pts = new double[(steps + 1) * 2];
                double[] surf = new double[steps + 1];
                double[] a = m.roadPoint(i, s0);
                double ya = g.top((int) Math.floor(a[0]), (int) Math.floor(a[1])) + 1;
                for (int k = 0; k <= steps; k++) {
                    double s = s0 + (s1 - s0) * k / steps;
                    double[] p = m.roadPoint(i, s);
                    pts[k * 2] = p[0];
                    pts[k * 2 + 1] = p[1];
                    double run = s - s0;
                    surf[k] = Math.min(D + 1, ya + run / 2.0);
                }
                // run the last point onto the quay edge
                pts[steps * 2] = -1059.5;
                MireRoads.causeway(plan, g, pts, surf, 4, salt + 1);
            }
        }
        // the gorge causeway: off the quay's east end, out over the lagoon in a long bend that keeps clear of the
        // heron's bell (its r32 is the statue's), down onto the gorge road on the far shore
        double[] pts = {-1041.5, -158.5, -1030, -167, -1013, -186, -1001, -205, -986, -217, -966, -223, -949, -240, -938, -265,
                -934, -290, -932.5, -313.5};
        double[] surf = new double[pts.length / 2];
        int n = surf.length;
        double end = g.top(-933, -314) + 1;
        for (int k = 0; k < n; k++) {
            if (k == 0) surf[k] = D + 1;
            else if (k == n - 1) surf[k] = end;
            else if (k == n - 2) surf[k] = Math.max(end, MireKit.WATER_TOP + 3.5);
            else surf[k] = MireKit.WATER_TOP + 4 + (k == 4 || k == 5 ? 1.5 : 0);   // a hump in the middle for the punts
        }
        MireRoads.causeway(plan, g, pts, surf, 4, salt + 2);
        // a rest platform with a lamp halfway, looking at the heron
        deck.rect(-990, -222, -985, -219, MireKit.WATER_TOP + 4);
        deck.lamp(-990, -222);
    }

    // ------------------------------------------------------------------ plank walks

    private void walks(BlockPlan plan, Ground g, long salt) {
        // the quay where the roads meet
        deck.rect(-1060, -164, -1042, -151, D);
        // jetty north to the ferry raft and its head platform
        deck.walk(new double[]{-1043.0, -164.0, -1041.0, -210.0}, 3.2, D);
        deck.rect(-1046, -216, -1036, -210, D);
        // main walk south through the village to the knoll
        walks.add(new double[]{-1051.5, -151.0, -1051.5, -137.5, -1045.5, -124.5, -1043.5, -113.5});
        // west walk
        walks.add(new double[]{-1051.5, -136.5, -1065.5, -136.5, -1070.5, -125.5, -1066.5, -113.5});
        // east walk over the shallows
        walks.add(new double[]{-1042.0, -152.0, -1032.0, -150.5, -1021.5, -150.5, -1014.5, -142.5});
        for (double[] w : walks) deck.walk(w, w.length > 4 ? 3.2 : 2.2, D);
        // stair down from the main walk onto the square, west walk down to h4's lane
        deck.open(-1044, -113);
        Stilts.steps(plan, g, -1045, -113, D, Dir.SOUTH, 3, W + "_STAIRS", W + "_FENCE", salt + 1);
        deck.open(-1067, -113);
        Stilts.steps(plan, g, -1068, -113, D, Dir.SOUTH, 3, W + "_STAIRS", W + "_FENCE", salt + 2);
        // a slipway down to the water off the quay's north edge
        deck.open(-1054, -164);
        deck.open(-1053, -164);
        Stilts.steps(plan, g, -1054, -164, D, Dir.NORTH, 2, W + "_STAIRS", W + "_FENCE", salt + 3);
        deck.build(plan, g, MireKit.DECKS, salt + 4);
    }

    // ------------------------------------------------------------------ waterfront life

    private void waterfront(BlockPlan plan, Ground g, long salt) {
        int y = D;
        // herb and pod racks along the quay's west side, nets on the jetty rails
        Wharf.rack(plan, -1059, y, -162, Dir.SOUTH, 4, W, salt);
        Wharf.rack(plan, -1047, y, -155, Dir.WEST, 4, W, salt + 1);
        Wharf.net(plan, -1044, y, -183, Dir.NORTH, 4, W);
        Wharf.net(plan, -1039, y, -196, Dir.NORTH, 4, W);
        // crates and barrels by the landing
        Props.stack(plan, -1056, y + 1, -152, Dir.EAST, salt + 2);
        Props.barrel(plan, -1043, y + 1, -152, true, Dir.NORTH);
        Props.barrel(plan, -1044, y + 1, -152, false, Dir.EAST);
        Props.bench(plan, -1050, y + 1, -163, Dir.SOUTH, Dir.EAST, 3, W);
        // fish traps hung off deck edges
        Wharf.trap(plan, g, -1047, y, -217);
        Wharf.trap(plan, g, -1035, y, -213);
        Wharf.trap(plan, g, -1061, y, -159);
        // mooring piles and punts along the jetty
        Wharf.mooring(plan, g, -1046, -176, y + 1, "DARK_OAK_LOG");
        Wharf.mooring(plan, g, -1039, -181, y + 1, "DARK_OAK_LOG");
        int[][] punts = {{-1049, -181, 0}, {-1036, -192, 0}, {-1050, -200, 0}, {-1033, -206, 1}, {-1066, -170, 1}, {-1037, -178, 0}};
        int placed = 0;
        for (int[] p : punts) {
            if (placed >= 4) break;
            if (Wharf.punt(plan, g, p[0], p[1], p[2] == 0 ? Dir.NORTH : Dir.EAST, 5, p[2] == 0 ? "SPRUCE" : "DARK_OAK", salt + 10 + placed)) placed++;
        }
        raft(plan, g, -1045, -230, salt + 20);
        plan.anchor(new BlockPlan.Anchor("ferry", -1040.5, MireKit.WATER_TOP + 1, -226.5, 180, 0));
    }

    /**
     * The ferry raft tied up at the jetty head: a deck of spruce slabs floating in the top water block, rails round it,
     * a stern post with a lantern and the ferry bell, a winch, barrels, and the guide chain running back to the jetty.
     */
    private void raft(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int y = MireKit.WATER_TOP;
        int x1 = x0 + 8, z1 = z0 + 8;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                if (corner) continue;
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                plan.set(x, y, z, edge ? BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (x == x0 || x == x1 ? "z" : "x"))
                        : BlockSpec.of(Math.floorMod(x, 2) == 0 ? "SPRUCE_SLAB" : "DARK_OAK_SLAB", "type=top,waterlogged=false"));
                plan.set(x, y + 1, z, edge && !(z == z1 && Math.abs(x - (x0 + 4)) <= 1) ? BlockSpec.of("DARK_OAK_FENCE") : BlockSpec.AIR);
                plan.setIfAbsent(x, y + 2, z, BlockSpec.AIR);
            }
        }
        // stern post and bell, winch drum, cargo
        int px = x0 + 1, pz = z0 + 1;
        for (int k = 1; k <= 4; k++) plan.set(px, y + k, pz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        plan.set(px + 1, y + 4, pz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(px + 1, y + 3, pz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(px, y + 5, pz, BlockSpec.of("BELL", "attachment=floor,facing=east,powered=false"));
        plan.set(x1 - 2, y + 1, z0 + 2, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
        plan.set(x1 - 1, y + 1, z0 + 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x1 - 3, y + 1, z0 + 2, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x0 + 2, y + 1, z1 - 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(x0 + 2, y + 1, z1 - 3, BlockSpec.of("BARREL", "facing=north,open=false"));
        plan.set(x0 + 3, y + 1, z1 - 2, BlockSpec.of("HAY_BLOCK", "axis=x"));
        // guide chain from the raft's bow back up to the jetty head
        for (int z = z1 + 1; z <= -217; z++) {
            int cy = y + 1 + (z - z1) * (D - y - 1) / Math.max(1, -217 - z1);
            plan.setIfAbsent(x0 + 4, cy, z, BlockSpec.of("IRON_CHAIN", "axis=z"));
        }
        Wharf.mooring(plan, g, x0 + 4, -217, D + 1, "DARK_OAK_LOG");
    }

    // ------------------------------------------------------------------ the square

    private void square(BlockPlan plan, Ground g, long salt) {
        double cx = way[0] + 0.5, cz = way[1] + 0.5;
        int n = 0;
        int[] v = new int[700];
        for (int x = way[0] - 10; x <= way[0] + 10; x++)
            for (int z = way[1] - 10; z <= way[1] + 10; z++) if (Math.hypot(x - way[0], z - way[1]) <= 10 && n < v.length) v[n++] = g.top(x, z);
        java.util.Arrays.sort(v, 0, n);
        plazaY = v[n / 2];
        for (int x = way[0] - 15; x <= way[0] + 15; x++) {
            for (int z = way[1] - 15; z <= way[1] + 15; z++) {
                double d = Math.hypot(x + 0.5 - cx, (z + 0.5 - cz) * 1.05);
                double edge = 12.0 + 1.6 * Rand.patch(salt, x, z, 5) + 0.6 * Rand.patch(salt + 1, x, z, 1.6);
                if (d > edge) continue;
                Ground.Col c = g.col(x, z);
                int top = c.top();
                // the shrine owns its pad and clearing: inside r 10.5 the square is only re-surfaced, never levelled
                boolean clearing = Math.hypot(x - way[0], z - way[1]) <= 10.5;
                if (clearing && (Math.abs(x - way[0]) <= 4 && Math.abs(z - way[1]) <= 4 || c.wet())) continue;
                int y = clearing ? top : d < edge - 2.5 ? plazaY : top;
                // level: fill under, cut over
                for (int yy = Math.min(top, y) + 1; yy <= Math.max(top, y); yy++) plan.set(x, yy, z, yy <= y ? BlockSpec.of("PACKED_MUD") : BlockSpec.AIR);
                if (c.wet()) for (int yy = top + 1; yy < y; yy++) plan.set(x, yy, z, BlockSpec.of("MUD_BRICKS"));
                double t = Rand.patch(salt + 2, x, z, 4.0) + 0.3 * Rand.patch(salt + 3, x, z, 1.3);
                String m;
                if (d < 5.6) m = "CHISELED_TUFF_BRICKS";
                else if (d > 7.6 && d < 8.6) m = Math.floorMod((int) Math.round(Math.atan2(z - way[1], x - way[0]) * 8), 3) == 0 ? "POLISHED_BLACKSTONE_BRICKS" : "TUFF_BRICKS";
                else if (edge - d < 1.2) m = Rand.u(salt + 4, x, z) < 0.5 ? "MUD" : "COARSE_DIRT";
                else if (t > 0.4) m = "PACKED_MUD";
                else if (t > -0.45) m = "MUD_BRICKS";
                else m = "TUFF_BRICKS";
                plan.set(x, y, z, BlockSpec.of(m));
                plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
            }
        }
        // four ember lamps just outside the clearing, benches facing the waystone
        int[][] l = {{-12, -6}, {12, -6}, {-11, 8}, {12, 7}};
        for (int i = 0; i < l.length; i++) MireKit.lamp(plan, g, way[0] + l[i][0], way[1] + l[i][1], salt + 10 + i);
        Props.bench(plan, way[0] - 2, plazaY + 1, way[1] + 11, Dir.NORTH, Dir.EAST, 4, W);
        Props.bench(plan, way[0] - 12, plazaY + 1, way[1] - 1, Dir.EAST, Dir.SOUTH, 3, W);
        // a notice post at the north edge
        plan.set(way[0] + 3, plazaY + 1, way[1] - 11, BlockSpec.of(MireKit.BEAM, "axis=y"));
        plan.set(way[0] + 3, plazaY + 2, way[1] - 11, BlockSpec.of(MireKit.BEAM, "axis=y"));
        plan.set(way[0] + 3, plazaY + 2, way[1] - 10, BlockSpec.of("MANGROVE_WALL_SIGN", "facing=south"));
        plan.set(way[0] + 3, plazaY + 3, way[1] - 11, Mat.of("DARK_OAK_PLANKS").slab(false));
    }

    // ------------------------------------------------------------------ training yard

    private void yard(BlockPlan plan, Ground g, long salt) {
        int x0 = -1029, z0 = -114, x1 = -1015, z1 = -101;
        int y = MireKit.median(g, x0, z0, x1, z1);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (Math.hypot(x - way[0], z - way[1]) <= 11.5) continue;
                int top = g.top(x, z);
                for (int yy = Math.min(top, y) + 1; yy <= Math.max(top, y); yy++) plan.set(x, yy, z, yy <= y ? BlockSpec.of("PACKED_MUD") : BlockSpec.AIR);
                double p = Rand.patch(salt, x, z, 3);
                plan.set(x, y, z, BlockSpec.of(p > 0.35 ? "COARSE_DIRT" : p > -0.3 ? "PACKED_MUD" : "GRAVEL"));
                plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
            }
        }
        // post-and-rail fence on the east and south sides
        for (int x = x0; x <= x1; x++) if (x % 4 != 0) plan.set(x, y + 1, z1, BlockSpec.of("DARK_OAK_FENCE"));
        for (int z = z0; z <= z1; z++) plan.set(x1, y + 1, z, BlockSpec.of("DARK_OAK_FENCE"));
        Camp.pell(plan, -1022, y, -108, Dir.NORTH);
        Camp.pell(plan, -1019, y, -108, Dir.NORTH);
        Camp.pell(plan, -1022, y, -104, Dir.WEST);
        Camp.shieldRack(plan, -1017, y, -112, Dir.SOUTH, Dir.WEST, 5, new String[]{"ORANGE", "BLACK", "BROWN"}, "DARK_OAK");
        plan.set(-1026, y + 1, -103, BlockSpec.of("TARGET", "power=0"));
        plan.set(-1026, y + 2, -103, BlockSpec.of("HAY_BLOCK", "axis=y"));
        plan.set(-1025, y + 1, -103, BlockSpec.of("HAY_BLOCK", "axis=x"));
        Props.barrel(plan, -1016, y + 1, -102, true, Dir.NORTH);
        plan.anchor(new BlockPlan.Anchor("trainer", -1020.5, y + 1, -110.5, 180, 0));
    }

    // ------------------------------------------------------------------ lanes on the knoll

    private void lanes(BlockPlan plan, Ground g, long salt) {
        // west to the smokehouse and h4, south out into the bog, east round the yard
        Paths.lay(plan, g, new double[]{way[0] - 11, way[1] - 2, -1062, -106, -1070, -114, -1084, -132, -1085, -144}, 2.6, MireKit.LANE, salt);
        Paths.lay(plan, g, new double[]{way[0] - 1, way[1] + 12, -1043, -78, -1050, -62}, 2.4, MireKit.LANE, salt + 1);
        Paths.lay(plan, g, new double[]{way[0] + 11, way[1] + 3, -1010, -96, -1000, -104}, 2.2, MireKit.LANE, salt + 2);
        Paths.lay(plan, g, new double[]{-1045, -110, way[0] - 3, way[1] - 11}, 3.0, MireKit.LANE, salt + 3);
    }

    // ------------------------------------------------------------------ lamps

    private void lamps(BlockPlan plan, Ground g, long salt) {
        // ochre lamp posts on the walk rails every ~9 blocks, alternating sides
        for (double[] w : walks) {
            if (w.length < 6 && Math.hypot(w[2] - w[0], w[3] - w[1]) < 9) continue;
            int side = 1;
            for (int i = 0; i + 3 < w.length; i += 2) {
                double dx = w[i + 2] - w[i], dz = w[i + 3] - w[i + 1], len = Math.hypot(dx, dz);
                for (double t = 4; t < len; t += 9) {
                    double nx = -dz / len, nz = dx / len;
                    int x = (int) Math.floor(w[i] + dx * t / len + nx * side * 1.2);
                    int z = (int) Math.floor(w[i + 1] + dz * t / len + nz * side * 1.2);
                    side = -side;
                    if (!deck.contains(x, z)) continue;
                    if (plan.get(x, D + 1, z) != null && !plan.get(x, D + 1, z).isFullSolid()) {
                        String m = plan.get(x, D + 1, z).material();
                        if (m.endsWith("FENCE") || m.startsWith("STRIPPED_DARK_OAK")) {
                            plan.set(x, D + 1, z, BlockSpec.of(MireKit.BEAM, "axis=y"));
                            plan.set(x, D + 2, z, BlockSpec.of(MireKit.BEAM, "axis=y"));
                            Stilts.lampTop(plan, x, D + 3, z, "OCHRE_FROGLIGHT", W + "_FENCE");
                        }
                    }
                }
            }
        }
        // the quay corners and the jetty head get tall lamps
        int[][] tall = {{-1060, -164}, {-1042, -151}, {-1046, -216}, {-1036, -216}};
        for (int[] t : tall) {
            plan.set(t[0], D + 1, t[1], BlockSpec.of(MireKit.BEAM, "axis=y"));
            plan.set(t[0], D + 2, t[1], BlockSpec.of(MireKit.BEAM, "axis=y"));
            plan.set(t[0], D + 3, t[1], BlockSpec.of("DARK_OAK_FENCE"));
            plan.set(t[0], D + 4, t[1], BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
            plan.set(t[0], D + 5, t[1], Mat.of("DARK_OAK_PLANKS").slab(false));
        }
        // lane lamps
        int[][] ground = {{-1068, -110}, {-1082, -128}, {-1046, -74}, {-1006, -99}, {-1088, -150}};
        for (int i = 0; i < ground.length; i++) MireKit.lamp(plan, g, ground[i][0], ground[i][1], salt + 20 + i);
    }

    // ------------------------------------------------------------------ the dry side of the village

    /** The knoll's back lanes: more cottages, the eel smokers' yards, net frames and stores, so the land side is lived in too. */
    private void infill(BlockPlan plan, Ground g, long salt) {
        Infill f = new Infill(plan, g, -1046, -100, 52, way, salt, (x, z) -> Math.hypot(x + 1046, z + 100) < 52 && g.top(x, z) >= 63);
        for (int[] mg : MANGROVES) f.use(mg[0], mg[1], 5);
        String[] walls = {"PACKED_MUD", "DARK_OAK_PLANKS", "MUD_BRICKS", "STRIPPED_MANGROVE_LOG", "TUFF_BRICKS"};
        f.houses(9, new int[][]{{8, 7}, {10, 8}, {7, 7}, {9, 7}}, 1, 1, 3, "MUD_BRICKS",
                (pts, s) -> Paths.lay(plan, g, pts, 2.2, MireKit.LANE, s), (x0, z0, w, d, G, door, i, s) -> {
                    Roofs.Cover roof = i % 3 == 0 ? MireKit.shingle(s) : i % 3 == 1 ? MireKit.mudTile(s) : MireKit.mangrove(s);
                    int stories = i % 3 == 1 ? 2 : 1;
                    House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, stories, door, roof, Mat.of(walls[i % walls.length]),
                            "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "DARK_OAK_PLANKS", stories == 2, i % 2,
                            i % 4 == 2 ? House.Fit.SHELTER : House.Fit.HOME, s, MireKit.TRIM));
                    return new int[]{b.frontX(), b.frontZ()};
                });
        f.scatter(6, 3, 12, 14, 1, (x, y, z, i, s) -> rack(plan, x, y, z, i % 2 == 0 ? Dir.EAST : Dir.SOUTH, i));
        f.scatter(9, 1, 11, 10, 1, (x, y, z, i, s) -> MireKit.lamp(plan, g, x, z, s));
        f.scatter(24, 2, 7, 10, 0, (x, y, z, i, s) -> {
            switch (i % 4) {
                case 0 -> Props.stack(plan, x, y + 1, z, Dir.EAST, s);
                case 1 -> Props.firewood(plan, x - 1, y + 1, z, Dir.EAST, 3, s);
                case 2 -> Props.cart(plan, x, y + 1, z, Dir.SOUTH, false);
                default -> {
                    Props.barrel(plan, x, y + 1, z, true, Dir.NORTH);
                    Props.barrel(plan, x + 1, y + 1, z, false, Dir.EAST);
                }
            }
        });
    }

    /** A drying frame: two posts, a rail, and herb bundles or nets hung on it. */
    private void rack(BlockPlan plan, int x, int y, int z, Dir along, int kind) {
        for (int t = -3; t <= 3; t++) {
            int px = x + along.dx * t, pz = z + along.dz * t;
            boolean post = Math.abs(t) == 3;
            if (post) for (int h = 1; h <= 3; h++) plan.set(px, y + h, pz, BlockSpec.of(MireKit.BEAM, "axis=y"));
            else {
                plan.set(px, y + 3, pz, BlockSpec.of(MireKit.BEAM, "axis=" + (along.dx != 0 ? "x" : "z")));
                if (kind % 3 == 0) plan.set(px, y + 2, pz, BlockSpec.of("HANGING_ROOTS"));
                else if (t % 2 == 0) plan.set(px, y + 2, pz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            }
        }
    }

    // ------------------------------------------------------------------ mangroves, snags, reeds

    private static final int[][] MANGROVES = {{-1096, -172, 8}, {-1079, -186, 7}, {-1018, -176, 9}, {-998, -152, 8}, {-1088, -96, 7}, {-996, -120, 9},
            {-1103, -138, 8}, {-1066, -196, 6}, {-1012, -196, 7}, {-1028, -88, 6}};

    private void greenery(BlockPlan plan, Ground g, long salt) {
        for (int[] mg : MANGROVES) {
            if (plan.get(mg[0], g.top(mg[0], mg[1]) + 1, mg[1]) != null) continue;
            MireKit.mangrove(plan, g, mg[0], mg[1], mg[2], salt + mg[0] * 31L + mg[1]);
        }
        MireKit.snags(plan, g, -1100, -118, 4, 6, salt + 1);
        MireKit.snags(plan, g, -1006, -86, 3, 5, salt + 2);
        MireKit.snags(plan, g, -1080, -92, 3, 4, salt + 3);
        MireKit.dress(plan, g, -1115, -215, -990, -75, 0.42, salt + 4,
                (x, z) -> Math.hypot(x - way[0], z - way[1]) > 13 && !g.col(x, z).onRoad());
    }
}
