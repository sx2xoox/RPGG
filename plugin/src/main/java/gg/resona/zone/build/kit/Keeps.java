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

import java.util.Set;

/**
 * Stone keeps and towers (docs/WORLD.md §2.1–2.3): two-block walls so windows sit one block deep, a battered plinth
 * stepped down to the ground, corner buttresses and mid-face pilasters (no straight run over nine), projecting string
 * courses at every floor, long-and-short quoins, arrow slits below and shuttered windows above, timber floors with
 * ladders, an overhanging timber gallery (hoarding) on corbels and a hipped spire over it. Round stair turrets with a
 * conical cap give the silhouette its asymmetry. Materials come from a {@link Style}: dark → light ramps chosen by height
 * and broad weathering patches, never a per-block mix.
 */
public final class Keeps {
    private Keeps() {
    }

    /**
     * Materials: {@code plinth} dark → light for the footing rows, {@code wall} dark → light for the body (lower rows
     * and weathered patches darker), {@code band} the string courses and sills, {@code quoin} corner stones,
     * {@code wood} the joinery family (planks, logs, fences, trapdoors), {@code roof} the spire cover, {@code glass} the
     * window infill (a pane or bars), {@code banner} the wall-banner colour of the house (null = none).
     */
    public record Style(Mat[] plinth, Mat[] wall, Mat band, Mat quoin, String wood, Roofs.Cover roof, String glass, String banner) {
    }

    /** What a tower produced. */
    public record Built(int doorX, int doorZ, int frontX, int frontZ, int deckY, int topY, int[] floors) {
    }

    static Mat pick(Mat[] ramp, double t) {
        int i = (int) Math.floor(Math.max(0, Math.min(0.999, t)) * ramp.length);
        return ramp[i];
    }

    /** Wall stone at (x, y, z) of a wall rising from G over h rows: darker low down and in broad stains. */
    public static Mat wallAt(Style st, int x, int y, int z, int G, int h, long salt) {
        int row = y - G;
        if (row <= 3) {
            double p = 0.5 + 0.4 * Rand.patch(salt, x, y * 0.7, z, 2.6) + row * 0.06;
            return pick(st.plinth(), p);
        }
        double t = 0.35 + 0.45 * (row / (double) Math.max(1, h)) + 0.30 * Rand.patch(salt + 1, x, y * 0.45, z, 3.4)
                + 0.08 * Rand.patch(salt + 2, x, y, z, 1.2);
        return pick(st.wall(), t);
    }

