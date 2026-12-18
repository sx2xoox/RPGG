package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Field camp pieces for expeditions and garrisons (docs/WORLD.md §3.5 Bellwarden Camp; reusable for any camp):
 * canvas tents in three silhouettes (ridge tent, cone lodge, bell tent), a sharpened log palisade that follows the
 * ground, timber watchtowers, sleds, fire pits, training pells, shield and spear racks and banner poles.
 */
public final class Camp {
    private Camp() {
    }

    /** Canvas: wool for the full blocks, a matching smooth stone/wood for the sloped stairs and slabs. */
    public static final Mat CANVAS_WHITE = Mat.of("WHITE_WOOL", "SMOOTH_QUARTZ_STAIRS", "SMOOTH_QUARTZ_SLAB", null);
    public static final Mat CANVAS_GREY = Mat.of("LIGHT_GRAY_WOOL", "POLISHED_ANDESITE_STAIRS", "POLISHED_ANDESITE_SLAB", null);
    public static final Mat CANVAS_OILED = Mat.of("PALE_OAK_PLANKS", "PALE_OAK_STAIRS", "PALE_OAK_SLAB", null);

    static BlockSpec log(String wood, String axis) {
        return BlockSpec.of(wood + "_LOG", "axis=" + axis);
    }

    // ------------------------------------------------------------------ tents

    /**
     * Ridge (A-frame) tent on ground {@code y} (the floor is y + 1), ridge along {@code along} centred on (x, z),
     * {@code len} long, {@code half} 2 or 3 across (3 adds low canvas side walls). The front (toward +along) is open
     * with tied-back flaps, the back gable is closed. The ridge pole sticks out at both ends on fork poles.
     */
    public static void ridgeTent(BlockPlan plan, int x, int y, int z, Dir along, int len, int half, Mat canvas, String wood, long salt) {
        Dir side = along.cw(1);
        int a0 = -(len / 2), a1 = a0 + len - 1;
        String axisAlong = along.dx != 0 ? "x" : "z";
        for (int a = a0; a <= a1; a++) {
            for (int c = -half; c <= half; c++) {
                int bx = x + along.dx * a + side.dx * c, bz = z + along.dz * a + side.dz * c;
                int ac = Math.abs(c);
                int roofY = y + 1 + (half - ac) + (half == 3 ? 0 : 0);
                if (half == 3 && ac == 3) {
                    // low canvas skirt wall, slope begins above it
                    plan.set(bx, y + 1, bz, canvas.block());
                    roofY = y + 2;
                    plan.set(bx, roofY, bz, canvas.stairs(c > 0 ? side.opposite() : side, false));
                    continue;
                }
                if (half == 3) roofY = y + 2 + (3 - ac);
                if (ac == 0) {
                    plan.set(bx, roofY, bz, log(wood, axisAlong));
                } else {
                    plan.set(bx, roofY, bz, canvas.stairs(c > 0 ? side.opposite() : side, false));
                    plan.setIfAbsent(bx, roofY - 1, bz, canvas.stairs(c > 0 ? side : side.opposite(), true));
                }
                for (int yy = y + 1; yy < roofY - (ac == 0 ? 0 : 1); yy++) plan.setIfAbsent(bx, yy, bz, BlockSpec.AIR);
                // closed back gable
                if (a == a0) {
                    for (int yy = y + 1; yy < roofY; yy++) plan.set(bx, yy, bz, canvas.block());
                }
            }
        }
        int top = y + 1 + half + (half == 3 ? 1 : 0);
        // ridge pole ends on fork poles
        for (int s = -1; s <= 1; s += 2) {
            int ex = x + along.dx * (s < 0 ? a0 - 1 : a1 + 1), ez = z + along.dz * (s < 0 ? a0 - 1 : a1 + 1);
            plan.set(ex, top, ez, log(wood, axisAlong));
            for (int yy = y + 1; yy < top; yy++) plan.set(ex, yy, ez, BlockSpec.of(wood + "_FENCE"));
        }
        // tied-back flaps at the open front
        int fx = x + along.dx * a1, fz = z + along.dz * a1;
        for (int s = -1; s <= 1; s += 2) {
            int px = fx + side.dx * s, pz = fz + side.dz * s;
            plan.set(px, y + 1, pz, BlockSpec.of(canvas.full().contains("WOOL") ? canvas.full().replace("_WOOL", "_WALL_BANNER")
                    : "WHITE_WALL_BANNER", "facing=" + along.id()));
        }
        // inside: bedroll, a chest or barrel, a hanging lantern from the ridge
        int bx = x + along.dx * a0 + along.dx, bz = z + along.dz * a0 + along.dz;
        plan.set(bx + side.dx, y + 1, bz + side.dz, BlockSpec.of(Rand.u(salt, x, z) < 0.5 ? "WHITE_CARPET" : "LIGHT_GRAY_CARPET"));
        plan.set(bx - side.dx, y + 1, bz - side.dz, Rand.u(salt + 1, x, z) < 0.5 ? BlockSpec.of("BARREL", "facing=up,open=false")
                : BlockSpec.of("CHEST", "facing=" + side.id() + ",type=single,waterlogged=false"));
        if (len >= 5) plan.set(x, top - 2, z, BlockSpec.of("LANTERN", "hanging=true"));
        // pegs and guy lines read as small posts at the corners
        for (int s = -1; s <= 1; s += 2) {
            int px = x + along.dx * a0 + side.dx * s * (half + 1), pz = z + along.dz * a0 + side.dz * s * (half + 1);
            plan.setIfAbsent(px, y + 1, pz, BlockSpec.of(wood + "_BUTTON", "face=floor,facing=" + along.id() + ",powered=false"));
        }
    }

