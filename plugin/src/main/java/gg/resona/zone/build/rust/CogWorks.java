package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Infill;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What makes Cogvale the town of cogs (docs/WORLD.md §3.3): the Great Cog Tower with a gear on every face and a toothed
 * crown, foundries with brick stacks, gear gantries over the high street, and rows of brick and iron-roofed houses with
 * running gear on their walls. The palette is dark iron, red brick and warm copper; verdigris is left to the forest.
 */
final class CogWorks {
    private CogWorks() {
    }

    private static final Mat COPPER = Patina.CUT[0], AGED = Patina.CUT[1], IRON = Mat.of("DEEPSLATE_TILES");
    private static final Mat[] COG = {AGED, COPPER, COPPER, COPPER};
    private static final Mat[] DARK_COG = {Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("POLISHED_BLACKSTONE")};
    private static final int[] UP = {0, 1, 0};

    static Roofs.Cover ironRoof(Mat gable) {
        return new Roofs.Cover(IRON, COPPER.block(), null, gable, false);
    }

    static Roofs.Cover brickRoof(Mat gable) {
        return new Roofs.Cover(Mat.of("BRICKS"), BlockSpec.of("POLISHED_BLACKSTONE_BRICKS"), null, gable, false);
    }

    /** Turns the town's green copper warm and its green lanterns to flame. */
    static void recolour(BlockPlan plan) {
        for (Map.Entry<Long, BlockSpec> e : new ArrayList<>(plan.cells().entrySet())) {
            BlockSpec b = e.getValue();
            String m = b.material();
            if (!m.startsWith("WAXED_")) continue;
            String to = m.endsWith("COPPER_LANTERN") ? "LANTERN" : m.replace("WAXED_OXIDIZED_", "WAXED_EXPOSED_").replace("WAXED_WEATHERED_", "WAXED_");
            if (to.equals("WAXED_COPPER")) to = "WAXED_COPPER_BLOCK";
            if (to.equals(m)) continue;
            long k = e.getKey();
            plan.set(BlockPlan.keyX(k), BlockPlan.keyY(k), BlockPlan.keyZ(k), new BlockSpec(to, b.state()));
        }
    }

    static void build(BlockPlan plan, Ground g, SiteContext ctx, int[] way, List<int[]> bare, long salt) {
        double cx = ctx.site.x(), cz = ctx.site.z();
        gantries(plan, g, way, salt + 900);
        // the foundrymen's back lane: west from the gate, round behind the smithy to the west houses
        Paths.lay(plan, g, new double[]{Cogvale.streetX(-551), -551, -822, -551, -845, -558, -858, -576, -860, -598, -858, -602}, 2.8, RustKit.LANE, salt + 950);
        Infill f = new Infill(plan, g, (int) cx, (int) cz, 66, way, salt, (x, z) -> Math.hypot(x - cx, z - cz) < 64
                && Math.hypot(x - Cogvale.WHEEL_X, z - Cogvale.WHEEL_Z + 6) > 17 && z > Cogvale.FLUME_Z + 6);
        Infill.Lane lane = (pts, s) -> Paths.lay(plan, g, pts, 2.6, RustKit.LANE, s);
        f.houses(1, new int[][]{{13, 13}}, 1, 1, 4, "COBBLESTONE", lane, (x0, z0, w, d, G, door, i, s) -> {
            bare.add(new int[]{x0 - 1, z0 - 1, x0 + w, z0 + d});
            return tower(plan, x0 + 6, z0 + 6, G, door, s);
        });
        f.houses(2, new int[][]{{14, 10}, {12, 9}}, 2, 5, 3, "COBBLESTONE", lane, (x0, z0, w, d, G, door, i, s) -> {
            House.Built b = house(plan, bare, x0, z0, w, d, G, 2, door, i, House.Fit.SHOP, s);
            stack(plan, g, x0, z0, w, d, G, b.ridgeY() + 7, door.opposite(), s + 3);
            wallGear(plan, x0, z0, w, d, G + 4, door.cw(1), 2.4, 10, s);
            return new int[]{b.frontX(), b.frontZ()};
        });
        f.houses(16, new int[][]{{9, 8}, {8, 7}, {10, 8}, {8, 7}}, 1, 1, 5, "COBBLESTONE", lane, (x0, z0, w, d, G, door, i, s) -> {
            House.Built b = house(plan, bare, x0, z0, w, d, G, i % 3 == 1 ? 1 : 2, door, i, House.Fit.HOME, s);
            if (i % 2 == 0) wallGear(plan, x0, z0, w, d, G + (i % 3 == 1 ? 3 : 4), door.cw(i % 4 == 0 ? 1 : 3), 1.9, 8, s);
            return new int[]{b.frontX(), b.frontZ()};
        });
        f.scatter(14, 3, 9, 12, 1, (x, y, z, i, s) -> {
            bare.add(new int[]{x - 3, z - 3, x + 3, z + 3});
            switch (i % 4) {
                case 0 -> spareGear(plan, x, y, z, i % 8 == 0, s);
                case 1 -> RustKit.logStack(plan, x - 2, y + 1, z, Dir.EAST, 5, 3, s);
                case 2 -> scrap(plan, g, x, z, s);
                default -> Props.cart(plan, x, y + 1, z, i % 8 == 3 ? Dir.EAST : Dir.SOUTH, true);
            }
        });
        f.scatter(18, 1, 7, 6, 1, (x, y, z, i, s) -> {
            if (i % 3 == 0) Props.stack(plan, x, y + 1, z, Dir.EAST, s);
            else if (i % 3 == 1) Props.barrel(plan, x, y + 1, z, i % 2 == 0, Dir.SOUTH);
            else Props.firewood(plan, x - 1, y + 1, z, Dir.EAST, 3, s);
        });
        f.scatter(44, 1, 7, 2, 1, (x, y, z, i, s) -> RustKit.lamp(plan, x, y, z, Dir.values()[i % 4], false));
    }

