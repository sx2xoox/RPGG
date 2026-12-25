package gg.resona.dungeon.build;

import gg.resona.dungeon.content.StyleRole;
import gg.resona.dungeon.content.ThemeStyle;
import gg.resona.dungeon.layout.RiftLayout;
import gg.resona.dungeon.layout.RiftLayout.Passage;
import gg.resona.dungeon.layout.RiftLayout.Room;
import gg.resona.dungeon.layout.RoomType;
import gg.resona.dungeon.layout.Side;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

import static gg.resona.dungeon.content.StyleRole.*;

/**
 * Turns a layout and a palette into blocks. Pure: writes into a {@link BlockSink} and returns gameplay points.
 *
 * <p>Every room shares one architectural grammar so the rift reads as one building:
 * <ul>
 *   <li>Walls: plinth row, field, string course on tall rooms, cornice under the ceiling.</li>
 *   <li>Pilasters every four blocks from each wall's centre, so doors are always flanked; bays between them carry
 *       panels (lit windows where the palette has them) and sconces on alternate pilasters.</li>
 *   <li>Ceiling beams continue the pilaster lines across the room; hanging lights sit in the bays between them.</li>
 *   <li>Floors are patterned per room type around the centre and the door paths, never random noise.</li>
 * </ul>
 * Variation inside a role (weathered bricks, moss) comes from a positional hash of the seed.
 */
public final class RiftBuilder {

    /** An invisible light source: nothing collides with it. */
    private static final String FILL_LIGHT = "light[level=15]";

    private final RiftLayout layout;
    private final ThemeStyle style;
    private final BlockSink out;
    private final long seed;
    private final List<RoomFeatures> features = new ArrayList<>();

    private RiftBuilder(RiftLayout layout, ThemeStyle style, BlockSink out) {
        this.layout = layout;
        this.style = style;
        this.out = out;
        this.seed = layout.seed() * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
    }

    /** Builds every room and passage. Returns features indexed by room. */
    public static List<RoomFeatures> build(RiftLayout layout, ThemeStyle style, BlockSink out) {
        RiftBuilder b = new RiftBuilder(layout, style, out);
        for (Passage p : layout.passages()) b.passage(p);
        for (Room r : layout.rooms()) b.features.add(b.room(r));
        return b.features;
    }

    // ------------------------------------------------------------------ primitives

