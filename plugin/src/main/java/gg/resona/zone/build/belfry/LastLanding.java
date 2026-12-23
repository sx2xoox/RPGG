package gg.resona.zone.build.belfry;

import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Cathedral;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.SkyBridges;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.build.statues.StatueKit;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 기사단 선착장 (Last Landing), the bellwarden resistance's camp on its island under the cloud layer (docs/WORLD.md
 * §3.8, island top ≈ 184).
 *
 * <p>Round the shrine square in the middle: to the north Knight Seel's command post, a tent whose roof is a huge shard
 * of the fallen bell lying on its side (verdigris outside, gold at the broken lip) propped on dark-oak posts, a war
 * table and the order's banners under it; to the east the quartermaster's stall with crates, a weapon rack and broken
 * bell pieces set out on plinths; to the south-west the duel ring of the last bellwarden knight between snapped gothic
 * piers; to the south-east the stump of an old belfry the knights use as a lookout (scaffold top, signal fire, a bell);
 * soldiers' tents and fire pits east; on the north-west rim the moored sky barge — a plank hull with a striped wool
 * balloon roped over it, about 18 tall — with its gangplank. Paths link it all to the two bridge heads.
 *
 * <p>The links that lead here are built by this plan as well: the arrival island clapper_landing → rubble_a (chain
 * bridge), rubble_a → Last Landing (broken stone bridge) and Last Landing → chain_steps, the chain bridge that climbs
 * through the clouds. A gate of banners stands where the way up from the deep reaches clapper_landing.
 */
public final class LastLanding implements SitePlanner {

    public static final String SITE = "last_landing";
    public static final int VERSION = 2;
    static final String ISLE = "last_landing";

