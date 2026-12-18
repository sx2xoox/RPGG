package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 가라앉은 예배당 (drowned chapel) (docs/WORLD.md §3.6): the bellringers' chapel the bog swallowed. A black pool opened
 * round it and the nave sank to its window heads: only the steep broken roof, the east gable with its amber rose window
 * and the west bell tower stand clear of the water. The pews are still in rows under the surface. A plank walk on
 * piles crosses from the west shore to the tower door; a ladder inside climbs to the open belfry, where the bell still
 * hangs. Gravestones lean on the shore among reeds and charred snags; candles burn on a few.
 */
public final class DrownedChapel implements SitePlanner {

    @Override
    public String site() {
        return "drowned_chapel";
    }

    @Override
    public int version() {
        return 3;
    }

    // nave footprint (outer wall faces), floor and wall heads
    static final int NX0 = -1372, NX1 = -1349, NZ0 = -525, NZ1 = -515;
    static final int FLOOR = 55, EAVE = 66;
    // tower (outer faces)
    static final int TX0 = -1379, TX1 = -1373, TZ0 = -523, TZ1 = -517;
    static final int TOWER_TOP = 81, TOWER_FLOOR = 63, BELFRY = 75;
    static final int W = MireKit.WATER_TOP;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0xD0C;
        plan.sweep(BlockPlan.SweepOp.circle(-1362.5, -519.5, 34, 50, 100, 4));
        pool(plan, g, salt);
        nave(plan, salt + 10);
        tower(plan, salt + 20);
        walk(plan, g, salt + 30);
        shore(plan, g, salt + 40);
        MireRoads.thawSpans(plan, ctx, -800, -300, salt + 50);
        plan.anchor(new BlockPlan.Anchor("view", -1336.5, 66, -548.5, Props.yaw(-24, 28), 8));
        plan.anchor(new BlockPlan.Anchor("belfry", -1375.5, BELFRY + 1, -519.5, 90, 10));
        plan.anchor(new BlockPlan.Anchor("door", -1384.5, W + 2, -519.5, -90, 0));
        return plan;
    }

    private static double poolR(long salt, int x, int z) {
        double a = Math.atan2(z + 520, x + 1362);
        return 20 + 3.0 * Math.sin(a * 3 + 1.3) + 2.0 * Rand.patch(salt, x, z, 9);
    }

    /** The black pool: shelving mud banks to a flat bed under the chapel, water up to the lagoon line. */
    private void pool(BlockPlan plan, Ground g, long salt) {
        for (int x = -1392; x <= -1332; x++) {
            for (int z = -550; z <= -490; z++) {
                double d = Math.hypot((x + 0.5 + 1362) * 0.85, z + 0.5 + 520);
                double R = poolR(salt, x, z);
                if (d > R) continue;
                int top = g.top(x, z);
                double t = 1 - d / R;
                int bed = W - (int) Math.round(Math.min(7, 1 + 9 * Math.pow(t, 0.8)));
                boolean under = x >= NX0 - 3 && x <= NX1 + 3 && z >= NZ0 - 3 && z <= NZ1 + 3 || x >= TX0 - 3 && x <= TX1 && z >= TZ0 - 3 && z <= TZ1 + 3;
                if (under) bed = FLOOR - 1;
                for (int y = bed + 1; y <= W; y++) plan.set(x, y, z, BlockSpec.of("WATER"));
                for (int y = W + 1; y <= Math.max(top, W + 1); y++) plan.set(x, y, z, BlockSpec.AIR);
                double q = Rand.patch(salt + 1, x, z, 3);
                plan.set(x, bed, z, BlockSpec.of(q > 0.35 ? "CLAY" : q > -0.25 ? "MUD" : "GRAVEL"));
                plan.set(x, bed - 1, z, BlockSpec.of("MUD"));
                g.carve(x, z, bed, W + 1);
                // weed in the dark water
                double u = Rand.u(salt + 2, x, z);
                if (!under && W - bed >= 3 && u < 0.12) {
                    plan.set(x, bed + 1, z, BlockSpec.of("TALL_SEAGRASS", "half=lower"));
                    plan.set(x, bed + 2, z, BlockSpec.of("TALL_SEAGRASS", "half=upper"));
                } else if (!under && u < 0.25) {
                    plan.set(x, bed + 1, z, BlockSpec.of("SEAGRASS"));
                }
                if (!under && t < 0.55 && Rand.patch(salt + 3, x, z, 4) > 0.35 && Rand.u(salt + 4, x, z) < 0.5) plan.set(x, W + 1, z, BlockSpec.of("LILY_PAD"));
            }
        }
    }

    /** The nave: walls from the bed to the eaves, lancets drowned to their heads, pews in rows, a broken steep roof. */
    private void nave(BlockPlan plan, long salt) {
        Gothic.walls(plan, NX0, NZ0, NX1, NZ1, FLOOR, EAVE, salt, W + 1, 200);
        for (int x = NX0 + 1; x < NX1; x++) {
            for (int z = NZ0 + 1; z < NZ1; z++) {
                plan.set(x, FLOOR, z, BlockSpec.of((x + z) % 2 == 0 ? "POLISHED_TUFF" : "TUFF_BRICKS"));
                for (int y = FLOOR + 1; y <= W; y++) plan.set(x, y, z, BlockSpec.of("WATER"));
                for (int y = W + 1; y <= EAVE + 8; y++) plan.set(x, y, z, BlockSpec.AIR);
            }
        }
        // pews: two rows of dark oak stairs facing the altar (east), an aisle down the middle
        for (int x = NX0 + 4; x <= NX1 - 6; x += 2) {
            for (int z = NZ0 + 2; z <= NZ1 - 2; z++) {
                if (Math.abs(z - (NZ0 + NZ1) / 2) <= 1) continue;
                if (Rand.u(salt + 5, x, z) < 0.15) continue;   // a few floated off
                plan.set(x, FLOOR + 1, z, BlockSpec.of("DARK_OAK_STAIRS", "facing=west,half=bottom,shape=straight,waterlogged=true"));
            }
        }
        // the altar under the rose window
        int mz = (NZ0 + NZ1) / 2;
        for (int z = mz - 1; z <= mz + 1; z++) plan.set(NX1 - 2, FLOOR + 1, z, BlockSpec.of("CHISELED_TUFF_BRICKS"));
        plan.set(NX1 - 2, FLOOR + 2, mz, BlockSpec.of("WAXED_OXIDIZED_COPPER_BULB", "lit=false,powered=false"));
        // buttresses and lancets on the long walls
        for (int x = NX0 + 2; x <= NX1 - 2; x += 4) {
            Gothic.buttress(plan, x, NZ0, Dir.NORTH, FLOOR, 5, EAVE - 2, salt + 6, W + 1, 200);
            Gothic.buttress(plan, x, NZ1, Dir.SOUTH, FLOOR, 5, EAVE - 2, salt + 7, W + 1, 200);
            if (x + 2 < NX1 - 1) {
                Gothic.lancet(plan, x + 2, FLOOR + 3, NZ0, Dir.EAST, 1, 8, W + 1);
                Gothic.lancet(plan, x + 2, FLOOR + 3, NZ1, Dir.EAST, 1, 8, W + 1);
            }
        }
        // the roof: a steep gable along x, deepslate tiles, holes burnt through where the rafters show
        Roofs.Cover cover = new Roofs.Cover(Mat.of("DEEPSLATE_TILES"), BlockSpec.of("POLISHED_BLACKSTONE_BRICKS"), null, Mat.of("TUFF_BRICKS"), false,
                new Mat[]{Mat.of("MOSSY_COBBLESTONE"), Mat.of("DEEPSLATE_TILES"), Mat.of("DEEPSLATE_TILES"), Mat.of("COBBLED_DEEPSLATE")}, salt + 8);
        Roofs.Result r = steep(plan, NX0, NZ0, NX1, NZ1, EAVE, cover);
        for (long k : new java.util.ArrayList<>(plan.cells().keySet())) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (y <= EAVE || x <= NX0 || x >= NX1) continue;
            BlockSpec b = plan.cells().get(k);
            if (!b.material().contains("DEEPSLATE") && !b.material().contains("COBBLE")) continue;
            double hole = Rand.patch(salt + 9, x, z, 3.5) + 0.3 * Rand.patch(salt + 10, x, y, z, 1.2);
            boolean near = x > -1366 && x < -1355;
            if (hole > (near ? 0.0 : 0.4)) plan.set(x, y, z, BlockSpec.AIR);
        }
        // charred rafters across the holes, every third bay
        for (int x = NX0 + 3; x < NX1; x += 3) {
            for (int z = NZ0; z <= NZ1; z++) {
                int y = EAVE + 1 + Math.min(z - NZ0, NZ1 - z);
                if (y > r.ridgeY()) continue;
                BlockSpec at = plan.get(x, y, z);
                if (at == null || at.isAir()) plan.set(x, y, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
            }
        }
        // gables: walls to the ridge, the rose window in the east end, a lancet pair in the west under the tower
        for (int end = 0; end < 2; end++) {
            int x = end == 0 ? NX0 : NX1;
            for (int z = NZ0; z <= NZ1; z++) {
                int h = EAVE + Math.min(z - NZ0, NZ1 - z);
                for (int y = EAVE + 1; y <= h; y++) plan.set(x, y, z, BlockSpec.of(Gothic.stone(salt + 11, x, y, z, W + 1, 200)));
            }
        }
        Gothic.rose(plan, NX1, EAVE - 1, mz, Dir.SOUTH, 3.2);
        plan.set(NX1, EAVE + 6, mz, BlockSpec.of("POLISHED_TUFF_WALL"));
        plan.set(NX1, EAVE + 7, mz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        // a sunken slab of fallen roof leaning against the north wall in the water
        for (int i = 0; i < 6; i++) plan.set(-1362 + i, W - 1 + i / 2, NZ0 - 3, Mat.of("DEEPSLATE_TILES").slab(i % 2 == 0));
    }

    /** A 1:1 gable roof over the box at plate {@code plate}, ridge along x, using the cover's ramp. */
    private Roofs.Result steep(BlockPlan plan, int x0, int z0, int x1, int z1, int plate, Roofs.Cover c) {
        return Roofs.gable(plan, x0, z0, x1, z1, plate, true, 1, c, c.rampSalt());
    }

    /** The bell tower at the west end: ladder from the door floor to the open belfry, the bell, a slate spire. */
    private void tower(BlockPlan plan, long salt) {
        Gothic.walls(plan, TX0, TZ0, TX1, TZ1, FLOOR, TOWER_TOP, salt, W + 1, TOWER_TOP - 6);
        for (int x = TX0 + 1; x < TX1; x++) {
            for (int z = TZ0 + 1; z < TZ1; z++) {
                for (int y = FLOOR; y < TOWER_FLOOR; y++) plan.set(x, y, z, BlockSpec.of(y == TOWER_FLOOR - 1 ? "MUD_BRICKS" : "MUD"));
                plan.set(x, TOWER_FLOOR, z, BlockSpec.of((x + z) % 2 == 0 ? "POLISHED_TUFF" : "TUFF_BRICKS"));
                for (int y = TOWER_FLOOR + 1; y <= TOWER_TOP; y++) plan.set(x, y, z, BlockSpec.AIR);
                plan.set(x, BELFRY, z, BlockSpec.of("SPRUCE_PLANKS"));
            }
        }
        int mx = (TX0 + TX1) / 2, mz = (TZ0 + TZ1) / 2;
        // door on the west face, a small window over it
        plan.set(TX0, TOWER_FLOOR + 1, mz, BlockSpec.of("SPRUCE_DOOR", "facing=east,half=lower,hinge=left,open=false,powered=false"));
        plan.set(TX0, TOWER_FLOOR + 2, mz, BlockSpec.of("SPRUCE_DOOR", "facing=east,half=upper,hinge=left,open=false,powered=false"));
        plan.set(TX0, TOWER_FLOOR + 3, mz, Gothic.HEAD.stairs(Dir.EAST, true));
        Gothic.lancet(plan, TX0, TOWER_FLOOR + 6, mz, Dir.SOUTH, 1, 4, TOWER_FLOOR + 6);
        // ladder up the east inner face to the belfry (a hatch in its floor)
        for (int y = TOWER_FLOOR + 1; y <= BELFRY; y++) plan.set(TX1 - 1, y, mz, BlockSpec.of("LADDER", "facing=west,waterlogged=false"));
        plan.set(TX1 - 1, BELFRY, mz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=west,half=bottom,open=true"));
        // belfry: tall pointed openings on all four faces, a rail inside
        for (Dir d : Dir.values()) {
            Dir along = d.cw(1);
            int fx = d == Dir.EAST ? TX1 : d == Dir.WEST ? TX0 : mx - 1;
            int fz = d == Dir.SOUTH ? TZ1 : d == Dir.NORTH ? TZ0 : mz - 1;
            if (d == Dir.EAST || d == Dir.WEST) fz = mz - 1;
            else fx = mx - 1;
            Dir run = (d == Dir.EAST || d == Dir.WEST) ? Dir.SOUTH : Dir.EAST;
            Gothic.lancet(plan, fx, BELFRY + 1, fz, run, 3, 5, 999);
            for (int i = 0; i < 3; i++) plan.set(fx + run.dx * i, BELFRY + 1, fz + run.dz * i, BlockSpec.of("POLISHED_TUFF_WALL"));
        }
        // the bell under a headstock beam
        for (int x = TX0 + 1; x < TX1; x++) plan.set(x, BELFRY + 5, mz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
        plan.set(mx, BELFRY + 4, mz, BlockSpec.of("BELL", "attachment=ceiling,facing=east,powered=false"));
        // parapet and spire
        for (int x = TX0 - 1; x <= TX1 + 1; x++) {
            for (int z = TZ0 - 1; z <= TZ1 + 1; z++) {
                boolean edge = x == TX0 - 1 || x == TX1 + 1 || z == TZ0 - 1 || z == TZ1 + 1;
                if (!edge) continue;
                plan.set(x, TOWER_TOP, z, Gothic.TRIM.block());
                if ((x + z) % 2 == 0) plan.set(x, TOWER_TOP + 1, z, BlockSpec.of("POLISHED_TUFF_WALL"));
            }
        }
        for (int k = 0; k <= 4; k++) {
            int y = TOWER_TOP + 1 + k * 2;
            int r = 3 - k * 3 / 4;
            for (int x = mx - r; x <= mx + r; x++) {
                for (int z = mz - r; z <= mz + r; z++) {
                    boolean edge = x == mx - r || x == mx + r || z == mz - r || z == mz + r;
                    if (!edge && r > 0) continue;
                    plan.set(x, y, z, BlockSpec.of("DEEPSLATE_TILES"));
                    plan.set(x, y + 1, z, BlockSpec.of(r == 0 ? "DEEPSLATE_TILE_WALL" : "DEEPSLATE_TILES"));
                }
            }
        }
        plan.set(mx, TOWER_TOP + 12, mz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(mx, TOWER_TOP + 13, mz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        // a lantern left burning in the belfry
        plan.set(mx - 1, BELFRY + 1, mz + 1, BlockSpec.of("LANTERN", "hanging=false"));
    }

    /** Plank walk on piles from the west shore to the tower door. */
    private void walk(BlockPlan plan, Ground g, long salt) {
        Stilts.Deck d = new Stilts.Deck();
        int y = TOWER_FLOOR;
        int mz = (TZ0 + TZ1) / 2;
        int shore = -1380;
        for (int x = -1380; x >= -1405; x--) if (!g.wet(x, mz) && plan.get(x, W, mz) == null) { shore = x; break; }
        d.walk(new double[]{shore - 2.5, mz + 0.5, TX0 - 0.5, mz + 0.5}, 3.2, y);
        d.rect(TX0 - 3, mz - 2, TX0 - 1, mz + 2, y);
        d.open(TX0 - 1, mz);
        d.lamp(TX0 - 3, mz - 2);
        d.lamp(shore - 1, mz + 1);
        d.build(plan, g, MireKit.DECKS, salt);
        // the walk's landward end steps down onto the bank
        for (int x = shore - 4; x <= shore - 2; x++) {
            for (int z = mz - 1; z <= mz + 1; z++) {
                int t = g.top(x, z);
                for (int yy = t + 1; yy < y; yy++) plan.setIfAbsent(x, yy, z, BlockSpec.of("PACKED_MUD"));
            }
        }
    }

    /** Graves on the shore, snags, reeds, a lamp and a few candles. */
    private void shore(BlockPlan plan, Ground g, long salt) {
        int[][] graves = {{-1392, -534}, {-1394, -529}, {-1390, -506}, {-1386, -501}, {-1340, -540}, {-1336, -534}, {-1344, -498},
                {-1395, -512}, {-1331, -508}};
        int i = 0;
        for (int[] gr : graves) {
            int x = gr[0], z = gr[1];
            if (g.wet(x, z) || plan.get(x, g.top(x, z), z) != null) continue;
            int y = g.top(x, z);
            double u = Rand.u(salt, i);
            if (u < 0.4) {
                plan.set(x, y + 1, z, BlockSpec.of("MOSSY_STONE_BRICK_WALL"));
                plan.set(x, y + 2, z, BlockSpec.of("STONE_BRICK_WALL"));
            } else if (u < 0.75) {
                plan.set(x, y + 1, z, BlockSpec.of("CHISELED_TUFF"));
                plan.set(x, y + 2, z, Mat.of("TUFF").slab(false));
            } else {
                plan.set(x, y + 1, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
                plan.set(x, y + 2, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
                plan.set(x + 1, y + 2, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
                plan.set(x - 1, y + 2, z, BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
            }
            if (Rand.u(salt + 1, i) < 0.45) plan.set(x, y + 1, z + 1, BlockSpec.of("CANDLE", "candles=" + (1 + i % 3) + ",lit=true,waterlogged=false"));
            i++;
        }
        MireKit.snags(plan, g, -1338, -495, 3, 5, salt + 2);
        MireKit.snags(plan, g, -1392, -545, 3, 4, salt + 3);
        MireKit.mangrove(plan, g, -1330, -526, 8, salt + 4);
        MireKit.mangrove(plan, g, -1398, -498, 7, salt + 5);
        MireKit.lamp(plan, g, -1398, -523, salt + 6);
        MireKit.dress(plan, g, -1405, -560, -1320, -480, 0.5, salt + 7, null);
    }
}