    private long hash(int x, int y, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    /** Uniform 0..1 from a position and a salt. */
    private double chance(int x, int y, int z, int salt) {
        return (hash(x, y + salt * 1031, z) >>> 11) * 0x1.0p-53;
    }

    private void put(int x, int y, int z, StyleRole role) {
        out.set(x, y, z, style.pick(role, hash(x, y, z)));
    }

    private void put(int x, int y, int z, String block) {
        out.set(x, y, z, block);
    }

    private String stairs(Side facing, boolean top) {
        return ThemeStyle.withState(style.first(STAIRS), "facing=" + facing.facing() + ",half=" + (top ? "top" : "bottom"));
    }

    private String slab(boolean top) {
        return ThemeStyle.withState(style.first(SLAB), "type=" + (top ? "top" : "bottom"));
    }

    private String torch(Side facing) {
        return ThemeStyle.withState(style.first(LIGHT_WALL), "facing=" + facing.facing());
    }

    private String beam(boolean alongX, int x, int y, int z) {
        String b = style.pick(BEAM, hash(x, y, z));
        return style.beamAxis() ? ThemeStyle.withState(b, "axis=" + (alongX ? "x" : "z")) : b;
    }

    /** Seal block for a door in a wall that runs along x (north/south walls) or along z. */
    public static String seal(ThemeStyle style, StyleRole role, boolean wallAlongX) {
        String b = style.first(role);
        if (!ThemeStyle.connects(b)) return b;
        return ThemeStyle.withState(b, wallAlongX ? "east=true,west=true" : "north=true,south=true");
    }

    public static String lever(Side facing, boolean powered) {
        return "lever[face=floor,facing=" + facing.facing() + ",powered=" + powered + "]";
    }

    public static String chest(ThemeStyle style, Side facing) {
        return ThemeStyle.withState(style.first(CHEST), "facing=" + facing.facing());
    }

    // ------------------------------------------------------------------ passages

    private void passage(Passage p) {
        boolean alongX = p.side().alongX();
        int len0 = alongX ? p.x0() : p.z0();
        int len1 = alongX ? p.x1() : p.z1();
        int mid = alongX ? p.z0() + 1 : p.x0() + 1;
        int ribPhase = Math.floorMod(len0, 4);
        for (int l = len0; l <= len1; l++) {
            boolean rib = Math.floorMod(l - ribPhase, 4) == 2 && l > len0 && l < len1;
            for (int w = -2; w <= 2; w++) {
                int x = alongX ? l : mid + w;
                int z = alongX ? mid + w : l;
                boolean wall = Math.abs(w) == 2;
                // floor: runner in the middle, bands under ribs
                if (wall) put(x, 0, z, WALL_BASE);
                else if (rib) put(x, 0, z, FLOOR_ACCENT);
                else put(x, 0, z, w == 0 ? FLOOR_ALT : FLOOR);
                // ceiling
                put(x, 5, z, rib ? WALL_TRIM : CEILING);
                if (wall) {
                    for (int y = 1; y <= 4; y++) {
                        if (rib) put(x, y, z, y == 1 ? PILLAR_BASE : y == 4 ? PILLAR_CAP : PILLAR);
                        else put(x, y, z, y == 1 ? WALL_BASE : WALL);
                    }
                } else {
                    for (int y = 1; y <= 4; y++) put(x, y, z, "air");
                }
            }
            if (rib) {
                // sconce on alternating sides of each rib
                boolean left = Math.floorMod((l - ribPhase) / 4, 2) == 0;
                int w = left ? -1 : 1;
                int x = alongX ? l : mid + w;
                int z = alongX ? mid + w : l;
                Side face = alongX ? (left ? Side.SOUTH : Side.NORTH) : (left ? Side.EAST : Side.WEST);
                put(x, 3, z, torch(face));
            }
        }
    }

    // ------------------------------------------------------------------ rooms

    private RoomFeatures room(Room r) {
        RoomFeatures f = new RoomFeatures(r.index());
        f.center = new int[]{r.cx(), 1, r.cz()};
        Set<Long> reserved = new HashSet<>();
        shell(r, f, reserved);
        switch (r.type()) {
            case START -> start(r, f, reserved);
            case COMBAT -> combat(r, f, reserved);
            case CORRIDOR -> corridor(r, f, reserved);
            case TREASURE -> treasure(r, f, reserved);
            case PUZZLE -> puzzle(r, f, reserved);
            case ELITE -> elite(r, f, reserved);
            case BOSS -> boss(r, f, reserved);
        }
        lights(r, reserved);
        ceilingDeco(r, reserved);
        return f;
    }

    private static long cell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private int x0(Room r) {
        return r.cx() - r.halfX();
    }

    private int x1(Room r) {
        return r.cx() + r.halfX();
    }

    private int z0(Room r) {
        return r.cz() - r.halfZ();
    }

    private int z1(Room r) {
        return r.cz() + r.halfZ();
    }

    /** Wall positions offset along a wall from its centre where pilasters stand (|o| = 2, 6, 10 ...). */
    private static List<Integer> pilasterOffsets(int half) {
        List<Integer> out = new ArrayList<>();
        for (int o = 2; o <= half - 2; o += 4) {
            out.add(o);
            out.add(-o);
        }
        return out;
    }

    /** Bay centres between pilasters (|o| = 0, 4, 8 ...), clear of the corner. */
    private static List<Integer> bayOffsets(int half) {
        List<Integer> out = new ArrayList<>();
        out.add(0);
        for (int o = 4; o <= half - 2; o += 4) {
            out.add(o);
            out.add(-o);
        }
        return out;
    }

    /** Interior cell next to the wall of a side, at offset o along that wall. */
    private int[] inner(Room r, Side s, int o, int inset) {
        int d = r.wallOffset(s) - 1 - inset;
        return s.alongX() ? new int[]{r.cx() + s.dx * d, r.cz() + o} : new int[]{r.cx() + o, r.cz() + s.dz * d};
    }

    /** Wall cell of a side at offset o (outward = 0) or behind it (outward = 1). */
    private int[] wallCell(Room r, Side s, int o, int outward) {
        int d = r.wallOffset(s) + outward;
        return s.alongX() ? new int[]{r.cx() + s.dx * d, r.cz() + o} : new int[]{r.cx() + o, r.cz() + s.dz * d};
    }

    private void shell(Room r, RoomFeatures f, Set<Long> reserved) {
        int h = r.height();
        int trimY = h >= 8 ? 4 : -1;
        // floor under walls and ceiling over everything
        for (int x = r.minX(); x <= r.maxX(); x++) {
            for (int z = r.minZ(); z <= r.maxZ(); z++) {
                boolean wall = x == r.minX() || x == r.maxX() || z == r.minZ() || z == r.maxZ();
                if (wall) {
                    put(x, 0, z, WALL_BASE);
                    for (int y = 1; y <= h; y++) {
                        StyleRole role = y == 1 ? WALL_BASE : y == h || y == trimY ? WALL_TRIM : WALL;
                        put(x, y, z, role);
                    }
                }
                put(x, h + 1, z, CEILING);
            }
        }
        // corner columns
        for (int[] c : new int[][]{{x0(r), z0(r)}, {x1(r), z0(r)}, {x0(r), z1(r)}, {x1(r), z1(r)}}) {
            column(c[0], c[1], 1, h, reserved);
        }
        for (Side s : Side.values()) {
            int half = r.wallHalf(s);
            boolean door = r.doors().containsKey(s);
            List<Integer> pil = pilasterOffsets(half);
            for (int i = 0; i < pil.size(); i++) {
                int o = pil.get(i);
                int[] c = inner(r, s, o, 0);
                column(c[0], c[1], 1, h, reserved);
                // sconce on every other pilaster (both sides of a door always get one)
                boolean lit = Math.abs(o) == 2 ? door || Math.floorMod(o / 2, 2) == 1 : (Math.abs(o) / 4) % 2 == 1;
                if (lit && h >= 6) {
                    int[] t = inner(r, s, o, 1);
                    put(t[0], 3, t[1], torch(s.opposite()));
                }
            }
            for (int o : bayOffsets(half)) {
                if (door && Math.abs(o) <= 1) continue;
                panel(r, s, o, h);
            }
            if (door) door(r, s, f, h);
        }
    }

    /** Full-height pilaster or pillar: base, shaft, capital. */
    private void column(int x, int z, int y0, int y1, Set<Long> reserved) {
        for (int y = y0; y <= y1; y++) put(x, y, z, y == y0 ? PILLAR_BASE : y == y1 ? PILLAR_CAP : PILLAR);
        reserved.add(cell(x, z));
    }

    private void panel(Room r, Side s, int o, int h) {
        int top = h - 2;
        if (style.has(WALL_PANEL)) {
            int[] w = wallCell(r, s, o, 0);
            int[] back = wallCell(r, s, o, 1);
            for (int y = 2; y <= top; y++) {
                put(w[0], y, w[1], WALL_PANEL);
                if (style.has(PANEL_LIGHT)) put(back[0], y, back[1], PANEL_LIGHT);
            }
            // sill and head
            put(w[0], 1, w[1], WALL_TRIM);
            put(w[0], top + 1, w[1], WALL_TRIM);
        } else {
            int[] w = wallCell(r, s, o, 0);
            put(w[0], 3, w[1], DOOR_FRAME);
            if (top >= 5) put(w[0], top, w[1], DOOR_FRAME);
        }
    }

    private void door(Room r, Side s, RoomFeatures f, int h) {
        List<int[]> cells = new ArrayList<>();
        for (int o = -2; o <= 2; o++) {
            int[] w = wallCell(r, s, o, 0);
            if (Math.abs(o) == 2) {
                for (int y = 1; y <= 5; y++) put(w[0], y, w[1], DOOR_FRAME);
                continue;
            }
            put(w[0], 0, w[1], FLOOR_ACCENT);
            for (int y = 1; y <= 4; y++) {
                put(w[0], y, w[1], "air");
                cells.add(new int[]{w[0], y, w[1]});
            }
            put(w[0], 5, w[1], DOOR_FRAME);
        }
        f.doorCells.put(s, cells);
    }

    /** Hanging lights in the bays between beams, on a checkerboard. */
    private void lights(Room r, Set<Long> reserved) {
        int h = r.height();
        int chainLen = h >= 12 ? 3 : h >= 9 ? 2 : 1;
        List<Integer> bx = bayOffsets(r.halfX()), bz = bayOffsets(r.halfZ());
        for (int ox : bx) {
            for (int oz : bz) {
                if (Math.floorMod(ox / 4 + oz / 4, 2) != 0) continue;
                int x = r.cx() + ox, z = r.cz() + oz;
                if (r.type() == RoomType.BOSS && Math.hypot(ox, oz) < 6) continue;
                for (int y = h; y > h - chainLen; y--) put(x, y, z, LIGHT_CHAIN);
                put(x, h - chainLen, z, LIGHT_HANGING);
            }
        }
        if (r.type() == RoomType.CORRIDOR) {
            // halls: cross beams on the pilaster lines of the long walls only
            boolean longX = r.halfX() > r.halfZ();
            for (int o : pilasterOffsets(longX ? r.halfX() : r.halfZ())) {
                if (longX) for (int z = z0(r); z <= z1(r); z++) put(r.cx() + o, h, z, beam(false, r.cx() + o, h, z));
                else for (int x = x0(r); x <= x1(r); x++) put(x, h, r.cz() + o, beam(true, x, h, r.cz() + o));
            }
            return;
        }
        // beams continue the pilaster lines: z-running beams at the x offsets, cross beams in large rooms (coffers)
        for (int o : pilasterOffsets(r.halfX())) {
            for (int z = z0(r); z <= z1(r); z++) put(r.cx() + o, h, z, beam(false, r.cx() + o, h, z));
        }
        if (r.halfZ() >= 9) {
            for (int o : pilasterOffsets(r.halfZ())) {
                for (int x = x0(r); x <= x1(r); x++) put(x, h, r.cz() + o, beam(true, x, h, r.cz() + o));
            }
        }
    }

    private void ceilingDeco(Room r, Set<Long> reserved) {
        if (!style.has(DECO_CEILING)) return;
        int h = r.height();
        for (int x = x0(r) + 1; x < x1(r); x++) {
            for (int z = z0(r) + 1; z < z1(r); z++) {
                if (reserved.contains(cell(x, z)) || chance(x, h, z, 7) > 0.025) continue;
                int dx = x - r.cx(), dz = z - r.cz();
                if (Math.floorMod(dx, 4) == 2 || Math.floorMod(dz, 4) == 2) continue; // beams
                if (Math.floorMod(dx, 4) == 0 && Math.floorMod(dz, 4) == 0) continue; // lights
                put(x, h, z, DECO_CEILING);
            }
        }
    }

    // ------------------------------------------------------------------ floor helpers

    private boolean onDoorPath(Room r, int x, int z) {
        for (Side s : r.doors().keySet()) {
            int dx = x - r.cx(), dz = z - r.cz();
            if (s.alongX()) {
                if (Math.abs(dz) <= 1 && Integer.signum(dx) == s.dx) return true;
            } else if (Math.abs(dx) <= 1 && Integer.signum(dz) == s.dz) return true;
        }
        return false;
    }

    private interface FloorRule {
        StyleRole at(int dx, int dz);
    }

    private void floor(Room r, FloorRule rule) {
        for (int x = x0(r); x <= x1(r); x++) {
            for (int z = z0(r); z <= z1(r); z++) put(x, 0, z, rule.at(x - r.cx(), z - r.cz()));
        }
    }

    private void corners(Room r, Set<Long> reserved, int salt) {
        if (!style.has(DECO_CORNER)) return;
        int[][] cs = {{x0(r), z0(r), 1, 1}, {x1(r), z0(r), -1, 1}, {x0(r), z1(r), 1, -1}, {x1(r), z1(r), -1, -1}};
        for (int[] c : cs) {
            // corner column sits in the corner cell; cluster beside it
            int[][] spots = {{c[0] + c[2], c[1]}, {c[0], c[1] + c[3]}, {c[0] + c[2], c[1] + c[3]}};
            for (int i = 0; i < spots.length; i++) {
                int x = spots[i][0], z = spots[i][1];
                if (reserved.contains(cell(x, z)) || onDoorPath(r, x, z)) continue;
                if (i == 2 && chance(x, 1, z, salt) < 0.5) continue;
                put(x, 1, z, DECO_CORNER);
                reserved.add(cell(x, z));
            }
        }
    }

    /** Sparse floor clutter along the walls (one block in from the wall). */
    private void edgeClutter(Room r, Set<Long> reserved, double density) {
        if (!style.has(DECO_FLOOR)) return;
        for (int x = x0(r); x <= x1(r); x++) {
            for (int z = z0(r); z <= z1(r); z++) {
                int dx = x - r.cx(), dz = z - r.cz();
                int edge = Math.max(Math.abs(dx) - r.halfX(), Math.abs(dz) - r.halfZ());
                if (edge < -1) continue;
                if (reserved.contains(cell(x, z)) || onDoorPath(r, x, z)) continue;
                if (chance(x, 1, z, 3) > density) continue;
                put(x, 1, z, DECO_FLOOR);
            }
        }
    }

    /** Freestanding pillar with a stair plinth and sconces on the sides that face the centre. */
    private void pillar(Room r, int x, int z, int h, Set<Long> reserved, boolean sconces) {
        column(x, z, 1, h, reserved);
        for (Side s : Side.values()) {
            int px = x + s.dx, pz = z + s.dz;
            // back of the stair against the shaft
            put(px, 1, pz, stairs(s.opposite(), false));
            reserved.add(cell(px, pz));
            if (sconces && h >= 6) {
                int towardX = Integer.signum(r.cx() - x), towardZ = Integer.signum(r.cz() - z);
                if (s.dx != 0 && s.dx == towardX || s.dz != 0 && s.dz == towardZ) put(px, 3, pz, torch(s));
            }
        }
        for (int[] d : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            put(x + d[0], 1, z + d[1], slab(false));
            reserved.add(cell(x + d[0], z + d[1]));
        }
        put(x, h, z, PILLAR_CAP);
    }

    private void pedestal(int x, int z, StyleRole top, Set<Long> reserved) {
        put(x, 1, z, PILLAR_BASE);
        put(x, 2, z, top);
        reserved.add(cell(x, z));
    }

    private void ringSpawns(Room r, RoomFeatures f, Set<Long> reserved, double radius, int count, double phase, int y) {
        for (int i = 0; i < count; i++) {
            double a = phase + i * (Math.PI * 2 / count);
            int x = r.cx() + (int) Math.round(Math.cos(a) * radius);
            int z = r.cz() + (int) Math.round(Math.sin(a) * radius);
            if (Math.abs(x - r.cx()) > r.halfX() - 1 || Math.abs(z - r.cz()) > r.halfZ() - 1) continue;
            if (reserved.contains(cell(x, z))) continue;
            f.spawns.add(new int[]{x, y, z});
        }
    }

    // ------------------------------------------------------------------ room types

    private Side onlyDoor(Room r) {
        return r.doors().keySet().iterator().next();
    }

    private void start(Room r, RoomFeatures f, Set<Long> reserved) {
        Side out = r.doors().keySet().stream().findFirst().orElse(Side.EAST);
        Side back = out.opposite();
        floor(r, (dx, dz) -> {
            double d = Math.hypot(dx, dz);
            int edge = Math.max(Math.abs(dx), Math.abs(dz));
            if (d < 1.5) return FLOOR_INLAY;
            if (d >= 2.5 && d < 3.5) return FLOOR_ACCENT;
            if (edge == r.halfX()) return FLOOR_ALT;
            if (onDoorPath(r, r.cx() + dx, r.cz() + dz) && Math.abs(out.alongX() ? dz : dx) == 0) return FLOOR_ACCENT;
            return Math.floorMod(dx + dz, 2) == 0 ? FLOOR : FLOOR_ALT;
        });
        // exit stone on a dais against the back wall, flanked by lit pedestals
        int[] e = inner(r, back, 0, 1);
        Side across = back.clockwise();
        for (int a = -1; a <= 1; a++) {
            for (int b = 0; b <= 1; b++) {
                int x = e[0] + across.dx * a - back.dx * b, z = e[1] + across.dz * a - back.dz * b;
                put(x, 0, z, FLOOR_INLAY);
                if (a != 0 || b != 0) {
                    put(x, 1, z, slab(false));
                    reserved.add(cell(x, z));
                }
            }
        }
        put(e[0], 1, e[1], style.first(EXIT));
        reserved.add(cell(e[0], e[1]));
        f.exit = new int[]{e[0], 1, e[1]};
        for (int a : new int[]{-3, 3}) pedestal(e[0] + across.dx * a, e[1] + across.dz * a, LIGHT_BLOCK, reserved);
        // benches along the side walls, backs against the wall
        for (Side s : new Side[]{across, across.opposite()}) {
            for (int o : bayOffsets(r.wallHalf(s))) {
                if (Math.abs(o) > r.wallHalf(s) - 3) continue;
                int[] c = inner(r, s, o, 0);
                if (reserved.contains(cell(c[0], c[1]))) continue;
                put(c[0], 1, c[1], stairs(s, false));
                reserved.add(cell(c[0], c[1]));
            }
        }
        corners(r, reserved, 1);
        edgeClutter(r, reserved, 0.06);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            f.respawns.add(new int[]{r.cx() + (int) Math.round(Math.cos(a) * 3.5), 1, r.cz() + (int) Math.round(Math.sin(a) * 3.5)});
        }
    }