    static final Paths.Style PATH = new Paths.Style(new Mat[]{Mat.of("COBBLED_DEEPSLATE"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF")},
            0.55, "DIRT_PATH", new String[]{"COARSE_DIRT", "MOSS_BLOCK", "TUFF"}, Mat.of("TUFF_BRICKS"));
    static final String[] KNIGHTS = {BelfryKit.KNIGHT, BelfryKit.KNIGHT2};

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
        return 10;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        Sky sky = new Sky(ctx.model);
        long salt = ctx.seed ^ 0x1A57;
        int cx = ctx.cx(), cz = ctx.cz();
        int[] way = ctx.waystone("belfry_last_landing");
        if (way == null) way = new int[]{cx, cz};
        int y0 = sky.top(way[0], way[1]);

        // links first: everything else keeps off the decks
        Links.Built inA = Links.link(plan, sky, g, "clapper_landing", "rubble_a", "chain", 3, 3, salt + 1);
        Links.Built inB = Links.link(plan, sky, g, "rubble_a", ISLE, "stone", 4, 3, salt + 2);
        Links.Built out = Links.link(plan, sky, g, ISLE, "chain_steps", "chain", 3, 3, salt + 3);
        double[] footW = inB.spans().get(inB.spans().size() - 1).b, footE = out.spans().get(0).a;

        plaza(plan, g, way, y0, salt + 10);
        double[] seel = command(plan, g, sky, way[0], way[1] - 17, salt + 20);
        double[] qm = quartermaster(plan, g, way[0] + 22, way[1] - 2, salt + 30);
        double[] trainer = duelRing(plan, g, way[0] - 15, way[1] + 20, salt + 40);
        double[] lookout = oldBelfry(plan, g, way[0] + 19, way[1] + 21, salt + 50);
        double[] barge = barge(plan, g, sky, sky.isle(ISLE), -128, salt + 60);
        tents(plan, g, sky, way, salt + 70);

        // paths: square to every place, then out to the bridge heads and the gangplank
        double sx = way[0] + 0.5, sz = way[1] + 0.5;
        path(plan, g, sky, new double[]{sx - 12, sz + 3, (sx + footW[0]) / 2, (sz + footW[2]) / 2 + 3, footW[0], footW[2]}, 3, salt + 80);
        path(plan, g, sky, new double[]{sx + 10, sz - 7, (sx + footE[0]) / 2, (sz + footE[2]) / 2 - 2, footE[0], footE[2]}, 3, salt + 81);
        path(plan, g, sky, new double[]{sx + 13, sz, qm[0] - 3, qm[2]}, 2.5, salt + 82);
        path(plan, g, sky, new double[]{sx - 9, sz + 9, trainer[0] + 4, trainer[2] - 5}, 2.5, salt + 83);
        path(plan, g, sky, new double[]{sx + 9, sz + 9, lookout[0] - 4, lookout[2] - 4}, 2.5, salt + 84);
        path(plan, g, sky, new double[]{sx - 10, sz - 8, barge[3], barge[4]}, 2.5, salt + 85);
        path(plan, g, sky, new double[]{sx, sz - 13, seel[0], seel[2] + 6}, 3, salt + 86);
        path(plan, g, sky, new double[]{sx + 12, sz - 6, way[0] + 30, way[1] - 16}, 2, salt + 87);

        islandDressing(plan, g, sky, sky.isle(ISLE), way, salt + 90);
        arrivalGate(plan, g, sky, inA, salt + 100);
        rubbleIsle(plan, g, sky, sky.isle("rubble_a"), inA, inB, salt + 110);

        // anchors
        double ay = y0 + 1;
        plan.anchor(new BlockPlan.Anchor("square", sx - 2.5, ay, sz, Dir.WEST.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("seel", seel[0], seel[1], seel[2], Dir.SOUTH.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("quartermaster", qm[0], qm[1], qm[2], Dir.WEST.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("trainer", trainer[0], trainer[1], trainer[2], StatueKit.yaw(trainer[0], trainer[2], sx, sz), 0));
        plan.anchor(new BlockPlan.Anchor("lookout", lookout[0], lookout[1], lookout[2], StatueKit.yaw(lookout[0], lookout[2], 660, -1580), 0));
        plan.anchor(new BlockPlan.Anchor("barge", barge[0], barge[1], barge[2], StatueKit.yaw(barge[0], barge[2], sx, sz), 0));
        plan.anchor(new BlockPlan.Anchor("bridge_west", footW[0], footW[1], footW[2], StatueKit.yaw(footW[0], footW[2], sx, sz), 0));
        plan.anchor(new BlockPlan.Anchor("bridge_east", footE[0], footE[1], footE[2], StatueKit.yaw(footE[0], footE[2], 660, -1580), 0));
        SkyBridges.Span cloud = out.spans().get(out.spans().size() - 1);
        double mx = (cloud.a[0] + cloud.b[0]) / 2, mz = (cloud.a[2] + cloud.b[2]) / 2;
        plan.anchor(new BlockPlan.Anchor("cloud_bridge", footE[0] - 6, footE[1], footE[2] + 4,
                StatueKit.yaw(footE[0] - 6, footE[2] + 4, mx, mz), -8));
        // views from 60-100 out: from the west bridge (arrival) and from above on the cloud bridge looking back
        plan.anchor(new BlockPlan.Anchor("view", footW[0] - 30, footW[1] + 1, footW[2] + 10,
                StatueKit.yaw(footW[0] - 30, footW[2] + 10, sx, sz), 8));
        plan.anchor(new BlockPlan.Anchor("view_high", mx, cloud.b[1] + 2, mz, StatueKit.yaw(mx, mz, sx, sz), 18));
        infill(plan, g, sky, way, salt + 200);
        return plan;
    }

    // ------------------------------------------------------------------ helpers

    private static int top(Ground g, int x, int z) {
        return g.top(x, z);
    }

    /** Lays a path but only where an island is under it (never on the ground far below). */
    static void path(BlockPlan plan, Ground g, Sky sky, double[] pts, double width, long salt) {
        BlockPlan tmp = new BlockPlan();
        for (Map.Entry<Long, BlockSpec> e : plan.cells().entrySet()) {
            long k = e.getKey();
            tmp.set(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k), e.getValue());
        }
        Paths.lay(tmp, g, pts, width, PATH, salt);
        for (Map.Entry<Long, BlockSpec> e : tmp.cells().entrySet()) {
            long k = e.getKey();
            if (plan.cells().containsKey(k)) continue;
            int x = BlockPlan.keyX(k), z = BlockPlan.keyZ(k);
            if (sky.top(x, z) == Sky.NONE) continue;
            plan.set(x, BlockPlan.keyY(k), z, e.getValue());
        }
    }

    /** The shrine square: rings of tuff paving (r 13), four lamp posts outside the shrine clearing. */
    private static void plaza(BlockPlan plan, Ground g, int[] w, int y0, long salt) {
        for (int dx = -14; dx <= 14; dx++) {
            for (int dz = -14; dz <= 14; dz++) {
                double r = Math.hypot(dx, dz) + 0.6 * Rand.patch(salt, dx, dz, 2.0);
                if (r > 13.5) continue;
                int x = w[0] + dx, z = w[1] + dz, y = top(g, x, z);
                if (y == Sky.NONE || y < y0 - 3) continue;
                Mat m;
                double rr = Math.hypot(dx, dz);
                if (rr < 4.5) continue;                                   // the shrine pad is the shrine's own
                if (Math.abs(rr - 7.5) < 0.55) m = Mat.of("POLISHED_TUFF");
                else if (Math.abs(rr - 12.5) < 0.6) m = Mat.of("CHISELED_TUFF");
                else if (Rand.patch(salt + 1, x, z, 2.2) > 0.45) m = Mat.of("MOSSY_COBBLESTONE");
                else m = Math.floorMod((int) Math.floor(Math.atan2(dz, dx) / (Math.PI / 12)), 2) == 0 ? Mat.of("TUFF_BRICKS") : Mat.of("COBBLED_DEEPSLATE");
                plan.set(x, y, z, m.block());
                if (plan.get(x, y + 1, z) == null) plan.set(x, y + 1, z, BlockSpec.AIR);
            }
        }
        for (int k = 0; k < 4; k++) {
            int dx = (k & 1) == 0 ? -10 : 10, dz = (k & 2) == 0 ? -10 : 10;
            int x = w[0] + dx, z = w[1] + dz;
            Props.lampPost(plan, x, top(g, x, z), z, Dir.of(-dx, -dz), BelfryKit.WOOD);
        }
    }

    // ------------------------------------------------------------------ command post

    /**
     * Seel's command post: a bell shard lying on its side as a vault (lip toward the square, the narrow crown end
     * closed by a canvas wall), dark-oak posts under its edges on a stone curb, a planked floor, the war table with a
     * map lectern, chests, a bedroll, banners at the mouth. Returns the anchor {x, y, z}.
     */
    private static double[] command(BlockPlan plan, Ground g, Sky sky, int x, int z, long salt) {
        int gy = top(g, x, z);
        double R = 8.5, H = 15;
        double lipX = x + 0.5, lipZ = z + 0.5, lipY = gy + 2 + R;     // shard's top at the lip end; bell axis at gy + 2
        int axisY = gy + 2;
        // floor and curb under the footprint (the vault runs north: crown end at z - H)
        for (int a = -1; a <= (int) H; a++) {
            double v = a / H;
            double rv = R * BelfryKit.bellR(Math.max(0, Math.min(1, v)));
            for (int s = -(int) Math.ceil(rv); s <= (int) Math.ceil(rv); s++) {
                int bx = x + s, bz = z - a;
                int t = top(g, bx, bz);
                if (t == Sky.NONE) continue;
                for (int y = Math.min(t, gy) - 1; y < gy; y++) plan.set(bx, y, bz, BlockSpec.of("COBBLED_DEEPSLATE"));
                boolean curb = Math.abs(s) >= (int) Math.floor(rv * 0.97) - 0;
                plan.set(bx, gy, bz, curb ? BlockSpec.of("POLISHED_DEEPSLATE") : Rand.patch(salt, bx, bz, 2.5) > 0.4
                        ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.of("DARK_OAK_PLANKS"));
                for (int y = gy + 1; y <= gy + 11; y++) plan.setIfAbsent(bx, y, bz, BlockSpec.AIR);
            }
        }
        // the shard: 150° of the bell wall, lip to 0.9 of its height
        Sculpture s = new Sculpture();
        BelfryKit.Bell bell = new BelfryKit.Bell("bell", lipX, lipY, lipZ, 90, -90, R, H, 1.3, 150, 0.0, 0.92, salt + 1);
        bell.addTo(s);
        Voxelizer.Result vox = Voxelizer.voxelize(s, bell.skin(null), plan,
                new Voxelizer.Options(1.4, Set.of("bell"), gy + 1));
        // posts under both edges every three blocks, up to the shard's inner face
        for (int a = 1; a < (int) H; a += 3) {
            double rv = R * BelfryKit.bellR(a / H);
            for (int sd = -1; sd <= 1; sd += 2) {
                int bx = x + (int) Math.round(sd * (rv - 1.6)), bz = z - a;
                double inner = axisY + Math.sqrt(Math.max(0, (rv - 0.65) * (rv - 0.65) - (bx + 0.5 - lipX) * (bx + 0.5 - lipX)));
                for (int y = gy + 1; y < (int) Math.floor(inner); y++) {
                    if (vox.solid(bx, y, bz)) break;
                    plan.set(bx, y, bz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
                }
                plan.setIfAbsent(bx, gy + 1, bz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            }
        }
        // crown end: a canvas wall of blue and white wool stripes
        int back = z - (int) H + 1;
        double rb = R * BelfryKit.bellR((H - 1) / H);
        for (int bx = x - (int) rb; bx <= x + (int) rb; bx++) {
            double inner = axisY + Math.sqrt(Math.max(0, (rb - 0.6) * (rb - 0.6) - (bx + 0.5 - lipX) * (bx + 0.5 - lipX)));
            for (int y = gy + 1; y <= inner; y++) {
                if (vox.solid(bx, y, back)) continue;
                plan.set(bx, y, back, BlockSpec.of(Math.floorMod(bx - x, 4) < 2 ? "BLUE_WOOL" : "WHITE_WOOL"));
            }
        }
        // inside: war table (cartography table + crafting table), map lectern, chests, a bedroll, hanging lanterns
        int ty = gy + 1;
        plan.set(x, ty, z - 6, BlockSpec.of("CARTOGRAPHY_TABLE"));
        plan.set(x + 1, ty, z - 6, BlockSpec.of("CRAFTING_TABLE"));
        plan.set(x - 1, ty, z - 6, BlockSpec.of("DARK_OAK_STAIRS", "facing=east,half=top,shape=straight"));
        plan.set(x, ty, z - 4, BlockSpec.of("DARK_OAK_STAIRS", "facing=south,half=bottom,shape=straight"));
        plan.set(x, ty, z - 10, BlockSpec.of("LECTERN", "facing=south,has_book=false,powered=false"));
        plan.set(x - 4, ty, z - 11, BlockSpec.of("CHEST", "facing=east,type=single,waterlogged=false"));
        plan.set(x - 4, ty, z - 12, BlockSpec.of("BARREL", "facing=up,open=false"));
        plan.set(x + 4, ty, z - 11, BlockSpec.of("CHEST", "facing=west,type=single,waterlogged=false"));
        plan.set(x + 4, ty, z - 9, BlockSpec.of("BLUE_BED", "facing=south,occupied=false,part=head"));
        plan.set(x + 4, ty, z - 8, BlockSpec.of("BLUE_BED", "facing=south,occupied=false,part=foot"));
        plan.set(x - 3, ty, z - 7, BlockSpec.of("BLUE_CARPET"));
        plan.set(x - 2, ty, z - 8, BlockSpec.of("BLUE_CARPET"));
        for (int a : new int[]{4, 9}) {
            int hy = axisY + (int) Math.floor(R * BelfryKit.bellR(a / H)) - 2;
            for (int y = hy; y > hy - 2; y--) plan.set(x, y, z - a, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(x, hy - 2, z - a, BlockSpec.of("LANTERN", "hanging=true"));
        }
        // banners either side of the mouth and the order's standard in front
        for (int sd = -1; sd <= 1; sd += 2) {
            int bx = x + sd * 7, bz = z + 2;
            Camp.bannerPole(plan, bx, top(g, bx, bz), bz, 6, KNIGHTS[sd < 0 ? 0 : 1], 0, BelfryKit.WOOD);
        }
        Camp.firePit(plan, x - 11, top(g, x - 11, z - 4), z - 4, Dir.EAST, BelfryKit.WOOD, salt + 5);
        return new double[]{x + 0.5, ty, z - 5 + 0.5};
    }

    // ------------------------------------------------------------------ quartermaster

    /** The quartermaster's stall facing the square (west): a canvas ridge on posts, counters, racks, bell pieces. */
    private static double[] quartermaster(BlockPlan plan, Ground g, int x, int z, long salt) {
        int gy = top(g, x, z);
        // level pad
        for (int dx = -4; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int bx = x + dx, bz = z + dz, t = top(g, bx, bz);
                for (int y = Math.min(t, gy) - 1; y < gy; y++) plan.set(bx, y, bz, BlockSpec.of("COBBLED_DEEPSLATE"));
                plan.set(bx, gy, bz, BlockSpec.of(Rand.patch(salt, bx, bz, 2) > 0.3 ? "SPRUCE_PLANKS" : "DARK_OAK_PLANKS"));
                for (int y = gy + 1; y <= gy + 6; y++) plan.setIfAbsent(bx, y, bz, BlockSpec.AIR);
            }
        }
        Camp.ridgeTent(plan, x + 1, gy, z, Dir.WEST, 9, 3, Camp.CANVAS_GREY, BelfryKit.WOOD, salt + 1);
        // counter along the open front: barrels, a crate, a trapdoor top
        int fx = x - 3;
        for (int dz = -3; dz <= 3; dz++) {
            int bz = z + dz;
            BlockSpec b = switch (Math.floorMod(dz, 3)) {
                case 0 -> BlockSpec.of("BARREL", "facing=west,open=false");
                case 1 -> BlockSpec.of("SPRUCE_PLANKS");
                default -> BlockSpec.of("CHEST", "facing=west,type=single,waterlogged=false");
            };
            if (dz == 0) continue;      // gap behind the counter
            plan.set(fx, gy + 1, bz, b);
            if (dz % 2 == 0) plan.set(fx, gy + 2, bz, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=west,half=bottom,open=false"));
        }
        // weapons on the back wall: spears (waxed rods), banners
        for (int dz = -2; dz <= 2; dz++) {
            plan.set(x + 4, gy + 1, z + dz, BlockSpec.of("WAXED_LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
            if (dz % 2 == 0) plan.set(x + 3, gy + 2, z + dz, BlockSpec.of(KNIGHTS[Math.floorMod(dz / 2, 2)] + "_WALL_BANNER", "facing=west"));
        }
        Props.stack(plan, x + 3, gy + 1, z - 4, Dir.SOUTH, salt + 2);
        Props.stack(plan, x - 1, gy + 1, z + 5, Dir.EAST, salt + 3);
        // bell pieces on plinths in front of the stall
        Sculpture s = new Sculpture();
        int[][] bits = {{-6, -3}, {-7, 1}, {-6, 4}};
        Skin skin = null;
        for (int i = 0; i < bits.length; i++) {
            int bx = x + bits[i][0], bz = z + bits[i][1], t = top(g, bx, bz);
            plan.set(bx, t + 1, bz, BlockSpec.of("POLISHED_TUFF"));
            double r = 2.0 + Rand.u(salt + 4, i) * 0.8;
            BelfryKit.Bell piece = new BelfryKit.Bell("bell" + i, bx + 0.5, t + 2.0, bz + 0.5, Rand.u(salt + 5, i) * 360,
                    12 + Rand.u(salt + 6, i) * 30, r, r * 1.6, 0.9, 70 + Rand.u(salt + 7, i) * 40, 0.0, 0.6, salt + 8 + i);
            piece.addTo(s);
            skin = piece.skin(skin);
        }
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.0, Set.of("bell0", "bell1", "bell2"), gy + 1));
        Props.wallLantern(plan, x - 3, gy + 4, z + 4, Dir.WEST, BelfryKit.WOOD);
        return new double[]{x - 1.5, gy + 1, z + 0.5};
    }

    // ------------------------------------------------------------------ duel ring

    /** The duel ring: a sand-and-gravel circle (r 7) in a curb, nine snapped gothic piers round it, a pell and a rack. */
    private static double[] duelRing(BlockPlan plan, Ground g, int x, int z, long salt) {
        int gy = top(g, x, z);
        Cathedral.Style st = Cathedral.BELFRY;
        for (int dx = -11; dx <= 11; dx++) {
            for (int dz = -11; dz <= 11; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > 11) continue;
                int bx = x + dx, bz = z + dz, t = top(g, bx, bz);
                if (t == Sky.NONE || Math.abs(t - gy) > 3) continue;
                for (int y = Math.min(t, gy) - 1; y < gy; y++) plan.set(bx, y, bz, BlockSpec.of("TUFF"));
                String m;
                if (r < 6.6) m = Rand.patch(salt, bx, bz, 1.8) > 0.25 ? "GRAVEL" : "PACKED_MUD";
                else if (r < 7.6) m = "POLISHED_TUFF";
                else m = Rand.patch(salt + 1, bx, bz, 2) > 0.2 ? "MOSSY_COBBLESTONE" : "TUFF_BRICKS";
                plan.set(bx, gy, bz, BlockSpec.of(m));
                if (r < 9) for (int y = gy + 1; y <= gy + 4; y++) plan.setIfAbsent(bx, y, bz, BlockSpec.AIR);
            }
        }
        for (int k = 0; k < 9; k++) {
            double a = Math.toRadians(k * 40 + 10);
            int px = x + (int) Math.round(Math.cos(a) * 9), pz = z + (int) Math.round(Math.sin(a) * 9);
            boolean whole = k == 2 || k == 6;
            Cathedral.pier(plan, px, pz, gy + 1, gy + (whole ? 9 : 6), st, !whole, salt + 2 + k);
            if (whole) plan.set(px, gy + 11, pz, BlockSpec.of("LANTERN", "hanging=false"));
        }
        Camp.pell(plan, x + 3, gy, z + 3, Dir.NORTH);
        Camp.pell(plan, x - 4, gy, z + 2, Dir.EAST);
        // a weapon rack on the outside (toward the square) and a bench
        for (int i = 0; i < 4; i++) {
            plan.set(x + 10, gy + 1, z - 6 + i, BlockSpec.of(i == 0 || i == 3 ? "STRIPPED_DARK_OAK_LOG" : "WAXED_LIGHTNING_ROD",
                    i == 0 || i == 3 ? "axis=y" : "facing=up,powered=false,waterlogged=false"));
        }
        plan.set(x + 10, gy + 2, z - 6, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
        plan.set(x + 10, gy + 2, z - 3, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=z"));
        plan.set(x + 10, gy + 2, z - 5, BlockSpec.of("DARK_OAK_SLAB", "type=bottom"));
        plan.set(x + 10, gy + 2, z - 4, BlockSpec.of("DARK_OAK_SLAB", "type=bottom"));
        Props.bench(plan, x - 9, gy + 1, z - 5, Dir.EAST, Dir.SOUTH, 3, BelfryKit.WOOD);
        BelfryKit.drum(plan, x - 2, gy + 1, z + 10, Dir.EAST, 4, st.dress());
        return new double[]{x + 0.5, gy + 1, z - 7.5};
    }

    // ------------------------------------------------------------------ old belfry stump

    /**
     * The stump of an old belfry tower (7×7, ragged top at about 14): stepped corner buttresses, a lancet each face, a
     * door to the square. The knights floored the top with planks, put up a rail and a timber bell frame with a bell,
     * and a signal fire. A ladder runs up inside. Returns the lookout anchor.
     */
    private static double[] oldBelfry(BlockPlan plan, Ground g, int x, int z, long salt) {
        Cathedral.Style st = Cathedral.BELFRY;
        int gy = top(g, x, z);
        int h = 14, half = 3;
        int deck = gy + h;
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                int bx = x + dx, bz = z + dz;
                boolean wall = Math.abs(dx) == half || Math.abs(dz) == half;
                int t = top(g, bx, bz);
                for (int y = Math.min(t, gy) - 2; y < gy; y++) plan.set(bx, y, bz, st.foot().block());
                plan.set(bx, gy, bz, wall ? st.foot().block() : st.floor()[0].block());
                int wallTop = deck + (wall ? Cathedral.ragged(salt, dx * 7 + dz * 3, 4, 0.7) : 0);
                for (int y = gy + 1; y <= (wall ? wallTop : deck - 1); y++) {
                    plan.set(bx, y, bz, wall ? Cathedral.stone(st, bx, y, bz, gy, salt).block() : BlockSpec.AIR);
                }
                if (!wall) plan.set(bx, deck, bz, Rand.patch(salt + 1, bx, bz, 2) > 0.3 ? BlockSpec.of("SPRUCE_PLANKS") : BlockSpec.of("DARK_OAK_PLANKS"));
            }
        }
        for (Dir d : Dir.values()) {
            Dir along = d.cw(1);
            int fx = x + d.dx * half - along.dx, fz = z + d.dz * half - along.dz;
            if (d == Dir.WEST) {
                // door toward the square
                gg.resona.zone.build.kit.Arches.opening(plan, fx, gy + 1, fz, along, 3, 4, gg.resona.zone.build.kit.Arches.Profile.POINTED, st.dress());
            } else {
                Cathedral.lancet(plan, fx, gy + 6, fz, along, d, 3, 5, st.glass()[d.ordinal() % 2], st, true, salt + 2);
            }
            // corner buttresses
            int cxx = x + d.dx * (half + 1) + along.dx * half, czz = z + d.dz * (half + 1) + along.dz * half;
            Cathedral.buttress(plan, g, cxx, czz, gy + 1, deck - 2, d, 2, st, false, salt + 3 + d.ordinal());
        }
        // ladder inside the east wall
        for (int y = gy + 1; y <= deck; y++) plan.set(x + half - 1, y, z, BlockSpec.of("LADDER", "facing=west,waterlogged=false"));
        plan.set(x + half - 1, deck, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=west,half=top,open=false"));
        // rail on the top where the wall fell low
        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                if (Math.abs(dx) != half && Math.abs(dz) != half) continue;
                int bx = x + dx, bz = z + dz;
                if (plan.get(bx, deck + 1, bz) == null) plan.set(bx, deck + 1, bz, BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
        // timber bell frame and bell, signal fire
        int fy = deck + 1;
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int y = fy; y <= fy + 3; y++) plan.set(x + sd, y, z - 1, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
        }
        plan.set(x - 1, fy + 4, z - 1, BlockSpec.of("DARK_OAK_LOG", "axis=x"));
        plan.set(x, fy + 4, z - 1, BlockSpec.of("DARK_OAK_LOG", "axis=x"));
        plan.set(x + 1, fy + 4, z - 1, BlockSpec.of("DARK_OAK_LOG", "axis=x"));
        plan.set(x, fy + 5, z - 1, BlockSpec.of("DARK_OAK_SLAB", "type=bottom"));
        plan.set(x, fy + 3, z - 1, BlockSpec.of("BELL", "attachment=ceiling,facing=north,powered=false"));
        plan.set(x - 1, fy, z + 1, BlockSpec.of("CAMPFIRE", "facing=north,lit=true,signal_fire=false,waterlogged=false"));
        return new double[]{x + 1.5, fy, z + 1.5};
    }

    // ------------------------------------------------------------------ sky barge

    /**
     * The moored sky barge on the rim at {@code bearing} (degrees, 0 = east): a plank hull 20 long, 7 wide, its bow
     * out over the void and its stern over the rim, a deck with a little stern cabin, a mast, a striped wool balloon
     * (white and blue gores, grey patches) roped to the gunwales, two mooring lines to stone bollards on the island,
     * an anchor hanging off the bow and a gangplank from the island to the deck. Returns {anchorX, deckY, anchorZ,
     * gangplankFootX, gangplankFootZ}.
     */
    private static double[] barge(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, double bearing, long salt) {
        double reach = sky.reach(is, bearing);
        double hx = Math.cos(Math.toRadians(bearing)), hz = Math.sin(Math.toRadians(bearing));
        double px = -hz, pz = hx;
        double mid = reach + 3;                                   // hull centre: just past the rim
        double ccx = is.x() + hx * mid, ccz = is.z() + hz * mid;
        int rimTop = sky.top((int) Math.floor(is.x() + hx * (reach - 2)), (int) Math.floor(is.z() + hz * (reach - 2)));
        int deckY = rimTop + 3;
        double L = 10, B = 3.6, D = 4.2;
        // hull: an ellipsoid cut flat at the deck, a keel blade under it
        Sculpture s = new Sculpture();
        Sdf hull = (x, y, z) -> {
            double dx = x - ccx, dz = z - ccz;
            double u = dx * hx + dz * hz, w = dx * px + dz * pz, v = y - (deckY + 0.6);
            double e = Math.sqrt(u * u / (L * L) + w * w / (B * B) + (v < 0 ? v * v / (D * D) : 0)) - 1;
            double upd = v - 0.0;                                       // flat at the deck line
            return Math.max(e * Math.min(L, B), upd);
        };
        double[] box = {ccx - L - 2, deckY - D - 3, ccz - L - 2, ccx + L + 2, deckY + 2, ccz + L + 2};
        s.add("hull", hull, box, 0);
        Sdf keel = (x, y, z) -> {
            double dx = x - ccx, dz = z - ccz;
            double u = dx * hx + dz * hz, w = dx * px + dz * pz, v = y - deckY;
            return Math.max(Math.abs(w) - 0.5, Math.max(Math.abs(u) - L * 0.8, Math.max(-(v + D + 1.0), v + D * 0.6 - 0.2 * Math.abs(u))));
        };
        s.add("keel", keel, box, 0);
        Skin skin = c -> {
            if (c.part.equals("keel")) return Mat.of("STRIPPED_DARK_OAK_WOOD", null, null, null);
            double p = Rand.patch(salt + 1, c.x, c.y, c.z, 2.4);
            if (c.y >= deckY) return Mat.of("STRIPPED_SPRUCE_WOOD", null, null, null);   // gunwale cap
            if (c.y == deckY - 2) return Mat.of("STRIPPED_DARK_OAK_WOOD", null, null, null);   // wale
            return p > 0.35 ? Mat.of("SPRUCE_PLANKS") : Mat.of("DARK_OAK_PLANKS");
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.3, Set.of("keel"), deckY - 12));
        // deck planks inside the gunwale, a rail of fences on the gunwale
        int R = (int) Math.ceil(L + 1);
        List<int[]> rail = new ArrayList<>();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = (int) Math.floor(ccx) + dx, z = (int) Math.floor(ccz) + dz;
                double u = x + 0.5 - ccx, w = z + 0.5 - ccz;
                double uu = u * hx + w * hz, ww = u * px + w * pz;
                double e = Math.sqrt(uu * uu / (L * L) + ww * ww / (B * B));
                if (e > 1.02) continue;
                if (e > 0.82) {
                    rail.add(new int[]{x, z});
                    continue;
                }
                plan.set(x, deckY, z, Rand.patch(salt + 2, x, z, 2.0) > 0.3 ? BlockSpec.of("SPRUCE_SLAB", "type=top,waterlogged=false")
                        : BlockSpec.of("DARK_OAK_SLAB", "type=top,waterlogged=false"));
                for (int y = deckY + 1; y <= deckY + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        for (int[] r : rail) {
            if (vox.solid(r[0], deckY, r[1]) || plan.get(r[0], deckY, r[1]) != null) plan.setIfAbsent(r[0], deckY + 1, r[1], BlockSpec.of("DARK_OAK_FENCE"));
        }
        // stern cabin (over the rim end): 4 × 5 planks box with a slab roof, a door forward
        double sU = -L * 0.55;
        int cx0 = (int) Math.floor(ccx + hx * sU), cz0 = (int) Math.floor(ccz + hz * sU);
        Dir fwd = Dir.of(hx, hz), side = fwd.cw(1);
        for (int a = -2; a <= 1; a++) {
            for (int c = -2; c <= 2; c++) {
                int x = cx0 + fwd.dx * a + side.dx * c, z = cz0 + fwd.dz * a + side.dz * c;
                boolean wall = a == -2 || a == 1 || Math.abs(c) == 2;
                for (int y = deckY + 1; y <= deckY + 3; y++) {
                    boolean corner = Math.abs(c) == 2 && (a == -2 || a == 1);
                    BlockSpec b;
                    if (!wall) b = BlockSpec.AIR;
                    else if (corner) b = BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y");
                    else if (y == deckY + 2 && Math.abs(c) == 2 && a == 0) b = BlockSpec.of("GLASS_PANE");
                    else b = BlockSpec.of("SPRUCE_PLANKS");
                    plan.set(x, y, z, b);
                }
                plan.set(x, deckY + 4, z, BlockSpec.of("DARK_OAK_SLAB", "type=bottom,waterlogged=false"));
            }
        }
        int dX = cx0 + fwd.dx, dZ = cz0 + fwd.dz;
        plan.set(dX, deckY + 1, dZ, BlockSpec.of("SPRUCE_DOOR", "facing=" + fwd.id() + ",half=lower,hinge=left,open=false,powered=false"));
        plan.set(dX, deckY + 2, dZ, BlockSpec.of("SPRUCE_DOOR", "facing=" + fwd.id() + ",half=upper,hinge=left,open=false,powered=false"));
        plan.set(cx0, deckY + 1, cz0, BlockSpec.of("BARREL", "facing=up,open=false"));
        Props.wallLantern(plan, cx0 + fwd.dx * 1, deckY + 3, cz0 + fwd.dz * 1, fwd, BelfryKit.WOOD);
        // mast and balloon
        double mU = L * 0.15;
        int mx = (int) Math.floor(ccx + hx * mU), mz = (int) Math.floor(ccz + hz * mU);
        for (int y = deckY; y <= deckY + 7; y++) plan.set(mx, y, mz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        double by = deckY + 12.5, bL = 9.5, bR = 4.6;
        Sculpture bs = new Sculpture();
        Sdf balloon = (x, y, z) -> {
            double dx = x - (ccx + hx * mU * 0.5), dz = z - (ccz + hz * mU * 0.5);
            double u = dx * hx + dz * hz, w = dx * px + dz * pz, v = y - by;
            double taper = u > 0 ? 1 - 0.12 * (u / bL) : 1;
            return (Math.sqrt(u * u / (bL * bL) + (w * w + v * v) / (bR * bR * taper * taper)) - 1) * bR;
        };
        bs.add("balloon", balloon, new double[]{ccx - bL - 3, by - bR - 2, ccz - bL - 3, ccx + bL + 3, by + bR + 2, ccz + bL + 3}, 0);
        Skin bskin = c -> {
            double dx = c.x + 0.5 - ccx, dz = c.z + 0.5 - ccz;
            double w = dx * px + dz * pz, v = c.y + 0.5 - by;
            double ang = Math.atan2(v, w);
            if (Rand.patch(salt + 3, c.x, c.y, c.z, 2.0) > 0.62) return Mat.of("LIGHT_GRAY_WOOL", null, null, null);
            int gore = Math.floorMod((int) Math.floor(ang / (Math.PI / 5)), 2);
            if (Math.abs(dx * hx + dz * hz) > bL * 0.86) return Mat.of("BLUE_WOOL", null, null, null);
            return Mat.of(gore == 0 ? "WHITE_WOOL" : "BLUE_WOOL", null, null, null);
        };
        Voxelizer.voxelize(bs, bskin, plan, new Voxelizer.Options(1.2, Set.of(), deckY + 4));
        // rigging: from the balloon's lower flank to the gunwale, both sides, three per side
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int k = -1; k <= 1; k++) {
                double u = k * L * 0.45;
                double gx = ccx + hx * u + px * sd * (B - 0.6), gz = ccz + hz * u + pz * sd * (B - 0.6);
                double tx = ccx + hx * (u * 0.9 + mU * 0.5) + px * sd * (bR * 0.75), tz = ccz + hz * (u * 0.9 + mU * 0.5) + pz * sd * (bR * 0.75);
                List<double[]> pts = List.of(new double[]{gx, deckY + 1.5, gz}, new double[]{tx, by - bR * 0.62, tz});
                for (int[] c : SkyBridges.line6(pts)) plan.setIfAbsent(c[0], c[1], c[2], BlockSpec.of("DARK_OAK_FENCE"));
            }
        }
        // spar from the mast top to the balloon belly
        for (int y = deckY + 8; y <= (int) (by - bR + 0.5); y++) plan.setIfAbsent(mx, y, mz, BlockSpec.of("DARK_OAK_FENCE"));
        // mooring: two lines from bollards on the island to the stern quarters
        for (int sd = -1; sd <= 1; sd += 2) {
            double bxw = is.x() + hx * (reach - 5) + px * sd * 6, bzw = is.z() + hz * (reach - 5) + pz * sd * 6;
            int bx = (int) Math.floor(bxw), bz = (int) Math.floor(bzw), bt = sky.top(bx, bz);
            if (bt == Sky.NONE) continue;
            plan.set(bx, bt + 1, bz, BlockSpec.of("POLISHED_DEEPSLATE"));
            plan.set(bx, bt + 2, bz, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            double sxw = ccx + hx * (-L * 0.75) + px * sd * (B * 0.7), szw = ccz + hz * (-L * 0.75) + pz * sd * (B * 0.7);
            List<double[]> pts = List.of(new double[]{bx + 0.5, bt + 2.5, bz + 0.5}, new double[]{sxw, deckY + 1.5, szw});
            for (int[] c : SkyBridges.line6(pts)) plan.setIfAbsent(c[0], c[1], c[2], BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        // anchor on a chain off the bow
        int ax = (int) Math.floor(ccx + hx * (L - 1.5)), az = (int) Math.floor(ccz + hz * (L - 1.5));
        for (int y = deckY - 1; y >= deckY - 9; y--) plan.setIfAbsent(ax, y, az, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(ax, deckY - 10, az, BlockSpec.of("ANVIL", "facing=" + side.id()));
        // gangplank: from the island (4 in from the rim, on the centre line off the stern quarter) up to the deck
        double gU = -L * 0.2;
        double gxa = ccx + hx * gU + px * (B + 1.2), gza = ccz + hz * gU + pz * (B + 1.2);
        double[] foot = null;
        for (double r = 2; r < 16; r += 0.5) {
            double fx = gxa - hx * r, fz = gza - hz * r;
            int t = sky.top((int) Math.floor(fx), (int) Math.floor(fz));
            if (t != Sky.NONE && t >= rimTop - 2) {
                foot = new double[]{fx, t + 1, fz};
                break;
            }
        }
        if (foot == null) foot = new double[]{gxa - hx * 6, rimTop + 1, gza - hz * 6};
        double[] onDeck = {ccx + hx * gU + px * (B - 1.5), deckY + 0.5, ccz + hz * gU + pz * (B - 1.5)};
        SkyBridges.Span plank = SkyBridges.chain(plan, foot, onDeck, 1, 0, new SkyBridges.ChainStyle(Mat.of("SPRUCE_PLANKS"), Mat.of("DARK_OAK_PLANKS"),
                "STRIPPED_SPRUCE_LOG", "SPRUCE_FENCE", "SPRUCE_FENCE", "IRON_CHAIN", "STRIPPED_DARK_OAK_LOG", "DARK_OAK_FENCE", "LANTERN"), salt + 4);
        BelfryKit.abut(plan, sky, plank, salt + 5);
        return new double[]{ccx, deckY + 1, ccz, foot[0], foot[2]};
    }

    // ------------------------------------------------------------------ tents

    /** Soldiers' tents east and south of the square, with fire pits, firewood and crates between them. */
    private static void tents(BlockPlan plan, Ground g, Sky sky, int[] w, long salt) {
        int[][] ridge = {{30, -14, 0}, {33, -5, 0}, {27, 10, 1}, {6, 31, 2}, {14, 34, 2}, {-28, -6, 3}};
        Dir[] doors = {Dir.WEST, Dir.WEST, Dir.NORTH, Dir.NORTH};
        for (int i = 0; i < ridge.length; i++) {
            int x = w[0] + ridge[i][0], z = w[1] + ridge[i][1];
            if (!clear(plan, g, sky, x, z, 4)) continue;
            int gy = g.top(x, z);
            Dir along = doors[ridge[i][2]];
            Camp.ridgeTent(plan, x, gy, z, along, 5, 2, i % 2 == 0 ? Camp.CANVAS_WHITE : Camp.CANVAS_GREY, BelfryKit.WOOD, salt + i);
            plan.setIfAbsent(x - along.dx, gy + 1, z - along.dz, BlockSpec.of(i % 2 == 0 ? "BLUE_CARPET" : "LIGHT_GRAY_CARPET"));
        }
        int[][] round = {{16, -27}, {-26, 8}};
        for (int i = 0; i < round.length; i++) {
            int x = w[0] + round[i][0], z = w[1] + round[i][1];
            if (!clear(plan, g, sky, x, z, 5)) continue;
            Camp.roundTent(plan, x, g.top(x, z), z, 3.4, true, Dir.of(-round[i][0], -round[i][1]), Camp.CANVAS_WHITE, BelfryKit.WOOD, salt + 20 + i);
        }
        int[][] fires = {{24, -4}, {12, 25}};
        for (int i = 0; i < fires.length; i++) {
            int x = w[0] + fires[i][0], z = w[1] + fires[i][1];
            if (!clear(plan, g, sky, x, z, 3)) continue;
            Camp.firePit(plan, x, g.top(x, z), z, Dir.NORTH, BelfryKit.WOOD, salt + 30 + i);
        }
        int[][] stacks = {{36, -10}, {31, 4}, {18, 30}, {-22, -12}};
        for (int i = 0; i < stacks.length; i++) {
            int x = w[0] + stacks[i][0], z = w[1] + stacks[i][1];
            if (!clear(plan, g, sky, x, z, 2)) continue;
            if (i % 2 == 0) Props.stack(plan, x, g.top(x, z) + 1, z, Dir.SOUTH, salt + 40 + i);
            else Props.firewood(plan, x, g.top(x, z) + 1, z, Dir.EAST, 3, salt + 40 + i);
        }
    }

    /** The last garrison's quarters: slate-roofed stone cottages, more tents and stores round the square. */
    private static void infill(BlockPlan plan, Ground g, Sky sky, int[] way, long salt) {
        Infill f = new Infill(plan, g, way[0], way[1], 56, way, salt, (x, z) -> {
            for (int dx = -5; dx <= 5; dx += 5) for (int dz = -5; dz <= 5; dz += 5) if (sky.top(x + dx, z + dz) == Sky.NONE) return false;
            return true;
        });
        House.Trim trim = new House.Trim(BelfryKit.WOOD, new String[]{"COBBLED_DEEPSLATE", "TUFF", "TUFF_BRICKS", "POLISHED_TUFF"},
                "COBBLED_DEEPSLATE", "LANTERN", null, new String[]{"POTTED_BLUE_ORCHID", "POTTED_CORNFLOWER", "POTTED_WHITE_TULIP"});
        String[] walls = {"CALCITE", "TUFF_BRICKS", "CALCITE", "POLISHED_TUFF"};
        f.houses(9, new int[][]{{9, 8}, {8, 7}, {10, 7}}, 2, 2, 3, "COBBLED_DEEPSLATE",
                (pts, s) -> path(plan, g, sky, pts, 2, s), (x0, z0, w, d, G, door, i, s) -> {
                    Mat wall = Mat.of(walls[i % walls.length]);
                    Mat tile = Mat.of(i % 3 == 1 ? "DARK_PRISMARINE" : "DEEPSLATE_TILES");
                    House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, G, i % 3 == 0 ? 2 : 1, door, Roofs.tile(tile, wall), wall,
                            "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "DARK_OAK_PLANKS", false, i % 2, i % 4 == 2 ? House.Fit.SHELTER : House.Fit.HOME, s, trim));
                    return new int[]{b.frontX(), b.frontZ()};
                });
        f.scatter(5, 4, 13, 16, 2, (x, y, z, i, s) -> Camp.roundTent(plan, x, y, z, 3.0, i % 2 == 0, Dir.of(way[0] - x, way[1] - z),
                i % 2 == 0 ? Camp.CANVAS_WHITE : Camp.CANVAS_GREY, BelfryKit.WOOD, s));
        f.scatter(8, 2, 12, 20, 2, (x, y, z, i, s) -> BelfryKit.windTree(plan, x, y, z, 4 + i % 3, 15 + 5 * (i % 4), s));
        f.scatter(18, 2, 8, 12, 0, (x, y, z, i, s) -> {
            switch (i % 4) {
                case 0 -> Props.stack(plan, x, y + 1, z, Dir.EAST, s);
                case 1 -> Camp.pell(plan, x, y, z, Dir.SOUTH);
                case 2 -> Props.firewood(plan, x - 1, y + 1, z, Dir.EAST, 3, s);
                default -> Props.bench(plan, x, y + 1, z, Dir.SOUTH, Dir.EAST, 2, BelfryKit.WOOD);
            }
        });
        f.scatter(12, 1, 12, 3, 1, (x, y, z, i, s) -> Props.lampPost(plan, x, y + 1, z, Dir.values()[i % 4], BelfryKit.WOOD));
    }

    /** Whether a square of half-size r round (x, z) is on the island, roughly level and free of plan cells. */
    static boolean clear(BlockPlan plan, Ground g, Sky sky, int x, int z, int r) {
        int t0 = sky.top(x, z);
        if (t0 == Sky.NONE) return false;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int t = sky.top(x + dx, z + dz);
                if (t == Sky.NONE || Math.abs(t - t0) > 2) return false;
                if (plan.get(x + dx, t + 1, z + dz) != null || plan.get(x + dx, t, z + dz) != null) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ island

    /** Wind-bent trees on the outer ring, rubble and drums, pale moss off the rim's underside. */
    private static void islandDressing(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, int[] way, long salt) {
        double[][] trees = {{-40, 18}, {-34, 30}, {38, 26}, {44, -20}, {-12, -44}, {24, -40}, {-46, -8}, {8, 46}};
        for (int i = 0; i < trees.length; i++) {
            int x = (int) Math.floor(is.x() + trees[i][0]), z = (int) Math.floor(is.z() + trees[i][1]);
            if (!clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.windTree(plan, x, sky.top(x, z), z, 4 + (int) (Rand.u(salt, i) * 3), 20 + Rand.u(salt + 1, i) * 30, salt + 2 + i);
        }
        Mat[] stones = {Mat.of("TUFF_BRICKS"), Mat.of("CRACKED_DEEPSLATE_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("TUFF")};
        double[][] heaps = {{-20, -30, 3.5}, {36, 18, 3}, {-36, -22, 2.5}, {30, 36, 2.5}};
        for (int i = 0; i < heaps.length; i++) {
            int x = (int) Math.floor(is.x() + heaps[i][0]), z = (int) Math.floor(is.z() + heaps[i][1]);
            if (!clear(plan, g, sky, x, z, 2)) continue;
            BelfryKit.rubble(plan, g, x + 0.5, z + 0.5, heaps[i][2], stones, salt + 20 + i);
        }
        mossRim(plan, sky, is, salt + 40);
    }

    /** Pale moss hanging off the island's underside along the rim, in damp patches. */
    static void mossRim(BlockPlan plan, Sky sky, Sky.Isle is, long salt) {
        int R = (int) Math.ceil(is.r() * 1.3);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = (int) Math.floor(is.x()) + dx, z = (int) Math.floor(is.z()) + dz;
                if (!is.id().equals(sky.isle(x, z))) continue;
                boolean rim = false;
                for (Dir d : Dir.values()) if (sky.top(x + d.dx * 2, z + d.dz * 2) == Sky.NONE) rim = true;
                if (!rim) continue;
                double p = Rand.patch(salt, x, z, 3.0);
                if (p < 0.15) continue;
                int b = sky.bottom(x, z);
                BelfryKit.hangMoss(plan, x, b - 1, z, 1 + (int) (Rand.u(salt + 1, x, z) * (p > 0.45 ? 5 : 2)));
            }
        }
    }

    // ------------------------------------------------------------------ arrival

    /**
     * The first gate on clapper_landing at the head of the chain bridge: a broken pointed arch of tuff over the path,
     * knight banners, two stone lanterns, a guard fire with a bedroll.
     */
    private static void arrivalGate(BlockPlan plan, Ground g, Sky sky, Links.Built in, long salt) {
        SkyBridges.Span first = in.spans().get(0);
        double fx = first.a[0], fz = first.a[2];
        double dx = first.b[0] - fx, dz = first.b[2] - fz, l = Math.hypot(dx, dz);
        dx /= l;
        dz /= l;
        // gate 7 blocks back from the bridge foot, toward the island centre
        int gx = (int) Math.floor(fx - dx * 7), gz = (int) Math.floor(fz - dz * 7);
        int gy = sky.top(gx, gz);
        if (gy == Sky.NONE) return;
        Dir along = Dir.of(dx, dz), across = along.cw(1);
        Cathedral.Style st = Cathedral.BELFRY;
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int k = 0; k <= 1; k++) {
                int px = gx + across.dx * sd * (3 + k), pz = gz + across.dz * sd * (3 + k);
                int pt = sky.top(px, pz);
                if (pt == Sky.NONE) continue;
                int h = sd < 0 ? 9 : 5 + k;     // the right jamb broke lower
                for (int y = Math.min(pt, gy) - 1; y <= gy + h; y++) plan.set(px, y, pz, Cathedral.stone(st, px, y, pz, gy, salt).block());
            }
        }
        // the surviving half of the arch head on the left jamb
        for (int k = 0; k <= 3; k++) {
            int ax = gx + across.dx * (-3 + k), az = gz + across.dz * (-3 + k);
            int ay = gy + 9 + (k < 2 ? 1 : 0) + (k == 0 ? 1 : 0);
            plan.set(ax, ay, az, (k == 3 ? st.cracked() : st.dress()).block());
            if (k > 0) plan.setIfAbsent(ax, ay - 1, az, st.trim().stairs(across, true));
        }
        plan.set(gx + across.dx * -3, gy + 12, gz + across.dz * -3, Cathedral.BELFRY.trim().slab(false));
        for (int sd = -1; sd <= 1; sd += 2) {
            int bx = gx + across.dx * sd * 6, bz = gz + across.dz * sd * 6;
            int bt = sky.top(bx, bz);
            if (bt != Sky.NONE) Camp.bannerPole(plan, bx, bt, bz, 6, KNIGHTS[sd < 0 ? 0 : 1], 0, BelfryKit.WOOD);
            int lx = gx + across.dx * sd * 2 - along.dx * 2, lz = gz + across.dz * sd * 2 - along.dz * 2;
            int lt = sky.top(lx, lz);
            if (lt != Sky.NONE) {
                plan.set(lx, lt + 1, lz, BlockSpec.of("POLISHED_TUFF_WALL"));
                plan.set(lx, lt + 2, lz, BlockSpec.of("LANTERN", "hanging=false"));
            }
        }
        // guard fire off to the side
        int ox = gx - along.dx * 6 + across.dx * 7, oz = gz - along.dz * 6 + across.dz * 7;
        if (clear(plan, g, sky, ox, oz, 3)) Camp.firePit(plan, ox, sky.top(ox, oz), oz, along, BelfryKit.WOOD, salt + 1);
        plan.anchor(new BlockPlan.Anchor("arrival", gx - along.dx * 3 + 0.5, gy + 1, gz - along.dz * 3 + 0.5, along.yaw(), 0));
    }

    /** rubble_a: the stump of a fallen pinnacle lying across the islet, rubble round it, a tree. */
    private static void rubbleIsle(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, Links.Built inA, Links.Built inB, long salt) {
        double[] a = inA.spans().get(inA.spans().size() - 1).b, b = inB.spans().get(0).a;
        // walk between the two bridge feet
        path(plan, g, sky, new double[]{a[0], a[2], b[0], b[2]}, 2.5, salt);
        double mx = (a[0] + b[0]) / 2, mz = (a[2] + b[2]) / 2;
        double dx = b[0] - a[0], dz = b[2] - a[2], l = Math.max(1, Math.hypot(dx, dz));
        int px = (int) Math.floor(mx - dz / l * 6), pz = (int) Math.floor(mz + dx / l * 6);
        int pt = sky.top(px, pz);
        if (pt != Sky.NONE) {
            Cathedral.Style st = Cathedral.BELFRY;
            // a toppled pinnacle: a short square shaft lying along the walk, its finial pointing off the islet
            Dir along = Dir.of(dx, dz);
            for (int k = 0; k < 6; k++) {
                for (int w = 0; w <= 1; w++) {
                    int x = px + along.dx * k + along.cw(1).dx * w, z = pz + along.dz * k + along.cw(1).dz * w;
                    int t = sky.top(x, z);
                    if (t == Sky.NONE) continue;
                    plan.set(x, t + 1, z, Cathedral.stone(st, x, t + 1, z, t - 3, salt).block());
                    if (k < 4) plan.set(x, t + 2, z, Cathedral.stone(st, x, t + 2, z, t - 3, salt).block());
                }
            }
            int fx = px + along.dx * 6, fz = pz + along.dz * 6, ft = sky.top(fx, fz);
            if (ft != Sky.NONE) {
                plan.set(fx, ft + 1, fz, st.dress().block());
                plan.set(fx + along.dx, ft + 1, fz + along.dz, BlockSpec.of("WAXED_OXIDIZED_LIGHTNING_ROD", "facing=" + along.id() + ",powered=false,waterlogged=false"));
            }
            BelfryKit.rubble(plan, g, px + 0.5 - along.dx * 2, pz + 0.5 - along.dz * 2, 2.5, new Mat[]{st.cracked(), st.wall()[1], st.trim()}, salt + 1);
        }
        int tx = (int) Math.floor(mx + dz / l * 5), tz = (int) Math.floor(mz - dx / l * 5);
        if (clear(plan, g, sky, tx, tz, 1)) BelfryKit.windTree(plan, tx, sky.top(tx, tz), tz, 4, 30, salt + 2);
        mossRim(plan, sky, is, salt + 3);
    }
}
