package gg.resona.zone.worldgen;

import java.util.ArrayList;
import java.util.List;

/**
 * Lumen Harbor townhouses: the streets and harbour fronts that make the hub read as a lived-in port town instead of a
 * few civic buildings on a lawn (docs/WORLD.md §3.1, hub critique). Houses stand in rows that share walls, so each row
 * has one broken roofline instead of repeated boxes: every house picks its own width, depth, storeys, roof direction
 * and pitch, wall colour, timber, roof material, shutters and window boxes, and only the free ends of a row get
 * chimneys, lean-to sheds and gable overhangs.
 *
 * <p>House-local coordinates: the front faces local north (front wall at z = 0, depth toward +z), x runs 0..w-1 to the
 * right when looking at the front from the street... i.e. local east; y = 0 is the ground surface (floor level).
 */
final class HubHouses {

    private HubHouses() {
    }

    /** Roof material: stairs, full block, slab, and the weathered variant used in the drip rows near the eaves. */
    enum Roof {
        TEAL("DARK_PRISMARINE_STAIRS", "DARK_PRISMARINE", "DARK_PRISMARINE_SLAB", "PRISMARINE_BRICK_STAIRS"),
        SLATE("DEEPSLATE_TILE_STAIRS", "DEEPSLATE_TILES", "DEEPSLATE_TILE_SLAB", "COBBLED_DEEPSLATE_STAIRS"),
        CLAY("BRICK_STAIRS", "BRICKS", "BRICK_SLAB", "MUD_BRICK_STAIRS"),
        SHINGLE("SPRUCE_STAIRS", "SPRUCE_PLANKS", "SPRUCE_SLAB", "DARK_OAK_STAIRS");

        final String stairs, block, slab, worn;

        Roof(String stairs, String block, String slab, String worn) {
            this.stairs = stairs;
            this.block = block;
            this.slab = slab;
            this.worn = worn;
        }
    }

    /**
     * One house.
     *
     * @param w         front width (outer walls included)
     * @param d         depth
     * @param floors    1 or 2 storeys under the roof
     * @param sideGable ridge parallel to the street (eaves face the street); false = gable end faces the street
     * @param pitch     roof rise per row (1 = 45°, 2 = steep)
     * @param plaster   wall colour of the plastered storeys
     * @param stoneGround ground storey in rubble stone instead of plaster
     * @param frame     timber for posts and beams
     * @param jetty     upper storey projects one block over the street (two-storey side-gabled houses)
     * @param chimney   0 none, -1 left end, 1 right end, 2 back wall
     * @param smoke     chimney ends in a lit campfire (smoke); keep to a few houses (block entity)
     * @param shutter   trapdoor wood of the shutters and window ledges
     * @param annex     0 none, -1 / 1 one-storey lean-to shed on that side (free row ends only)
     * @param door      local x of the door
     * @param flowers   index into the window-box plant cycle
     */
    record House(int w, int d, int floors, boolean sideGable, int pitch, String plaster, boolean stoneGround, String frame,
                 Roof roof, boolean jetty, int chimney, boolean smoke, String shutter, int annex, int door, int flowers) {
    }

    private static final String[] PLANTS = {"POTTED_RED_TULIP", "POTTED_FLOWERING_AZALEA_BUSH", "POTTED_BLUE_ORCHID",
            "POTTED_ALLIUM", "POTTED_AZURE_BLUET", "POTTED_POPPY", "POTTED_CORNFLOWER", "POTTED_PINK_TULIP"};
    private static final String[] BEDS = {"RED_BED", "BLUE_BED", "CYAN_BED", "YELLOW_BED", "LIGHT_GRAY_BED", "GREEN_BED"};

    /** Footprint (hub-local) of everything placed, for keeping trees and ground cover off the houses. */
    static final class Lots {
        final List<int[]> boxes = new ArrayList<>();

        boolean hits(int x, int z, int margin) {
            for (int[] b : boxes) {
                if (x >= b[0] - margin && x <= b[2] + margin && z >= b[1] - margin && z <= b[3] + margin) return true;
            }
            return false;
        }
    }