    private void combat(Room r, RoomFeatures f, Set<Long> reserved) {
        int half = r.halfX();
        floor(r, (dx, dz) -> {
            double d = Math.hypot(dx, dz);
            int edge = Math.max(Math.abs(dx), Math.abs(dz));
            if (d < 1.5) return FLOOR_INLAY;
            if (d >= 2.5 && d < 3.5) return FLOOR_ACCENT;
            if (edge == half) return FLOOR_ACCENT;
            if (onDoorPath(r, r.cx() + dx, r.cz() + dz) && d >= 3.5) return FLOOR_ACCENT;
            return Math.floorMod(Math.floorDiv(dx + 1, 3) + Math.floorDiv(dz + 1, 3), 2) == 0 ? FLOOR : FLOOR_ALT;
        });
        int p = (half + 1) / 2 + 1;
        for (int[] c : new int[][]{{p, p}, {p, -p}, {-p, p}, {-p, -p}}) {
            pillar(r, r.cx() + c[0], r.cz() + c[1], r.height(), reserved, true);
        }
        corners(r, reserved, 2);
        edgeClutter(r, reserved, 0.05);
        ringSpawns(r, f, reserved, half - 2.5, 10, Math.PI / 10, 1);
        ringSpawns(r, f, reserved, 3, 4, Math.PI / 4, 1);
    }