    private static House.Built house(BlockPlan plan, List<int[]> bare, int x0, int z0, int w, int d, int G, int stories, Dir door, int i,
                                     House.Fit fit, long s) {
        String[] walls = {"BRICKS", "MUD_BRICKS", "PACKED_MUD", "BRICKS", "GRANITE"};
        Mat wall = Mat.of(walls[i % walls.length]);
        Roofs.Cover roof = switch (i % 5) {
            case 1 -> Roofs.copper(wall, s + 1);
            case 2 -> Roofs.shingle("DARK_OAK", wall);
            default -> ironRoof(wall);
        };
        bare.add(new int[]{x0 - 2, z0 - 2, x0 + w + 1, z0 + d + 1});
        return House.build(plan, new House.Spec(x0, z0, w, d, G, stories, door, roof, wall, "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG",
                "SPRUCE_PLANKS", stories == 2 && i % 2 == 0, -1, fit, s, RustKit.TRIM));
    }

    /** A gear train on the outside of the wall facing {@code side}. */
    private static void wallGear(BlockPlan plan, int x0, int z0, int w, int d, int y, Dir side, double r, int teeth, long s) {
        int x = side == Dir.EAST ? x0 + w : side == Dir.WEST ? x0 - 1 : x0 + w / 2;
        int z = side == Dir.SOUTH ? z0 + d : side == Dir.NORTH ? z0 - 1 : z0 + d / 2;
        int[] a = side.dx != 0 ? new int[]{0, 0, 1} : new int[]{1, 0, 0};
        Gears.flat(plan, x, y, z, a, UP, r, teeth, 4, COG, Patina.CHISELED[0], s + 20);
        plan.set(x, y, z, BlockSpec.of("SHROOMLIGHT"));   // the hub glows like a furnace door after dark
    }

