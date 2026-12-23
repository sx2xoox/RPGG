package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.IronTrees;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Timber;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * 톱니골 (Cogvale), the Rustwood logging and smelting town at the end of the west road (docs/WORLD.md §3.3).
 *
 * <p>The north road is the high street. Coming in under the south gate (a log frame with a copper pent roof and a gear
 * crest) the street opens onto the square round the {@code rustwood_gate} waystone: Dorka's two-storey overseer's office
 * with its log yard to the north-east, the smithy and scrap merchant across the street with its red cinnabar-brick
 * smelting stack (the town's landmark from the forest). Further north the sawmill's waterwheel turns under a timber
 * flume that leaves a water tower on the north-east hill, strides over the street on trestles (the north gate) and
 * drops onto the wheel. The knights' guard post with its lookout tower and training yard watches the north road. Eight
 * houses — no two alike — line the street and lanes with copper awnings, woodpiles and mushroom logs; iron trees frame
 * the edges and copper and iron lanterns keep the street lit at night.
 *
 * <p>Pure function of the terrain model; coordinates are absolute and fitted to the generated plateau (Y 83) and the
 * rust_north road of layout v1.
 */
public final class Cogvale implements SitePlanner {

    public static final String SITE = "cogvale";

    @Override
    public String site() {
        return SITE;
    }

    @Override
    public int version() {
        return 5;
    }

    @Override
    public int priority() {
        return 10;
    }

    /** rust_north centre line through town (straight in layout v1): x at z. */
    static double streetX(double z) {
        return -800 + 0.3176 * (z + 560);
    }

    private record Lot(String id, int x0, int z0, int w, int d, int stories, Dir door, String roof, String plaster, String post,
                       boolean jetty, int chimney, House.Fit fit, int extras) {
    }

    // extras bit flags
    private static final int AWNING = 1, WOODPILE = 2, GARDEN = 4, MUSHLOG = 8, BALCONY = 16;

    private static final Lot[] LOTS = {
            new Lot("office", -797, -607, 14, 10, 2, Dir.SOUTH, "copper", "PACKED_MUD", "DARK_OAK_LOG", true, 1, House.Fit.CHIEF, AWNING | BALCONY),
            new Lot("sawmill", -868, -652, 17, 12, 2, Dir.EAST, "dark_oak", "POPLAR_PLANKS", "DARK_OAK_LOG", false, -1, House.Fit.SHOP, AWNING),
            new Lot("e1", -788, -571, 8, 7, 1, Dir.WEST, "poplar", "PACKED_MUD", "DARK_OAK_LOG", false, 0, House.Fit.HOME, WOODPILE | GARDEN),
            new Lot("e2", -783, -589, 9, 8, 2, Dir.WEST, "poplar", "POPLAR_PLANKS", "DARK_OAK_LOG", true, 1, House.Fit.HOME, AWNING | MUSHLOG),
            new Lot("e3", -806, -633, 9, 7, 1, Dir.WEST, "dark_oak", "MUD_BRICKS", "POPLAR_LOG", false, 1, House.Fit.HOME, WOODPILE),
            new Lot("e4", -779, -613, 8, 8, 2, Dir.WEST, "poplar", "PACKED_MUD", "DARK_OAK_LOG", false, 0, House.Fit.HOME, GARDEN | MUSHLOG),
            new Lot("w1", -817, -570, 8, 7, 2, Dir.EAST, "copper", "MUD_BRICKS", "DARK_OAK_LOG", true, 0, House.Fit.HOME, AWNING | WOODPILE),
            new Lot("w2", -833, -617, 9, 7, 1, Dir.EAST, "poplar", "POPLAR_PLANKS", "DARK_OAK_LOG", false, 0, House.Fit.HOME, GARDEN),
            new Lot("w3", -843, -631, 8, 8, 2, Dir.EAST, "dark_oak", "PACKED_MUD", "POPLAR_LOG", false, 1, House.Fit.HOME, WOODPILE | MUSHLOG),
            new Lot("w4", -851, -606, 9, 8, 1, Dir.EAST, "poplar", "MUD_BRICKS", "DARK_OAK_LOG", false, 1, House.Fit.HOME, GARDEN | AWNING),
            new Lot("guard", -817, -668, 12, 9, 1, Dir.WEST, "dark_oak", "TUFF_BRICKS", "DARK_OAK_LOG", false, 1, House.Fit.SHELTER, 0),
            // v2 infill: street frontage north of the square, both sides of the south gate, a back lane east of the
            // training yard and a west lane behind the smithy, so the high street reads as a continuous town
            new Lot("n1", -822, -651, 8, 7, 2, Dir.WEST, "copper", "MUD_BRICKS", "DARK_OAK_LOG", true, 0, House.Fit.HOME, AWNING | WOODPILE),
            new Lot("n2", -850, -680, 8, 7, 2, Dir.EAST, "poplar", "PACKED_MUD", "DARK_OAK_LOG", true, 1, House.Fit.HOME, AWNING | MUSHLOG),
            new Lot("n3", -829, -685, 8, 7, 1, Dir.WEST, "poplar", "MUD_BRICKS", "POPLAR_LOG", false, 1, House.Fit.HOME, WOODPILE),
            new Lot("s1", -816, -560, 9, 7, 1, Dir.EAST, "dark_oak", "POPLAR_PLANKS", "DARK_OAK_LOG", false, 1, House.Fit.HOME, GARDEN | MUSHLOG),
            new Lot("s2", -791, -562, 8, 7, 2, Dir.WEST, "poplar", "PACKED_MUD", "DARK_OAK_LOG", false, 0, House.Fit.HOME, WOODPILE | AWNING),
            new Lot("e5", -787, -651, 9, 8, 2, Dir.SOUTH, "dark_oak", "POPLAR_PLANKS", "DARK_OAK_LOG", true, 1, House.Fit.SHOP, AWNING | WOODPILE),
            new Lot("w5", -869, -613, 8, 8, 1, Dir.EAST, "dark_oak", "MUD_BRICKS", "POPLAR_LOG", false, 0, House.Fit.HOME, GARDEN | WOODPILE),
    };

    // smithy hall and lean-to workshop
    static final int SX0 = -834, SX1 = -826, SZ0 = -596, SZ1 = -582, WX1 = -820;
    // water tower, flume line, wheel
    static final int TX = -776, TZ = -690, WATER = 97, FLUME_Z = -690, FLUME_X = -859, FLUME_END = -658;
    static final int WHEEL_X = -861, WHEEL_Z = -655;

    private int[] way;
    private final List<int[]> bare = new ArrayList<>();   // x0, z0, x1, z1 boxes the cover keeps clear

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        bare.clear();
        way = ctx.waystone("rustwood_gate");
        if (way == null) way = new int[]{-800, -580};

        // aqueduct corridor through the forest north of town: no vanilla tree may stand in it
        plan.sweep(BlockPlan.SweepOp.rect(FLUME_X - 3, FLUME_Z - 3, TX + 6, FLUME_Z + 3, 80, WATER + 12, 6));
        plan.sweep(BlockPlan.SweepOp.rect(FLUME_X - 3, FLUME_Z, FLUME_X + 3, FLUME_END, 80, WATER + 12, 6));
        plan.sweep(BlockPlan.SweepOp.circle(TX + 0.5, TZ + 0.5, 9, 82, WATER + 14, 6));

        square(plan, g, salt);
        for (Lot l : LOTS) house(plan, g, l, salt);
        smithy(plan, g, salt + 100);
        waterTower(plan, g, salt + 200);
        flume(plan, g, salt + 300);
        wheel(plan, g, salt + 400);
        logYard(plan, g, salt + 500);
        watchtower(plan, g, salt + 600);
        trainingYard(plan, g, salt + 700);

        // gates and street
        int gz = -547;
        RustKit.gate(plan, g, (int) Math.floor(streetX(gz)), gz, Dir.EAST, 3, salt + 800);
        bare.add(new int[]{(int) streetX(gz) - 7, gz - 2, (int) streetX(gz) + 7, gz + 2});
        plan.anchor(new BlockPlan.Anchor("gate_south", streetX(gz + 4) + 0.5, g.top((int) streetX(gz + 4), gz + 4) + 1, gz + 4.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("gate_north", streetX(FLUME_Z - 5) + 0.5, g.top((int) streetX(FLUME_Z - 5), FLUME_Z - 5) + 1,
                FLUME_Z - 4.5, 0, 0));
        streetLamps(plan, g);
        laneBox(g);
        CogWorks.build(plan, g, ctx, way, bare, salt + 1200);
        trees(plan, g, salt + 900);
        groveTrees(plan, g, ctx, salt + 950);
        Cover.paint(plan, g, ctx.layout, ctx.site.x(), ctx.site.z(), 78, Cover.RUST, salt + 1000, (x, z) -> {
            for (int[] k : bare) if (x >= k[0] && x <= k[2] && z >= k[1] && z <= k[3]) return false;
            return true;
        });

        sunkenLane(plan, g, salt + 1100);

        plan.anchor(new BlockPlan.Anchor("square", way[0] - 4.5, g.top(way[0] - 5, way[1]) + 1, way[1] + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("view", -760.5, 104, -520.5, Props.yaw(-830 + 760, -610 + 520), 18));

        CogWorks.recolour(plan);

        // the waystone owns its clearing: drop anything planned above the ground within r 10.5
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            double dx = x + 0.5 - (way[0] + 0.5), dz = z + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5 && y > g.top(x, z)) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        return plan;
    }

    // ------------------------------------------------------------------ square

    /** Mud-brick and granite setts round the waystone, an organic edge, benches, a trough and a notice board. */
    private void square(BlockPlan plan, Ground g, long salt) {
        double cx = way[0] - 2.5, cz = way[1] - 1.5;
        for (int x = (int) cx - 18; x <= cx + 18; x++) {
            for (int z = (int) cz - 18; z <= cz + 18; z++) {
                double d = Math.hypot(x + 0.5 - cx, (z + 0.5 - cz) * 1.1);
                double edge = 15 + 2.2 * Rand.patch(salt, x, z, 6) + 0.8 * Rand.patch(salt + 1, x, z, 2);
                if (d > edge) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet()) continue;
                int y = c.top();
                double t = Rand.patch(salt + 2, x, z, 5.5) + 0.25 * Rand.patch(salt + 4, x, z, 1.6);
                double rim = (edge - d);
                String m;
                if (rim < 1.3) m = Rand.u(salt + 3, x, z) < 0.5 ? "COARSE_DIRT" : "PACKED_MUD";
                else if (t > 0.5) m = "GRANITE";
                else if (t > -0.2) m = "MUD_BRICKS";
                else m = "PACKED_MUD";
                if (c.onRoad() && rim > 1.3) m = t > 0 ? "MUD_BRICKS" : "PACKED_MUD";
                plan.set(x, y, z, BlockSpec.of(m));
                plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
            }
        }
        bare.add(new int[]{(int) cx - 18, (int) cz - 18, (int) cx + 18, (int) cz + 18});
        // a copper gear inlaid flush in the paving round the shrine: hub ring, six spokes, rim and sixteen teeth, one
        // weathered tone with oxidised blooms so it reads as a single casting from the roofs
        double wx = way[0] + 0.5, wz = way[1] + 0.5;
        for (int x = way[0] - 11; x <= way[0] + 11; x++) {
            for (int z = way[1] - 11; z <= way[1] + 11; z++) {
                double r = Math.hypot(x + 0.5 - wx, z + 0.5 - wz);
                double a = Math.atan2(z + 0.5 - wz, x + 0.5 - wx);
                double ph = (a / (Math.PI * 2 / 16)) % 1.0;
                if (ph < 0) ph += 1;
                double sp = (a / (Math.PI * 2 / 6) + 0.25) % 1.0;
                if (sp < 0) sp += 1;
                double spokeHalf = 0.75 / Math.max(r, 1) / (Math.PI * 2 / 6);
                boolean rim = r >= 6.9 && r < 8.6;
                boolean tooth = r >= 8.6 && r < 10.1 && Math.abs(ph - 0.5) < 0.23;
                boolean hub = r >= 3.4 && r < 4.4;
                boolean spoke = r >= 4.4 && r < 6.9 && Math.min(sp, 1 - sp) < spokeHalf;
                boolean edge = !rim && !tooth && r >= 8.6 && r < 10.1;
                if (!rim && !tooth && !hub && !spoke && !edge) continue;
                if (g.col(x, z).wet()) continue;
                if (edge) {   // the gaps between teeth are dark setts so the teeth stand out
                    if (r < 9.6) plan.set(x, g.top(x, z), z, BlockSpec.of("POLISHED_BLACKSTONE_BRICKS"));
                    continue;
                }
                int age = Rand.patch(salt + 9, x, z, 2.2) > 0.45 ? 3 : 2;
                plan.set(x, g.top(x, z), z, Patina.CUT[age].block());
            }
        }
        // benches facing the waystone on the square's north and south edges
        int y = g.top(way[0], way[1]);
        Props.bench(plan, way[0] - 2, y + 1, way[1] + 12, Dir.NORTH, Dir.EAST, 3, "DARK_OAK");
        Props.bench(plan, way[0] + 11, y + 1, way[1] - 3, Dir.WEST, Dir.SOUTH, 3, "DARK_OAK");
        // stone water trough with a hand pump (cauldrons of water in a granite surround)
        int tx = way[0] - 13, tz = way[1] + 7;
        int ty = g.top(tx, tz);
        for (int i = 0; i < 3; i++) {
            plan.set(tx, ty + 1, tz + i, BlockSpec.of("WATER_CAULDRON", "level=3"));
            plan.set(tx - 1, ty + 1, tz + i, Mat.of("POLISHED_GRANITE").stairs(Dir.EAST, false));
        }
        plan.set(tx + 1, ty + 1, tz + 1, BlockSpec.of("GRANITE_WALL"));
        plan.set(tx + 1, ty + 2, tz + 1, BlockSpec.of("IRON_BARS"));
        plan.set(tx + 1, ty + 3, tz + 1, BlockSpec.of("LIGHTNING_ROD".replace("LIGHTNING", "WAXED_OXIDIZED_LIGHTNING"), "facing=west"));
        // notice board: posts, a planked board under a little copper hood, papers and a lantern
        int nx = way[0] + 9, nz = way[1] + 9;
        int ny = g.top(nx, nz);
        for (int i = -1; i <= 1; i++) {
            plan.set(nx + i, ny + 1, nz, i == 0 ? BlockSpec.of("BARREL", "facing=up,open=false") : BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            plan.set(nx + i, ny + 2, nz, i == 0 ? BlockSpec.of("DARK_OAK_PLANKS") : BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            plan.set(nx + i, ny + 3, nz, BlockSpec.of(i == 0 ? "DARK_OAK_PLANKS" : "DARK_OAK_LOG", i == 0 ? "" : "axis=y"));
            plan.set(nx + i, ny + 4, nz, Patina.CUT[2].stairs(Dir.SOUTH, false));
            plan.set(nx + i, ny + 2, nz - 1, BlockSpec.of(i == 0 ? "WHITE_CARPET" : "AIR"));
        }
        plan.set(nx, ny + 2, nz - 1, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=top,open=true"));
        plan.set(nx - 1, ny + 3, nz - 1, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=top,open=true"));
        plan.set(nx + 1, ny + 3, nz - 1, BlockSpec.of("BIRCH_TRAPDOOR", "facing=north,half=top,open=true"));
        plan.set(nx + 2, ny + 3, nz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(nx + 2, ny + 2, nz, BlockSpec.of("LANTERN", "hanging=true"));
        // crates and sacks by the smithy side of the square
        Props.stack(plan, -819, g.top(-819, -578) + 1, -578, Dir.SOUTH, salt + 7);
    }

    // ------------------------------------------------------------------ houses

    private void house(BlockPlan plan, Ground g, Lot l, long salt) {
        long ls = Rand.seed(l.id()) ^ salt;
        int G = RustKit.median(g, l.x0(), l.z0(), l.x0() + l.w() - 1, l.z0() + l.d() - 1);
        Mat plaster = Mat.of(l.plaster().equals("POPLAR_PLANKS") ? "BRICKS" : l.plaster());
        Roofs.Cover roof = switch (l.roof()) {
            case "copper" -> Roofs.copper(plaster, ls + 1);
            case "dark_oak" -> l.stories() == 1 ? Roofs.shingle("DARK_OAK", plaster) : CogWorks.brickRoof(plaster);
            default -> CogWorks.ironRoof(plaster);
        };
        String floor = l.fit() == House.Fit.CHIEF ? "DARK_OAK_PLANKS" : "SPRUCE_PLANKS";
        House.Built b = House.build(plan, new House.Spec(l.x0(), l.z0(), l.w(), l.d(), G, l.stories(), l.door(), roof, plaster,
                l.post(), "STRIPPED_DARK_OAK_LOG", floor, l.jetty(), l.chimney(), l.fit(), ls, RustKit.TRIM));
        bare.add(new int[]{l.x0() - 2, l.z0() - 2, l.x0() + l.w() + 1, l.z0() + l.d() + 1});
        // stone footing course where the ground falls away from the floor (no floating corners)
        for (int x = l.x0(); x < l.x0() + l.w(); x++) {
            for (int z = l.z0(); z < l.z0() + l.d(); z++) {
                for (int y = g.top(x, z) + 1; y < G - 2; y++) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
            }
        }
        // lane to the street
        double[] to = laneTarget(l, b);
        Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, to[0], to[1]}, 2.2, RustKit.LANE, ls + 2);
        Dir side = l.door().cw(1);
        if ((l.extras() & AWNING) != 0) awning(plan, b, l.door(), G, ls + 3);
        if ((l.extras() & WOODPILE) != 0) {
            int wx = b.doorX() + side.dx * 3 - l.door().dx * 0, wz = b.doorZ() + side.dz * 3;
            Props.firewood(plan, wx + l.door().dx, G + 1, wz + l.door().dz, side, 3, ls + 4);
        }
        if ((l.extras() & MUSHLOG) != 0) {
            int mx = b.doorX() - side.dx * 3 + l.door().dx, mz = b.doorZ() - side.dz * 3 + l.door().dz;
            int my = g.top(mx, mz);
            String ax = side.dx != 0 ? "x" : "z";
            plan.set(mx, my + 1, mz, BlockSpec.of("DARK_OAK_LOG", "axis=" + ax));
            plan.set(mx - side.dx, my + 1, mz - side.dz, BlockSpec.of("DARK_OAK_LOG", "axis=" + ax));
            plan.set(mx, my + 2, mz, BlockSpec.of("RED_MUSHROOM"));
            plan.set(mx - side.dx, my + 2, mz - side.dz, BlockSpec.of("BROWN_MUSHROOM"));
            plan.setIfAbsent(mx + l.door().dx, my + 1, mz + l.door().dz, BlockSpec.of("SHELF_MUSHROOM", "age=1,facing=" + l.door().id()));
        }
        if ((l.extras() & GARDEN) != 0) garden(plan, g, l, ls + 5);
        if ((l.extras() & BALCONY) != 0) balcony(plan, l, b, G);
        switch (l.id()) {
            case "office" -> office(plan, g, l, b, G, ls);
            case "sawmill" -> plan.anchor(new BlockPlan.Anchor("sawyer", b.frontX() + 0.5, G + 1, b.frontZ() + 2.5, 90, 0));
            case "guard" -> plan.anchor(new BlockPlan.Anchor("trainer", -800.5, G + 1, -657.5, 90, 0));
            default -> {
            }
        }
        plan.anchor(new BlockPlan.Anchor("door." + l.id(), b.frontX() + 0.5, G + 1, b.frontZ() + 0.5, l.door().opposite().yaw(), 0));
    }

    private double[] laneTarget(Lot l, House.Built b) {
        if (l.id().equals("office")) return new double[]{b.frontX() + 0.5, b.frontZ() + 7.5};
        if (l.door() == Dir.NORTH || l.door() == Dir.SOUTH) {
            double z = b.frontZ() + l.door().dz * 3 + 0.5;
            return new double[]{streetX(z), z};
        }
        double z = b.frontZ() + 0.5;
        return new double[]{streetX(z) + (l.door() == Dir.EAST ? -1.5 : 1.5), z};
    }

    /** Copper sheet awning over the door: three top slabs on two chains, weathered greener at the drip edge. */
    private static void awning(BlockPlan plan, House.Built b, Dir door, int G, long salt) {
        Dir side = door.cw(1);
        for (int s = -1; s <= 1; s++) {
            int x = b.frontX() + side.dx * s, z = b.frontZ() + side.dz * s;
            plan.set(x, G + 4, z, Patina.CUT[s == 0 ? 1 : 2].slab(true));
            plan.set(x + door.dx, G + 4, z + door.dz, Patina.CUT[3].stairs(door.opposite(), true));
        }
        plan.set(b.frontX() + side.dx * 2 + door.dx, G + 4, b.frontZ() + side.dz * 2 + door.dz, BlockSpec.of("IRON_CHAIN", "axis=y"));
    }

    private void garden(BlockPlan plan, Ground g, Lot l, long salt) {
        Dir back = l.door().opposite();
        int bx = l.door() == Dir.EAST ? l.x0() - 4 : l.door() == Dir.WEST ? l.x0() + l.w() : l.x0();
        int bz = l.door() == Dir.SOUTH ? l.z0() - 4 : l.door() == Dir.NORTH ? l.z0() + l.d() : l.z0();
        boolean alongZ = l.door() == Dir.EAST || l.door() == Dir.WEST;
        int span = alongZ ? l.d() : l.w();
        String[] crops = {"PUMPKIN", "SWEET_BERRY_BUSH", "CARROTS", "BEETROOTS"};
        for (int i = 0; i < span; i++) {
            for (int dd = 0; dd < 4; dd++) {
                int x = alongZ ? bx + dd : bx + i, z = alongZ ? bz + i : bz + dd;
                Ground.Col c = g.col(x, z);
                if (c.onRoad() || c.wet()) continue;
                int y = c.top();
                if (plan.get(x, y + 1, z) != null) continue;
                boolean edge = dd == 3 || i == 0 || i == span - 1;
                if (edge) {
                    plan.set(x, y + 1, z, BlockSpec.of("DARK_OAK_FENCE"));
                    continue;
                }
                String crop = crops[(int) (Rand.u(salt, i / 2, dd) * crops.length)];
                switch (crop) {
                    case "PUMPKIN" -> {
                        plan.set(x, y, z, BlockSpec.of("ROOTED_DIRT"));
                        if (((i + dd) & 1) == 0) plan.set(x, y + 1, z, BlockSpec.of("PUMPKIN"));
                    }
                    case "SWEET_BERRY_BUSH" -> {
                        plan.set(x, y, z, BlockSpec.of("PODZOL"));
                        plan.set(x, y + 1, z, BlockSpec.of("SWEET_BERRY_BUSH", "age=3"));
                    }
                    default -> Props.crop(plan, x, y, z, crop);
                }
            }
        }
        bare.add(new int[]{Math.min(bx, bx + (alongZ ? 4 : span)), Math.min(bz, bz + (alongZ ? span : 4)),
                Math.max(bx, bx + (alongZ ? 4 : span)), Math.max(bz, bz + (alongZ ? span : 4))});
        if (back == null) return;
    }

    /** Upper-floor balcony over the door: plank floor on corbels, fence rail, hanging lantern. */
    private static void balcony(BlockPlan plan, Lot l, House.Built b, int G) {
        Dir door = l.door(), side = door.cw(1);
        int y = G + 5;
        for (int s = -2; s <= 2; s++) {
            for (int o = 1; o <= 2; o++) {
                int x = b.doorX() + side.dx * s + door.dx * (o + (l.jetty() ? 1 : 0)), z = b.doorZ() + side.dz * s + door.dz * (o + (l.jetty() ? 1 : 0));
                plan.set(x, y - 1, z, Mat.of("DARK_OAK_PLANKS").slab(true));
                plan.set(x, y, z, o == 2 || Math.abs(s) == 2 ? BlockSpec.of("DARK_OAK_FENCE") : BlockSpec.AIR);
            }
        }
        int x = b.doorX() + door.dx * (l.jetty() ? 1 : 0), z = b.doorZ() + door.dz * (l.jetty() ? 1 : 0);
        plan.set(x, y, z, BlockSpec.of("DARK_OAK_DOOR", "facing=" + door.opposite().id() + ",half=lower,hinge=left,open=false"));
        plan.set(x, y + 1, z, BlockSpec.of("DARK_OAK_DOOR", "facing=" + door.opposite().id() + ",half=upper,hinge=left,open=false"));
    }

    /** Dorka's office: gear crest on the west gable, a log yard and the overseer's anchor. */
    private void office(BlockPlan plan, Ground g, Lot l, House.Built b, int G, long salt) {
        // gear crest high on the west gable end, facing the square
        int gx = l.x0() - 1, gz = l.z0() + l.d() / 2;
        Gears.flat(plan, gx, b.plateY() + 3, gz, new int[]{0, 0, 1}, new int[]{0, 1, 0}, 2.2, 8, 4, RustKit.CREST, Patina.CHISELED[1], salt + 9);
        // iron-oak log yard either side of the walk to the square
        RustKit.logStack(plan, b.frontX() + 3, G + 1, b.frontZ() + 2, Dir.EAST, 5, 3, salt + 10);
        RustKit.logStack(plan, b.frontX() - 7, G + 1, b.frontZ() + 3, Dir.EAST, 4, 2, salt + 11);
        plan.anchor(new BlockPlan.Anchor("dorka", b.frontX() + 0.5, G + 1, b.frontZ() + 1.5, 180, 0));
    }

    // ------------------------------------------------------------------ smithy

    /**
     * The smithy and scrap merchant: a cinnabar-brick forge hall under a copper roof, an open lean-to workshop on the
     * street with anvils, grindstone and quench, the 3×3 smelting stack (cinnabar brick → brick → granite crown, iron
     * hoops, smoking) and the scrap heap with a jib crane behind.
     */
    private void smithy(BlockPlan plan, Ground g, long salt) {
        int G = RustKit.median(g, SX0, SZ0, WX1, SZ1);
        bare.add(new int[]{SX0 - 5, SZ0 - 10, WX1 + 3, SZ1 + 2});
        // platform and floor
        for (int x = SX0; x <= WX1 + 1; x++) {
            for (int z = SZ0; z <= SZ1; z++) {
                for (int y = g.top(x, z) + 1; y < G; y++) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
                double t = Rand.patch(salt, x, z, 2.5);
                plan.set(x, G, z, BlockSpec.of(x > SX1 ? (t > 0.2 ? "GRAVEL" : t > -0.3 ? "COBBLESTONE" : "TUFF")
                        : (t > 0.3 ? "POLISHED_TUFF" : t > -0.2 ? "COBBLESTONE" : "TUFF")));
                for (int y = G + 1; y <= G + 8; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        // hall walls
        for (int x = SX0; x <= SX1; x++) {
            for (int z = SZ0; z <= SZ1; z++) {
                boolean wall = x == SX0 || x == SX1 || z == SZ0 || z == SZ1;
                if (!wall) continue;
                boolean corner = (x == SX0 || x == SX1) && (z == SZ0 || z == SZ1);
                boolean post = corner || ((x == SX0 || x == SX1) && (z - SZ0) % 4 == 0) || ((z == SZ0 || z == SZ1) && (x - SX0) % 4 == 0);
                for (int y = G + 1; y <= G + 6; y++) {
                    BlockSpec b;
                    if (post) b = BlockSpec.of("DARK_OAK_LOG", "axis=y");
                    else if (y == G + 6) b = BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (x == SX0 || x == SX1 ? "z" : "x"));
                    else if (y <= G + 3) b = BlockSpec.of(Rand.patch(salt + 1, x, y, z, 2) > 0.45 ? "BRICKS" : "CINNABAR_BRICKS");
                    else if (y == G + 5 && (z - SZ0) % 4 == 2) b = BlockSpec.of("IRON_BARS");
                    else b = BlockSpec.of("MUD_BRICKS");
                    plan.set(x, y, z, b);
                }
            }
        }
        // two wide arches from the hall into the workshop
        for (int[] o : new int[][]{{-592, -590}, {-587, -585}}) {
            for (int z = o[0]; z <= o[1]; z++) {
                for (int y = G + 1; y <= G + 3; y++) plan.set(SX1, y, z, BlockSpec.AIR);
                plan.set(SX1, G + 4, z, z == o[0] ? Mat.of("CINNABAR_BRICKS").stairs(Dir.NORTH, true)
                        : z == o[1] ? Mat.of("CINNABAR_BRICKS").stairs(Dir.SOUTH, true) : BlockSpec.of("CHISELED_CINNABAR"));
            }
        }
        Roofs.gable(plan, SX0, SZ0, SX1, SZ1, G + 6, false, 1, Roofs.copper(Mat.of("MUD_BRICKS"), salt + 2), salt + 3);
        // hearth against the west wall, hood into the stack
        for (int z = -591; z <= -587; z++) {
            plan.set(SX0 + 1, G + 1, z, BlockSpec.of("CINNABAR_BRICKS"));
            plan.set(SX0 + 2, G + 1, z, z == -589 ? BlockSpec.of("MAGMA_BLOCK") : BlockSpec.of("POLISHED_CINNABAR"));
            plan.set(SX0 + 1, G + 2, z, BlockSpec.of(z == -589 ? "MAGMA_BLOCK" : "MAGMA_BLOCK"));
            plan.set(SX0 + 2, G + 2, z, BlockSpec.of("IRON_BARS"));
            plan.set(SX0 + 1, G + 3, z, BlockSpec.of("BRICKS"));
            plan.set(SX0 + 2, G + 3, z, Mat.of("BRICKS").stairs(Dir.WEST, true));
            plan.set(SX0 + 1, G + 4, z, Mat.of("BRICKS").stairs(Dir.EAST, false));
        }
        plan.set(SX0 + 3, G + 1, -593, BlockSpec.of("BLAST_FURNACE", "facing=east,lit=false"));
        plan.set(SX0 + 3, G + 1, -594, BlockSpec.of("SMITHING_TABLE"));
        plan.set(SX0 + 4, G + 1, -594, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(SX0 + 3, G + 1, -584, BlockSpec.of("CHEST", "facing=east,type=single"));
        plan.set(SX0 + 4, G + 1, -583, BlockSpec.of("DARK_OAK_SHELF", "facing=north"));
        plan.set(SX0 + 4, G + 2, -583, BlockSpec.of("DARK_OAK_SHELF", "facing=north"));
        // the hall lantern hangs on a chain from the roof boards (the chain runs up until it meets them)
        for (int y = G + 5; y <= G + 14; y++) {
            BlockSpec at = plan.get(SX0 + 5, y, -589);
            if (at != null && !at.isAir()) break;
            plan.set(SX0 + 5, y, -589, BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        plan.set(SX0 + 5, G + 4, -589, BlockSpec.of("LANTERN", "hanging=true"));
        // stack outside the west wall
        int cx = SX0 - 2, cz = -589, top = G + 19;
        for (int y = G - 1; y <= top; y++) {
            double t = (y - G) / 19.0 + 0.08 * Rand.patch(salt + 4, cx, y, cz, 1.6);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    String m = y < G + 2 ? "MOSSY_COBBLESTONE" : t < 0.48 ? (Rand.patch(salt + 5, cx + dx, y, cz + dz, 1.5) > 0.5 ? "BRICKS" : "CINNABAR_BRICKS")
                            : t < 0.8 ? "BRICKS" : "POLISHED_GRANITE";
                    if (dx == 0 && dz == 0 && y > G + 3) m = y == top ? "CINNABAR_BRICKS" : "AIR";
                    plan.set(cx + dx, y, cz + dz, BlockSpec.of(m));
                }
            }
            // iron hoops and a stepped granite collar
            if (y == G + 7 || y == G + 13) {
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                        if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                        plan.set(cx + dx, y, cz + dz, BlockSpec.of("IRON_BARS"));
                    }
                }
            }
            if (y == G + 16) {
                for (Dir d : Dir.values()) {
                    for (int s = -1; s <= 1; s++) {
                        Dir sd = d.cw(1);
                        plan.set(cx + d.dx * 2 + sd.dx * s, y, cz + d.dz * 2 + sd.dz * s, Mat.of("GRANITE").stairs(d.opposite(), true));
                    }
                }
            }
            if (y > G + 16) {
                for (Dir d : Dir.values()) for (int s = -1; s <= 1; s++) {
                    Dir sd = d.cw(1);
                    if (y <= top) plan.set(cx + d.dx * 2 + sd.dx * s, y, cz + d.dz * 2 + sd.dz * s, BlockSpec.of(y == top ? "POLISHED_GRANITE" : "GRANITE"));
                }
            }
        }
        // the crown: corner posts and a smoking fire well inside
        plan.set(cx, top, cz, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=true,facing=north"));
        plan.set(cx, top - 1, cz, BlockSpec.of("HAY_BLOCK", "axis=y"));
        for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) plan.set(cx + dx, top + 1, cz + dz, Mat.of("GRANITE").slab(false));
        for (Dir d : Dir.values()) for (int s = -1; s <= 1; s++) {
            Dir sd = d.cw(1);
            plan.set(cx + d.dx * 2 + sd.dx * s, top + 1, cz + d.dz * 2 + sd.dz * s, BlockSpec.of("GRANITE_WALL"));
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) plan.set(cx + dx, top, cz + dz, BlockSpec.of("POLISHED_GRANITE"));
        // lean-to workshop on the street side
        int[] posts = {SZ0, -591, -587, SZ1};
        for (int z : posts) {
            plan.set(WX1, G, z, BlockSpec.of("POLISHED_GRANITE"));
            for (int y = G + 1; y <= G + 4; y++) plan.set(WX1, y, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            plan.set(WX1 - 1, G + 4, z, Mat.of("DARK_OAK_PLANKS").stairs(Dir.EAST, true));
        }
        for (int z = SZ0 - 1; z <= SZ1 + 1; z++) {
            plan.set(WX1, G + 5, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
            for (int x = SX1 + 1; x <= WX1 + 1; x++) {
                int step = x - SX1;   // 1..7
                int y = G + 7 - (step + 1) / 3;
                Mat m = Patina.CUT[x >= WX1 ? 3 : x >= WX1 - 2 ? 2 : 1];
                plan.set(x, y, z, (step % 3 == 0) ? m.slab(true) : m.stairs(Dir.WEST, false));
                if (step % 3 == 1 && x > SX1 + 1) plan.set(x, y - 1, z, m.stairs(Dir.EAST, true));
            }
        }
        // workshop kit
        plan.set(-823, G + 1, -594, BlockSpec.of("ANVIL", "facing=north"));
        plan.set(-822, G + 1, -589, BlockSpec.of("CHIPPED_ANVIL", "facing=east"));
        plan.set(-824, G + 1, -586, BlockSpec.of("GRINDSTONE", "face=floor,facing=east"));
        plan.set(-822, G + 1, -584, BlockSpec.of("WATER_CAULDRON", "level=3"));
        plan.set(-821, G + 1, -584, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(-821, G + 1, -595, BlockSpec.of("BARREL", "facing=east,open=false"));
        plan.set(-821, G + 2, -595, BlockSpec.of("IRON_BARS"));
        for (int z : new int[]{-593, -588, -585}) {
            plan.set(-822, G + 4, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(-822, G + 3, z, z == -588 ? BlockSpec.of("LANTERN", "hanging=true") : BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        plan.anchor(new BlockPlan.Anchor("smith", -823.5, G + 1, -589.5, -90, 0));
        // scrap heap north of the hall: a mound of metal with chains and a broken gear, under a jib crane
        int hx = -829, hz = -600;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.hypot(dx / 4.5, dz / 3.4) + 0.25 * Rand.patch(salt + 6, dx, dz, 2);
                if (d > 1) continue;
                int h = (int) Math.round(2.6 * (1 - d) + 0.4);
                int gy = g.top(hx + dx, hz + dz);
                for (int k = 1; k <= h; k++) {
                    double r = Rand.u(salt + 7, hx + dx, gy + k, hz + dz);
                    String m = k == h && r < 0.35 ? "IRON_BARS" : r < 0.25 ? "WAXED_WEATHERED_COPPER" : r < 0.45 ? "RAW_IRON_BLOCK"
                            : r < 0.6 ? "WAXED_OXIDIZED_CUT_COPPER" : r < 0.75 ? "IRON_BLOCK" : r < 0.88 ? "RAW_COPPER_BLOCK" : "COBBLED_DEEPSLATE";
                    plan.set(hx + dx, gy + k, hz + dz, BlockSpec.of(m));
                }
                if (h > 0 && Rand.u(salt + 8, dx, dz) < 0.25) plan.setIfAbsent(hx + dx, gy + h + 1, hz + dz, BlockSpec.of("IRON_CHAIN", "axis=x"));
            }
        }
        Gears.flat(plan, hx - 1, g.top(hx - 1, hz - 3) + 3, hz - 3, new int[]{1, 0, 0}, new int[]{0, 1, 0}, 2.2, 8, 3,
                new Mat[]{Patina.CUT[3], Patina.CUT[2], Patina.CUT[2]}, Patina.CHISELED[2], salt + 9);
        int px = hx + 5, pz = hz - 3, py = g.top(px, pz);
        for (int y = py + 1; y <= py + 9; y++) plan.set(px, y, pz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        for (int i = 1; i <= 6; i++) plan.set(px - i, py + 9, pz + (i > 3 ? 1 : 0) * 0, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        plan.set(px - 1, py + 8, pz, Mat.of("DARK_OAK_PLANKS").stairs(Dir.EAST, true));
        for (int y = py + 4; y <= py + 8; y++) plan.set(px - 5, y, pz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(px - 5, py + 3, pz, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=true"));
    }

    // ------------------------------------------------------------------ water tower, flume, wheel

    /** Octagonal timber tank on log legs on the hill, iron hoops, conical copper roof. Water level = flume level. */
    private void waterTower(BlockPlan plan, Ground g, long salt) {
        int floor = WATER - 1;
        int gy = g.top(TX, TZ);
        // legs and cross beams
        for (int[] o : new int[][]{{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            int x = TX + o[0], z = TZ + o[1];
            int ly = g.top(x, z);
            plan.set(x, ly, z, BlockSpec.of("GRANITE"));
            plan.set(x, ly + 1, z, BlockSpec.of("POLISHED_GRANITE"));
            for (int y = ly + 2; y < floor; y++) plan.set(x, y, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        }
        for (int i = -3; i <= 3; i++) {
            plan.set(TX + i, floor - 1, TZ - 3, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
            plan.set(TX + i, floor - 1, TZ + 3, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
            plan.set(TX - 3, floor - 1, TZ + i, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
            plan.set(TX + 3, floor - 1, TZ + i, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
        }
        // tank: walls of upright logs on an octagon r 3.6, floor planks, water inside, hoops
        int wTop = WATER + 3;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double r = Math.max(Math.abs(dx), Math.abs(dz)) * 0.72 + Math.min(Math.abs(dx), Math.abs(dz)) * 0.42;
                if (r > 3.6) continue;
                int x = TX + dx, z = TZ + dz;
                boolean wall = r > 2.75;
                plan.set(x, floor, z, BlockSpec.of("DARK_OAK_PLANKS"));
                for (int y = floor + 1; y <= wTop; y++) {
                    if (wall) {
                        boolean hoop = y == floor + 1 || y == wTop - 1;
                        plan.set(x, y, z, hoop ? Patina.CUT[3].block() : BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
                    } else {
                        plan.set(x, y, z, y <= WATER + 2 ? BlockSpec.of("WATER", "level=0") : BlockSpec.AIR);
                    }
                }
                plan.set(x, wTop + 1, z, wall ? Patina.CUT[2].slab(false) : BlockSpec.AIR);
            }
        }
        // the flume's mouth: only the WATER row opens west
        for (int y = floor + 1; y <= wTop; y++) {
            if (y == WATER) plan.set(TX - 3, y, TZ, BlockSpec.of("WATER", "level=0"));
        }
        // conical roof: copper rings stepping in
        int ry = wTop + 2;
        for (int ring = 0; ring < 4; ring++) {
            double rr = 4.3 - ring * 1.15;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r > rr || r <= rr - 1.25) continue;
                    Dir out = Dir.of(dx, dz);
                    plan.set(TX + dx, ry + ring, TZ + dz, Patina.CUT[Math.max(1, 3 - ring)].stairs(out.opposite(), false));
                }
            }
        }
        plan.set(TX, ry + 4, TZ, Patina.CUT[1].block());
        plan.set(TX, ry + 5, TZ, BlockSpec.of("WAXED_EXPOSED_LIGHTNING_ROD", "facing=up"));
        // ladder up a leg
        for (int y = gy + 1; y <= floor + 3; y++) plan.set(TX + 4, y, TZ + 3, BlockSpec.of("LADDER", "facing=east"));
        bare.add(new int[]{TX - 6, TZ - 6, TX + 6, TZ + 6});
    }

    /** The flume: west from the tower along the north edge of town, over the street, then south to the wheel. */
    private void flume(BlockPlan plan, Ground g, long salt) {
        int[] way = {TX - 4, FLUME_Z, FLUME_X, FLUME_Z, FLUME_X, FLUME_END};
        Timber.flume(plan, g, way, WATER, "DARK_OAK_PLANKS", "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", 7, "COBBLESTONE");
        // open the spout end: water spills south off the last cell and falls beside the wheel
        plan.set(FLUME_X, WATER, FLUME_END + 1, BlockSpec.AIR);
        plan.set(FLUME_X, WATER - 1, FLUME_END + 1, BlockSpec.AIR);
        plan.set(FLUME_X, WATER + 1, FLUME_END + 1, BlockSpec.AIR);
        // the crossing over the street is the north gate: a gear crest and lanterns hang from the flume
        int sx = (int) Math.floor(streetX(FLUME_Z));
        Gears.flat(plan, sx, WATER - 4, FLUME_Z + 1, new int[]{1, 0, 0}, new int[]{0, 1, 0}, 2.2, 8, 4, RustKit.CREST, Patina.CHISELED[1], salt);
        plan.set(sx, WATER - 2, FLUME_Z + 1, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(sx, WATER - 1, FLUME_Z + 1, BlockSpec.of("DARK_OAK_FENCE"));
        for (int s : new int[]{-3, 3}) {
            plan.set(sx + s, WATER - 2, FLUME_Z + 1, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(sx + s, WATER - 3, FLUME_Z + 1, BlockSpec.of("WAXED_EXPOSED_COPPER_LANTERN", "hanging=true"));
        }
        // keep the street under the flume clear
        for (int s = -3; s <= 3; s++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int y = g.top(sx + s, FLUME_Z + dz) + 1; y < WATER - 5; y++) plan.remove(sx + s, y, FLUME_Z + dz);
            }
        }
    }

    /**
     * Overshot waterwheel on the sawmill's north wall: two dark-oak rims with pale stripped-spruce spokes and a copper
     * hub, spruce paddles standing out round the rim (the toothed silhouette that reads as a mill wheel from the lane),
     * the lowest paddles dipping into a stone-lined race that runs under the wheel into the pond. The flume spout falls
     * just in front of the wheel's rising side; the flume's last trestle bent is taken out so nothing stands between
     * the wheel and the forest-side view. The axle rests on a stone pier and runs into the mill.
     */
    private void wheel(BlockPlan plan, Ground g, long salt) {
        int G = RustKit.median(g, -868, -652, -852, -641);
        int cy = G + 4;
        int zA = WHEEL_Z - 1, zB = WHEEL_Z + 1;          // rim planes -656, -654; paddles span zA..zB
        double cx = WHEEL_X + 0.5, cyc = cy + 0.5;
        // the mill clearing: no vanilla tree may hide the wheel from the lane or the forest edge
        plan.sweep(BlockPlan.SweepOp.circle(WHEEL_X + 0.5, WHEEL_Z - 6.5, 14, G - 2, G + 24, 8));
        // the flume's last bent stood right in front of the wheel: the trough cantilevers from the bent before it
        for (int x = FLUME_X - 3; x <= FLUME_X + 3; x++) {
            for (int z = FLUME_END - 1; z <= FLUME_END + 1; z++) {
                for (int y = g.top(x, z) + 1; y <= WATER - 3; y++) plan.remove(x, y, z);
            }
        }
        // race and pond: stone kerb, water G-3..G-1, gravel bed; open under the wheel up to the mill wall
        int rx0 = WHEEL_X - 8, rx1 = WHEEL_X + 7, rz0 = -663, rz1 = -653;
        for (int x = rx0; x <= rx1; x++) {
            for (int z = rz0; z <= rz1; z++) {
                boolean edge = x == rx0 || x == rx1 || z == rz0;
                int top = g.top(x, z);
                for (int y = G - 4; y <= Math.max(top, G + 1); y++) {
                    if (edge) {
                        if (y < G) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
                        else if (y == G) plan.set(x, y, z, BlockSpec.of(Rand.patch(salt + 1, x, z, 2.0) > 0.1 ? "MOSSY_COBBLESTONE" : "STONE_BRICKS"));
                        else plan.set(x, y, z, BlockSpec.AIR);
                    } else if (y == G - 4) {
                        plan.set(x, y, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.3 ? "MUD" : "GRAVEL"));
                    } else {
                        plan.set(x, y, z, y < G ? BlockSpec.of("WATER", "level=0") : BlockSpec.AIR);
                    }
                }
            }
        }
        // a few lily pads and moss where the pond is still, away from the fall
        for (int[] lp : new int[][]{{rx0 + 2, rz0 + 2}, {rx0 + 3, rz0 + 4}, {rx0 + 1, rz0 + 6}}) plan.set(lp[0], G, lp[1], BlockSpec.of("LILY_PAD"));
        // wheel
        for (int x = WHEEL_X - 7; x <= WHEEL_X + 7; x++) {
            for (int y = cy - 7; y <= cy + 7; y++) {
                double dx = x + 0.5 - cx, dy = y + 0.5 - cyc, r = Math.hypot(dx, dy);
                double a = Math.atan2(dy, dx);
                double pp = (a / (Math.PI * 2 / 16) + 1000.25) % 1.0;            // 16 paddles
                double sp = (a / (Math.PI * 2 / 8) + 1000.0) % 1.0;              // 8 spokes
                double spokeHalf = 0.62 / Math.max(r, 0.8) / (Math.PI * 2 / 8);
                if (r >= 4.3 && r < 5.3) {
                    for (int z : new int[]{zA, zB}) plan.set(x, y, z, BlockSpec.of("DARK_OAK_PLANKS"));
                } else if (r >= 5.3 && r < 6.6 && Math.abs(pp - 0.5) < 0.17) {
                    for (int z = zA; z <= zB; z++) plan.set(x, y, z, BlockSpec.of(r >= 6.1 ? "SPRUCE_PLANKS" : "STRIPPED_SPRUCE_WOOD"));
                } else if (r >= 1.6 && r < 4.3 && Math.min(sp, 1 - sp) < spokeHalf) {
                    for (int z : new int[]{zA, zB}) plan.set(x, y, z, BlockSpec.of("STRIPPED_SPRUCE_WOOD"));
                } else if (r < 1.6) {
                    for (int z : new int[]{zA, zB}) plan.set(x, y, z, r < 0.8 ? BlockSpec.of("IRON_BLOCK") : Patina.CUT[1].block());
                }
            }
        }
        // axle: through both hubs into the mill, resting on a stone pier in the race
        for (int z = zA - 1; z <= -652; z++) {
            if (z == zA || z == zB) continue;
            plan.set(WHEEL_X, cy, z, BlockSpec.of("DARK_OAK_LOG", "axis=z"));
        }
        for (int y = G - 3; y < cy; y++) plan.set(WHEEL_X, y, zA - 1, BlockSpec.of(y < G ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS"));
        plan.set(WHEEL_X, cy - 1, zA - 1, Mat.of("STONE_BRICKS").stairs(Dir.SOUTH, true));
        // the spout: water falls from the trough's open end into the pond just north of the rim
        for (int y = WATER - 1; y >= G; y--) plan.set(FLUME_X, y, FLUME_END + 1, BlockSpec.of("WATER", "level=8"));
        bare.add(new int[]{rx0 - 1, rz0 - 1, rx1 + 1, rz1 + 1});
    }

    /** Logs waiting for the saw between the sawmill and the street, a jib crane and a saw horse. */
    private void logYard(BlockPlan plan, Ground g, long salt) {
        int y = g.top(-845, -647);
        RustKit.logStack(plan, -849, g.top(-849, -646) + 1, -646, Dir.EAST, 7, 3, salt);
        RustKit.logStack(plan, -847, g.top(-847, -641) + 1, -641, Dir.EAST, 6, 2, salt + 1);
        RustKit.logStack(plan, -846, g.top(-846, -637) + 1, -637, Dir.EAST, 5, 3, salt + 2);
        int px = -840, pz = -644, py = g.top(px, pz);
        for (int k = 1; k <= 8; k++) plan.set(px, py + k, pz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        for (int i = 1; i <= 5; i++) plan.set(px - i, py + 8, pz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        plan.set(px - 1, py + 7, pz, Mat.of("DARK_OAK_PLANKS").stairs(Dir.EAST, true));
        for (int k = 4; k <= 7; k++) plan.set(px - 4, py + k, pz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(px - 4, py + 3, pz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        plan.set(px - 5, py + 3, pz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        // saw horse with a half-cut log
        plan.set(-842, y + 1, -651, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(-838, y + 1, -651, BlockSpec.of("DARK_OAK_FENCE"));
        for (int x = -843; x <= -837; x++) plan.set(x, y + 2, -651, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        plan.set(-840, y + 3, -651, BlockSpec.of("STONECUTTER", "facing=south"));
        bare.add(new int[]{-851, -653, -836, -634});
    }

    // ------------------------------------------------------------------ guard post

    /** The knights' lookout tower north of the guard post: stone base, timber shaft, gallery, copper hip roof, banner. */
    private void watchtower(BlockPlan plan, Ground g, long salt) {
        int x0 = -807, z0 = -675, s = 5;
        int G = RustKit.median(g, x0, z0, x0 + s - 1, z0 + s - 1);
        for (int x = x0; x < x0 + s; x++) {
            for (int z = z0; z < z0 + s; z++) {
                boolean wall = x == x0 || x == x0 + s - 1 || z == z0 || z == z0 + s - 1;
                boolean corner = (x == x0 || x == x0 + s - 1) && (z == z0 || z == z0 + s - 1);
                for (int y = g.top(x, z) + 1; y < G; y++) plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
                plan.set(x, G, z, BlockSpec.of(wall ? "GRANITE" : "SPRUCE_PLANKS"));
                for (int y = G + 1; y <= G + 12; y++) {
                    BlockSpec b;
                    if (!wall) b = BlockSpec.AIR;
                    else if (y <= G + 4) b = BlockSpec.of(corner ? "POLISHED_GRANITE" : Rand.patch(salt, x, y, z, 2) > 0.3 ? "MOSSY_COBBLESTONE" : "TUFF_BRICKS");
                    else if (corner) b = BlockSpec.of("DARK_OAK_LOG", "axis=y");
                    else if (y % 4 == 0) b = BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (x == x0 || x == x0 + s - 1 ? "z" : "x"));
                    else if (y == G + 11) b = BlockSpec.AIR;
                    else b = BlockSpec.of("DARK_OAK_PLANKS");
                    plan.set(x, y, z, b);
                }
            }
        }
        // door (south), arrow slits, ladder
        int dx = x0 + 2;
        plan.set(dx, G + 1, z0 + s - 1, BlockSpec.of("DARK_OAK_DOOR", "facing=north,half=lower,hinge=left,open=false"));
        plan.set(dx, G + 2, z0 + s - 1, BlockSpec.of("DARK_OAK_DOOR", "facing=north,half=upper,hinge=left,open=false"));
        for (int y : new int[]{G + 7, G + 8}) {
            plan.set(x0, y, z0 + 2, BlockSpec.of("IRON_BARS"));
            plan.set(x0 + s - 1, y, z0 + 2, BlockSpec.of("IRON_BARS"));
            plan.set(x0 + 2, y, z0, BlockSpec.of("IRON_BARS"));
        }
        for (int y = G + 1; y <= G + 12; y++) plan.set(x0 + 2, y, z0 + 1, BlockSpec.of("LADDER", "facing=south"));
        // gallery floor overhanging one block, rail, corner posts, lanterns
        int fy = G + 13;
        for (int x = x0 - 1; x <= x0 + s; x++) {
            for (int z = z0 - 1; z <= z0 + s; z++) {
                boolean edge = x == x0 - 1 || x == x0 + s || z == z0 - 1 || z == z0 + s;
                plan.set(x, fy, z, edge ? Mat.of("DARK_OAK_PLANKS").slab(false).with("type", "top") : BlockSpec.of("SPRUCE_PLANKS"));
                if (edge) plan.set(x, fy + 1, z, BlockSpec.of("DARK_OAK_FENCE"));
                boolean corner = (x == x0 - 1 || x == x0 + s) && (z == z0 - 1 || z == z0 + s);
                if (corner) for (int y = fy + 1; y <= fy + 3; y++) plan.set(x, y, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            }
        }
        for (int x = x0 - 1; x <= x0 + s; x++) {
            for (int z = z0 - 1; z <= z0 + s; z++) {
                boolean edge = x == x0 - 1 || x == x0 + s || z == z0 - 1 || z == z0 + s;
                if (edge) plan.set(x, fy - 1, z, Mat.of("DARK_OAK_PLANKS").stairs(Dir.of(x - (x0 + 2), z - (z0 + 2)).opposite(), true));
            }
        }
        plan.set(x0 + 2, fy, z0 + 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=south,half=top,open=false"));
        plan.set(x0 - 1, fy + 2, z0 + 2, BlockSpec.of("LANTERN", "hanging=false").with("hanging", "true"));
        // hip roof: copper rings from the gallery posts to a point
        int ry = fy + 4;
        for (int ring = 0; ring <= 3; ring++) {
            int lo = x0 - 2 + ring, hi = x0 + s + 1 - ring, zlo = z0 - 2 + ring, zhi = z0 + s + 1 - ring;
            for (int x = lo; x <= hi; x++) {
                for (int z = zlo; z <= zhi; z++) {
                    if (x != lo && x != hi && z != zlo && z != zhi) continue;
                    Dir out = Dir.of(x - (x0 + 2), z - (z0 + 2));
                    boolean corner = (x == lo || x == hi) && (z == zlo || z == zhi);
                    String shape = corner ? "outer_left" : "straight";
                    Mat m = Patina.CUT[ring == 0 ? 3 : ring == 1 ? 2 : 1];
                    if (corner) {
                        Dir f = (x == lo ? Dir.WEST : Dir.EAST);
                        Dir fz = (z == zlo ? Dir.NORTH : Dir.SOUTH);
                        // outer corner stairs: facing toward the inside along one axis
                        plan.set(x, ry + ring, z, m.stairs(fz.opposite(), false, f == Dir.WEST ^ fz == Dir.NORTH ? "outer_left" : "outer_right"));
                    } else {
                        plan.set(x, ry + ring, z, m.stairs(out.opposite(), false, shape));
                    }
                }
            }
        }
        plan.set(x0 + 2, ry + 4, z0 + 2, Patina.CUT[1].block());
        plan.set(x0 + 2, ry + 5, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x0 + 2, ry + 6, z0 + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x0 + 2, ry + 7, z0 + 2, BlockSpec.of("BLUE_BANNER", "rotation=4"));
        plan.set(x0 + 2, ry + 3, z0 + 2, BlockSpec.of("LANTERN", "hanging=true"));
        plan.anchor(new BlockPlan.Anchor("lookout", x0 + 2.5, fy + 1, z0 - 0.5, 180, 10));
        bare.add(new int[]{x0 - 3, z0 - 3, x0 + s + 2, z0 + s + 2});
    }

    /** Training yard: a fenced ring with straw dummies and target butts. */
    private void trainingYard(BlockPlan plan, Ground g, long salt) {
        int x0 = -803, z0 = -664, x1 = -790, z1 = -650;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int y = g.top(x, z);
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                double t = Rand.patch(salt, x, z, 2.5);
                plan.set(x, y, z, BlockSpec.of(t > 0.3 ? "COARSE_DIRT" : t > -0.3 ? "PACKED_MUD" : "GRAVEL"));
                if (edge && !(x == x0 && z >= -659 && z <= -656)) {
                    boolean post = ((x - x0) % 4 == 0 && (z == z0 || z == z1)) || ((z - z0) % 4 == 0 && (x == x0 || x == x1));
                    plan.set(x, y + 1, z, post ? BlockSpec.of("DARK_OAK_LOG", "axis=y") : BlockSpec.of("DARK_OAK_FENCE"));
                    if (post && Rand.u(salt + 1, x, z) < 0.3) plan.set(x, y + 2, z, BlockSpec.of("LANTERN", "hanging=false"));
                } else {
                    plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
                }
            }
        }
        int y = g.top(-796, -657);
        int[][] dummies = {{-797, -660}, {-794, -656}, {-797, -653}};
        for (int i = 0; i < dummies.length; i++) {
            Props.scarecrow(plan, dummies[i][0], g.top(dummies[i][0], dummies[i][1]) + 1, dummies[i][1], Dir.WEST, Dir.NORTH, salt + 10 + i);
        }
        for (int z : new int[]{-662, -652}) {
            plan.set(-791, y + 1, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
            plan.set(-791, y + 2, z, BlockSpec.of("TARGET"));
        }
        plan.set(-792, y + 1, -657, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(-792, y + 1, -658, BlockSpec.of("DARK_OAK_FENCE"));
        bare.add(new int[]{x0 - 1, z0 - 1, x1 + 1, z1 + 1});
    }

    // ------------------------------------------------------------------ street, trees

    private void streetLamps(BlockPlan plan, Ground g) {
        int i = 0;
        for (int z = -556; z >= -684; z -= 14) {
            boolean east = (i++ & 1) == 0;
            double sx = streetX(z) + (east ? 4 : -4);
            int x = (int) Math.floor(sx);
            if (Math.hypot(x - way[0], z - way[1]) < 11) continue;
            if (plan.get(x, g.top(x, z) + 1, z) != null && !plan.get(x, g.top(x, z) + 1, z).isAir()) continue;
            RustKit.lamp(plan, x, g.top(x, z), z, east ? Dir.WEST : Dir.EAST, i % 3 == 0);
        }
    }

    /**
     * Autumn poplars filling the town's decoration-free chunks (vanilla trees never grow there, which left a bald
     * square of ground round the town): sparse yard trees near the street, thickening outward into the forest edge so the
     * town sits in a clearing instead of on a plate. A jittered 7-block grid; nothing within 3 of the street, a lane, a
     * yard, the square, the mill view, the flume or another plan cell.
     */
    private void groveTrees(BlockPlan plan, Ground g, SiteContext ctx, long salt) {
        double cx = ctx.site.x(), cz = ctx.site.z();
        int step = 7;
        for (int gx = (int) cx - 98; gx <= cx + 98; gx += step) {
            for (int gz = (int) cz - 98; gz <= cz + 98; gz += step) {
                int x = gx + (int) Math.floor(Rand.u(salt, gx, gz) * (step - 2)) - 2;
                int z = gz + (int) Math.floor(Rand.u(salt + 1, gx, gz) * (step - 2)) - 2;
                if (!Cover.decorFree(ctx.layout, Math.floorDiv(x, 16), Math.floorDiv(z, 16))) continue;
                double r = Math.hypot(x + 0.5 - cx, z + 0.5 - cz);
                double keep = r < 40 ? 0.08 : r < 58 ? 0.22 : r < 70 ? 0.7 : 0.9;
                if (Rand.u(salt + 2, gx, gz) > keep) continue;
                if (Math.abs(x + 0.5 - streetX(z)) < 7) continue;
                if (Math.hypot(x - way[0], z - way[1]) < 20) continue;
                if (Math.hypot(x - WHEEL_X, z - (WHEEL_Z - 6)) < 16) continue;
                if (z > FLUME_Z - 6 && z < FLUME_Z + 6 && x > FLUME_X - 6 && x < TX + 9) continue;
                if (x > FLUME_X - 6 && x < FLUME_X + 6 && z > FLUME_Z && z < FLUME_END + 4) continue;
                if (blocked(plan, g, x, z)) continue;
                int y = g.top(x, z);
                int h = 6 + (int) (Rand.u(salt + 3, gx, gz) * 4) + (r > 60 ? 1 : 0);
                RustKit.autumnTree(plan, x, y, z, h, salt + gx * 31L + gz);
                bare.add(new int[]{x - 1, z - 1, x + 1, z + 1});
            }
        }
    }

    /** True where a tree may not stand: water, rock, road, a yard box, or any plan cell within 3 blocks of the trunk. */
    private boolean blocked(BlockPlan plan, Ground g, int x, int z) {
        Ground.Col c = g.col(x, z);
        if (c.wet() || c.rock() > 0.4 || c.roadClass() > 0 && c.roadD() < c.roadHalf() + 4) return true;
        for (int[] k : bare) if (x >= k[0] - 3 && x <= k[2] + 3 && z >= k[1] - 3 && z <= k[3] + 3) return true;
        int y = c.top();
        if (Math.abs(g.top(x + 2, z) - y) > 2 || Math.abs(g.top(x, z + 2) - y) > 2) return true;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int ty = g.top(x + dx, z + dz);
                for (int dy = 0; dy <= 6; dy++) {
                    BlockSpec b = plan.get(x + dx, ty + dy, z + dz);
                    if (b != null && !(dy == 0 && dx * dx + dz * dz > 4)) return true;
                }
            }
        }
        return false;
    }

    private void trees(BlockPlan plan, Ground g, long salt) {
        int[][] spots = {{-772, -560, 13}, {-846, -570, 15}, {-860, -622, 12}, {-768, -636, 14}, {-812, -700, 16}, {-874, -590, 13},
                {-790, -628, 10}, {-765, -598, 12}, {-838, -560, 11}, {-881, -674, 14}};
        for (int i = 0; i < spots.length; i++) {
            int x = spots[i][0], z = spots[i][1];
            if (blocked(plan, g, x, z)) continue;
            int y = g.top(x, z);
            IronTrees.Spec sp = IronTrees.Spec.forest(spots[i][2], salt + i * 31L);
            IronTrees.grow(plan, x, y, z, sp);
            bare.add(new int[]{x - 2, z - 2, x + 2, z + 2});
        }
    }
    // ------------------------------------------------------------------ sunken lane

    /** Rows of the south road's cutting before the gate (the generator's road cut, up to 10 blocks deep). */
    static final int LANE_Z0 = -536, LANE_Z1 = -478;

    /** Road edges per lane row: {x0, x1, surface}, or null where the row has no road. */
    private int[] laneRow(Ground g, int z) {
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE;
        for (int x = -830; x <= -740; x++) {
            if (g.col(x, z).onRoad()) {
                x0 = Math.min(x0, x);
                x1 = Math.max(x1, x);
            }
        }
        if (x0 > x1) return null;
        return new int[]{x0, x1, g.top((x0 + x1) / 2, z)};
    }

    /** Keeps trees and cover off the lane banks (they are re-terraced by {@link #sunkenLane}). */
    private void laneBox(Ground g) {
        for (int z = LANE_Z0; z <= LANE_Z1; z += 6) {
            int[] r = laneRow(g, z);
            if (r != null) bare.add(new int[]{r[0] - 14, z - 3, r[1] + 14, z + 3});
        }
    }

    /**
     * The south road's last stretch runs in the generator's cutting, raw dirt banks up to ten blocks high that left the
     * way into town dark and blank. Each bank is re-terraced into an old sunken lane: a grassy verge, then dry-stone
     * retaining walls three blocks high stepping back from the road (mossy cobble, cobble and tuff with stone-brick
     * courses), each wall topped by a planted ledge — fern, grass, leaf litter, the odd red bush — until the step meets the
     * natural crest. Vines trail over some walls, a lamp stands on the verge every fourteen blocks on alternating sides,
     * and autumn poplars crown the crest where the old trees were cleared. Light gets in, the banks read as built, and
     * the road still climbs the same gentle grade.
     */
    private void sunkenLane(BlockPlan plan, Ground g, long salt) {
        String[] dry = {"MOSSY_COBBLESTONE", "COBBLESTONE", "MOSSY_COBBLESTONE", "TUFF", "COBBLESTONE", "MOSSY_STONE_BRICKS"};
        int lampI = 0;
        for (int z = LANE_Z0; z <= LANE_Z1; z++) {
            int[] r = laneRow(g, z);
            if (r == null) continue;
            int rTop = r[2];
            for (int side = -1; side <= 1; side += 2) {
                int edge = side < 0 ? r[0] : r[1];
                int crest = rTop;
                for (int d = 3; d <= 13; d++) crest = Math.max(crest, g.top(edge + side * d, z));
                int rise = crest - rTop;
                if (rise <= 2) continue;
                // the old forest trees stood on the banks: clear them before the banks are cut back
                plan.sweep(BlockPlan.SweepOp.rect(edge + side, z, edge + side * 13, z, rTop - 1, crest + 30, 4));
                int prev = 0;
                for (int d = 1; d <= 13; d++) {
                    int lim = d <= 2 ? 0 : d <= 5 ? 3 : d <= 8 ? 6 : d <= 11 ? 9 : 12;
                    int lvl = Math.min(lim, rise);
                    int x = edge + side * d;
                    int top = g.top(x, z);
                    if (lvl >= rise && top >= crest - 1 && d > 3) break;          // the natural crest: leave it
                    int tgt = rTop + lvl;
                    boolean wall = lvl > prev;
                    // cut the bank back (one block over the old top too, for grass and leaves on it) or fill a dip
                    for (int y = tgt + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    for (int y = top + 1; y < tgt; y++) plan.set(x, y, z, BlockSpec.of("DIRT"));
                    if (wall) {
                        // dry-stone face from the lower ledge up; a coping course of mossy cobble
                        for (int y = rTop + prev + 1; y <= tgt; y++) {
                            boolean course = Math.floorMod(y - rTop, 3) == 0 && Rand.u(salt + 3, x, z) < 0.6;
                            String m = course ? (Rand.u(salt + 4, x, y, z) < 0.5 ? "STONE_BRICKS" : "MOSSY_STONE_BRICKS")
                                    : dry[(int) ((Rand.patch(salt + 5, x, y, z, 1.6) + 1) * 0.5 * dry.length) % dry.length];
                            if (y == tgt) m = Rand.patch(salt + 6, x, z, 2.0) > -0.2 ? "MOSSY_COBBLESTONE" : "COBBLESTONE";
                            plan.set(x, y, z, BlockSpec.of(m));
                        }
                        // vines trailing over the wall face toward the road
                        if (tgt - rTop - prev >= 2 && Rand.patch(salt + 7, x, z * 0.7, 2.5) > 0.35) {
                            int vx = x - side;
                            String face = side > 0 ? "east=true" : "west=true";
                            int len = 1 + (int) (Rand.u(salt + 8, x, z) * (tgt - rTop - prev - 1));
                            for (int k = 0; k < len; k++) {
                                int vy = tgt - k;
                                if (vy <= rTop + prev) break;
                                BlockSpec at = plan.get(vx, vy, z);
                                if (at != null && !at.isAir()) break;
                                if (g.top(vx, z) >= vy && (at == null)) break;
                                plan.set(vx, vy, z, BlockSpec.of("VINE", face));
                            }
                        }
                        double moss = Rand.u(salt + 9, x, z);
                        if (moss < 0.25) plan.set(x, tgt + 1, z, BlockSpec.of("MOSS_CARPET"));
                    } else {
                        // verge and ledges: turf and planting
                        double p = Rand.patch(salt + 10, x, z, 3.0);
                        String turf = d <= 2 ? (p > 0.25 ? "COARSE_DIRT" : p > -0.3 ? "GRASS_BLOCK" : "ROOTED_DIRT")
                                : (p > 0.45 ? "PODZOL" : p > -0.45 ? "GRASS_BLOCK" : "COARSE_DIRT");
                        plan.set(x, tgt, z, BlockSpec.of(turf));
                        double u = Rand.u(salt + 11, x, z);
                        BlockSpec plant = null;
                        if (d >= 2) {
                            if (u < 0.22) plant = BlockSpec.of("FERN");
                            else if (u < 0.40) plant = BlockSpec.of("SHORT_GRASS");
                            else if (u < 0.52) plant = BlockSpec.of("LEAF_LITTER", "facing=" + (u < 0.46 ? "north" : "east") + ",segment_amount=" + (1 + (int) (u * 37) % 4));
                            else if (u < 0.56 && d >= 4) plant = BlockSpec.of(u < 0.54 ? "RED_POPLAR_LEAVES" : "ORANGE_POPLAR_LEAVES", "persistent=true");
                            else if (u < 0.59) plant = BlockSpec.of("BUSH");
                        }
                        if (plant != null && !turf.equals("COARSE_DIRT")) plan.set(x, tgt + 1, z, plant);
                    }
                    prev = lvl;
                }
                // crest poplars where the forest trees were cleared, one every nine rows on alternating sides
                if (Math.floorMod(z + (side > 0 ? 4 : 0), 9) == 0 && rise >= 5) {
                    int tx = edge + side * (rise >= 9 ? 12 : rise >= 6 ? 10 : 7);
                    int ty = g.top(tx, z);
                    BlockSpec here = plan.get(tx, ty, z);
                    if (here == null || !here.isAir()) RustKit.autumnTree(plan, tx, Math.min(ty, rTop + rise), z, 7 + (int) (Rand.u(salt + 12, z) * 3), salt + z * 7L + side);
                }
            }
            // a lamp on the verge every fourteen rows, alternating sides, arm over the road
            if (Math.floorMod(z, 14) == 0) {
                boolean east = (lampI++ & 1) == 0;
                int x = east ? r[1] + 2 : r[0] - 2;
                BlockSpec v = plan.get(x, rTop, z);
                int ly = v != null && !v.isAir() && plan.get(x, rTop + 1, z) != null ? rTop : g.top(x, z);
                RustKit.lamp(plan, x, ly, z, east ? Dir.WEST : Dir.EAST, lampI % 3 == 0);
            }
        }
    }

}