    private void corridor(Room r, RoomFeatures f, Set<Long> reserved) {
        boolean longX = r.halfX() > r.halfZ();
        int shortHalf = longX ? r.halfZ() : r.halfX();
        int longHalf = longX ? r.halfX() : r.halfZ();
        floor(r, (dx, dz) -> {
            int l = longX ? dx : dz, w = longX ? dz : dx;
            if (Math.abs(w) <= 1) return Math.floorMod(l, 4) == 0 ? FLOOR_INLAY : FLOOR_ACCENT;
            if (Math.floorMod(l, 4) == 2) return FLOOR_ALT;
            if (Math.abs(w) == shortHalf) return FLOOR_ALT;
            return FLOOR;
        });
        // arch corbels under the beams: upside-down stairs stepping out from the long walls
        int h = r.height();
        for (int l = -longHalf; l <= longHalf; l++) {
            if (Math.floorMod(l, 4) != 2 || Math.abs(l) > longHalf - 2) continue;
            for (int sgn : new int[]{-1, 1}) {
                int w = sgn * (shortHalf - 1);
                int x = longX ? r.cx() + l : r.cx() + w;
                int z = longX ? r.cz() + w : r.cz() + l;
                Side toward = longX ? (sgn < 0 ? Side.NORTH : Side.SOUTH) : (sgn < 0 ? Side.WEST : Side.EAST);
                put(x, h - 1, z, stairs(toward, true));
            }
        }
        // statues/urns in the bays of the long walls
        if (style.has(DECO_CORNER)) {
            Side[] longWalls = longX ? new Side[]{Side.NORTH, Side.SOUTH} : new Side[]{Side.WEST, Side.EAST};
            for (Side s : longWalls) {
                for (int o : bayOffsets(longHalf)) {
                    if (Math.abs(o) > longHalf - 2 || Math.floorMod(o, 8) != 4) continue;
                    int[] c = inner(r, s, o, 0);
                    put(c[0], 1, c[1], DECO_CORNER);
                    reserved.add(cell(c[0], c[1]));
                }
            }
        }
        for (int l = -longHalf + 2; l <= longHalf - 2; l += 3) {
            for (int w : new int[]{-2, 0, 2}) {
                int x = longX ? r.cx() + l : r.cx() + w;
                int z = longX ? r.cz() + w : r.cz() + l;
                if (!reserved.contains(cell(x, z))) f.spawns.add(new int[]{x, 1, z});
            }
        }
    }