    /**
     * Builds a row of houses side by side. The row's front line starts at hub-local {@code (x, z)} and runs along the
     * row canvas' local +x (for a row facing north that is east; facing east, south; facing south, west; facing west,
     * north).
     */
    static void row(Canvas c, Lots lots, int x, int z, Dir facing, House... houses) {
        Canvas rc = c.facing(x, 0, z, facing);
        int off = 0;
        for (int i = 0; i < houses.length; i++) {
            House h = houses[i];
            Canvas hc = rc.facing(off, 0, 0, Dir.NORTH);
            boolean leftFree = i == 0, rightFree = i == houses.length - 1;
            build(hc, h, leftFree, rightFree, i * 31 + x * 7 + z * 13);
            yard(hc, h, i > 0, i * 31 + x * 7 + z * 13);
            // record the footprint (with overhangs, annex and chimney) in hub-local coordinates
            int lx0 = (leftFree ? -1 : 0) - (h.annex() < 0 ? 4 : 0) - (h.chimney() == -1 ? 1 : 0);
            int lx1 = h.w() - 1 + (rightFree ? 1 : 0) + (h.annex() > 0 ? 4 : 0) + (h.chimney() == 1 ? 1 : 0);
            int lz0 = -3, lz1 = h.d() + 4;
            int[] a = {hc.worldX(lx0, lz0) - c.worldX(0, 0), hc.worldZ(lx0, lz0) - c.worldZ(0, 0)};
            int[] b = {hc.worldX(lx1, lz1) - c.worldX(0, 0), hc.worldZ(lx1, lz1) - c.worldZ(0, 0)};
            lots.boxes.add(new int[]{Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[0], b[0]), Math.max(a[1], b[1])});
            off += h.w();
        }
    }

    // ------------------------------------------------------------------ one house

    private static void build(Canvas c, House h, boolean leftFree, boolean rightFree, int seed) {
        int w = h.w(), d = h.d();
        boolean two = h.floors() >= 2;
        boolean jetty = two && h.jetty() && h.sideGable();
        int plate = two ? 8 : 4;               // top plate (beam ring under the roof)
        int zf = jetty ? -1 : 0;               // front line of the upper storey / roof
        String floor = h.plaster().equals("CALCITE") || h.plaster().endsWith("TERRACOTTA") ? "SPRUCE_PLANKS" : "OAK_PLANKS";

        // foundation, floor, clear the volume
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                boolean edge = x == 0 || x == w - 1 || z == 0 || z == d - 1;
                c.set(x, 0, z, edge ? rubble(x, 0, z, seed) : floor);
                c.set(x, -1, z, "COBBLESTONE");
                for (int y = 1; y <= plate + 1; y++) c.set(x, y, z, BlockSpec.AIR);
            }
        }

        // walls of the ground storey (y 1..3)
        for (int[] wall : walls(w, d)) {
            int x0 = wall[0], z0 = wall[1], dx = wall[2], dz = wall[3], len = wall[4], side = wall[5];
            boolean free = side == 0 || side == 2 || (side == 3 && leftFree) || (side == 1 && rightFree);
            char[] pat = pattern(len, false, side == 0 ? h.door() : -1, free);
            for (int i = 0; i < len; i++) {
                int x = x0 + dx * i, z = z0 + dz * i;
                for (int y = 1; y <= 3; y++) {
                    BlockSpec b;
                    boolean corner = i == 0 || i == len - 1;
                    if (corner) b = h.stoneGround() ? BlockSpec.of(y == 2 ? "POLISHED_ANDESITE" : "STONE_BRICKS")
                            : States.axis(h.frame(), 'y');
                    else if (pat[i] == 'W' && y >= 2) b = BlockSpec.of("GLASS_PANE");
                    else if (pat[i] == 'D') b = null;
                    else if (h.stoneGround() || y == 1) b = BlockSpec.of(rubble(x, y, z, seed));
                    else b = BlockSpec.of(h.plaster());
                    if (b != null) c.set(x, y, z, b);
                }
                if (pat[i] == 'W' && side == 0) shutters(c, h, x, z, dx, 2, 3, pat, i);
            }
        }
        // door, hood, lamp, path
        int dxr = h.door();
        c.set(dxr, 1, 0, BlockSpec.of(door(h), "facing=south,half=lower,hinge=left,open=false"));
        c.set(dxr, 2, 0, BlockSpec.of(door(h), "facing=south,half=upper,hinge=left,open=false"));
        c.set(dxr, 0, 0, floor);
        c.set(dxr, 0, -1, "POLISHED_ANDESITE");
        c.set(dxr, 0, -2, hashOf(dxr, 7, seed) < 50 ? "POLISHED_ANDESITE" : "STONE_BRICKS");
        if (jetty) {
            c.set(dxr + 1, 3, -1, States.hanging("LANTERN"));
        } else {
            for (int x = dxr - 1; x <= dxr + 1; x++) c.set(x, 3, -1, States.stairs("SPRUCE_STAIRS", Dir.SOUTH));
            c.set(dxr + 1, 2, -1, States.hanging("LANTERN"));
        }

        // floor beam ring (y 4) and the upper storey (y 5..7)
        int beamY = 4;
        if (two) {
            for (int[] wall : wallsAt(w, d, zf)) {
                int x0 = wall[0], z0 = wall[1], dx = wall[2], dz = wall[3], len = wall[4], side = wall[5];
                boolean free = side == 0 || side == 2 || (side == 3 && leftFree) || (side == 1 && rightFree);
                char[] pat = pattern(len, true, -1, free);
                char axis = dx != 0 ? 'x' : 'z';
                for (int i = 0; i < len; i++) {
                    int x = x0 + dx * i, z = z0 + dz * i;
                    c.set(x, beamY, z, States.axis(h.frame(), axis));
                    for (int y = 5; y <= 7; y++) {
                        boolean corner = i == 0 || i == len - 1;
                        BlockSpec b;
                        if (corner || pat[i] == 'P') b = States.axis(h.frame(), 'y');
                        else if (pat[i] == 'W' && y == 6) b = BlockSpec.of("GLASS_PANE");
                        else b = BlockSpec.of(h.plaster());
                        c.set(x, y, z, b);
                    }
                    if (pat[i] == 'W' && side == 0) {
                        c.set(x, 5, z - 1, BlockSpec.of(h.shutter() + "_TRAPDOOR", "facing=north,half=top,open=false"));
                        c.set(x, 6, z - 1, PLANTS[Math.floorMod(h.flowers() + i, PLANTS.length)]);
                    }
                }
            }
            // upper floor boards (inside the beam ring) and the jetty corbels
            for (int x = 1; x < w - 1; x++) for (int z = zf + 1; z < d - 1; z++) c.set(x, beamY, z, floor);
            if (jetty) {
                for (int x = 0; x < w; x++) {
                    if (x == 0 || x == w - 1 || x % 2 == 0) {
                        c.set(x, 3, -1, States.stairs(h.frame().contains("DARK_OAK") ? "DARK_OAK_STAIRS" : "SPRUCE_STAIRS",
                                Dir.SOUTH, "top"));
                    }
                }
                if (c.get(dxr + 1, 3, -1) != null && !"LANTERN".equals(c.get(dxr + 1, 3, -1).material())) {
                    c.set(dxr + 1, 3, -1, States.hanging("LANTERN"));
                }
            }
        }
        // top plate
        for (int[] wall : wallsAt(w, d, zf)) {
            char axis = wall[2] != 0 ? 'x' : 'z';
            for (int i = 0; i < wall[4]; i++) c.set(wall[0] + wall[2] * i, plate, wall[1] + wall[3] * i, States.axis(h.frame(), axis));
        }
        if (!two) plate = beamY;

        int ridgeY = h.sideGable() ? roofAlongX(c, h, w, d, zf, plate, leftFree, rightFree, seed)
                : roofAlongZ(c, h, w, d, zf, plate, leftFree, rightFree, seed);

        if (h.annex() != 0) annex(c, h, w, d, h.annex(), seed);
        if (h.chimney() != 0) chimney(c, h, w, d, zf, ridgeY, seed);
        interior(c, h, w, d, two, seed);
    }

    /** Ground-storey walls: {x0, z0, dx, dz, len, side} with side 0 front, 1 right, 2 back, 3 left. */
    private static int[][] walls(int w, int d) {
        return wallsAt(w, d, 0);
    }

    private static int[][] wallsAt(int w, int d, int zf) {
        int depth = d - zf;
        return new int[][]{
                {0, zf, 1, 0, w, 0},
                {w - 1, zf, 0, 1, depth, 1},
                {0, d - 1, 1, 0, w, 2},
                {0, zf, 0, 1, depth, 3}};
    }

    /**
     * Openings along a wall of {@code len} blocks (corners at 0 and len-1): 'W' window, 'D' door, 'P' timber post
     * (upper storey), '-' plain wall. Walls against a neighbour ({@code free} false) stay blind.
     */
    static char[] pattern(int len, boolean upper, int door, boolean free) {
        char[] p = new char[len];
        java.util.Arrays.fill(p, '-');
        int n = len - 2;
        if (door >= 0) p[door] = 'D';
        if (!free || n < 1) return p;
        if (upper) {
            if (n % 2 == 1) {
                int pad = n >= 7 ? 1 : 0;
                for (int i = 1 + pad; i <= n - pad; i++) p[i] = (i - 1 - pad) % 2 == 0 ? 'W' : 'P';
            } else {
                int c = len / 2;
                p[c - 1] = 'W';
                p[c] = 'W';
                if (n >= 6) {
                    p[1] = 'P';
                    p[n] = 'P';
                    if (n >= 8) {
                        p[2] = 'W';
                        p[n - 1] = 'W';
                    }
                }
            }
            return p;
        }
        for (int i = 1; i <= n; i++) {
            if (i % 2 == 1 && (door < 0 || Math.abs(i - door) >= 2)) p[i] = 'W';
        }
        if (door < 0 && n % 2 == 0) { // keep blind walls symmetric: windows on even slots instead
            java.util.Arrays.fill(p, 1, n + 1, '-');
            for (int i = 2; i <= n - 1; i += 2) p[i] = 'W';
            if (n == 2) p[1] = 'W';
        }
        return p;
    }

    /** Open shutters flat against the wall on both sides of a ground-floor window (front wall only). */
    private static void shutters(Canvas c, House h, int x, int z, int dx, int y0, int y1, char[] pat, int i) {
        for (int s = -1; s <= 1; s += 2) {
            int j = i + s;
            if (j <= 0 || j >= pat.length - 1 || pat[j] != '-') continue;
            for (int y = y0; y <= y1; y++) {
                c.set(x + dx * s, y, z - 1, BlockSpec.of(h.shutter() + "_TRAPDOOR", "facing=north,half=bottom,open=true"));
            }
        }
    }

    private static String door(House h) {
        return switch (h.shutter()) {
            case "WARPED" -> "SPRUCE_DOOR";
            case "MANGROVE" -> "MANGROVE_DOOR";
            case "BIRCH" -> "OAK_DOOR";
            default -> "DARK_OAK_DOOR";
        };
    }

    /** Rubble stone for plinths and stone storeys: mossy at the foot, cobble, then dressed stone higher up. */
    private static String rubble(int x, int y, int z, int seed) {
        int r = hashOf(x * 3 + y * 101, z * 5 - y * 17, seed);
        if (y <= 1) return r < 30 ? "MOSSY_COBBLESTONE" : r < 75 ? "COBBLESTONE" : "STONE_BRICKS";
        if (y == 2) return r < 12 ? "MOSSY_STONE_BRICKS" : r < 40 ? "COBBLESTONE" : "STONE_BRICKS";
        return r < 10 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS";
    }

    // ------------------------------------------------------------------ roofs

    /** Side-gabled roof (ridge along x). Returns the ridge height. */
    private static int roofAlongX(Canvas c, House h, int w, int d, int zf, int plate, boolean leftFree, boolean rightFree,
                                  int seed) {
        int rz0 = zf - 1, rz1 = d;
        if ((rz1 - rz0 + 1) % 2 == 0) rz1++;
        int xa = leftFree ? -1 : 0, xb = rightFree ? w : w - 1;
        int p = h.pitch();
        int top = 0;
        for (int z = rz0; z <= rz1; z++) {
            int i = Math.min(z - rz0, rz1 - z);
            boolean center = z - rz0 == rz1 - z;
            int y = plate + p * i;
            top = Math.max(top, y);
            Dir up = z - rz0 < rz1 - z ? Dir.SOUTH : Dir.NORTH;
            for (int x = xa; x <= xb; x++) {
                if (center) {
                    c.set(x, y, z, h.roof().block);
                    c.set(x, y + 1, z, States.slab(h.roof().slab, "bottom"));
                } else {
                    String m = i <= 1 && hashOf(x, z, seed + 3) < 22 ? h.roof().worn : h.roof().stairs;
                    c.set(x, y, z, States.stairs(m, up));
                }
                for (int k = 1; k < p && i > 0; k++) c.set(x, y - k, z, h.roof().block);
            }
            // gable walls under this row
            if (z >= zf && z <= d - 1) {
                for (int yy = plate + 1; yy < y - (p - 1) * (i > 0 ? 1 : 0); yy++) {
                    c.set(0, yy, z, h.plaster());
                    c.set(w - 1, yy, z, h.plaster());
                }
            }
        }
        // king posts and a small window in each free gable
        int mz = (zf + d - 1) / 2;
        for (int s = 0; s < 2; s++) {
            boolean free = s == 0 ? leftFree : rightFree;
            int x = s == 0 ? 0 : w - 1;
            int crown = plate + p * Math.min(mz - rz0, rz1 - mz);
            for (int yy = plate + 1; yy < crown - (p - 1); yy++) c.set(x, yy, mz, States.axis(h.frame(), 'y'));
            if (free && crown - plate >= 4) {
                c.set(x, plate + 2, mz - 1, "GLASS_PANE");
                c.set(x, plate + 2, mz + 1, "GLASS_PANE");
            }
        }
        return top + 1;
    }

    /** Front-gabled roof (ridge along z, gable faces the street). Returns the ridge height. */
    private static int roofAlongZ(Canvas c, House h, int w, int d, int zf, int plate, boolean leftFree, boolean rightFree,
                                  int seed) {
        int rx0 = leftFree ? -1 : 0, rx1 = rightFree ? w : w - 1;
        int rz0 = zf - 1, rz1 = d;
        int p = h.pitch();
        int span = rx1 - rx0 + 1;
        int top = 0;
        for (int x = rx0; x <= rx1; x++) {
            int i = Math.min(x - rx0, rx1 - x);
            boolean center = span % 2 == 1 && x - rx0 == rx1 - x;
            boolean pairTop = span % 2 == 0 && i == span / 2 - 1;
            int y = plate + p * i;
            top = Math.max(top, y);
            Dir up = x - rx0 < rx1 - x ? Dir.EAST : Dir.WEST;
            for (int z = rz0; z <= rz1; z++) {
                if (center) {
                    c.set(x, y, z, h.roof().block);
                    c.set(x, y + 1, z, States.slab(h.roof().slab, "bottom"));
                } else {
                    String m = i <= 1 && hashOf(x, z, seed + 5) < 22 ? h.roof().worn : h.roof().stairs;
                    c.set(x, y, z, States.stairs(m, up));
                    if (pairTop) c.set(x, y + 1, z, States.slab(h.roof().slab, "bottom"));
                }
                for (int k = 1; k < p && i > 0; k++) c.set(x, y - k, z, h.roof().block);
            }
            if (x >= 0 && x <= w - 1) {
                for (int yy = plate + 1; yy < y - (p - 1) * (i > 0 ? 1 : 0); yy++) {
                    c.set(x, yy, zf, h.plaster());
                    c.set(x, yy, d - 1, h.plaster());
                }
            }
        }
        // front gable: king post, a pair of attic windows and a lantern under the ridge
        int mx2 = w - 1; // twice the centre
        int crown = plate + p * ((span - 1) / 2);
        if (mx2 % 2 == 0) {
            int mx = mx2 / 2;
            for (int yy = plate + 1; yy < crown - (p - 1); yy++) c.set(mx, yy, zf, States.axis(h.frame(), 'y'));
            if (crown - plate >= 3) {
                c.set(mx - 1, plate + 1, zf, "GLASS_PANE");
                c.set(mx + 1, plate + 1, zf, "GLASS_PANE");
                if (crown - plate >= 5) c.set(mx, plate + 3, zf, "GLASS_PANE");
            }
            c.set(mx, crown - 1, zf - 1, States.hanging("LANTERN"));
        } else {
            int a = mx2 / 2, b = a + 1;
            if (crown - plate >= 3) {
                c.set(a, plate + 1, zf, "GLASS_PANE");
                c.set(b, plate + 1, zf, "GLASS_PANE");
            }
        }
        return top + 1;
    }

    // ------------------------------------------------------------------ windmill

    /**
     * Smock windmill on the green behind the north street: rubble plinth, tapering plastered tower with timber posts
     * and a floor band, a boat-shaped cap, and four diagonal sails (fence spars, cloth on the trailing side) turned
     * to the sea in the south. A second skyline mark for the town besides the lighthouse; static (no ticking blocks).
     */
    static void windmill(Canvas c, Lots lots, int cx, int cz) {
        Canvas m = c.facing(cx, 0, cz, Dir.NORTH);
        int top = 13;
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d <= 4.6) m.set(x, 0, z, d > 3.6 ? rubble(x, 0, z, 77) : "SPRUCE_PLANKS");
                for (int y = 1; y <= top; y++) {
                    double r = y <= 3 ? 4.4 : 4.0 - (y - 4) * 0.11;
                    if (d > r + 0.01) continue;
                    boolean wall = d > r - 1.05;
                    if (!wall) {
                        m.set(x, y, z, BlockSpec.AIR);
                        continue;
                    }
                    String mat;
                    if (y <= 3) mat = rubble(x, y, z, 78);
                    else if (y == 8) mat = "STRIPPED_SPRUCE_LOG";
                    else if ((x == 0 || z == 0) && Math.abs(x) + Math.abs(z) >= 3) mat = "STRIPPED_SPRUCE_LOG";
                    else mat = "CALCITE";
                    m.set(x, y, z, mat.endsWith("_LOG") ? States.axis(mat, y == 8 ? (Math.abs(x) > Math.abs(z) ? 'z' : 'x') : 'y')
                            : BlockSpec.of(mat));
                }
            }
        }
        // door on the east side (toward the street yards), small windows
        m.set(4, 1, 0, BlockSpec.of("SPRUCE_DOOR", "facing=west,half=lower,hinge=left,open=false"));
        m.set(4, 2, 0, BlockSpec.of("SPRUCE_DOOR", "facing=west,half=upper,hinge=left,open=false"));
        m.set(4, 3, 0, States.axis("STRIPPED_SPRUCE_LOG", 'z'));
        m.set(5, 0, 0, "POLISHED_ANDESITE");
        m.set(5, 3, 1, States.hanging("LANTERN"));
        m.set(5, 4, 1, BlockSpec.of("SPRUCE_FENCE"));
        for (int[] wpos : new int[][]{{-3, 6, 1}, {2, 10, -2}, {-2, 11, -2}, {2, 6, 3}}) m.set(wpos[0], wpos[1], wpos[2], "GLASS_PANE");
        // floor inside at the band, a lantern on a chain
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (x * x + z * z <= 6) m.set(x, 8, z, "SPRUCE_PLANKS");
        m.set(0, 7, 0, States.hanging("LANTERN"));
        // cap: boat roof, ridge along z (wind from the sea), overhanging the tower
        int cy = top + 1;
        for (int x = -4; x <= 4; x++) {
            int i = 4 - Math.abs(x);
            int y = cy + i;
            for (int z = -4; z <= 4; z++) {
                if (Math.abs(z) == 4 && Math.abs(x) >= 3) continue;
                if (x == 0) {
                    m.set(x, y, z, "DARK_OAK_PLANKS");
                    m.set(x, y + 1, z, States.slab("DARK_OAK_SLAB", "bottom"));
                } else {
                    m.set(x, y, z, States.stairs("DARK_OAK_STAIRS", x < 0 ? Dir.EAST : Dir.WEST));
                }
                for (int yy = cy; yy < y; yy++) if (Math.abs(z) == 3) m.set(x, yy, z, "SPRUCE_PLANKS");
            }
        }
        // shaft out of the south gable and the sails
        int hy = cy + 1, hz = 5;
        for (int z = 3; z <= hz; z++) m.set(0, hy, z, States.axis("STRIPPED_DARK_OAK_LOG", 'z'));
        m.set(0, hy, hz + 1, "DARK_OAK_PLANKS");
        // four sails in a + (axis-aligned lattices read crisp at every distance; diagonals turn into stair-steps)
        int len = 9;
        int[][] blades = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
        for (int[] b : blades) {
            int px = -b[1], py = b[0]; // trailing side, the same turn for every blade
            for (int a = 1; a <= len; a++) {
                int sx = b[0] * a, sy = b[1] * a;
                m.set(sx, hy + sy, hz + 1, BlockSpec.of("DARK_OAK_FENCE"));
                if (a < 3) continue;
                for (int o = 1; o <= 2; o++) {
                    boolean frame = o == 2 || a == len || a == 3;
                    m.set(sx + px * o, hy + sy + py * o, hz + 1, frame ? BlockSpec.of("SPRUCE_FENCE")
                            : BlockSpec.of(hashOf(sx + px * o, sy + py * o, 79) < 18 ? "LIGHT_GRAY_WOOL" : "WHITE_WOOL"));
                }
            }
        }
        // sacks and a cart by the door
        m.set(6, 1, -2, States.upright("HAY_BLOCK"));
        m.set(6, 1, -1, BlockSpec.of("BARREL", "facing=up"));
        m.set(6, 2, -2, BlockSpec.of("WHITE_CARPET"));
        m.set(6, 1, 2, BlockSpec.of("COMPOSTER"));
        lots.boxes.add(new int[]{cx - 10, cz - 6, cx + 10, cz + 7});
    }

    // ------------------------------------------------------------------ extras

    /**
     * Back yard behind a house (3 deep): a kitchen garden, a flower bed with a bench, or a woodpile, closed by a
     * fence line at the back with a gate; a fence on the left separates it from the neighbour's yard.
     */
    private static void yard(Canvas c, House h, boolean fenceLeft, int seed) {
        int w = h.w(), d = h.d();
        int z0 = d + (h.chimney() == 2 ? 1 : 0), zb = d + 3;
        int kind = Math.floorMod(seed * 7 + w * 3 + d, 3);
        String fence = h.frame().contains("DARK_OAK") ? "DARK_OAK_FENCE" : "SPRUCE_FENCE";
        for (int x = 0; x < w; x++) {
            boolean gate = x == w / 2;
            c.set(x, 1, zb, gate ? BlockSpec.of(fence + "_GATE", "facing=south,open=false,in_wall=false")
                    : BlockSpec.of(fence));
        }
        if (fenceLeft) for (int z = d + 1; z < zb; z++) c.set(0, 1, z, fence);
        String[] crops = {"CARROTS", "POTATOES", "BEETROOTS"};
        for (int x = 1; x < w - 1; x++) {
            for (int z = z0 + 1; z < zb; z++) {
                switch (kind) {
                    case 0 -> { // kitchen garden: crop rows on farmland
                        c.set(x, 0, z, BlockSpec.of("FARMLAND", "moisture=7"));
                        String crop = crops[Math.floorMod(x + seed, crops.length)];
                        c.set(x, 1, z, BlockSpec.of(crop, "age=" + (crop.equals("BEETROOTS") ? 3 : 7)));
                    }
                    case 1 -> { // flower bed along the fence, path in front of it
                        if (z == zb - 1) {
                            String[] f = {"ROSE_BUSH", "PEONY", "LILAC", "OXEYE_DAISY", "CORNFLOWER"};
                            String m = f[Math.floorMod(x * 3 + seed, f.length)];
                            if (m.endsWith("BUSH") || m.equals("PEONY") || m.equals("LILAC")) {
                                c.set(x, 1, z, BlockSpec.of(m, "half=lower"));
                                c.set(x, 2, z, BlockSpec.of(m, "half=upper"));
                            } else {
                                c.set(x, 1, z, m);
                            }
                            c.set(x, 0, z, "ROOTED_DIRT");
                        } else {
                            c.set(x, 0, z, hashOf(x, z, seed) < 50 ? "MOSS_BLOCK" : "GRASS_BLOCK");
                        }
                    }
                    default -> { // woodpile against the house, packed yard
                        c.set(x, 0, z, hashOf(x, z, seed + 1) < 40 ? "COARSE_DIRT" : "PACKED_MUD");
                    }
                }
            }
        }
        if (kind == 1 && w >= 5) { // bench against the back wall
            c.set(1, 1, z0 + 1, States.stairs("SPRUCE_STAIRS", Dir.SOUTH));
            c.set(2, 1, z0 + 1, States.stairs("SPRUCE_STAIRS", Dir.SOUTH));
        }
        if (kind == 2) {
            int n = Math.min(3, w - 3);
            for (int x = 1; x <= n; x++) {
                c.set(x, 1, z0 + 1, States.axis("SPRUCE_LOG", 'x'));
                if (x < n) c.set(x, 2, z0 + 1, States.axis("STRIPPED_SPRUCE_LOG", 'x'));
            }
            c.set(w - 2, 1, z0 + 1, States.upright("HAY_BLOCK"));
            c.set(w - 2, 1, zb - 1, "COMPOSTER");
            c.set(n + 1 < w - 2 ? n + 1 : 1, 1, zb - 1, States.axis("OAK_LOG", 'y')); // chopping block
        }
    }

    /** One-storey lean-to shed against a free side wall: board walls, a single-pitch roof rising to the house. */
    private static void annex(Canvas c, House h, int w, int d, int side, int seed) {
        int z0 = 1, z1 = d - 2;
        int xo = side < 0 ? -1 : w;     // first column outside the wall
        int s = side < 0 ? -1 : 1;
        Dir up = side < 0 ? Dir.EAST : Dir.WEST;
        for (int k = 0; k < 3; k++) {
            int x = xo + s * k;
            for (int z = z0; z <= z1; z++) {
                c.set(x, 0, z, k == 2 || z == z0 || z == z1 ? rubble(x, 0, z, seed) : "SPRUCE_PLANKS");
                boolean wall = k == 2 || z == z0 || z == z1;
                int hgt = k == 2 ? 2 : 3;
                for (int y = 1; y <= 3; y++) {
                    if (!wall || y > hgt) {
                        if (y <= hgt) c.set(x, y, z, BlockSpec.AIR);
                        continue;
                    }
                    boolean post = (k == 2 && (z == z0 || z == z1));
                    c.set(x, y, z, post ? States.axis("STRIPPED_SPRUCE_LOG", 'y')
                            : BlockSpec.of(y == 1 ? rubble(x, 1, z, seed) : "SPRUCE_PLANKS"));
                }
            }
        }
        // roof: the outer two columns at y 3, the inner one at y 4 (stairs rising toward the house), with overhangs
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            c.set(xo + s * 3, 3, z, States.stairs(h.roof() == Roof.TEAL ? "SPRUCE_STAIRS" : h.roof().stairs, up));
            c.set(xo + s * 2, 3, z, States.stairs(h.roof() == Roof.TEAL ? "SPRUCE_STAIRS" : h.roof().stairs, up));
            c.set(xo + s, 4, z, States.stairs(h.roof() == Roof.TEAL ? "SPRUCE_STAIRS" : h.roof().stairs, up));
            c.set(xo, 4, z, States.stairs(h.roof() == Roof.TEAL ? "SPRUCE_STAIRS" : h.roof().stairs, up));
        }
        // a window and a barrel stack in the front face, a door into the shed from the yard side
        c.set(xo + s, 2, z0, "GLASS_PANE");
        c.set(xo + s * 2, 1, z1 - 1, BlockSpec.of("BARREL", "facing=up"));
        c.set(xo + s * 2, 2, z1 - 1, BlockSpec.of("BARREL", "facing=up"));
        c.set(xo + s * 3, 1, z0 + 1, BlockSpec.of("COMPOSTER"));
        c.set(xo + s * 3, 1, z0 + 2, BlockSpec.of("BARREL", "facing=" + (side < 0 ? "west" : "east")));
    }

    /** Rubble chimney against a free gable (or the back wall), through the roof, with a brick pot. */
    private static void chimney(Canvas c, House h, int w, int d, int zf, int ridgeY, int seed) {
        int x, z;
        if (h.chimney() == 2) {
            x = h.w() >= 7 ? w - 2 : 1;
            z = d;
        } else {
            x = h.chimney() < 0 ? -1 : w;
            z = (zf + d - 1) / 2 + (h.sideGable() ? 1 : 0);
        }
        int top = ridgeY + 2;
        for (int y = 0; y <= top; y++) {
            String m = y <= 1 ? rubble(x, y, z, seed) : y >= top - 1 ? "BRICKS" : y < 4 ? "COBBLESTONE" : "STONE_BRICKS";
            c.set(x, y, z, m);
        }
        if (h.smoke()) {
            c.set(x, top + 1, z, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
        } else {
            c.set(x, top + 1, z, States.slab("STONE_BRICK_SLAB", "bottom"));
        }
    }

    /** Lantern-lit rooms behind the windows: a bed, a table and barrels below, a chest upstairs. */
    private static void interior(Canvas c, House h, int w, int d, boolean two, int seed) {
        int cx = w / 2, cz = d / 2;
        hang(c, cx, 3, cz);
        String bed = BEDS[Math.floorMod(seed, BEDS.length)];
        int bx = h.door() <= w / 2 ? w - 2 : 1;
        c.set(bx, 1, d - 3, BlockSpec.of(bed, "facing=south,part=foot,occupied=false"));
        c.set(bx, 1, d - 2, BlockSpec.of(bed, "facing=south,part=head,occupied=false"));
        int tx = bx == 1 ? w - 2 : 1;
        c.set(tx, 1, d - 2, BlockSpec.of("BARREL", "facing=up"));
        if (d >= 6) c.set(tx, 1, d - 3, BlockSpec.of("SPRUCE_STAIRS", "facing=" + (tx == 1 ? "west" : "east")
                + ",half=bottom,shape=straight"));
        if (two) {
            hang(c, cx, 7, cz);
            c.set(bx, 5, d - 2, BlockSpec.of("CHEST", "facing=north"));
        }
    }

    /** A lantern hanging at {@code y}, on a chain up to the first block above (the boards or the roof). */
    private static void hang(Canvas c, int x, int y, int z) {
        int top = y + 1;
        while (top < y + 14 && (c.get(x, top, z) == null || c.get(x, top, z).material().equals("AIR"))) top++;
        for (int k = y + 1; k < top; k++) c.set(x, k, z, States.axis("IRON_CHAIN", 'y'));
        c.set(x, y, z, States.hanging("LANTERN"));
    }

    static int hashOf(int x, int z, int salt) {
        return HubPlanner.hash(x, z, salt);
    }
}
