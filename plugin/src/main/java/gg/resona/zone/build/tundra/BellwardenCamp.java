package gg.resona.zone.build.tundra;

import gg.resona.zone.build.kit.Trees;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Keeps;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * 종지기 야영지 (Bellwarden Camp), the knights' winter camp at the east end of the tundra crossing (docs/WORLD.md §3.5).
 *
 * <p>The camp fills a snow shelf under the rock wall that keeps the north-east wind off it. The crossing road runs
 * through it from the dunes gate (east) to the west gate: a log palisade with sharpened tops follows the edge of the
 * shelf, two watchtowers over it. Inside the east gate the road widens into the square round the
 * {@code tundra_bellward_camp} waystone, with banner poles and the camp notice board. North of the square stands the
 * command post — a white calcite keep with a dark spruce gallery and spire, a round stair turret with a cone cap and
 * the knights' hall beside it — the landmark seen from the dunes road. East of it the training yard (pells, shield
 * rack, sparring ring) and the signal belfry with its frozen bell; along the road the long supply barracks with its
 * woodpile and smoking chimney; west the bunkhouse and eight canvas tents round fire pits, sleds drawn up beside them.
 * Snow lies on every top; icicles hang from the eaves; lanterns keep the road and square lit at night.
 *
 * <p>Pure function of the terrain model; coordinates are absolute and fitted to the generated shelf (Y 105) and the
 * tundra_crossing road of layout v1.
 */
public final class BellwardenCamp implements SitePlanner {

    public static final String SITE = "bellwarden_camp";
    static final String W = TundraKit.WOOD;

    // gates on the road (centre of the opening)
    static final int EGX = 652, EGZ = -1926, WGX = 562, WGZ = -1949;
    // keep box and turret
    static final int KX0 = 609, KZ0 = -2010, KX1 = 619, KZ1 = -2000;

    /** The palisade loop (clockwise from north), fitted to the edge of the shelf. */
    static final double[] WALL = {
            614, -2026, 637, -2021, 656, -2009, 667, -1990, 671, -1966, 667, -1945, 659, -1934, 652, -1926, 646, -1917,
            628, -1910, 604, -1910, 584, -1916, 570, -1929, 562, -1949, 558, -1966, 562, -1989, 575, -2008, 593, -2021};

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

    private int[] way;
    private final List<int[]> bare = new ArrayList<>();   // x0, z0, x1, z1 boxes the snow dusting keeps clear