    private void treasure(Room r, RoomFeatures f, Set<Long> reserved) {
        Side in = onlyDoor(r);
        floor(r, (dx, dz) -> {
            double d = Math.hypot(dx, dz);
            if (d < 1.5) return FLOOR_INLAY;
            if (d >= 2.5 && d < 3.5) return FLOOR_ACCENT;
            if (Math.abs(dx) == Math.abs(dz)) return FLOOR_ALT;
            if (d >= 5 && d < 5.8) return FLOOR_ACCENT;
            return FLOOR;
        });
        // two-step dais: 5x5 slab skirt, 3x3 raised block, chest on top
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = r.cx() + dx, z = r.cz() + dz;
                boolean inner = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                put(x, 1, z, inner ? style.pick(FLOOR_INLAY, hash(x, 1, z)) : slab(false));
                reserved.add(cell(x, z));
            }
        }
        if (style.has(RUG)) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != 3) continue;
                    int x = r.cx() + dx, z = r.cz() + dz;
                    if (!reserved.contains(cell(x, z))) put(x, 1, z, RUG);
                }
            }
        }
        f.chest = new int[]{r.cx(), 2, r.cz()};
        f.chestFacing = in;
        put(r.cx(), 2, r.cz(), chest(style, in));
        for (int[] d : new int[][]{{4, 4}, {4, -4}, {-4, 4}, {-4, -4}}) pedestal(r.cx() + d[0], r.cz() + d[1], LIGHT_BLOCK, reserved);
        corners(r, reserved, 3);
        edgeClutter(r, reserved, 0.14);
    }

    private void puzzle(Room r, RoomFeatures f, Set<Long> reserved) {
        Side in = onlyDoor(r);
        Side back = in.opposite();
        floor(r, (dx, dz) -> {
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) return dx == 0 && dz == 0 ? FLOOR_INLAY : FLOOR_ACCENT;
            if (Math.floorMod(dx + 2, 4) == 0 || Math.floorMod(dz + 2, 4) == 0) return FLOOR_ACCENT;
            return Math.floorMod(Math.floorDiv(dx + 2, 4) + Math.floorDiv(dz + 2, 4), 2) == 0 ? FLOOR : FLOOR_ALT;
        });
        List<ThemeStyle.Entry> colours = style.entries(PUZZLE);
        int n = Math.min(4, colours.size());
        // pedestals in a row across the room, levers on top
        Side across = back.clockwise();
        int[] offsets = {-4, -1, 2, 5};
        int shift = -1;
        SplittableRandom rng = new SplittableRandom(seed ^ r.index());
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < n; i++) order.add(i);
        for (int i = order.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = order.get(i);
            order.set(i, order.get(j));
            order.set(j, t);
        }
        f.leverOrder = order.stream().mapToInt(Integer::intValue).toArray();
        // positions shuffled independently of the order, so the hint is not the left-to-right layout
        List<Integer> place = new ArrayList<>(order);
        for (int i = place.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            int t = place.get(i);
            place.set(i, place.get(j));
            place.set(j, t);
        }
        int[][] levers = new int[n][];
        for (int i = 0; i < n; i++) {
            int a = offsets[i] + shift;
            int x = r.cx() + across.dx * a + back.dx * 2, z = r.cz() + across.dz * a + back.dz * 2;
            int colour = place.get(i);
            put(x, 1, z, PILLAR_BASE);
            put(x, 2, z, colours.get(colour).block());
            put(x, 3, z, lever(in, false));
            reserved.add(cell(x, z));
            levers[colour] = new int[]{x, 3, z};
        }
        for (int[] l : levers) f.levers.add(l);
        // hint on the back wall: the pull order, framed
        int[] hintOffsets = {-3, -1, 1, 3};
        for (int i = 0; i < n; i++) {
            int[] w = wallCell(r, back, hintOffsets[i] * (back == Side.NORTH || back == Side.EAST ? 1 : -1), 0);
            int colour = f.leverOrder[i];
            put(w[0], 3, w[1], colours.get(colour).block());
            put(w[0], 4, w[1], colours.get(colour).block());
            put(w[0], 2, w[1], DOOR_FRAME);
            put(w[0], 5, w[1], DOOR_FRAME);
        }
        for (int o : new int[]{-2, 0, 2}) {
            int[] w = wallCell(r, back, o, 0);
            for (int y = 2; y <= 5; y++) put(w[0], y, w[1], DOOR_FRAME);
        }
        f.chest = new int[]{r.cx(), 1, r.cz()};
        f.chestFacing = in;
        corners(r, reserved, 4);
        edgeClutter(r, reserved, 0.05);
    }

    private void elite(Room r, RoomFeatures f, Set<Long> reserved) {
        int half = r.halfX();
        floor(r, (dx, dz) -> {
            int d = Math.max(Math.abs(dx), Math.abs(dz));
            if (d == 0) return FLOOR_INLAY;
            if (d == 3 || d == 6) return FLOOR_ACCENT;
            if (d == half) return FLOOR_ALT;
            if (Math.abs(dx) == Math.abs(dz) && d < 6) return FLOOR_ALT;
            return Math.floorMod(d, 2) == 0 ? FLOOR : FLOOR_ALT;
        });
        // heavy 2x2 piers in the corners
        int h = r.height();
        for (int[] c : new int[][]{{x0(r), z0(r), 1, 1}, {x1(r), z0(r), -1, 1}, {x0(r), z1(r), 1, -1}, {x1(r), z1(r), -1, -1}}) {
            for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) column(c[0] + c[2] * a, c[1] + c[3] * b, 1, h, reserved);
            int tx = c[0] + c[2] * 2, tz = c[1] + c[3];
            put(tx, 4, tz, torch(c[2] > 0 ? Side.EAST : Side.WEST));
            put(c[0] + c[2], 4, c[1] + c[3] * 2, torch(c[3] > 0 ? Side.SOUTH : Side.NORTH));
        }
        // braziers on the axes, clear of doors
        for (Side s : Side.values()) {
            int[] c = inner(r, s, 0, 2);
            if (r.doors().containsKey(s)) continue;
            pedestal(c[0], c[1], BRAZIER, reserved);
        }
        edgeClutter(r, reserved, 0.04);
        ringSpawns(r, f, reserved, 2, 3, 0, 1);
        ringSpawns(r, f, reserved, 5, 6, Math.PI / 6, 1);
    }

    /** Distance of the guardian room's columns from its centre. */
    static final double COLUMNS = 15.5;

    private void boss(Room r, RoomFeatures f, Set<Long> reserved) {
        int half = r.halfX();
        floor(r, (dx, dz) -> {
            double d = Math.hypot(dx, dz);
            boolean spoke = (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz)) && d > 5.5;
            if (d < 3) return FLOOR_INLAY;
            if (spoke) return FLOOR_ACCENT;
            if (d >= 5.5 && d < 6.5 || d >= 10.5 && d < 11.5 || d >= 15.5 && d < 16.5 || d >= half - 0.5 && d < half + 0.5) return FLOOR_ACCENT;
            return Math.floorMod((int) Math.floor(d / 2.5), 2) == 0 ? FLOOR : FLOOR_ALT;
        });
        // unseen fill light over the whole fighting floor, so a dark theme stays readable; what is built later wins
        for (int dx = -16; dx <= 16; dx += 2) {
            for (int dz = -16; dz <= 16; dz += 2) {
                if (Math.hypot(dx, dz) <= 17) put(r.cx() + dx, 3, r.cz() + dz, FILL_LIGHT);
            }
        }
        // dais: raised disc and a slab step around it
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double d = Math.hypot(dx, dz);
                int x = r.cx() + dx, z = r.cz() + dz;
                if (d < 4.5) put(x, 1, z, d < 1.5 ? FLOOR_INLAY : d < 3.5 ? FLOOR : FLOOR_ACCENT);
                else if (d < 5.5) put(x, 1, z, slab(false));
            }
        }
        int h = r.height();
        // eight columns between the spokes, set back to the walls: the widest guardian (RiftRun.GUARDIAN_WIDTH) walks the
        // whole inner ring and passes between any two of them
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            int x = r.cx() + (int) Math.round(Math.cos(a) * COLUMNS), z = r.cz() + (int) Math.round(Math.sin(a) * COLUMNS);
            pillar(r, x, z, h, reserved, true);
        }
        // braziers on the diagonal spokes, in the corners behind the columns
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            int x = r.cx() + (int) Math.round(Math.cos(a) * 22), z = r.cz() + (int) Math.round(Math.sin(a) * 22);
            pedestal(x, z, BRAZIER, reserved);
        }
        // chandeliers over the dais ring
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2;
            int x = r.cx() + (int) Math.round(Math.cos(a) * 7), z = r.cz() + (int) Math.round(Math.sin(a) * 7);
            for (int y = h; y > h - 4; y--) put(x, y, z, LIGHT_CHAIN);
            put(x, h - 4, z, LIGHT_HANGING);
        }
        // lamps set flush into the floor: the heart and rim of the dais, then the inlaid ring around it. The walls and
        // chandeliers are too far to reach the middle, and nothing may stand in the guardian's way
        put(r.cx(), 1, r.cz(), LIGHT_BLOCK);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            put(r.cx() + (int) Math.round(Math.cos(a) * 4), 1, r.cz() + (int) Math.round(Math.sin(a) * 4), LIGHT_BLOCK);
            put(r.cx() + (int) Math.round(Math.cos(a) * 11), 0, r.cz() + (int) Math.round(Math.sin(a) * 11), LIGHT_BLOCK);
        }
        corners(r, reserved, 5);
        edgeClutter(r, reserved, 0.04);
        f.guardian = new int[]{r.cx(), 2, r.cz()};
        ringSpawns(r, f, reserved, 12, 8, 0, 1);
    }
}