    /**
     * A round tent sculpted and voxelized (stairs and slabs follow the curve): {@code bell} = a canvas drum wall 2 high
     * under a shallow cone (bell tent), otherwise a tall cone lodge with its poles crossing out of the smoke hole. The
     * door faces {@code door}. Ground {@code y}.
     */
    public static void roundTent(BlockPlan plan, int x, int y, int z, double r, boolean bell, Dir door, Mat canvas, String wood, long salt) {
        double cx = x + 0.5, cz = z + 0.5, y0 = y + 1;
        double h = bell ? r * 1.25 + 2.5 : r * 2.1 + 1;
        Sculpture s = new Sculpture();
        Sdf body;
        if (bell) {
            Sdf drum = Sdfs.cylinder(cx, cz, r, y0, y0 + 2.2);
            Sdf cone = Sdfs.cone(cx, y0 + 2.0, cz, cx, y0 + h, cz, r + 0.6, 0.35);
            body = Sdfs.smooth(0.5, drum, cone);
        } else {
            body = Sdfs.cone(cx, y0 - 0.2, cz, cx, y0 + h, cz, r, 0.2);
        }
        s.add("canvas", body, new double[]{cx - r - 2, y0 - 1, cz - r - 2, cx + r + 2, y0 + h + 1, cz + r + 2}, 0.1);
        Voxelizer.Result vox = Voxelizer.voxelize(s, c -> canvas, plan, new Voxelizer.Options(1.1, Set.of(), y + 1, bell));
        // hollow inside, a door gap with a rolled flap
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++) {
            for (int dz = -ir; dz <= ir; dz++) {
                for (int yy = y + 1; yy < y0 + h; yy++) {
                    if (!vox.solid(x + dx, yy, z + dz) && body.d(x + dx + 0.5, yy + 0.5, z + dz + 0.5) < -0.6) {
                        plan.set(x + dx, yy, z + dz, BlockSpec.AIR);
                    }
                }
            }
        }
        int dr = (int) Math.round(r);
        int ddx = x + door.dx * dr, ddz = z + door.dz * dr;
        Dir side = door.cw(1);
        for (int k = 0; k <= 1; k++) {
            int ox = ddx - door.dx * k, oz = ddz - door.dz * k;
            plan.set(ox, y + 1, oz, BlockSpec.AIR);
            plan.set(ox, y + 2, oz, BlockSpec.AIR);
        }
        plan.set(ddx, y + 3, ddz, canvas.slab(true));
        plan.set(ddx + side.dx, y + 1, ddz + side.dz, canvas.block());
        plan.set(ddx + door.dx + side.dx, y + 1, ddz + door.dz + side.dz,
                BlockSpec.of(canvas.full().contains("WOOL") ? canvas.full().replace("_WOOL", "_WALL_BANNER") : "WHITE_WALL_BANNER",
                        "facing=" + door.id()));
        // poles out of the top
        int top = (int) Math.floor(y0 + h);
        if (!bell) {
            plan.set(x, top, z, BlockSpec.of(wood + "_FENCE"));
            plan.set(x, top + 1, z, BlockSpec.of(wood + "_FENCE"));
            plan.set(x + 1, top + 1, z, BlockSpec.of(wood + "_FENCE"));
            plan.set(x, top + 1, z - 1, BlockSpec.of(wood + "_FENCE"));
            plan.set(x - 1, top + 2, z + 1, BlockSpec.of(wood + "_FENCE"));
        } else {
            plan.set(x, top, z, BlockSpec.of(wood + "_FENCE"));
            plan.set(x, top + 1, z, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        }
        // inside: central pole, bedrolls, a lantern
        for (int yy = y + 1; yy < top; yy++) {
            if (!vox.solid(x, yy, z)) plan.set(x, yy, z, BlockSpec.of(wood + "_FENCE"));
        }
        plan.set(x - door.dx * (dr - 1) + side.dx, y + 1, z - door.dz * (dr - 1) + side.dz, BlockSpec.of("WHITE_CARPET"));
        plan.set(x - door.dx * (dr - 1) - side.dx, y + 1, z - door.dz * (dr - 1) - side.dz, BlockSpec.of("BROWN_CARPET"));
        plan.set(x + side.dx, y + 3, z + side.dz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(x + side.dx, y + 4, z + side.dz, BlockSpec.of(wood + "_FENCE"));
    }

    // ------------------------------------------------------------------ palisade

    /** Columns where a wall must leave a gap (gates, roads). */
    @FunctionalInterface
    public interface Gap {
        boolean open(int x, int z);
    }

    /**
     * A palisade of sharpened logs along the closed loop {@code pts} (x, z pairs): each post stands on its own ground
     * (posts on a slope reach down to it), heights wobble 4–6 by a slow wave so the top line rises and falls, every
     * post ends in a fence point, and a stripped rail runs along the inner side at chest height. Returns the post
     * columns (key → ground y). {@code inside} = a point inside the loop (rails go on that side).
     */
    public static Map<Long, Integer> palisade(BlockPlan plan, Ground g, double[] pts, double insideX, double insideZ, Gap gap,
                                              String wood, long salt) {
        Map<Long, Integer> cols = new LinkedHashMap<>();
        int n = pts.length / 2;
        int px = Integer.MIN_VALUE, pz = 0;
        for (int i = 0; i < n; i++) {
            double ax = pts[i * 2], az = pts[i * 2 + 1], bx = pts[((i + 1) % n) * 2], bz = pts[((i + 1) % n) * 2 + 1];
            double len = Math.hypot(bx - ax, bz - az);
            int steps = (int) Math.ceil(len * 3);
            for (int k = 0; k < steps; k++) {
                double t = k / (double) steps;
                int x = (int) Math.floor(ax + (bx - ax) * t), z = (int) Math.floor(az + (bz - az) * t);
                if (x == px && z == pz) continue;
                if (px != Integer.MIN_VALUE && x != px && z != pz) {
                    // keep the wall 4-connected: fill the corner of a diagonal step
                    add(cols, g, px, z);
                }
                add(cols, g, x, z);
                px = x;
                pz = z;
            }
        }
        for (Map.Entry<Long, Integer> e : cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            if (gap != null && gap.open(x, z)) continue;
            int gy = e.getValue();
            double wave = Rand.patch(salt, x, z, 5.0);
            int h = 4 + (int) Math.round(1.0 + wave * 1.2 + (Rand.u(salt + 1, x, z) - 0.5) * 0.9);
            h = Math.max(3, Math.min(6, h));
            String logM = Rand.patch(salt + 2, x, z, 7.0) > 0.45 ? "STRIPPED_" + wood + "_LOG" : wood + "_LOG";
            for (int yy = gy - 2; yy <= gy + h; yy++) {
                if (yy <= gy && g.top(x, z) >= yy && yy < gy) continue;
                plan.set(x, yy, z, BlockSpec.of(logM, "axis=y"));
            }
            plan.set(x, gy + h + 1, z, BlockSpec.of(wood + "_FENCE"));
            // inner rail
            double ix = insideX - (x + 0.5), iz = insideZ - (z + 0.5), il = Math.hypot(ix, iz);
            Dir in = Dir.of(ix / il, iz / il);
            int rx = x + in.dx, rz = z + in.dz;
            if (!cols.containsKey(key(rx, rz))) {
                Dir run = in.cw(1);
                plan.setIfAbsent(rx, gy + 2, rz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (run.dx != 0 ? "x" : "z")));
            }
        }
        return cols;
    }