    /** Road centre z at x through camp (layout v1 tundra_crossing, measured). */
    static double roadZ(double x) {
        if (x < 612) return -1950 + (x - 558) * (12.0 / 54);
        if (x < 648) return -1938 + (x - 612) * (11.0 / 36);
        return -1927 + (x - 648) * (0.33);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        bare.clear();
        way = ctx.waystone("tundra_bellward_camp");
        if (way == null) way = new int[]{600, -1935};

        street(plan, g, salt + 10);
        square(plan, g, salt + 20);
        keep(plan, g, salt + 30);
        barracks(plan, g, salt + 40);
        bunkhouse(plan, g, salt + 50);
        yard(plan, g, salt + 60);
        int[] bell = Camp.belfry(plan, g, 657, -1972, TundraKit.median(g, 657, -1972, 660, -1969), 4, 8, Dir.WEST, W, false, salt + 70);
        plan.anchor(new BlockPlan.Anchor("bell", 654.5, g.top(654, -1970) + 1, -1969.5, -90, -30));
        bare.add(new int[]{654, -1975, 663, -1966});
        tents(plan, g, salt + 80);
        quarter(plan, g, salt + 85);
        defences(plan, g, salt + 90);
        lamps(plan, g, salt + 100);
        infill(plan, g, salt + 200);
        drifts(plan, g, salt + 110);

        // snow on every exposed top except the trodden ways
        Frost.dust(plan, g, salt + 120, 0.82, (x, z) -> {
            for (int[] k : bare) if (x >= k[0] && x <= k[2] && z >= k[1] && z <= k[3]) return true;
            return g.col(x, z).onRoad();
        });

        plan.anchor(new BlockPlan.Anchor("square", way[0] + 4.5, g.top(way[0] + 4, way[1] - 3) + 1, way[1] - 2.5, 90, 0));
        plan.anchor(new BlockPlan.Anchor("gate_east", EGX + 4.5, g.top(EGX + 4, EGZ) + 1, EGZ + 0.5, 90, 0));
        plan.anchor(new BlockPlan.Anchor("gate_west", WGX - 3.5, g.top(WGX - 4, WGZ) + 1, WGZ + 0.5, -90, 0));
        plan.anchor(new BlockPlan.Anchor("view", 700.5, 160, -1880.5, Props.yaw(620 - 700, -1965 + 1880), 25));

        // the waystone owns its clearing: drop anything planned above the ground within r 10.5
        List<Long> drop = new ArrayList<>();
        for (long k : plan.cells().keySet()) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            double dx = x + 0.5 - (way[0] + 0.5), dz = z + 0.5 - (way[1] + 0.5);
            if (dx * dx + dz * dz <= 10.5 * 10.5 && y > g.top(x, z)) drop.add(k);
        }
        for (long k : drop) plan.remove(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k));
        Frost.thaw(plan);
        return plan;
    }

    // ------------------------------------------------------------------ street and square

    /** The road through camp re-laid as a setts street between the gates, wider at the square. */
    private void street(BlockPlan plan, Ground g, long salt) {
        double[] pts = {WGX - 6, roadZ(WGX - 6), 590, roadZ(590), 612, roadZ(612), 630, roadZ(630), EGX + 6, roadZ(EGX + 6)};
        Paths.lay(plan, g, pts, 5.2, Frost.STREET, salt);
        for (int x = WGX - 6; x <= EGX + 6; x++) {
            int z = (int) Math.floor(roadZ(x));
            bare.add(new int[]{x, z - 3, x, z + 3});
        }
    }

    private void square(BlockPlan plan, Ground g, long salt) {
        double cx = way[0] + 2.5, cz = way[1] - 3.5;
        for (int x = (int) cx - 16; x <= cx + 16; x++) {
            for (int z = (int) cz - 16; z <= cz + 16; z++) {
                double d = Math.hypot((x + 0.5 - cx) * 0.9, z + 0.5 - cz);
                double edge = 12.5 + 2.0 * Rand.patch(salt, x, z, 6) + 0.7 * Rand.patch(salt + 1, x, z, 2);
                if (d > edge) continue;
                Ground.Col c = g.col(x, z);
                if (c.wet()) continue;
                int y = c.top();
                double t = Rand.patch(salt + 2, x, z, 4.5) + 0.25 * Rand.patch(salt + 4, x, z, 1.4);
                double rim = edge - d;
                String m;
                if (rim < 1.2) m = Rand.u(salt + 3, x, z) < 0.55 ? "SNOW_BLOCK" : "GRAVEL";
                else if (t > 0.45) m = "POLISHED_ANDESITE";
                else if (t > -0.1) m = "TUFF_BRICKS";
                else if (t > -0.5) m = "TUFF";
                else m = "ANDESITE";
                plan.set(x, y, z, BlockSpec.of(m));
                plan.setIfAbsent(x, y + 1, z, BlockSpec.AIR);
            }
        }
        // a ring of dark setts round the waystone (a bell's mouth seen from above)
        double wx = way[0] + 0.5, wz = way[1] + 0.5;
        for (int x = way[0] - 9; x <= way[0] + 9; x++) {
            for (int z = way[1] - 9; z <= way[1] + 9; z++) {
                double r = Math.hypot(x + 0.5 - wx, z + 0.5 - wz);
                if (r >= 7.2 && r < 8.4) plan.set(x, g.top(x, z), z, BlockSpec.of("POLISHED_DEEPSLATE"));
                else if (r >= 8.4 && r < 9.2 && Rand.patch(salt + 5, x, z, 1.5) > -0.2) plan.set(x, g.top(x, z), z, BlockSpec.of("POLISHED_TUFF"));
            }
        }
        bare.add(new int[]{(int) cx - 16, (int) cz - 16, (int) cx + 16, (int) cz + 16});
        // banner poles flanking the square on the keep side, benches facing the waystone
        int y = g.top(way[0], way[1]);
        Camp.bannerPole(plan, way[0] - 11, g.top(way[0] - 11, way[1] - 7), way[1] - 7, 7, TundraKit.BANNER, 8, W);
        Camp.bannerPole(plan, way[0] + 12, g.top(way[0] + 12, way[1] - 9), way[1] - 9, 7, TundraKit.BANNER, 8, W);
        Camp.bannerPole(plan, way[0] + 13, g.top(way[0] + 13, way[1] - 4), way[1] - 4, 6, "WHITE", 8, W);
        Props.bench(plan, way[0] - 3, y + 1, way[1] - 12, Dir.SOUTH, Dir.EAST, 3, W);
        Props.bench(plan, way[0] + 11, y + 1, way[1] + 1, Dir.WEST, Dir.SOUTH, 3, W);
        // notice board under a little snowy roof
        int nx = way[0] - 12, nz = way[1] - 2;
        int ny = g.top(nx, nz);
        for (int i = -1; i <= 1; i++) {
            plan.set(nx, ny + 1, nz + i, i == 0 ? BlockSpec.of("BARREL", "facing=up,open=false") : BlockSpec.of("SPRUCE_LOG", "axis=y"));
            plan.set(nx, ny + 2, nz + i, i == 0 ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.of("SPRUCE_LOG", "axis=y"));
            plan.set(nx, ny + 3, nz + i, i == 0 ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.of("SPRUCE_LOG", "axis=y"));
            plan.set(nx, ny + 4, nz + i, Mat.of("SPRUCE_PLANKS").stairs(Dir.WEST, false));
            plan.set(nx + 1, ny + 4, nz + i, Mat.of("SPRUCE_PLANKS").stairs(Dir.WEST, true));
        }
        plan.set(nx + 1, ny + 2, nz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=east,half=top,open=true"));
        plan.set(nx + 1, ny + 3, nz - 1, BlockSpec.of("BIRCH_TRAPDOOR", "facing=east,half=top,open=true"));
        plan.set(nx + 1, ny + 3, nz + 1, BlockSpec.of("PALE_OAK_TRAPDOOR", "facing=east,half=top,open=true"));
        Frost.fringe(plan, nx + 1, nz - 1, nx + 1, nz + 1, ny + 3, 2, salt + 7);
        // crates, sled and a hitching rail by the gate side of the square
        Camp.sled(plan, way[0] + 14, g.top(way[0] + 14, way[1] + 4) + 1, way[1] + 4, Dir.WEST, 1, W, salt + 8);
        Props.stack(plan, way[0] - 13, g.top(way[0] - 13, way[1] + 4) + 1, way[1] + 4, Dir.SOUTH, salt + 9);
    }

    // ------------------------------------------------------------------ command post

    private void keep(BlockPlan plan, Ground g, long salt) {
        int G = TundraKit.median(g, KX0, KZ0, KX1, KZ1);
        Keeps.Built k = Keeps.tower(plan, g, KX0, KZ0, KX1, KZ1, G, 14, Dir.SOUTH, TundraKit.KEEP, salt);
        int turretTop = Keeps.turret(plan, g, KX1 + 1, KZ0, 3.2, G, 18, TundraKit.KEEP, "SPRUCE", salt + 1);
        // the turret's door into the keep's top floor
        plan.set(KX1, G + 11, KZ0 + 2, BlockSpec.AIR);
        plan.set(KX1 - 1, G + 11, KZ0 + 2, BlockSpec.AIR);
        plan.set(KX1, G + 12, KZ0 + 2, BlockSpec.AIR);
        plan.set(KX1 - 1, G + 12, KZ0 + 2, BlockSpec.AIR);
        bare.add(new int[]{KX0 - 2, KZ0 - 4, KX1 + 5, KZ1 + 2});
        // ground floor: the commander's map table, benches, chests, banners and a hanging lantern
        int y = G + 1;
        for (int x = KX0 + 4; x <= KX1 - 4; x++) {
            plan.set(x, y, KZ0 + 4, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(x, y, KZ0 + 5, BlockSpec.of("SPRUCE_PLANKS"));
            plan.set(x, y + 1, KZ0 + 4, BlockSpec.of(x == KX0 + 5 ? "WHITE_CARPET" : "BLUE_CARPET"));
            plan.set(x, y + 1, KZ0 + 5, BlockSpec.of("WHITE_CARPET"));
            plan.set(x, y, KZ0 + 3, Mat.of("SPRUCE_PLANKS").stairs(Dir.SOUTH, false));
            plan.set(x, y, KZ0 + 6, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
        }
        plan.set(KX0 + 4, y + 2, KZ0 + 4, BlockSpec.of("CANDLE", "candles=2,lit=true,waterlogged=false"));
        plan.set(KX0 + 2, y, KZ0 + 2, BlockSpec.of("CHEST", "facing=south,type=single,waterlogged=false"));
        plan.set(KX0 + 2, y, KZ0 + 3, BlockSpec.of("LECTERN", "facing=east,has_book=false,powered=false"));
        plan.set(KX0 + 2, y, KZ1 - 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(KX0 + 2, y + 1, KZ1 - 2, BlockSpec.of("CARTOGRAPHY_TABLE"));
        plan.set(KX0 + 3, y, KZ1 - 2, BlockSpec.of("SPRUCE_SHELF", "facing=north"));
        for (int x = KX0 + 3; x <= KX1 - 3; x += 2) plan.set(x, y + 2, KZ0 + 1, BlockSpec.of((x / 2) % 2 == 0 ? "BLUE_WALL_BANNER" : "WHITE_WALL_BANNER", "facing=south"));
        plan.set((KX0 + KX1) / 2, G + 4, (KZ0 + KZ1) / 2, BlockSpec.of("LANTERN", "hanging=true"));
        // first floor: bunks and a rack; top floor: the watch room with a brazier of soul fire under the gallery hatch
        int f1 = G + 6;
        plan.set(KX0 + 2, f1, KZ0 + 2, BlockSpec.of("BLUE_BED", "facing=south,occupied=false,part=head"));
        plan.set(KX0 + 2, f1, KZ0 + 3, BlockSpec.of("BLUE_BED", "facing=south,occupied=false,part=foot"));
        plan.set(KX0 + 4, f1, KZ0 + 2, BlockSpec.of("WHITE_BED", "facing=south,occupied=false,part=head"));
        plan.set(KX0 + 4, f1, KZ0 + 3, BlockSpec.of("WHITE_BED", "facing=south,occupied=false,part=foot"));
        plan.set(KX0 + 2, f1, KZ1 - 2, BlockSpec.of("CHEST", "facing=east,type=single,waterlogged=false"));
        plan.set(KX0 + 3, f1, KZ1 - 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set((KX0 + KX1) / 2, G + 9, (KZ0 + KZ1) / 2, BlockSpec.of("LANTERN", "hanging=true"));
        int f2 = G + 11;
        plan.set(KX0 + 3, f2, KZ0 + 3, BlockSpec.of("LECTERN", "facing=south,has_book=false,powered=false"));
        plan.set(KX0 + 2, f2, KZ1 - 2, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(KX0 + 3, f2, KZ1 - 2, BlockSpec.of("SPRUCE_SHELF", "facing=north"));
        plan.set((KX0 + KX1) / 2, G + 14, (KZ0 + KZ1) / 2, BlockSpec.of("LANTERN", "hanging=true"));
        plan.anchor(new BlockPlan.Anchor("commander", KX0 + 6.5, y, KZ0 + 7.5, 180, 0));

        // the knights' hall beside the keep: two storeys, spruce joinery over a dark plinth, snow on the roof
        int hx0 = 594, hz0 = -2007, hw = 12, hd = 9;
        int HG = TundraKit.median(g, hx0, hz0, hx0 + hw - 1, hz0 + hd - 1);
        long hs = salt + 5;
        House.Built h = House.build(plan, new House.Spec(hx0, hz0, hw, hd, HG, 2, Dir.SOUTH, Frost.snowRoof(W, Mat.of("SPRUCE_PLANKS"), hs),
                Mat.of("POLISHED_CALCITE_BRICKS"), "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", true, 0, House.Fit.CHIEF, hs, TundraKit.TRIM));
        eaves(plan, hx0, hz0, hw, hd, h, true, hs);
        footing(plan, g, hx0, hz0, hw, hd, HG);
        bare.add(new int[]{hx0 - 2, hz0 - 2, hx0 + hw + 1, hz0 + hd + 1});
        plan.anchor(new BlockPlan.Anchor("door.hall", h.frontX() + 0.5, HG + 1, h.frontZ() + 0.5, 0, 0));
        // covered passage between hall and keep: a snowy lean-to on posts
        for (int z = KZ1 - 6; z <= KZ1 - 2; z++) {
            for (int x = hx0 + hw; x <= KX0 - 2; x++) {
                plan.set(x, HG + 4, z, Mat.of("SPRUCE_PLANKS").slab(true));
                plan.set(x, HG, z, BlockSpec.of("TUFF_BRICKS"));
            }
        }
        for (int z : new int[]{KZ1 - 6, KZ1 - 2}) for (int yy = HG + 1; yy <= HG + 3; yy++) plan.set(hx0 + hw, yy, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        Frost.fringe(plan, hx0 + hw, KZ1 - 1, KX0 - 2, KZ1 - 1, HG + 3, 2, salt + 6);
        // forecourt: setts lane from the square to the keep door, two banner poles, a weapon rack
        Paths.lay(plan, g, new double[]{k.frontX() + 0.5, k.frontZ() + 0.5, k.frontX() + 0.5, KZ1 + 12.5, way[0] + 4.5, way[1] - 10.5},
                3.4, TundraKit.SETTS, salt + 7);
        bare.add(new int[]{k.frontX() - 3, KZ1 + 1, k.frontX() + 3, way[1] - 8});
        Camp.bannerPole(plan, k.frontX() - 3, g.top(k.frontX() - 3, KZ1 + 4), KZ1 + 4, 6, TundraKit.BANNER, 0, W);
        Camp.bannerPole(plan, k.frontX() + 3, g.top(k.frontX() + 3, KZ1 + 4), KZ1 + 4, 6, TundraKit.BANNER, 0, W);
        Props.lampPost(plan, h.frontX() + 3, g.top(h.frontX() + 3, h.frontZ() + 3) + 1, h.frontZ() + 3, Dir.WEST, W);
        // the hall's lane joins the forecourt
        Paths.lay(plan, g, new double[]{h.frontX() + 0.5, h.frontZ() + 0.5, h.frontX() + 0.5, h.frontZ() + 4.5, k.frontX() - 1.5, KZ1 + 6.5},
                2.2, Frost.LANE, salt + 8);
    }

    // ------------------------------------------------------------------ houses

    /** Icicle fringes along both eave lines of a house whose ridge runs along x ({@code alongX}). */
    static void eaves(BlockPlan plan, int x0, int z0, int w, int d, House.Built b, boolean alongX, long salt) {
        int eave = b.plateY() - 1;
        if (alongX || w >= d) {
            Frost.fringe(plan, x0 - 1, z0 - 2, x0 + w, z0 - 2, eave, 3, salt + 11);
            Frost.fringe(plan, x0 - 1, z0 + d + 1, x0 + w, z0 + d + 1, eave, 3, salt + 12);
        } else {
            Frost.fringe(plan, x0 - 2, z0 - 1, x0 - 2, z0 + d, eave, 3, salt + 11);
            Frost.fringe(plan, x0 + w + 1, z0 - 1, x0 + w + 1, z0 + d, eave, 3, salt + 12);
        }
    }

    /** Stone footing where the ground falls away from a house floor (no floating corners). */
    static void footing(BlockPlan plan, Ground g, int x0, int z0, int w, int d, int G) {
        for (int x = x0; x < x0 + w; x++) {
            for (int z = z0; z < z0 + d; z++) {
                for (int y = g.top(x, z) + 1; y < G - 2; y++) plan.set(x, y, z, BlockSpec.of("COBBLED_DEEPSLATE"));
            }
        }
    }

    /** The supply barracks (quartermaster's store) along the road: long, one storey and a loft, a woodpile and smoke. */
    private void barracks(BlockPlan plan, Ground g, long salt) {
        int x0 = 621, z0 = -1955, w = 17, d = 8;
        int G = TundraKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1);
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, 1, Dir.SOUTH, Frost.snowRoof(W, Mat.of("SPRUCE_PLANKS"), salt),
                Mat.of("SPRUCE_PLANKS"), "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", false, 1, House.Fit.SHOP, salt, TundraKit.TRIM));
        eaves(plan, x0, z0, w, d, b, true, salt);
        footing(plan, g, x0, z0, w, d, G);
        bare.add(new int[]{x0 - 2, z0 - 2, x0 + w + 1, z0 + d + 3});
        // woodpile under a lean-to along the west end, chopping block and axe
        Props.firewood(plan, x0 - 2, G + 1, z0 + 1, Dir.SOUTH, 6, salt + 1);
        Props.firewood(plan, x0 - 3, G + 1, z0 + 2, Dir.SOUTH, 4, salt + 2);
        for (int z = z0; z <= z0 + 7; z++) {
            plan.set(x0 - 2, G + 4, z, Mat.of("SPRUCE_PLANKS").stairs(Dir.EAST, false));
            plan.set(x0 - 3, G + 3, z, Mat.of("SPRUCE_PLANKS").stairs(Dir.EAST, false));
        }
        plan.set(x0 - 4, G + 1, z0 + 7, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        // a counter under an awning at the front: barrels, sacks (wool), a scale (lectern)
        int fz = b.frontZ() + 1;
        for (int i = -4; i <= 4; i++) {
            int x = b.frontX() + i;
            if (Math.abs(i) <= 1) continue;
            plan.set(x, G + 4, z0 + d, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, true));
            plan.set(x, G + 4, z0 + d + 1, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
        }
        plan.set(b.frontX() - 4, G + 1, fz, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(b.frontX() - 3, G + 1, fz, BlockSpec.of("BARREL", "facing=up,open=true"));
        plan.set(b.frontX() + 3, G + 1, fz, BlockSpec.of("LIGHT_GRAY_WOOL"));
        plan.set(b.frontX() + 4, G + 1, fz, BlockSpec.of("WHITE_WOOL"));
        plan.set(b.frontX() + 4, G + 2, fz, BlockSpec.of("WHITE_CARPET"));
        Camp.sled(plan, b.frontX() + 6, G + 1, fz + 3, Dir.WEST, 2, W, salt + 3);
        plan.anchor(new BlockPlan.Anchor("quartermaster", b.frontX() + 0.5, G + 1, fz + 1.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("door.barracks", b.frontX() + 0.5, G + 1, b.frontZ() + 0.5, 0, 0));
    }

    /** The bunkhouse west of the square: a squat log house with a jettied loft. */
    private void bunkhouse(BlockPlan plan, Ground g, long salt) {
        int x0 = 571, z0 = -1997, w = 11, d = 9;
        int G = TundraKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1);
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, 2, Dir.EAST, Frost.snowRoof(W, Mat.of("STRIPPED_SPRUCE_LOG"), salt),
                Mat.of("STRIPPED_SPRUCE_LOG"), "SPRUCE_LOG", "SPRUCE_LOG", "SPRUCE_PLANKS", true, 1, House.Fit.SHELTER, salt, TundraKit.TRIM));
        eaves(plan, x0, z0, w, d, b, true, salt);
        footing(plan, g, x0, z0, w, d, G);
        bare.add(new int[]{x0 - 2, z0 - 2, x0 + w + 2, z0 + d + 1});
        Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, b.frontX() + 6.5, b.frontZ() + 0.5, way[0] - 8.5, way[1] - 9.5},
                2.2, Frost.LANE, salt + 1);
        Props.firewood(plan, x0 + 2, G + 1, z0 - 2, Dir.EAST, 5, salt + 2);
        plan.anchor(new BlockPlan.Anchor("door.bunkhouse", b.frontX() + 0.5, G + 1, b.frontZ() + 0.5, -90, 0));
    }

    // ------------------------------------------------------------------ training yard

    private void yard(BlockPlan plan, Ground g, long salt) {
        int x0 = 629, z0 = -2003, x1 = 652, z1 = -1980;
        List<int[]> cells = new ArrayList<>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double ex = (x - (x0 + x1) / 2.0) / ((x1 - x0) / 2.0), ez = (z - (z0 + z1) / 2.0) / ((z1 - z0) / 2.0);
                double r = Math.hypot(ex, ez) + 0.12 * Rand.patch(salt, x, z, 3);
                if (r > 1.05) continue;
                int y = g.top(x, z);
                plan.set(x, y, z, BlockSpec.of(Rand.patch(salt + 1, x, z, 3.5) > 0.35 ? "GRAVEL" : "SNOW_BLOCK"));
                cells.add(new int[]{x, z});
            }
        }
        TundraKit.trodden(plan, g, cells, salt + 2);
        // sparring ring of polished andesite set flush, eight pells facing it, rope fence on two sides
        double rx = 638.5, rz = -1991.5;
        for (int x = 631; x <= 646; x++) {
            for (int z = -1999; z <= -1984; z++) {
                double r = Math.hypot(x + 0.5 - rx, z + 0.5 - rz);
                if (r >= 5.6 && r < 6.6) plan.set(x, g.top(x, z), z, BlockSpec.of("POLISHED_ANDESITE"));
                if (r < 5.6) plan.remove(x, g.top(x, z) + 1, z);
            }
        }
        int[][] pells = {{648, -1998}, {648, -1994}, {648, -1990}, {648, -1986}, {633, -2001}, {637, -2001}, {641, -2001}};
        for (int[] p : pells) Camp.pell(plan, p[0], g.top(p[0], p[1]), p[1], p[0] == 648 ? Dir.WEST : Dir.SOUTH);
        Camp.shieldRack(plan, 631, g.top(631, -1982), -1982, Dir.EAST, Dir.SOUTH, 6, new String[]{"BLUE", "WHITE", "LIGHT_BLUE", "BLUE"}, W);
        Props.fence(plan, x1 + 1, g.top(x1 + 1, z0 + 2) + 1, z0 + 2, Dir.SOUTH, z1 - z0 - 4, W, new String[]{"WHITE", "LIGHT_GRAY"}, salt + 3);
        Props.bench(plan, 634, g.top(634, -1985) + 1, -1985, Dir.NORTH, Dir.EAST, 3, W);
        Camp.firePit(plan, 627, g.top(627, -1988), -1988, Dir.EAST, W, salt + 4);
        plan.anchor(new BlockPlan.Anchor("trainer", 642.5, g.top(642, -1985) + 1, -1984.5, 180, 0));
    }

    // ------------------------------------------------------------------ tents

    private void tents(BlockPlan plan, Ground g, long salt) {
        record T(int x, int z, int kind, Dir dir, int len, int half, double r, int canvas) {
        }
        T[] ts = {
                new T(582, -1969, 0, Dir.SOUTH, 5, 2, 0, 0),
                new T(592, -1979, 1, Dir.SOUTH, 0, 0, 2.6, 1),
                new T(573, -1962, 2, Dir.EAST, 0, 0, 3.0, 0),
                new T(603, -1965, 0, Dir.EAST, 6, 3, 0, 2),
                new T(587, -2014, 2, Dir.SOUTH, 0, 0, 3.2, 0),
                new T(601, -2019, 1, Dir.SOUTH, 0, 0, 2.6, 0),
                new T(634, -2013, 0, Dir.WEST, 5, 2, 0, 1),
                new T(645, -1962, 2, Dir.WEST, 0, 0, 2.8, 1),
        };
        Mat[] canvas = {Camp.CANVAS_WHITE, Camp.CANVAS_GREY, Camp.CANVAS_OILED};
        int i = 0;
        for (T t : ts) {
            int y = TundraKit.median(g, t.x() - 2, t.z() - 2, t.x() + 2, t.z() + 2);
            long ss = salt + i * 17L;
            switch (t.kind()) {
                case 0 -> Camp.ridgeTent(plan, t.x(), y, t.z(), t.dir(), t.len(), t.half(), canvas[t.canvas()], W, ss);
                case 1 -> Camp.roundTent(plan, t.x(), y, t.z(), t.r(), false, t.dir(), canvas[t.canvas()], W, ss);
                default -> Camp.roundTent(plan, t.x(), y, t.z(), t.r(), true, t.dir(), canvas[t.canvas()], W, ss);
            }
            // trodden floor round each tent
            for (int x = t.x() - 5; x <= t.x() + 5; x++) {
                for (int z = t.z() - 5; z <= t.z() + 5; z++) {
                    double d = Math.hypot(x - t.x(), z - t.z()) + 1.2 * Rand.patch(ss, x, z, 2);
                    if (d < 5 && plan.get(x, g.top(x, z), z) == null && Rand.patch(ss + 1, x, z, 1.6) > 0.1) {
                        plan.set(x, g.top(x, z), z, BlockSpec.of("GRAVEL"));
                    }
                }
            }
            i++;
        }
        // fire pits between the tent groups, sleds and stacked gear
        Camp.firePit(plan, 589, g.top(589, -1966), -1966, Dir.SOUTH, W, salt + 300);
        Camp.firePit(plan, 594, g.top(594, -2008), -2008, Dir.EAST, W, salt + 301);
        Camp.sled(plan, 577, g.top(577, -1975) + 1, -1975, Dir.EAST, 0, W, salt + 302);
        Camp.sled(plan, 610, g.top(610, -2018) + 1, -2018, Dir.WEST, 3, W, salt + 303);
        Props.stack(plan, 598, g.top(598, -1970) + 1, -1970, Dir.EAST, salt + 304);
        Props.stack(plan, 629, g.top(629, -2017) + 1, -2017, Dir.SOUTH, salt + 305);
        Props.firewood(plan, 640, g.top(640, -2016) + 1, -2016, Dir.EAST, 4, salt + 306);
        bare.add(new int[]{585, -1970, 593, -1962});
        bare.add(new int[]{590, -2012, 598, -2004});
    }

    // ------------------------------------------------------------------ the working quarter

    /**
     * What fills the parade ground between the square, the keep and the yard: trodden lanes between them, the farrier's
     * lean-to (anvil, grindstone, a lava-glow forge pot), the supply dump under a canvas fly, the sled-dog kennels with
     * their pen and hay, the open sled shed along the south palisade, and crates stacked against the wall.
     */
    private void quarter(BlockPlan plan, Ground g, long salt) {
        double[][] lanes = {
                {598.5, -1943.5, 589.5, -1958.5, 582.5, -1965.5},
                {644.5, -1931.5, 646.5, -1946.5, 643.5, -1962.5, 640.5, -1979.5},
                {643.5, -1962.5, 654.5, -1969.5},
                {606.5, -1946.5, 612.5, -1961.5, 619.5, -1975.5}};
        for (int i = 0; i < lanes.length; i++) Paths.lay(plan, g, lanes[i], 2.3, Frost.LANE, salt + i);
        smithy(plan, g, 618, -1987, salt + 10);
        dump(plan, g, 617, -1974, salt + 20);
        kennels(plan, g, 645, -1958, salt + 30);
        shed(plan, g, 598, -1931, salt + 40);
        int[][] stacks = {{566, -1940}, {660, -1951}, {630, -1916}, {580, -1921}, {650, -2004}, {578, -2003}};
        for (int i = 0; i < stacks.length; i++) {
            int x = stacks[i][0], z = stacks[i][1];
            Props.stack(plan, x, g.top(x, z) + 1, z, i % 2 == 0 ? Dir.SOUTH : Dir.EAST, salt + 50 + i);
            Props.firewood(plan, x + 2, g.top(x + 2, z + 2) + 1, z + 2, i % 2 == 0 ? Dir.EAST : Dir.SOUTH, 3, salt + 60 + i);
        }
    }

    /**
     * The farrier's lean-to: a deepslate back wall on the south, a sloped plank roof on posts falling toward the lane
     * (north), so the forge, anvil and grindstone face the people walking past; v4 turned it round (it showed the lane
     * its back wall).
     */
    private void smithy(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int G = TundraKit.median(g, x0, z0, x0 + 6, z0 + 4);
        footing(plan, g, x0, z0, 7, 5, G + 1);
        int zb = z0 + 4;                 // back wall row (south); k = rows toward the open north side
        for (int x = x0; x <= x0 + 6; x++) {
            for (int z = z0; z <= z0 + 4; z++) plan.set(x, G, z, BlockSpec.of(Rand.patch(salt, x, z, 2) > 0 ? "COBBLED_DEEPSLATE" : "GRAVEL"));
            for (int y = G + 1; y <= G + 3; y++) plan.set(x, y, zb, BlockSpec.of(y == G + 3 ? "TUFF_BRICKS" : Rand.u(salt + 1, x, y) < 0.7 ? "COBBLED_DEEPSLATE" : "TUFF"));
            plan.set(x, G + 4, zb, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
            plan.set(x, G + 4, zb - 1, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
            plan.set(x, G + 3, zb - 2, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
            plan.set(x, G + 3, zb - 3, Mat.of("SPRUCE_PLANKS").stairs(Dir.NORTH, false));
            plan.set(x, G + 2, zb - 4, BlockSpec.of("SPRUCE_SLAB", "type=top"));
        }
        for (int x : new int[]{x0, x0 + 6}) {
            plan.set(x, G + 1, zb - 4, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(x, G + 1, zb - 2, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(x, G + 2, zb - 2, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        }
        plan.set(x0 + 1, G + 1, zb - 1, BlockSpec.of("LAVA_CAULDRON"));
        plan.set(x0 + 1, G + 2, zb - 1, BlockSpec.of("IRON_BARS"));
        plan.set(x0 + 2, G + 1, zb - 1, BlockSpec.of("WATER_CAULDRON", "level=2"));
        plan.set(x0 + 3, G + 1, zb - 2, BlockSpec.of("ANVIL", "facing=east"));
        plan.set(x0 + 4, G + 1, zb - 1, BlockSpec.of("SMITHING_TABLE"));
        plan.set(x0 + 5, G + 1, zb - 1, BlockSpec.of("GRINDSTONE", "face=floor,facing=north"));
        plan.set(x0 + 5, G + 1, zb - 3, BlockSpec.of("BARREL", "facing=up,open=true"));
        plan.set(x0 + 2, G + 3, zb - 1, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x0 + 4, G + 3, zb - 1, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x0 + 4, G + 2, zb - 1, BlockSpec.of("LANTERN", "hanging=true"));
        // tools on the back wall, a horseshoe rack and a quench bucket by the door post
        plan.set(x0 + 3, G + 2, zb - 1, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=north,half=top,open=true"));
        plan.set(x0 + 6, G + 1, zb - 5, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x0 + 6, G + 2, zb - 5, BlockSpec.of("LANTERN"));
        bare.add(new int[]{x0 - 1, z0 - 2, x0 + 7, z0 + 5});
        plan.anchor(new BlockPlan.Anchor("farrier", x0 + 3.5, G + 1, zb - 2.5, 180, 0));
    }

    /** Supply dump: crates and barrels under a grey canvas fly on poles. */
    private void dump(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int G = TundraKit.median(g, x0, z0, x0 + 8, z0 + 6);
        for (int x = x0; x <= x0 + 8; x++) {
            for (int z = z0; z <= z0 + 6; z++) {
                if (Rand.patch(salt, x, z, 2) > -0.2) plan.set(x, g.top(x, z), z, BlockSpec.of("GRAVEL"));
            }
        }
        for (int x : new int[]{x0 + 1, x0 + 7}) {
            for (int y = G + 1; y <= G + 3; y++) plan.set(x, y, z0 + 3, BlockSpec.of("SPRUCE_FENCE"));
        }
        for (int x = x0; x <= x0 + 8; x++) {
            plan.set(x, G + 4, z0 + 3, BlockSpec.of("LIGHT_GRAY_WOOL"));
            plan.set(x, G + 3, z0 + 1, BlockSpec.of("LIGHT_GRAY_CARPET"));
            plan.set(x, G + 4, z0 + 2, Camp.CANVAS_GREY.stairs(Dir.SOUTH, false));
            plan.set(x, G + 4, z0 + 4, Camp.CANVAS_GREY.stairs(Dir.NORTH, false));
            plan.set(x, G + 3, z0 + 5, Camp.CANVAS_GREY.slab(true));
        }
        for (int i = 0; i < 3; i++) Props.stack(plan, x0 + 2 + i * 2, G + 1, z0 + 2 + (i % 2) * 2, Dir.EAST, salt + 1 + i);
        Camp.sled(plan, x0 + 10, g.top(x0 + 10, z0 + 3) + 1, z0 + 3, Dir.SOUTH, 3, W, salt + 9);
    }

    /** Sled-dog kennels: four plank boxes with slab roofs in a fenced pen, hay and water troughs, a sled. */
    private void kennels(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int G = TundraKit.median(g, x0, z0, x0 + 11, z0 + 8);
        for (int i = 0; i < 4; i++) {
            int kx = x0 + 1 + i * 3, kz = z0 + 1;
            for (int dx = 0; dx <= 1; dx++) {
                plan.set(kx + dx, G + 1, kz, BlockSpec.of("SPRUCE_PLANKS"));
                plan.set(kx + dx, G + 2, kz, BlockSpec.of("SPRUCE_PLANKS"));
                plan.set(kx + dx, G + 1, kz + 1, BlockSpec.of(dx == 0 ? "SPRUCE_PLANKS" : "SPRUCE_TRAPDOOR", dx == 0 ? "" : "facing=east,half=bottom,open=true"));
                plan.set(kx + dx, G + 2, kz + 1, BlockSpec.of("SPRUCE_PLANKS"));
                plan.set(kx + dx, G + 3, kz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
                plan.set(kx + dx, G + 3, kz + 1, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
                plan.set(kx + dx, G + 1, kz + 2, BlockSpec.of(dx == 0 ? "BROWN_CARPET" : "WHITE_CARPET"));
            }
        }
        // the pen
        for (int x = x0; x <= x0 + 12; x++) {
            plan.set(x, G + 1, z0, BlockSpec.of("SPRUCE_FENCE"));
            if (x != x0 + 6) plan.set(x, G + 1, z0 + 8, BlockSpec.of("SPRUCE_FENCE"));
            else plan.set(x, G + 1, z0 + 8, BlockSpec.of("SPRUCE_FENCE_GATE", "facing=south,open=false"));
        }
        for (int z = z0; z <= z0 + 8; z++) {
            plan.set(x0, G + 1, z, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(x0 + 12, G + 1, z, BlockSpec.of("SPRUCE_FENCE"));
        }
        plan.set(x0 + 2, G + 1, z0 + 6, BlockSpec.of("HAY_BLOCK", "axis=x"));
        plan.set(x0 + 3, G + 1, z0 + 6, BlockSpec.of("HAY_BLOCK", "axis=x"));
        plan.set(x0 + 2, G + 2, z0 + 6, BlockSpec.of("HAY_BLOCK", "axis=x"));
        plan.set(x0 + 9, G + 1, z0 + 6, BlockSpec.of("COMPOSTER", "level=3"));
        plan.set(x0 + 10, G + 1, z0 + 6, BlockSpec.of("WATER_CAULDRON", "level=1"));
        Camp.sled(plan, x0 + 6, G + 1, z0 + 11, Dir.EAST, 1, W, salt + 1);
        for (int x = x0 + 1; x < x0 + 12; x++) {
            for (int z = z0 + 3; z < z0 + 8; z++) if (plan.get(x, G + 1, z) == null && Rand.patch(salt + 2, x, z, 1.8) > 0.2) plan.set(x, G, z, BlockSpec.of("COARSE_DIRT"));
        }
    }

    /** Open sled shed along the south wall: posts, a snow-laden lean-to roof, two sleds and the harness rack. */
    private void shed(BlockPlan plan, Ground g, int x0, int z0, long salt) {
        int G = TundraKit.median(g, x0, z0, x0 + 14, z0 + 5);
        for (int x = x0; x <= x0 + 14; x++) {
            if ((x - x0) % 7 == 0) {
                for (int y = G + 1; y <= G + 3; y++) plan.set(x, y, z0, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
                for (int y = G + 1; y <= G + 4; y++) plan.set(x, y, z0 + 5, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            } else {
                plan.set(x, G + 1, z0 + 5, BlockSpec.of("SPRUCE_PLANKS"));
                plan.set(x, G + 2, z0 + 5, BlockSpec.of("SPRUCE_PLANKS"));
            }
            for (int z = z0 - 1; z <= z0 + 6; z++) {
                int y = G + 4 + (z - z0) / 3;
                plan.set(x, y, z, Mat.of("SPRUCE_PLANKS").stairs(Dir.SOUTH, false));
            }
        }
        Frost.fringe(plan, x0, z0 - 1, x0 + 14, z0 - 1, G + 3, 3, salt);
        Camp.sled(plan, x0 + 3, G + 1, z0 + 2, Dir.EAST, 2, W, salt + 1);
        Camp.sled(plan, x0 + 9, G + 1, z0 + 3, Dir.EAST, 0, W, salt + 2);
        for (int x = x0 + 1; x < x0 + 14; x += 2) plan.set(x, G + 3, z0 + 4, BlockSpec.of(x % 4 == 1 ? "TRIPWIRE_HOOK" : "IRON_CHAIN",
                x % 4 == 1 ? "facing=north,attached=false,powered=false" : "axis=y"));
    }

    // ------------------------------------------------------------------ defences

    private void defences(BlockPlan plan, Ground g, long salt) {
        Camp.palisade(plan, g, WALL, 614, -1966, (x, z) -> Math.abs(x - EGX) <= 2 && Math.abs(z - EGZ) <= 4
                || Math.abs(x - WGX) <= 2 && Math.abs(z - WGZ) <= 4, W, salt);
        Camp.gate(plan, g, EGX, EGZ, g.top(EGX, EGZ), Dir.NORTH, 5, W, TundraKit.BANNER, salt + 1);
        Camp.gate(plan, g, WGX, WGZ, g.top(WGX, WGZ), Dir.NORTH, 5, W, TundraKit.BANNER, salt + 2);
        bare.add(new int[]{EGX - 4, EGZ - 6, EGX + 4, EGZ + 6});
        bare.add(new int[]{WGX - 4, WGZ - 6, WGX + 4, WGZ + 6});
        // watchtowers: one over the dunes gate, one at the north-west corner looking down the crossing
        Camp.watchtower(plan, g, 640, -1921, TundraKit.median(g, 640, -1921, 643, -1918), 10, Dir.NORTH, W, salt + 3);
        Camp.watchtower(plan, g, 566, -2005, TundraKit.median(g, 566, -2005, 569, -2002), 9, Dir.EAST, W, salt + 4);
        bare.add(new int[]{638, -1923, 645, -1916});
        bare.add(new int[]{564, -2007, 571, -2000});
    }

    // ------------------------------------------------------------------ lights and snow

    private void lamps(BlockPlan plan, Ground g, long salt) {
        // along the street, alternating sides, every ~15 blocks, none in the waystone clearing
        for (int x = WGX + 8; x <= EGX - 6; x += 15) {
            if (Math.abs(x - way[0]) < 12) continue;
            int s = ((x / 15) & 1) == 0 ? -1 : 1;
            int z = (int) Math.floor(roadZ(x)) + s * 4;
            int y = g.top(x, z);
            if (plan.get(x, y + 1, z) != null) continue;
            Props.lampPost(plan, x, y + 1, z, s < 0 ? Dir.SOUTH : Dir.NORTH, W);
        }
        // the square's corners
        Props.lampPost(plan, way[0] - 11, g.top(way[0] - 11, way[1] - 12) + 1, way[1] - 12, Dir.EAST, W);
        Props.lampPost(plan, way[0] + 12, g.top(way[0] + 12, way[1] + 5) + 1, way[1] + 5, Dir.WEST, W);
        // tent rows
        Props.lampPost(plan, 597, g.top(597, -1985) + 1, -1985, Dir.WEST, W);
        Props.lampPost(plan, 614, g.top(614, -2020) + 1, -2020, Dir.WEST, W);
    }

    /**
     * The garrison grown into a winter town: log houses along the lanes, then tents, pyres, sleds, stores and snow
     * spruces on the parade ground that was left bare.
     */
    private void infill(BlockPlan plan, Ground g, long salt) {
        Infill f = new Infill(plan, g, 614, -1967, 62, way, salt, (x, z) -> inside(x, z, 3));
        String[] walls = {"SPRUCE_PLANKS", "STRIPPED_SPRUCE_LOG", "CALCITE", "STRIPPED_SPRUCE_LOG", "TUFF_BRICKS"};
        f.houses(11, new int[][]{{10, 8}, {9, 7}, {12, 8}, {8, 7}}, 1, 1, 3, "COBBLED_DEEPSLATE",
                (pts, s) -> Paths.lay(plan, g, pts, 2.3, Frost.LANE, s), (x0, z0, w, d, G, door, i, s) -> {
                    Mat wall = Mat.of(walls[i % walls.length]);
                    int stories = i % 3 == 0 ? 1 : 2;
                    House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, stories, door, Frost.snowRoof(W, wall, s), wall,
                            "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", stories == 2, i % 2,
                            i % 4 == 3 ? House.Fit.SHELTER : House.Fit.HOME, s, TundraKit.TRIM));
                    bare.add(new int[]{x0 - 1, z0 - 1, x0 + w, z0 + d});
                    return new int[]{b.frontX(), b.frontZ()};
                });
        Mat[] canvas = {Camp.CANVAS_WHITE, Camp.CANVAS_GREY, Camp.CANVAS_OILED};
        f.scatter(7, 4, 12, 16, 1, (x, y, z, i, s) -> Camp.roundTent(plan, x, y, z, 2.8, i % 2 == 0, Dir.values()[i % 4], canvas[i % 3], W, s));
        f.scatter(9, 3, 11, 20, 2, (x, y, z, i, s) -> Trees.spruce(plan, x, y, z, 8 + i % 4, s));
        f.scatter(2, 2, 15, 10, 1, (x, y, z, i, s) -> {
            Camp.firePit(plan, x, y, z, Dir.values()[i % 4], W, s);
            bare.add(new int[]{x - 3, z - 3, x + 3, z + 3});
        });
        f.scatter(26, 2, 7, 10, 0, (x, y, z, i, s) -> {
            switch (i % 4) {
                case 0 -> Camp.sled(plan, x, y + 1, z, i % 8 == 0 ? Dir.EAST : Dir.SOUTH, i % 3, W, s);
                case 1 -> Props.stack(plan, x, y + 1, z, Dir.EAST, s);
                case 2 -> Props.firewood(plan, x - 1, y + 1, z, Dir.EAST, 3, s);
                default -> Camp.pell(plan, x, y, z, Dir.SOUTH);
            }
        });
        f.scatter(12, 1, 13, 3, 0, (x, y, z, i, s) -> Props.lampPost(plan, x, y + 1, z, Dir.values()[i % 4], W));
    }

    /** Whether (x, z) lies inside the palisade, at least {@code m} blocks from it. */
    private static boolean inside(double x, double z, double m) {
        boolean in = false;
        int n = WALL.length / 2;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double ax = WALL[i * 2], az = WALL[i * 2 + 1], bx = WALL[j * 2], bz = WALL[j * 2 + 1];
            if (az > z != bz > z && x < (bx - ax) * (z - az) / (bz - az) + ax) in = !in;
            double t = Math.clamp(((x - ax) * (bx - ax) + (z - az) * (bz - az)) / ((bx - ax) * (bx - ax) + (bz - az) * (bz - az)), 0, 1);
            if (Math.hypot(x - ax - (bx - ax) * t, z - az - (bz - az) * t) < m) return false;
        }
        return in;
    }

    /** Wind drifts in the lee (south-west) of the palisade and the big buildings. */
    private void drifts(BlockPlan plan, Ground g, long salt) {
        int[][] at = {{600, -1913}, {615, -1912}, {632, -1914}, {573, -1924}, {594, -1998}, {621, -1946}, {568, -1985}};
        int i = 0;
        for (int[] a : at) {
            Frost.drift(plan, g, a[0], a[1], Dir.NORTH, Dir.EAST, 4 + (i % 3), 3 + (i % 2), salt + i);
            i++;
        }
    }
}