    /** A brick smokestack with iron bands against the back wall. */
    private static void stack(BlockPlan plan, Ground g, int x0, int z0, int w, int d, int G, int top, Dir back, long s) {
        int cx = back == Dir.EAST ? x0 + w + 1 : back == Dir.WEST ? x0 - 2 : x0 + w / 2;
        int cz = back == Dir.SOUTH ? z0 + d + 1 : back == Dir.NORTH ? z0 - 2 : z0 + d / 2;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int y = Math.min(G, g.top(cx + dx, cz + dz)); y <= top; y++) {
                    boolean band = (y - G) % 6 == 5 || y == top;
                    String m = band ? "POLISHED_BLACKSTONE_BRICKS" : y < G + 3 ? "COBBLESTONE"
                            : Rand.patch(s, cx + dx, y, cz + dz, 2) > 0.4 ? "CINNABAR_BRICKS" : "BRICKS";
                    if (dx == 0 && dz == 0 && y > top - 3) m = "AIR";
                    plan.set(cx + dx, y, cz + dz, BlockSpec.of(m));
                }
            }
        }
    }

    /** A casting waiting for its axle: a gear on edge in a timber cradle, or lying flat on sleepers. */
    private static void spareGear(BlockPlan plan, int x, int y, int z, boolean flat, long s) {
        if (flat) {
            for (int i = -2; i <= 2; i++) for (int q : new int[]{-1, 1}) plan.set(x + i, y + 1, z + q, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
            Gears.flat(plan, x, y + 2, z, new int[]{1, 0, 0}, new int[]{0, 0, 1}, 2.2, 8, 4, COG, Patina.CHISELED[0], s);
            return;
        }
        for (int q : new int[]{-1, 1}) for (int i : new int[]{-2, 2}) plan.set(x + i, y + 1, z + q, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        Gears.flat(plan, x, y + 4, z, new int[]{1, 0, 0}, UP, 2.2, 8, 4, DARK_COG, Patina.CHISELED[0], s);
    }

    private static void scrap(BlockPlan plan, Ground g, int x, int z, long s) {
        String[] m = {"RAW_IRON_BLOCK", "RAW_COPPER_BLOCK", "WAXED_CUT_COPPER", "COBBLED_DEEPSLATE", "RAW_IRON_BLOCK"};
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int h = (int) Math.round(2.4 - Math.hypot(dx, dz) + 0.7 * Rand.patch(s, x + dx, z + dz, 1.5)), y = g.top(x + dx, z + dz);
                for (int k = 1; k <= h; k++) plan.set(x + dx, y + k, z + dz, BlockSpec.of(m[(int) (Rand.u(s + k, dx, dz) * m.length)]));
            }
        }
    }

    // ------------------------------------------------------------------ gantries over the street

    /** Timber gantries that carry a line of meshing gears over the high street, wherever both posts find free ground. */
    private static void gantries(BlockPlan plan, Ground g, int[] way, long salt) {
        int last = 0, n = 0;
        for (int z = -556; z >= -678 && n < 3; z--) {
            int x = (int) Math.floor(Cogvale.streetX(z));
            if (Math.hypot(x - way[0], z - way[1]) < 20 || n > 0 && last - z < 34) continue;
            int y = g.top(x, z);
            boolean free = true;
            for (int i = -7; i <= 7 && free; i++) {
                for (int q = -1; q <= 1 && free; q++) {
                    for (int k = 1; k <= 13 && free; k++) {
                        if (k < 5 && Math.abs(i) < 5) continue;
                        BlockSpec b = plan.get(x + i, y + k, z + q);
                        free = b == null || b.isAir();
                    }
                    if (Math.abs(i) >= 5) free &= Math.abs(g.top(x + i, z + q) - y) <= 2;
                }
            }
            if (!free) continue;
            for (int s : new int[]{-6, 6}) {
                int gy = g.top(x + s, z);
                for (int q = -1; q <= 1; q++) for (int k = gy; k <= gy + 1; k++) plan.set(x + s, k, z + q, BlockSpec.of("POLISHED_BLACKSTONE_BRICKS"));
                for (int k = gy + 2; k <= y + 12; k++) plan.set(x + s, k, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            }
            for (int i = -7; i <= 7; i++) {
                plan.set(x + i, y + 6, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
                plan.set(x + i, y + 12, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=x"));
                plan.set(x + i, y + 13, z, IRON.slab(false));
                for (int q : new int[]{-1, 1}) plan.set(x + i, y + 12, z + q, IRON.stairs(q < 0 ? Dir.SOUTH : Dir.NORTH, false));
            }
            for (int q : new int[]{-1, 1}) {
                Gears.flat(plan, x, y + 9, z + q, new int[]{1, 0, 0}, UP, 1.9, 8, 4, COG, Patina.CHISELED[0], salt + n);
                Gears.flat(plan, x - 4, y + 9, z + q, new int[]{1, 0, 0}, UP, 1.0, 6, 0, DARK_COG, COPPER, salt + n + 10);
                Gears.flat(plan, x + 4, y + 9, z + q, new int[]{1, 0, 0}, UP, 1.0, 6, 0, DARK_COG, COPPER, salt + n + 20);
            }
            for (int i : new int[]{-3, 3}) {
                plan.set(x + i, y + 5, z, BlockSpec.of("LANTERN", "hanging=true"));
            }
            last = z;
            n++;
        }
    }

    // ------------------------------------------------------------------ the Great Cog Tower

    /** 11x11 brick foot, 9x9 shaft with a great gear on each face, a toothed crown, an open works loft and a steep cap. */
    private static int[] tower(BlockPlan plan, int cx, int cz, int G, Dir door, long s) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int e = Math.max(Math.abs(dx), Math.abs(dz)), c = Math.min(Math.abs(dx), Math.abs(dz));
                plan.set(cx + dx, G, cz + dz, BlockSpec.of(e == 5 ? "COBBLESTONE" : (dx + dz & 1) == 0 ? "POLISHED_TUFF" : "POLISHED_BLACKSTONE_BRICKS"));
                for (int y = G + 1; y <= G + 38; y++) plan.set(cx + dx, y, cz + dz, BlockSpec.AIR);
                // foot
                if (e == 5) {
                    for (int y = G + 1; y <= G + 9; y++) {
                        String m = c >= 4 ? "POLISHED_BLACKSTONE_BRICKS" : y <= G + 2 ? "COBBLESTONE"
                                : Rand.patch(s, cx + dx, y, cz + dz, 2.2) > 0.35 ? "CINNABAR_BRICKS" : "BRICKS";
                        boolean window = c == 2 && y >= G + 5 && y <= G + 7;
                        plan.set(cx + dx, y, cz + dz, BlockSpec.of(window ? "IRON_BARS" : m));
                    }
                }
                if (e <= 5) plan.set(cx + dx, G + 10, cz + dz, BlockSpec.of(e == 5 ? "WAXED_CUT_COPPER" : "DARK_OAK_PLANKS"));
                // shaft: iron-dark recesses behind the gears, log posts at the corners
                if (e == 4) {
                    for (int y = G + 11; y <= G + 24; y++) {
                        BlockSpec b = c == 4 ? BlockSpec.of("DARK_OAK_LOG", "axis=y")
                                : y == G + 11 || y == G + 24 ? BlockSpec.of("DARK_OAK_PLANKS") : BlockSpec.of("DEEPSLATE_TILES");
                        plan.set(cx + dx, y, cz + dz, b);
                    }
                }
                if (e <= 5) plan.set(cx + dx, G + 25, cz + dz, BlockSpec.of(e >= 4 ? "POLISHED_BLACKSTONE_BRICKS" : "DARK_OAK_PLANKS"));
                // loft
                if (e == 4 && c >= 3) for (int y = G + 26; y <= G + 30; y++) plan.set(cx + dx, y, cz + dz, BlockSpec.of(c == 4 ? "DARK_OAK_LOG" : "DARK_OAK_FENCE", c == 4 ? "axis=y" : ""));
                if (e == 4 && c < 3) plan.set(cx + dx, G + 26, cz + dz, BlockSpec.of("DARK_OAK_FENCE"));
                if (e == 4) plan.set(cx + dx, G + 31, cz + dz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", Math.abs(dx) == 4 ? "axis=z" : "axis=x"));
            }
        }
        // cornices
        for (Dir f : Dir.values()) {
            Dir q = f.cw(1);
            for (int i = -6; i <= 6; i++) {
                plan.set(cx + f.dx * 6 + q.dx * i, G + 10, cz + f.dz * 6 + q.dz * i, COPPER.stairs(f.opposite(), true));
                if (Math.abs(i) <= 5) plan.set(cx + f.dx * 5 + q.dx * i, G + 11, cz + f.dz * 5 + q.dz * i, IRON.stairs(f.opposite(), false));
            }
            // the great gear, a pinion at each lower corner, a lit eye in the hub
            int gx = cx + f.dx * 5, gz = cz + f.dz * 5;
            int[] a = {Math.abs(q.dx), 0, Math.abs(q.dz)};
            Gears.flat(plan, gx, G + 18, gz, a, UP, 3.6, 10, 4, COG, Patina.CHISELED[0], s + f.ordinal());
            plan.set(gx, G + 18, gz, BlockSpec.of("OCHRE_FROGLIGHT", "axis=" + (f.dx != 0 ? "x" : "z")));
            for (int i : new int[]{-2, 2}) {
                int lx = cx + f.dx * 6 + q.dx * i * 2, lz = cz + f.dz * 6 + q.dz * i * 2;
                plan.set(lx, G + 9, lz, BlockSpec.of("LANTERN", "hanging=true"));
            }
        }
        // the crown: a gear lying round the tower, teeth against the sky
        Gears.flat(plan, cx, G + 25, cz, new int[]{1, 0, 0}, new int[]{0, 0, 1}, 7.2, 18, 0, new Mat[]{COPPER}, Mat.of("DARK_OAK_PLANKS"), s + 9);
        // running works in the loft
        for (int y = G + 26; y <= G + 32; y++) plan.set(cx, y, cz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        Gears.flat(plan, cx, G + 28, cz, new int[]{1, 0, 0}, new int[]{0, 0, 1}, 2.6, 10, 4, DARK_COG, COPPER, s + 10);
        for (int[] l : new int[][]{{2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) {
            plan.set(cx + l[0], G + 31, cz + l[1], BlockSpec.of("DARK_OAK_PLANKS"));
            plan.set(cx + l[0], G + 30, cz + l[1], BlockSpec.of("LANTERN", "hanging=true"));
        }
        // cap: steep iron tiles, copper hips
        for (int k = 0; k <= 5; k++) {
            int r = 5 - k;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    boolean hip = Math.abs(dx) == Math.abs(dz);
                    for (int h = 0; h < 2; h++) {
                        Dir in = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Dir.WEST : Dir.EAST) : dz > 0 ? Dir.NORTH : Dir.SOUTH;
                        plan.set(cx + dx, G + 31 + k * 2 + h, cz + dz, hip ? COPPER.block() : h == 0 ? IRON.block() : IRON.stairs(in, false));
                    }
                }
            }
        }
        plan.set(cx, G + 43, cz, COPPER.block());
        for (int y = G + 44; y <= G + 46; y++) plan.set(cx, y, cz, BlockSpec.of("WAXED_LIGHTNING_ROD", "facing=up"));
        // door arch and what stands inside
        Dir q = door.cw(1);
        for (int i = -1; i <= 1; i++) {
            for (int y = G + 1; y <= G + 4; y++) {
                if (y == G + 4 && i != 0) plan.set(cx + door.dx * 5 + q.dx * i, y, cz + door.dz * 5 + q.dz * i, Mat.of("BRICKS").stairs(i < 0 ? q.opposite() : q, true));
                else plan.set(cx + door.dx * 5 + q.dx * i, y, cz + door.dz * 5 + q.dz * i, BlockSpec.AIR);
            }
        }
        for (int y = G + 1; y <= G + 9; y++) plan.set(cx, y, cz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        Gears.flat(plan, cx, G + 7, cz, new int[]{1, 0, 0}, new int[]{0, 0, 1}, 3.0, 10, 4, COG, Patina.CHISELED[0], s + 11);
        for (int[] l : new int[][]{{3, 3}, {-3, 3}, {3, -3}, {-3, -3}}) {
            plan.set(cx + l[0], G + 9, cz + l[1], BlockSpec.of("LANTERN", "hanging=true"));
            plan.set(cx + l[0], G + 1, cz + l[1], BlockSpec.of("BARREL", "facing=up,open=false"));
        }
        return new int[]{cx + door.dx * 7, cz + door.dz * 7};
    }
}