    /**
     * A tower over the wall box x0..x1, z0..z1 (outer faces, inclusive) standing on ground {@code G} (floor at G) with
     * {@code h} wall rows (G+1..G+h), door in the middle of the {@code door} face. Floors every 5 rows. Returns where
     * things ended up.
     */
    public static Built tower(BlockPlan plan, Ground g, int x0, int z0, int x1, int z1, int G, int h, Dir door, Style st, long salt) {
        String wood = st.wood();
        // footing: fill down to the ground under the box and a one-block battered apron around it
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean apron = x < x0 || x > x1 || z < z0 || z > z1;
                int gy = g.top(x, z);
                for (int y = Math.min(gy, G) - 1; y <= G; y++) {
                    plan.set(x, y, z, pick(st.plinth(), 0.15 + 0.3 * Rand.patch(salt + 3, x, y, z, 2.0)).block());
                }
                if (apron) {
                    // talus: a sloped stair course leaning on the wall
                    Dir in = x < x0 ? Dir.EAST : x > x1 ? Dir.WEST : z < z0 ? Dir.SOUTH : Dir.NORTH;
                    boolean corner = (x < x0 || x > x1) && (z < z0 || z > z1);
                    Mat m = pick(st.plinth(), 0.35 + 0.3 * Rand.patch(salt + 4, x, z, 2.0));
                    if (corner) {
                        Dir a = x < x0 ? Dir.EAST : Dir.WEST, b = z < z0 ? Dir.SOUTH : Dir.NORTH;
                        String shape = b == a.cw(1) ? "outer_left" : "outer_right";
                        plan.set(x, G + 1, z, m.stairs(a, false, shape));
                    } else {
                        plan.set(x, G + 1, z, m.stairs(in, false));
                    }
                    for (int y = G + 2; y <= G + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
                }
            }
        }
        int[] floors = new int[h / 5 + 1];
        for (int i = 0; i < floors.length; i++) floors[i] = G + 5 * i;
        // walls: two thick, quoins on the outer corners
        for (int y = G + 1; y <= G + h; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean outer = x == x0 || x == x1 || z == z0 || z == z1;
                    boolean inner = !outer && (x == x0 + 1 || x == x1 - 1 || z == z0 + 1 || z == z1 - 1);
                    if (!outer && !inner) {
                        plan.set(x, y, z, BlockSpec.AIR);
                        continue;
                    }
                    boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                    Mat m;
                    if (corner && y - G > 2) {
                        // long-and-short work: the quoin alternates its long face every row
                        m = ((y - G) % 2 == 0) ? st.quoin() : wallAt(st, x, y, z, G, h, salt);
                    } else {
                        m = wallAt(st, x, y, z, G, h, salt);
                    }
                    plan.set(x, y, z, inner ? pick(st.wall(), 0.2).block() : m.block());
                }
            }
        }
        // floors and ceilings (planks on a log border), ladder in the corner opposite the door
        Dir side = door.cw(1);
        int lx = door == Dir.NORTH || door == Dir.SOUTH ? x1 - 2 : (door == Dir.EAST ? x0 + 2 : x1 - 2);
        int lz = door == Dir.EAST || door == Dir.WEST ? z1 - 2 : (door == Dir.SOUTH ? z0 + 2 : z1 - 2);
        Dir ladderFace = door == Dir.NORTH || door == Dir.SOUTH ? Dir.WEST : Dir.NORTH;   // ladder against the x1 / z1 inner wall
        for (int i = 1; i < floors.length; i++) {
            int fy = floors[i];
            if (fy >= G + h) break;
            for (int x = x0 + 2; x <= x1 - 2; x++) {
                for (int z = z0 + 2; z <= z1 - 2; z++) {
                    boolean rim = x == x0 + 2 || x == x1 - 2 || z == z0 + 2 || z == z1 - 2;
                    plan.set(x, fy, z, rim ? BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=" + (x == x0 + 2 || x == x1 - 2 ? "z" : "x"))
                            : BlockSpec.of(wood + "_PLANKS"));
                }
            }
        }
        for (int y = G + 1; y <= G + h; y++) {
            plan.set(lx, y, lz, BlockSpec.of("LADDER", "facing=" + (ladderFace == Dir.WEST ? "west" : "north") + ",waterlogged=false"));
        }
        // ground floor: flagstones
        for (int x = x0 + 2; x <= x1 - 2; x++) {
            for (int z = z0 + 2; z <= z1 - 2; z++) {
                plan.set(x, G, z, pick(st.plinth(), 0.55 + 0.35 * Rand.patch(salt + 5, x, z, 1.7)).block());
            }
        }
        // buttresses at the corners (stepped, capped with stairs) and pilasters mid-face on long walls
        int bh = Math.max(4, (int) Math.round(h * 0.45));
        int[][] corners = {{x0, z0, -1, -1}, {x1, z0, 1, -1}, {x0, z1, -1, 1}, {x1, z1, 1, 1}};
        for (int[] c : corners) {
            for (int k = 0; k < 2; k++) {
                int bx = k == 0 ? c[0] + c[2] : c[0], bz = k == 0 ? c[1] : c[1] + c[3];
                Dir out = k == 0 ? (c[2] < 0 ? Dir.WEST : Dir.EAST) : (c[3] < 0 ? Dir.NORTH : Dir.SOUTH);
                int top = G + bh - (k == 0 ? 0 : 1);
                for (int y = g.top(bx, bz) - 1; y <= top; y++) plan.set(bx, y, bz, wallAt(st, bx, y, bz, G, h, salt + 6).block());
                plan.set(bx, top + 1, bz, st.band().stairs(out.opposite(), false));
            }
        }
        // pilasters on faces longer than 9
        for (Dir f : Dir.values()) {
            int len = (f == Dir.NORTH || f == Dir.SOUTH) ? x1 - x0 + 1 : z1 - z0 + 1;
            if (len <= 9) continue;
            int mid = len / 2;
            int px, pz;
            switch (f) {
                case NORTH -> { px = x0 + mid; pz = z0 - 1; }
                case SOUTH -> { px = x0 + mid; pz = z1 + 1; }
                case WEST -> { px = x0 - 1; pz = z0 + mid; }
                default -> { px = x1 + 1; pz = z0 + mid; }
            }
            if (f == door) continue;   // the door has its own porch
            for (int y = G + 1; y <= G + bh - 2; y++) plan.set(px, y, pz, wallAt(st, px, y, pz, G, h, salt + 7).block());
            plan.set(px, G + bh - 1, pz, st.band().stairs(f.opposite(), false));
        }
        // string courses: projecting upside-down stairs at each floor line (outside the wall, skipping buttresses)
        for (int i = 1; i < floors.length; i++) {
            int y = floors[i];
            if (y >= G + h - 1) break;
            ring(plan, x0, z0, x1, z1, 1, (x, z, out) -> plan.setIfAbsent(x, y, z, st.band().stairs(out.opposite(), true)));
        }
        // windows: arrow slits on the lower floors, shuttered two-high windows on the top floor
        for (int i = 0; i < floors.length; i++) {
            int fy = floors[i];
            if (fy + 3 > G + h) break;
            boolean top = fy + 5 + 3 > G + h;
            for (Dir f : Dir.values()) {
                if (i == 0 && f != door.opposite()) continue;   // ground floor: the door, one slit at the back
                int len = (f == Dir.NORTH || f == Dir.SOUTH) ? x1 - x0 + 1 : z1 - z0 + 1;
                int[] at = len >= 11 ? new int[]{len / 2 - 2, len / 2 + 2} : new int[]{len / 2};
                for (int a : at) {
                    int wx, wz;
                    switch (f) {
                        case NORTH -> { wx = x0 + a; wz = z0; }
                        case SOUTH -> { wx = x0 + a; wz = z1; }
                        case WEST -> { wx = x0; wz = z0 + a; }
                        default -> { wx = x1; wz = z0 + a; }
                    }
                    int ix = wx - f.dx, iz = wz - f.dz;
                    int y0w = fy + 2, y1w = fy + 3;
                    if (f == door && i == 1) {
                        y0w = fy + 2;
                    }
                    for (int y = y0w; y <= y1w; y++) {
                        plan.set(wx, y, wz, BlockSpec.AIR);   // the reveal: one block deep
                        plan.set(ix, y, iz, top ? BlockSpec.of(st.glass()) : BlockSpec.of(st.glass().contains("PANE") ? "IRON_BARS" : st.glass()));
                    }
                    plan.set(wx, y0w - 1, wz, st.band().slab(true));   // sill
                    plan.set(wx, y1w + 1, wz, st.band().stairs(f, true));   // lintel / drip
                    if (top) {
                        Dir s = f.cw(1);
                        plan.set(wx + s.dx + f.dx, y1w, wz + s.dz + f.dz, BlockSpec.of(wood + "_TRAPDOOR", "facing=" + s.id() + ",half=top,open=true"));
                        plan.set(wx - s.dx + f.dx, y1w, wz - s.dz + f.dz, BlockSpec.of(wood + "_TRAPDOOR", "facing=" + s.opposite().id() + ",half=top,open=true"));
                    }
                }
            }
        }
        // door: two high in the middle of the door face, an arch of stairs, a porch step and lanterns
        int dlen = (door == Dir.NORTH || door == Dir.SOUTH) ? x1 - x0 + 1 : z1 - z0 + 1;
        int dx, dz;
        switch (door) {
            case NORTH -> { dx = x0 + dlen / 2; dz = z0; }
            case SOUTH -> { dx = x0 + dlen / 2; dz = z1; }
            case WEST -> { dx = x0; dz = z0 + dlen / 2; }
            default -> { dx = x1; dz = z0 + dlen / 2; }
        }
        int ix = dx - door.dx, iz = dz - door.dz;
        for (int y = G + 1; y <= G + 3; y++) {
            plan.set(dx, y, dz, BlockSpec.AIR);
            plan.set(ix, y, iz, BlockSpec.AIR);
        }
        plan.set(ix, G + 1, iz, BlockSpec.of(wood + "_DOOR", "facing=" + door.id() + ",half=lower,hinge=left,open=false,powered=false"));
        plan.set(ix, G + 2, iz, BlockSpec.of(wood + "_DOOR", "facing=" + door.id() + ",half=upper,hinge=left,open=false,powered=false"));
        plan.set(dx + side.dx, G + 3, dz + side.dz, st.band().stairs(side, true));
        plan.set(dx - side.dx, G + 3, dz - side.dz, st.band().stairs(side.opposite(), true));
        plan.set(dx, G + 4, dz, st.band().block());
        int fx = dx + door.dx, fz = dz + door.dz;
        plan.set(fx, G + 1, fz, BlockSpec.AIR);
        plan.set(fx, G, fz, st.band().block());
        plan.set(fx + door.dx, G, fz + door.dz, st.band().slab(true));
        for (int y = G + 1; y <= G + 3; y++) plan.set(fx + door.dx, y, fz + door.dz, BlockSpec.AIR);
        Props.wallLantern(plan, dx + side.dx * 2, G + 4, dz + side.dz * 2, door, wood);
        Props.wallLantern(plan, dx - side.dx * 2, G + 4, dz - side.dz * 2, door, wood);
        if (st.banner() != null) {
            plan.set(dx + door.dx, G + 7, dz + door.dz, BlockSpec.of(st.banner() + "_WALL_BANNER", "facing=" + door.id()));
            plan.set(dx + side.dx * 2 + door.dx, G + 7, dz + side.dz * 2 + door.dz, BlockSpec.of("WHITE_WALL_BANNER", "facing=" + door.id()));
            plan.set(dx - side.dx * 2 + door.dx, G + 7, dz - side.dz * 2 + door.dz, BlockSpec.of("WHITE_WALL_BANNER", "facing=" + door.id()));
        }
        // gallery (hoarding): a timber deck overhanging one block on corbels, posts, rails, and the spire over it
        int deck = G + h + 1;
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean edge = x == x0 - 1 || x == x1 + 1 || z == z0 - 1 || z == z1 + 1;
                boolean wallCell = !edge && (x == x0 || x == x1 || z == z0 || z == z1);
                if (edge) {
                    plan.set(x, deck, z, BlockSpec.of(wood + "_SLAB", "type=top"));
                    Dir out = x == x0 - 1 ? Dir.WEST : x == x1 + 1 ? Dir.EAST : z == z0 - 1 ? Dir.NORTH : Dir.SOUTH;
                    boolean cornerEdge = (x == x0 - 1 || x == x1 + 1) && (z == z0 - 1 || z == z1 + 1);
                    if (!cornerEdge) plan.set(x, deck - 1, z, BlockSpec.of(wood + "_STAIRS", "facing=" + out.opposite().id() + ",half=top,shape=straight"));
                    int along = (x == x0 - 1 || x == x1 + 1) ? z - z0 : x - x0;
                    boolean post = cornerEdge || along % 3 == 0;
                    if (post) {
                        for (int y = deck + 1; y <= deck + 3; y++) plan.set(x, y, z, BlockSpec.of("STRIPPED_" + wood + "_LOG", "axis=y"));
                    } else {
                        plan.set(x, deck + 1, z, BlockSpec.of(wood + "_FENCE"));
                        plan.set(x, deck + 3, z, BlockSpec.of(wood + "_TRAPDOOR", "facing=" + out.opposite().id() + ",half=top,open=false"));
                    }
                } else {
                    plan.set(x, deck, z, wallCell ? st.band().block() : BlockSpec.of(wood + "_PLANKS"));
                    for (int y = deck + 1; y <= deck + 3; y++) plan.set(x, y, z, BlockSpec.AIR);
                }
            }
        }
        // ladder hatch through the deck
        plan.set(lx, deck, lz, BlockSpec.of("LADDER", "facing=" + (ladderFace == Dir.WEST ? "west" : "north") + ",waterlogged=false"));
        plan.set(lx, deck + 1, lz, BlockSpec.AIR);
        // spire
        Hips.Result r = Hips.roof(plan, x0 - 1, z0 - 1, x1 + 1, z1 + 1, deck + 4, 1, 1, st.roof());
        Hips.ceiling(plan, x0 - 1, z0 - 1, x1 + 1, z1 + 1, deck + 4, BlockSpec.of(wood + "_PLANKS"));
        int cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        // the ceiling should not cover the ladder hatch
        for (int y = deck + 1; y <= deck + 3; y++) plan.set(cx, y, cz, BlockSpec.of(wood + "_FENCE"));
        plan.set(cx, deck + 3, cz + 1, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(cx, deck + 3, cz - 1, BlockSpec.of("LANTERN", "hanging=true"));
        int topY = r.topY();
        plan.set(cx, topY + 1, cz, BlockSpec.of(wood + "_FENCE"));
        plan.set(cx, topY + 2, cz, BlockSpec.of(wood + "_FENCE"));
        plan.set(cx, topY + 3, cz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        if (st.banner() != null) plan.set(cx + 1, topY + 2, cz, BlockSpec.of(st.banner() + "_WALL_BANNER", "facing=east"));
        return new Built(ix, iz, fx + door.dx, fz + door.dz, deck, topY + 3, floors);
    }

    @FunctionalInterface
    interface RingCell {
        void at(int x, int z, Dir out);
    }

    /** Visits the ring {@code off} blocks outside the box (no corners). */
    static void ring(BlockPlan plan, int x0, int z0, int x1, int z1, int off, RingCell f) {
        for (int x = x0; x <= x1; x++) {
            f.at(x, z0 - off, Dir.NORTH);
            f.at(x, z1 + off, Dir.SOUTH);
        }
        for (int z = z0; z <= z1; z++) {
            f.at(x0 - off, z, Dir.WEST);
            f.at(x1 + off, z, Dir.EAST);
        }
    }

    /**
     * A round turret centred on (cx, cz) (block centre at +0.5), outer radius {@code r} (2.5–4), from ground G to the
     * eave at G + h, walls one thick, slit windows spiralling up, a conical cap in {@code capWood} planks that sheds
     * to stairs along the curve, and a finial. Ladder inside. Returns the cap top y.
     */
    public static int turret(BlockPlan plan, Ground g, int cx, int cz, double r, int G, int h, Style st, String capWood, long salt) {
        double ox = cx + 0.5, oz = cz + 0.5;
        int ir = (int) Math.ceil(r) + 1;
        for (int x = cx - ir; x <= cx + ir; x++) {
            for (int z = cz - ir; z <= cz + ir; z++) {
                double d = Math.hypot(x + 0.5 - ox, z + 0.5 - oz);
                if (d > r) continue;
                int gy = g.top(x, z);
                for (int y = Math.min(gy, G) - 1; y <= G; y++) plan.set(x, y, z, pick(st.plinth(), 0.2).block());
                boolean wall = d > r - 1.05;
                for (int y = G + 1; y <= G + h; y++) {
                    if (wall) plan.set(x, y, z, wallAt(st, x, y, z, G, h, salt).block());
                    else plan.set(x, y, z, BlockSpec.AIR);
                }
                if (wall) {
                    // corbelled crown: the top course steps out
                    double a = Math.atan2(z + 0.5 - oz, x + 0.5 - ox);
                    int sx = (int) Math.floor(ox + Math.cos(a) * (r + 0.6)), sz = (int) Math.floor(oz + Math.sin(a) * (r + 0.6));
                    Dir out = Dir.of(Math.cos(a), Math.sin(a));
                    plan.setIfAbsent(sx, G + h, sz, st.band().stairs(out.opposite(), true));
                }
            }
        }
        // slit windows spiralling with the stair
        for (int k = 0; k * 4 + 4 < h; k++) {
            double a = k * 1.9 + salt % 7;
            int wx = (int) Math.floor(ox + Math.cos(a) * (r - 0.5)), wz = (int) Math.floor(oz + Math.sin(a) * (r - 0.5));
            int y = G + 3 + k * 4;
            plan.set(wx, y, wz, BlockSpec.of("IRON_BARS"));
            plan.set(wx, y + 1, wz, BlockSpec.of("IRON_BARS"));
        }
        // cap: a cone voxelized so the slope reads as stairs
        double capH = r * 2.6 + 1.5;
        Sculpture s = new Sculpture();
        Sdf cone = Sdfs.cone(ox, G + h + 0.5, oz, ox, G + h + 0.5 + capH, oz, r + 1.0, 0.15);
        s.add("cap", cone, new double[]{ox - r - 2, G + h, oz - r - 2, ox + r + 2, G + h + capH + 1, oz + r + 2}, 0);
        Mat planks = Mat.of(capWood + "_PLANKS");
        Mat dark = Mat.of("DARK_OAK_PLANKS");
        Voxelizer.voxelize(s, c -> c.y < G + h + 2 ? dark : planks, plan, new Voxelizer.Options(1.2, Set.of(), G + h + 1));
        int top = (int) Math.floor(G + h + 0.5 + capH);
        plan.set(cx, top, cz, BlockSpec.of(capWood + "_FENCE"));
        plan.set(cx, top + 1, cz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false,waterlogged=false"));
        for (int y = G + 1; y <= G + h; y++) plan.set(cx, y, cz, BlockSpec.of(capWood + "_FENCE"));
        return top + 1;
    }
}