    private static void add(Map<Long, Integer> cols, Ground g, int x, int z) {
        cols.putIfAbsent(key(x, z), g.top(x, z));
    }

    public static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    // ------------------------------------------------------------------ towers and gates

    /**
     * A timber watchtower on a 4×4 post square with its south-west post at (x, z), ground {@code y}: braced posts, a
     * platform at {@code h} with a railed overhanging deck, four roof posts and a snowy hip cap, a ladder on the
     * {@code ladder} side and a lantern under the cap. Returns the platform floor y.
     */
    public static int watchtower(BlockPlan plan, Ground g, int x, int z, int y, int h, Dir ladder, String wood, long salt) {
        int x1 = x + 3, z1 = z + 3;
        int deck = y + h;
        int[][] posts = {{x, z}, {x1, z}, {x, z1}, {x1, z1}};
        for (int[] p : posts) {
            int gy = g.top(p[0], p[1]);
            for (int yy = Math.min(gy, y) - 1; yy <= deck + 4; yy++) plan.set(p[0], yy, p[1], log("STRIPPED_" + wood, "y"));
            plan.set(p[0], Math.min(gy, y), p[1], BlockSpec.of("COBBLESTONE"));
        }
        // X braces on every face, two storeys
        for (int f = 0; f < 4; f++) {
            for (int k = 1; k <= 2; k++) {
                int yy = y + k * (h / 3);
                for (int i = 1; i <= 2; i++) {
                    int bx, bz;
                    switch (f) {
                        case 0 -> { bx = x + i; bz = z; }
                        case 1 -> { bx = x + i; bz = z1; }
                        case 2 -> { bx = x; bz = z + i; }
                        default -> { bx = x1; bz = z + i; }
                    }
                    plan.setIfAbsent(bx, yy, bz, log(wood, f < 2 ? "x" : "z"));
                }
            }
        }
        // deck with overhang and railing
        for (int bx = x - 1; bx <= x1 + 1; bx++) {
            for (int bz = z - 1; bz <= z1 + 1; bz++) {
                boolean edge = bx == x - 1 || bx == x1 + 1 || bz == z - 1 || bz == z1 + 1;
                boolean post = (bx == x || bx == x1) && (bz == z || bz == z1);
                if (post) continue;
                plan.set(bx, deck, bz, edge ? BlockSpec.of(wood + "_SLAB", "type=top") : BlockSpec.of(wood + "_PLANKS"));
                if (edge) plan.set(bx, deck + 1, bz, BlockSpec.of(wood + "_FENCE"));
                if (edge) {
                    Dir out = bx == x - 1 ? Dir.WEST : bx == x1 + 1 ? Dir.EAST : bz == z - 1 ? Dir.NORTH : Dir.SOUTH;
                    plan.setIfAbsent(bx, deck - 1, bz, BlockSpec.of(wood + "_STAIRS", "facing=" + out.opposite().id() + ",half=top,shape=straight"));
                }
            }
        }
        // ladder hatch on the ladder side
        int lx = ladder == Dir.WEST ? x + 1 : ladder == Dir.EAST ? x1 - 1 : x + 1;
        int lz = ladder == Dir.NORTH ? z + 1 : ladder == Dir.SOUTH ? z1 - 1 : z + 1;
        int wx = lx + ladder.dx, wz = lz + ladder.dz;
        for (int yy = y + 1; yy <= deck; yy++) {
            plan.set(wx, yy, wz, log(wood, ladder.dx != 0 ? "z" : "x"));
            plan.set(lx, yy, lz, BlockSpec.of("LADDER", "facing=" + ladder.opposite().id() + ",waterlogged=false"));
        }
        plan.set(lx, deck + 1, lz, BlockSpec.AIR);
        // roof
        Roofs.Cover cap = Frost.snowRoof(wood, Mat.of(wood + "_PLANKS"), salt);
        Hips.Result r = Hips.roof(plan, x, z, x1, z1, deck + 4, 2, 1, cap);
        plan.set(x + 1, r.topY() + 1, z + 1, BlockSpec.of(wood + "_FENCE"));
        plan.set(x + 1, r.topY() + 2, z + 1, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        plan.set(x + 2, deck + 3, z + 2, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(x + 2, deck + 4, z + 2, BlockSpec.of(wood + "_FENCE"));
        Frost.fringe(plan, x - 2, z - 2, x1 + 2, z - 2, r.eaveY() - 1, 2, salt + 3);
        Frost.fringe(plan, x - 2, z1 + 2, x1 + 2, z1 + 2, r.eaveY() - 1, 2, salt + 4);
        return deck;
    }

    /**
     * A palisade gate across a road: two tall log towers-posts either side of an opening {@code width} wide centred on
     * (x, z) across {@code across}, a double lintel with a hanging bell crest and lanterns, open gate leaves folded
     * back against the posts. Ground {@code y}.
     */
    public static void gate(BlockPlan plan, Ground g, int x, int z, int y, Dir across, int width, String wood, String banner, long salt) {
        Dir along = across.cw(1);
        int half = width / 2 + 1;
        String ax = across.dx != 0 ? "x" : "z";
        for (int s = -1; s <= 1; s += 2) {
            for (int t = 0; t <= 1; t++) {
                int px = x + across.dx * s * (half + t), pz = z + across.dz * s * (half + t);
                int gy = Math.min(g.top(px, pz), y);
                for (int yy = gy - 1; yy <= y + 8 - t; yy++) plan.set(px, yy, pz, log(wood, "y"));
                plan.set(px, y + 9 - t, pz, BlockSpec.of(wood + "_FENCE"));
            }
            // folded leaves
            for (int yy = y + 1; yy <= y + 3; yy++) {
                int fx = x + across.dx * s * (half - 1) + along.dx, fz = z + across.dz * s * (half - 1) + along.dz;
                plan.set(fx, yy, fz, BlockSpec.of(wood + "_TRAPDOOR", "facing=" + across.id() + ",half=bottom,open=true"));
            }
            // banner on the outer face of the post
            int bx = x + across.dx * s * half - along.dx, bz = z + across.dz * s * half - along.dz;
            plan.set(bx, y + 6, bz, BlockSpec.of(banner + "_WALL_BANNER", "facing=" + along.opposite().id()));
            Props.wallLantern(plan, x + across.dx * s * half, y + 4, z + across.dz * s * half, along.opposite(), wood);
        }
        // lintels
        for (int k = -half; k <= half; k++) {
            int lx = x + across.dx * k, lz = z + across.dz * k;
            plan.set(lx, y + 6, lz, log("STRIPPED_" + wood, ax));
            plan.set(lx, y + 7, lz, log(wood, ax));
            if (Math.abs(k) < half) plan.setIfAbsent(lx, y + 8, lz, BlockSpec.of(wood + "_SLAB", "type=bottom"));
        }
        // bell crest hanging under the lintel
        plan.set(x, y + 5, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x, y + 4, z, BlockSpec.of("BELL", "attachment=ceiling,facing=" + along.id() + ",powered=false"));
        Frost.fringe(plan, x - across.dx * half, z - across.dz * half, x + across.dx * half, z + across.dz * half, y + 5, 2, salt);
    }

    // ------------------------------------------------------------------ props

    /** A sled two wide along {@code along} from (x, z): top-slab bed on plank runners, upturned front, a load. */
    public static void sled(BlockPlan plan, int x, int y, int z, Dir along, int load, String wood, long salt) {
        Dir side = along.cw(1);
        for (int i = 0; i < 3; i++) {
            for (int s = 0; s <= 1; s++) {
                int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                plan.set(bx, y, bz, BlockSpec.of(wood + "_SLAB", "type=top"));
            }
        }
        for (int s = 0; s <= 1; s++) {
            int fx = x + along.dx * 3 + side.dx * s, fz = z + along.dz * 3 + side.dz * s;
            plan.set(fx, y, fz, BlockSpec.of(wood + "_STAIRS", "facing=" + along.opposite().id() + ",half=bottom,shape=straight"));
        }
        plan.set(x + along.dx * 4, y, z + along.dz * 4, BlockSpec.of(wood + "_FENCE"));
        plan.set(x + along.dx * 4 + side.dx, y, z + along.dz * 4 + side.dz, BlockSpec.of(wood + "_FENCE"));
        for (int i = 0; i < 2; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            switch ((load + i) % 4) {
                case 0 -> plan.set(bx, y + 1, bz, BlockSpec.of("BARREL", "facing=" + along.id() + ",open=false"));
                case 1 -> plan.set(bx + side.dx, y + 1, bz + side.dz, BlockSpec.of("WHITE_WOOL"));
                case 2 -> plan.set(bx, y + 1, bz, BlockSpec.of(wood + "_LOG", "axis=" + (along.dx != 0 ? "x" : "z")));
                default -> plan.set(bx + side.dx, y + 1, bz + side.dz, BlockSpec.of("CHEST", "facing=" + side.opposite().id()
                        + ",type=single,waterlogged=false"));
            }
        }
        if (Rand.u(salt, x, z) < 0.5) plan.set(x + side.dx, y + 1, z + side.dz, BlockSpec.of("LIGHT_GRAY_CARPET"));
    }

    /** Fire pit on ground y: campfire in a stone ring, log benches on two sides, a tripod with a hanging pot. */
    public static void firePit(BlockPlan plan, int x, int y, int z, Dir face, String wood, long salt) {
        plan.set(x, y, z, BlockSpec.of("COBBLESTONE"));
        plan.set(x, y + 1, z, BlockSpec.of("CAMPFIRE", "facing=" + face.id() + ",lit=true,signal_fire=false,waterlogged=false"));
        for (Dir d : Dir.values()) {
            plan.set(x + d.dx, y + 1, z + d.dz, BlockSpec.of(Rand.u(salt, d.ordinal()) < 0.5 ? "COBBLESTONE_SLAB" : "STONE_SLAB", "type=bottom"));
            Dir c = d.cw(1);
            plan.set(x + d.dx + c.dx, y + 1, z + d.dz + c.dz, BlockSpec.of("COBBLESTONE_SLAB", "type=bottom"));
        }
        Dir side = face.cw(1);
        for (int s = -1; s <= 1; s += 2) {
            for (int k = -1; k <= 1; k++) {
                int bx = x + side.dx * s * 3 + face.dx * k, bz = z + side.dz * s * 3 + face.dz * k;
                plan.set(bx, y + 1, bz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (face.dx != 0 ? "x" : "z")));
            }
        }
        int bx = x - face.dx * 3, bz = z - face.dz * 3;
        plan.set(bx, y + 1, bz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (side.dx != 0 ? "x" : "z")));
        plan.set(bx + side.dx, y + 1, bz + side.dz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (side.dx != 0 ? "x" : "z")));
    }

    /** Training pell on ground y: post, straw torso with fence arms, a target head. */
    public static void pell(BlockPlan plan, int x, int y, int z, Dir face) {
        Dir side = face.cw(1);
        plan.set(x, y + 1, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        plan.set(x, y + 2, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
        plan.set(x + side.dx, y + 2, z + side.dz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x - side.dx, y + 2, z - side.dz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x, y + 3, z, BlockSpec.of("TARGET", "power=0"));
        plan.set(x, y + 4, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + face.id() + ",half=bottom,open=false"));
    }

    /**
     * Shield rack: two posts and a beam {@code len} long along {@code along}, painted shields (wall banners) hung on
     * the beam's {@code face} side and spears (lightning rods) leaning in a row below.
     */
    public static void shieldRack(BlockPlan plan, int x, int y, int z, Dir along, Dir face, int len, String[] colours, String wood) {
        String ax = along.dx != 0 ? "x" : "z";
        for (int i = 0; i < len; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            boolean post = i == 0 || i == len - 1;
            if (post) {
                plan.set(bx, y + 1, bz, log(wood, "y"));
                plan.set(bx, y + 2, bz, log(wood, "y"));
            } else {
                plan.set(bx, y + 1, bz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
                plan.set(bx + face.dx, y + 2, bz + face.dz, BlockSpec.of(colours[i % colours.length] + "_WALL_BANNER", "facing=" + face.id()));
            }
            plan.set(bx, y + 3, bz, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + ax));
            if (!post) plan.set(bx, y + 2, bz, BlockSpec.of(wood + "_PLANKS"));
        }
        plan.set(x - along.dx, y + 3, z - along.dz, BlockSpec.of(wood + "_STAIRS", "facing=" + along.id() + ",half=top,shape=straight"));
        plan.set(x + along.dx * len, y + 3, z + along.dz * len, BlockSpec.of(wood + "_STAIRS", "facing=" + along.opposite().id() + ",half=top,shape=straight"));
    }

    /** A banner pole: a tall fence pole on a log foot with a standing banner on top. */
    public static void bannerPole(BlockPlan plan, int x, int y, int z, int h, String banner, int rotation, String wood) {
        plan.set(x, y + 1, z, log("STRIPPED_" + wood, "y"));
        for (int k = 2; k < h; k++) plan.set(x, y + k, z, BlockSpec.of(wood + "_FENCE"));
        plan.set(x, y + h, z, BlockSpec.of(banner + "_BANNER", "rotation=" + rotation));
    }

    /**
     * A timber bell tower on a {@code w}×{@code w} post square with its north-west post at (x, z), ground {@code y}:
     * braced legs to a floor at {@code h}, an open bell chamber four high with arched knee braces, the bell hung from a
     * doubled headstock, a steep snowy pyramid cap with a finial, icicles along the eaves and off the bell frame, and a
     * ladder on the {@code ladder} side. {@code frozen} wraps the bell rope in ice down to the ground (a column of
     * packed ice under blue ice). Returns the bell position {x, y, z}.
     */
    public static int[] belfry(BlockPlan plan, Ground g, int x, int z, int y, int w, int h, Dir ladder, String wood, boolean frozen, long salt) {
        int x1 = x + w - 1, z1 = z + w - 1;
        int floor = y + h;
        int top = floor + 5;
        int[][] posts = {{x, z}, {x1, z}, {x, z1}, {x1, z1}};
        for (int[] p : posts) {
            int gy = g.top(p[0], p[1]);
            plan.set(p[0], Math.min(gy, y), p[1], BlockSpec.of("COBBLED_DEEPSLATE"));
            plan.set(p[0], Math.min(gy, y) + 1, p[1], BlockSpec.of("COBBLED_DEEPSLATE_WALL"));
            for (int yy = Math.min(gy, y) + 2; yy <= top; yy++) plan.set(p[0], yy, p[1], log(wood, "y"));
        }
        // diagonal-ish braces on every face (stairs climbing toward the corners), two tiers
        for (int f = 0; f < 4; f++) {
            for (int tier = 0; tier < 2; tier++) {
                int yy = y + 2 + tier * (h / 2);
                for (int i = 1; i < w - 1; i++) {
                    int bx, bz;
                    Dir along;
                    switch (f) {
                        case 0 -> { bx = x + i; bz = z; along = Dir.EAST; }
                        case 1 -> { bx = x + i; bz = z1; along = Dir.EAST; }
                        case 2 -> { bx = x; bz = z + i; along = Dir.SOUTH; }
                        default -> { bx = x1; bz = z + i; along = Dir.SOUTH; }
                    }
                    plan.setIfAbsent(bx, yy + (i - 1) % 2, bz, log(wood, along.dx != 0 ? "x" : "z"));
                }
            }
        }
        // floor deck with a railed overhang
        for (int bx = x - 1; bx <= x1 + 1; bx++) {
            for (int bz = z - 1; bz <= z1 + 1; bz++) {
                boolean edge = bx == x - 1 || bx == x1 + 1 || bz == z - 1 || bz == z1 + 1;
                boolean post = (bx == x || bx == x1) && (bz == z || bz == z1);
                if (post) continue;
                plan.set(bx, floor, bz, edge ? BlockSpec.of(wood + "_SLAB", "type=top") : BlockSpec.of(wood + "_PLANKS"));
                if (edge) {
                    plan.set(bx, floor + 1, bz, BlockSpec.of(wood + "_FENCE"));
                    Dir out = bx == x - 1 ? Dir.WEST : bx == x1 + 1 ? Dir.EAST : bz == z - 1 ? Dir.NORTH : Dir.SOUTH;
                    boolean c = (bx == x - 1 || bx == x1 + 1) && (bz == z - 1 || bz == z1 + 1);
                    if (!c) plan.setIfAbsent(bx, floor - 1, bz, BlockSpec.of(wood + "_STAIRS", "facing=" + out.opposite().id() + ",half=top,shape=straight"));
                }
            }
        }
        // bell chamber: knee braces (upside-down stairs) under a ring beam at top - 1
        for (int f = 0; f < 4; f++) {
            for (int i = 1; i < w - 1; i++) {
                int bx, bz;
                Dir in;
                switch (f) {
                    case 0 -> { bx = x + i; bz = z; in = Dir.SOUTH; }
                    case 1 -> { bx = x + i; bz = z1; in = Dir.NORTH; }
                    case 2 -> { bx = x; bz = z + i; in = Dir.EAST; }
                    default -> { bx = x1; bz = z + i; in = Dir.WEST; }
                }
                plan.set(bx, top, bz, log("STRIPPED_" + wood, f < 2 ? "x" : "z"));
                if (i == 1 || i == w - 2) {
                    Dir toPost = f < 2 ? (i == 1 ? Dir.WEST : Dir.EAST) : (i == 1 ? Dir.NORTH : Dir.SOUTH);
                    plan.set(bx, top - 1, bz, BlockSpec.of(wood + "_STAIRS", "facing=" + toPost.opposite().id() + ",half=top,shape=straight"));
                }
            }
        }
        // headstock across the middle and the bell
        int cx = x + (w - 1) / 2, cz = z + (w - 1) / 2;
        boolean alongX = (salt & 1) == 0;
        for (int i = 1; i < w - 1; i++) {
            int bx = alongX ? x + i : cx, bz = alongX ? cz : z + i;
            plan.set(bx, top, bz, log(wood, alongX ? "x" : "z"));
        }
        plan.set(cx, top - 1, cz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(cx, top - 2, cz, BlockSpec.of("BELL", "attachment=ceiling,facing=" + (alongX ? "south" : "east") + ",powered=false"));
        if (frozen) {
            // the rope froze: an ice column from under the bell down through a hole in the deck to the ground
            for (int yy = floor; yy < top - 2; yy++) plan.set(cx, yy, cz, BlockSpec.of(yy == top - 3 ? "BLUE_ICE" : "PACKED_ICE"));
            for (int yy = g.top(cx, cz) + 1; yy < floor; yy++) {
                plan.set(cx, yy, cz, BlockSpec.of(yy < floor - 3 ? "PACKED_ICE" : "BLUE_ICE"));
            }
            int gy = g.top(cx, cz);
            for (Dir d : Dir.values()) {
                plan.setIfAbsent(cx + d.dx, gy + 1, cz + d.dz, BlockSpec.of("PACKED_ICE"));
                if (Rand.u(salt + 9, d.ordinal()) < 0.6) plan.setIfAbsent(cx + d.dx, gy + 2, cz + d.dz, BlockSpec.of("ICE_CRYSTAL", "facing=up,waterlogged=false"));
            }
        }
        // icicles hanging off the headstock beside the bell
        for (int i = 1; i < w - 1; i++) {
            int bx = alongX ? x + i : cx, bz = alongX ? cz : z + i;
            if (bx == cx && bz == cz) continue;
            Frost.icicle(plan, bx, top - 1, bz, 1 + (int) (Rand.u(salt + 3, bx, bz) * 2.5));
        }
        // cap
        Roofs.Cover cap = Frost.snowRoof(wood, Mat.of(wood + "_PLANKS"), salt + 5);
        Hips.Result r = Hips.roof(plan, x, z, x1, z1, top + 1, 2, 2, cap);
        plan.set(cx, r.topY() + 1, cz, BlockSpec.of(wood + "_FENCE"));
        plan.set(cx, r.topY() + 2, cz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        Frost.fringe(plan, x - 2, z - 2, x1 + 2, z - 2, r.eaveY() - 1, 3, salt + 6);
        Frost.fringe(plan, x - 2, z1 + 2, x1 + 2, z1 + 2, r.eaveY() - 1, 3, salt + 7);
        Frost.fringe(plan, x - 2, z - 1, x - 2, z1 + 1, r.eaveY() - 1, 2, salt + 8);
        Frost.fringe(plan, x1 + 2, z - 1, x1 + 2, z1 + 1, r.eaveY() - 1, 2, salt + 9);
        // ladder up the outside of the ladder face
        int lx = ladder == Dir.WEST ? x - 1 : ladder == Dir.EAST ? x1 + 1 : x + 1;
        int lz = ladder == Dir.NORTH ? z - 1 : ladder == Dir.SOUTH ? z1 + 1 : z + 1;
        if (ladder == Dir.NORTH || ladder == Dir.SOUTH) lx = x + 1;
        else lz = z + 1;
        int wx = lx - ladder.dx, wz = lz - ladder.dz;
        for (int yy = g.top(lx, lz) + 1; yy <= floor + 1; yy++) {
            plan.set(wx, yy, wz, log(wood, ladder.dx != 0 ? "z" : "x"));
            plan.set(lx, yy, lz, BlockSpec.of("LADDER", "facing=" + ladder.id() + ",waterlogged=false"));
        }
        plan.set(lx, floor, lz, BlockSpec.of("LADDER", "facing=" + ladder.id() + ",waterlogged=false"));
        plan.set(lx, floor + 1, lz, BlockSpec.AIR);
        return new int[]{cx, top - 2, cz};
    }
}
