package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Flat-roofed desert houses for the Glass Dunes (docs/WORLD.md §2.3, §3.4): thick plastered walls that darken toward
 * a battered stone foot, a string course at every floor, protruding roof beams (vigas), a parapet with stepped
 * merlons and rain spouts, an arched entrance niche with a bench, small deep windows with painted shutters or
 * wooden lattice screens, and one of several crowns — a plain roof terrace with an awning, a set-back upper storey,
 * a plaster dome, or a wind tower. Outside stairs climb to the roof. Interiors get rugs, cushions, jars, a hearth
 * pot, shelves and a hanging lantern.
 *
 * <p>Every house is a pure function of its {@link Spec}; the salt varies bays, shutters, merlons, the crown details
 * and the furniture, so a street built from one generator never repeats.
 */
public final class Adobe {
    private Adobe() {
    }

    /** What crowns the house. */
    public enum Crown { TERRACE, UPPER, DOME, WIND }

    /** Interior fit-out. */
    public enum Fit { HOME, SHOP, WEAVER, OFFICE, INN, STORE }

    /**
     * Footprint x0..x0+w-1, z0..z0+d-1 (outer wall faces) on ground top {@code ground}; the door is on the {@code door}
     * side ({@code doorAt} cells from that side's left end, or -1 for the middle). {@code stories} 1 or 2.
     * {@code stair}: outside stair to the roof on the side to the right of the door (+1), left (-1) or none (0).
     */
    public record Spec(int x0, int z0, int w, int d, int ground, int stories, Dir door, int doorAt, Desert.Finish finish,
                       Crown crown, int stair, String wood, String shutter, Fit fit, long salt) {
    }

    /** Where things ended up: door cell, the cell in front of it, floor, roof surface y, inner box. */
    public record Built(int doorX, int doorZ, int frontX, int frontZ, int floorY, int roofY, int topY, int[] inner) {
    }

    static final int STOREY = 5;

    public static Built build(BlockPlan plan, Ground g, Spec s) {
        int x0 = s.x0(), z0 = s.z0(), x1 = x0 + s.w() - 1, z1 = z0 + s.d() - 1;
        int G = s.ground();
        long salt = s.salt();
        Desert.Finish f = s.finish();
        int roofY = G + STOREY * s.stories();
        // clear the volume, lay the foundation down to the ground everywhere under the footprint
        for (int x = x0 - 1; x <= x1 + 1; x++) {
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                for (int y = G + 1; y <= roofY + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                plan.set(x, G, z, edge ? f.ramp()[0].block() : BlockSpec.of(floor(s, x, z)));
                int gt = g.top(x, z);
                for (int y = Math.min(gt + 1, G - 2); y < G; y++) plan.set(x, y, z, f.ramp()[0].block());
            }
        }
        // storeys
        int[] box = {x0, z0, x1, z1};
        int[] upper = box;
        boolean setback = s.stories() == 2 && s.crown() == Crown.UPPER;
        walls(plan, s, box, G, 0, roofY);
        if (setback) {
            upper = setback(s, box);
            roof(plan, s, box, G + STOREY, salt + 1, true);
            walls(plan, s, upper, G + STOREY, 1, roofY);
            roof(plan, s, upper, roofY, salt + 2, true);
        } else {
            if (s.stories() == 2) walls(plan, s, box, G + STOREY, 1, roofY);
            roof(plan, s, box, roofY, salt + 1, true);
        }
        // battered foot: bottom stairs leaning on the wall all round (except at the door)
        int dx, dz;
        boolean doorOnZ = s.door() == Dir.NORTH || s.door() == Dir.SOUTH;
        int sideLen = doorOnZ ? s.w() : s.d();
        int at = s.doorAt() >= 0 ? s.doorAt() : sideLen / 2;
        at = Math.max(1, Math.min(sideLen - 2, at));
        Dir right = s.door().cw(1);
        int[] start = sideStart(s.door(), x0, z0, x1, z1);
        dx = start[0] + right.dx * at;
        dz = start[1] + right.dz * at;
        foot(plan, s, box, G, dx, dz);
        int topY = roofY + 2;
        // entrance
        entrance(plan, s, dx, G + 1, dz);
        int fx = dx + s.door().dx, fz = dz + s.door().dz;
        // crown
        int deckY = G + STOREY * s.stories();
        switch (s.crown()) {
            case DOME -> {
                double cx = (upper[0] + upper[2] + 1) / 2.0, cz = (upper[1] + upper[3] + 1) / 2.0;
                double r = Math.min(upper[2] - upper[0] + 1, upper[3] - upper[1] + 1) / 2.0 - 1.0;
                int dy = deckY + 1;
                // a short octagonal drum ring so the dome stands on the parapet instead of sinking behind it
                Domes.drum(plan, cx, dy, cz, r + 0.2, 2, 0, f.ramp()[2], f.band(), BlockSpec.AIR);
                Domes.build(plan, cx, dy + 2, cz, r + 0.2, r * 1.05, Domes.Profile.HEMI, 1.6,
                        Domes.plaster(cx, cz, new Mat[]{f.ramp()[1], f.ramp()[2], f.ramp()[3]}, 0, null, salt + 9));
                Domes.finial(plan, (int) Math.floor(cx), dy + 2 + (int) Math.ceil(r * 1.05) - 1, (int) Math.floor(cz), false);
                topY = dy + 2 + (int) Math.ceil(r * 1.05) + 1;
            }
            case WIND -> {
                // wind tower on the back corner opposite the stair
                Dir back = s.door().opposite();
                int cxw = back == Dir.NORTH || back == Dir.SOUTH ? (s.stair() > 0 ? x0 + 1 : x1 - 1) : (back == Dir.WEST ? x0 + 1 : x1 - 1);
                int czw = back == Dir.NORTH ? z0 + 1 : back == Dir.SOUTH ? z1 - 1 : (s.stair() > 0 ? z0 + 1 : z1 - 1);
                topY = windTower(plan, f, cxw, czw, deckY + 1, 7 + (int) (Rand.u(salt, 7) * 4), salt + 10);
            }
            case TERRACE -> terraceShade(plan, s, box, deckY, salt + 11);
            default -> {
            }
        }
        if (s.stair() != 0) outsideStair(plan, g, s, box, G, deckY);
        interior(plan, s, box, G, dx, dz);
        return new Built(dx, dz, fx, fz, G + 1, deckY, topY, new int[]{x0 + 1, z0 + 1, x1 - 1, z1 - 1});
    }

    private static String floor(Spec s, int x, int z) {
        return switch (s.fit()) {
            case OFFICE, INN -> "SMOOTH_SANDSTONE";
            case SHOP, STORE -> "CUT_SANDSTONE";
            default -> Rand.patch(s.salt() + 3, x, z, 2.5) > 0.35 ? "SMOOTH_SANDSTONE" : "PACKED_MUD";
        };
    }

    private static int[] setback(Spec s, int[] b) {
        // the door side and one other side step back two blocks: a roof terrace in front of the upper room
        int[] o = b.clone();
        switch (s.door()) {
            case NORTH -> o[1] += 3;
            case SOUTH -> o[3] -= 3;
            case WEST -> o[0] += 3;
            default -> o[2] -= 3;
        }
        if (Rand.u(s.salt(), 21) < 0.5) {
            if (s.door() == Dir.NORTH || s.door() == Dir.SOUTH) o[0] += 2;
            else o[1] += 2;
        }
        return o;
    }

    private static int[] sideStart(Dir side, int x0, int z0, int x1, int z1) {
        // left end of a side as seen from outside (the right direction = side.cw(1))
        return switch (side) {
            case NORTH -> new int[]{x0, z0};   // right = east
            case SOUTH -> new int[]{x1, z1};   // right = west
            case EAST -> new int[]{x1, z0};    // right = south
            default -> new int[]{x0, z1};      // west: right = north
        };
    }

    // ------------------------------------------------------------------ walls

    private static void walls(BlockPlan plan, Spec s, int[] b, int base, int st, int roofY) {
        Desert.Finish f = s.finish();
        long salt = s.salt() + st * 97;
        int x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
        int wallTop = base + STOREY - 1;   // beam row
        if (st > 0) {
            // the floor row of an upper storey: string course outside, floor boards inside
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    plan.set(x, base, z, edge ? f.band().block() : BlockSpec.of(s.wood() + "_PLANKS"));
                }
            }
        }
        for (Dir out : Dir.values()) {
            int len = (out == Dir.NORTH || out == Dir.SOUTH) ? x1 - x0 + 1 : z1 - z0 + 1;
            Dir along = out == Dir.NORTH ? Dir.WEST : out == Dir.SOUTH ? Dir.EAST : out == Dir.EAST ? Dir.NORTH : Dir.SOUTH;
            int sx = out == Dir.NORTH ? x1 : out == Dir.SOUTH ? x0 : out == Dir.EAST ? x1 : x0;
            int sz = out == Dir.NORTH ? z0 : out == Dir.SOUTH ? z1 : out == Dir.EAST ? z1 : z0;
            boolean[] win = windows(len, salt + out.ordinal());
            for (int i = 0; i < len; i++) {
                int x = sx + along.dx * i, z = sz + along.dz * i;
                boolean corner = i == 0 || i == len - 1;
                for (int y = base + 1; y <= wallTop; y++) {
                    double h = (y - (s.ground() + 1)) / (double) Math.max(1, roofY - s.ground());
                    BlockSpec spec;
                    if (y == wallTop) spec = f.band().block();                       // string course at the floor line
                    else if (corner && y == base + 1 && st == 0) spec = f.ramp()[0].block();
                    else spec = Desert.wall(f, x, y, z, h, corner ? 0.1 : 0, salt + 5).block();
                    plan.set(x, y, z, spec);
                }
                if (!corner && win[i]) window(plan, s, x, base + 2, z, out, along, st, salt + i * 13 + out.ordinal());
                // vigas: beam ends through the wall under the string course on the two long sides
                boolean longSide = len >= Math.max(x1 - x0 + 1, z1 - z0 + 1);
                if (longSide && !corner && i % 2 == 1 && !win[i] && Rand.u(salt + 31, x, z) < 0.9) {
                    plan.setIfAbsent(x + out.dx, wallTop, z + out.dz, BlockSpec.of("STRIPPED_" + s.wood() + "_LOG",
                            "axis=" + (out.dx != 0 ? "x" : "z")));
                }
            }
        }
        // floor / ceiling: beams across the short span, planks between
        boolean beamsAlongX = (x1 - x0) < (z1 - z0);
        for (int x = x0 + 1; x < x1; x++) {
            for (int z = z0 + 1; z < z1; z++) {
                boolean beam = beamsAlongX ? (z - z0) % 2 == 1 : (x - x0) % 2 == 1;
                plan.set(x, wallTop, z, beam ? BlockSpec.of("STRIPPED_" + s.wood() + "_LOG", "axis=" + (beamsAlongX ? "x" : "z"))
                        : BlockSpec.of(s.wood() + "_PLANKS"));
                for (int y = base + 1; y < wallTop; y++) plan.set(x, y, z, BlockSpec.AIR);
            }
        }
    }

    /** Window bays: never next to a corner, never two in a row, about one per three blocks. */
    private static boolean[] windows(int len, long salt) {
        boolean[] w = new boolean[len];
        int phase = (int) (Rand.u(salt, 1) * 2);
        for (int i = 2; i < len - 2; i++) {
            if ((i + phase) % 3 == 0) w[i] = true;
        }
        if (len >= 5 && len <= 6) {
            w[len / 2] = true;
        }
        return w;
    }

    private static void window(BlockPlan plan, Spec s, int x, int y, int z, Dir out, Dir along, int st, long salt) {
        double kind = Rand.u(salt, 3);
        int ox = x + out.dx, oz = z + out.dz;
        if (st == 1 && kind < 0.55) {
            // wooden lattice screen (oriel) on the upper storey: two rows of lattice, a sill below and a hood above
            plan.set(x, y, z, BlockSpec.of("GLASS_PANE"));
            plan.set(x, y + 1, z, BlockSpec.of("GLASS_PANE"));
            plan.set(ox, y, oz, BlockSpec.of(s.wood() + "_TRAPDOOR", "facing=" + out.opposite().id() + ",half=bottom,open=true"));
            plan.set(ox, y + 1, oz, BlockSpec.of(s.wood() + "_TRAPDOOR", "facing=" + out.opposite().id() + ",half=bottom,open=true"));
            plan.set(ox, y - 1, oz, BlockSpec.of(s.wood() + "_STAIRS", "facing=" + out.opposite().id() + ",half=top,shape=straight"));
            plan.set(ox, y + 2, oz, BlockSpec.of(s.wood() + "_SLAB", "type=bottom"));
            return;
        }
        // small deep window: iron bars or glass pane, a dressed sill and a lintel slab, shutters on some
        boolean tall = kind > 0.8;
        plan.set(x, y, z, BlockSpec.of(kind < 0.35 ? "IRON_BARS" : "GLASS_PANE"));
        if (tall) plan.set(x, y + 1, z, BlockSpec.of(kind < 0.35 ? "IRON_BARS" : "GLASS_PANE"));
        Mat trim = s.finish().trim();
        plan.setIfAbsent(ox, y - 1, oz, trim.stairs(out.opposite(), true));
        plan.setIfAbsent(ox, y + (tall ? 2 : 1), oz, trim.slab(false));
        if (Rand.u(salt, 4) < 0.6 && s.shutter() != null) {
            plan.setIfAbsent(ox + along.dx, y, oz + along.dz, BlockSpec.of(s.shutter() + "_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
            plan.setIfAbsent(ox - along.dx, y, oz - along.dz, BlockSpec.of(s.shutter() + "_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true"));
        }
    }

    // ------------------------------------------------------------------ foot, roof, parapet

    private static void foot(BlockPlan plan, Spec s, int[] b, int G, int doorX, int doorZ) {
        Mat foot = s.finish().ramp()[0];
        for (Dir out : Dir.values()) {
            int len = (out == Dir.NORTH || out == Dir.SOUTH) ? b[2] - b[0] + 1 : b[3] - b[1] + 1;
            for (int i = 0; i < len; i++) {
                int x = out == Dir.NORTH || out == Dir.SOUTH ? b[0] + i : (out == Dir.WEST ? b[0] : b[2]);
                int z = out == Dir.EAST || out == Dir.WEST ? b[1] + i : (out == Dir.NORTH ? b[1] : b[3]);
                if (Math.abs(x - doorX) <= 2 && Math.abs(z - doorZ) <= 2) continue;
                int ox = x + out.dx, oz = z + out.dz;
                plan.setIfAbsent(ox, G + 1, oz, foot.stairs(out.opposite(), false));
                plan.setIfAbsent(ox, G, oz, foot.block());
            }
        }
    }

    private static void roof(BlockPlan plan, Spec s, int[] b, int deck, long salt, boolean parapet) {
        Desert.Finish f = s.finish();
        int x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
        // roof surface one row over the beams (deck = the beam row + 1)
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (edge) continue;
                plan.set(x, deck, z, BlockSpec.of(Rand.patch(salt, x, z, 3) > 0.3 ? "SMOOTH_SANDSTONE" : "SANDSTONE"));
            }
        }
        if (!parapet) return;
        // parapet: wall row at deck and deck + 1, merlons (stepped: full / stair pairs) on the top
        int phase = (int) (Rand.u(salt, 1) * 3);
        boolean stepped = Rand.u(salt, 2) < 0.5;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                if (!edge) continue;
                plan.set(x, deck, z, Desert.wall(f, x, deck, z, 1, 0, salt + 3).block());
                plan.set(x, deck + 1, z, f.trim().block());
                boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                int k = (x - x0) + (z - z0);
                if (corner) {
                    plan.set(x, deck + 2, z, f.trim().block());
                    plan.set(x, deck + 3, z, f.trim().slab(false));
                } else if ((k + phase) % 3 == 0) {
                    plan.set(x, deck + 2, z, stepped ? f.trim().slab(false) : f.trim().block());
                }
            }
        }
        // rain spouts: a wooden spout through the parapet on the two long sides
        int mx = (x0 + x1) / 2, mz = (z0 + z1) / 2;
        Dir[] sides = (x1 - x0) >= (z1 - z0) ? new Dir[]{Dir.NORTH, Dir.SOUTH} : new Dir[]{Dir.WEST, Dir.EAST};
        for (Dir out : sides) {
            int sx = out.dx != 0 ? (out == Dir.WEST ? x0 : x1) : mx + (Rand.u(salt, 5) < 0.5 ? -1 : 1);
            int sz = out.dz != 0 ? (out == Dir.NORTH ? z0 : z1) : mz + (Rand.u(salt, 6) < 0.5 ? -1 : 1);
            plan.setIfAbsent(sx + out.dx, deck, sz + out.dz, BlockSpec.of(s.wood() + "_TRAPDOOR", "facing=" + out.id() + ",half=top,open=false"));
        }
    }

    private static void entrance(BlockPlan plan, Spec s, int x, int y, int z, int... unused) {
        Dir out = s.door();
        Dir right = out.cw(1);
        Desert.Finish f = s.finish();
        // door
        String door = s.shutter() != null && Rand.u(s.salt(), 41) < 0.5 ? s.shutter() : s.wood();
        String hinge = Rand.u(s.salt(), 42) < 0.5 ? "left" : "right";
        plan.set(x, y, z, BlockSpec.of(door + "_DOOR", "facing=" + out.opposite().id() + ",half=lower,hinge=" + hinge + ",open=false"));
        plan.set(x, y + 1, z, BlockSpec.of(door + "_DOOR", "facing=" + out.opposite().id() + ",half=upper,hinge=" + hinge + ",open=false"));
        plan.set(x, y + 2, z, f.trim().block());
        // arched niche one block proud: pillars at ±2, arch over the three cells in front of the door
        int ox = x + out.dx, oz = z + out.dz;
        for (int k = -2; k <= 2; k++) {
            int bx = ox + right.dx * k, bz = oz + right.dz * k;
            if (Math.abs(k) == 2) {
                for (int h = 0; h <= 3; h++) plan.set(bx, y + h, bz, h == 0 ? f.ramp()[0].block() : f.trim().block());
                plan.set(bx, y + 4, bz, f.trim().slab(false));
            } else {
                for (int h = 0; h < 3; h++) plan.set(bx, y + h, bz, BlockSpec.AIR);
                plan.set(bx, y + 3, bz, k == 0 ? f.trim().block() : f.trim().stairs(k < 0 ? right.opposite() : right, true));
                plan.set(bx, y + 4, bz, f.trim().slab(false));
                if (k != 0) plan.set(bx, y + 2, bz, BlockSpec.AIR);
            }
        }
        // accent tile over the door and a bench in the niche
        plan.set(ox, y + 3, oz, f.accent().block());
        plan.set(ox + right.dx, y, oz + right.dz, f.trim().stairs(right, false));
        plan.set(ox - right.dx, y, oz - right.dz, f.trim().stairs(right.opposite(), false));
        // a lantern under the arch
        plan.set(ox, y + 2, oz, BlockSpec.of("LANTERN", "hanging=true"));
        // a step in front
        plan.setIfAbsent(ox + out.dx, y, oz + out.dz, BlockSpec.AIR);
        plan.setIfAbsent(ox + out.dx, y + 1, oz + out.dz, BlockSpec.AIR);
    }

    // ------------------------------------------------------------------ crowns

    /**
     * A wind tower (badgir) on the roof: a 3×3 stack rising {@code h} blocks from y0 at centre (cx, cz), vent slots near
     * the top on all four faces (wooden fence louvres), a cornice and a stepped cap. Returns the top y.
     */
    public static int windTower(BlockPlan plan, Desert.Finish f, int cx, int cz, int y0, int h, long salt) {
        int top = y0 + h;
        for (int y = y0; y <= top; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean centre = dx == 0 && dz == 0;
                    boolean mid = (dx == 0) != (dz == 0);
                    int x = cx + dx, z = cz + dz;
                    if (centre) {
                        plan.set(x, y, z, y >= top - 3 ? BlockSpec.AIR : f.ramp()[2].block());
                        continue;
                    }
                    boolean vent = mid && y >= top - 3 && y <= top - 1;
                    if (vent) plan.set(x, y, z, BlockSpec.of("JUNGLE_FENCE"));
                    else if (y == top - 4) plan.set(x, y, z, f.band().block());
                    else plan.set(x, y, z, Desert.wall(f, x, y, z, 0.6 + 0.4 * (y - y0) / (double) h, 0, salt).block());
                }
            }
        }
        // cornice ring and cap
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) < 2 && Math.abs(dz) < 2) continue;
                Dir out = Math.abs(dx) == 2 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) plan.set(cx + dx, top, cz + dz, f.trim().slab(true));
                else plan.set(cx + dx, top, cz + dz, f.trim().stairs(out.opposite(), true));
            }
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) plan.set(cx + dx, top + 1, cz + dz, f.trim().slab(false));
        plan.set(cx, top + 1, cz, f.trim().block());
        plan.set(cx, top + 2, cz, f.trim().slab(false));
        return top + 2;
    }

    private static void terraceShade(BlockPlan plan, Spec s, int[] b, int deck, long salt) {
        // a pergola of poles and a striped cloth over one end of the roof, rugs and jars under it
        int x0 = b[0] + 1, z0 = b[1] + 1, x1 = b[2] - 1, z1 = b[3] - 1;
        boolean alongX = (x1 - x0) >= (z1 - z0);
        int len = Math.min(alongX ? x1 - x0 + 1 : z1 - z0 + 1, 5);
        int sx = Rand.u(salt, 1) < 0.5 ? (alongX ? x0 : z0) : (alongX ? x1 - len + 1 : z1 - len + 1);
        String[] col = Canopy.stripes(salt, 2);
        for (int i = 0; i < len; i++) {
            for (int j = alongX ? z0 : x0; j <= (alongX ? z1 : x1); j++) {
                int x = alongX ? sx + i : j, z = alongX ? j : sx + i;
                plan.set(x, deck + 3, z, BlockSpec.of(col[(i / 2) % 2] + "_WOOL"));
            }
        }
        int[][] poles = alongX ? new int[][]{{sx, z0}, {sx, z1}, {sx + len - 1, z0}, {sx + len - 1, z1}}
                : new int[][]{{x0, sx}, {x1, sx}, {x0, sx + len - 1}, {x1, sx + len - 1}};
        for (int[] p : poles) {
            plan.set(p[0], deck + 1, p[1], BlockSpec.of(s.wood() + "_FENCE"));
            plan.set(p[0], deck + 2, p[1], BlockSpec.of(s.wood() + "_FENCE"));
        }
        int rx0 = alongX ? sx + 1 : x0 + 1, rz0 = alongX ? z0 + 1 : sx + 1;
        int rx1 = alongX ? sx + len - 2 : x1 - 1, rz1 = alongX ? z1 - 1 : sx + len - 2;
        if (rx1 >= rx0 && rz1 >= rz0) Desert.rug(plan, rx0, rz0, rx1, rz1, deck + 1, salt + 3);
        Desert.jars(plan, alongX ? (sx == x0 ? x1 - 1 : x0 + 1) : x0 + 1, deck, alongX ? z0 + 1 : (sx == z0 ? z1 - 1 : z0 + 1), salt + 4);
    }

    private static void outsideStair(BlockPlan plan, Ground g, Spec s, int[] b, int G, int deck) {
        // along the side wall right (+1) or left (-1) of the door, climbing away from the door's front
        Dir side = s.stair() > 0 ? s.door().cw(1) : s.door().cw(3);
        Dir climb = s.door().opposite();
        int x0 = b[0], z0 = b[1], x1 = b[2], z1 = b[3];
        // first step cell: outside the side wall, one in from the door-side corner
        int sx, sz;
        switch (side) {
            case EAST -> sx = x1 + 1;
            case WEST -> sx = x0 - 1;
            default -> sx = 0;
        }
        switch (side) {
            case NORTH -> sz = z0 - 1;
            case SOUTH -> sz = z1 + 1;
            default -> sz = 0;
        }
        int startAlong;   // coordinate along the climb axis at the door-side end
        if (climb == Dir.NORTH || climb == Dir.SOUTH) {
            startAlong = climb == Dir.NORTH ? z1 : z0;
        } else {
            startAlong = climb == Dir.WEST ? x1 : x0;
        }
        int rise = deck - G;
        Mat st = s.finish().trim();
        Mat body = s.finish().ramp()[1];
        for (int k = 0; k < rise; k++) {
            int ax = climb.dx != 0 ? startAlong + climb.dx * k : sx;
            int az = climb.dz != 0 ? startAlong + climb.dz * k : sz;
            int y = G + 1 + k;
            plan.set(ax, y, az, st.stairs(climb, false));
            for (int yy = G + 1; yy < y; yy++) plan.set(ax, yy, az, body.block());
            for (int yy = y + 1; yy <= y + 2; yy++) plan.set(ax, yy, az, BlockSpec.AIR);
        }
        // opening in the parapet at the top of the stair
        int tx = climb.dx != 0 ? startAlong + climb.dx * (rise - 1) : sx - side.dx;
        int tz = climb.dz != 0 ? startAlong + climb.dz * (rise - 1) : sz - side.dz;
        plan.set(tx, deck + 1, tz, BlockSpec.AIR);
        plan.set(tx, deck + 2, tz, BlockSpec.AIR);
        plan.set(tx, deck, tz, BlockSpec.of("SMOOTH_SANDSTONE"));
    }

    // ------------------------------------------------------------------ interior

    private static void interior(BlockPlan plan, Spec s, int[] b, int G, int doorX, int doorZ) {
        int ix0 = b[0] + 1, iz0 = b[1] + 1, ix1 = b[2] - 1, iz1 = b[3] - 1;
        long salt = s.salt() + 51;
        int y = G + 1;
        int inX = doorX - s.door().dx, inZ = doorZ - s.door().dz;
        java.util.function.BiPredicate<Integer, Integer> free = (x, z) -> !(Math.abs(x - inX) <= 1 && Math.abs(z - inZ) <= 1)
                && plan.get(x, y, z) != null && plan.get(x, y, z).isAir();
        // rug in the middle of the room
        int cx = (ix0 + ix1) / 2, cz = (iz0 + iz1) / 2;
        Desert.rug(plan, Math.max(ix0 + 1, cx - 2), Math.max(iz0 + 1, cz - 1), Math.min(ix1 - 1, cx + 2), Math.min(iz1 - 1, cz + 1), y, salt);
        // lantern from the middle beam
        int beam = G + STOREY - 1;
        Desert.hangLantern(plan, cx, beam, cz, 0);
        // furniture along the walls
        String[] kit = switch (s.fit()) {
            case SHOP -> new String[]{"BARREL", "SHELF", "POT", "BARREL", "SHELF", "CHEST", "LOOM", "POT"};
            case WEAVER -> new String[]{"LOOM", "WOOL", "WOOL", "SHELF", "LOOM", "CUSHION", "POT", "WOOL"};
            case OFFICE -> new String[]{"BOOKSHELF", "LECTERN", "CHEST", "CARTOGRAPHY_TABLE", "BOOKSHELF", "BARREL", "POT", "SHELF"};
            case INN -> new String[]{"BED", "CUSHION", "BED", "BARREL", "CUSHION", "BED", "POT", "CAULDRON"};
            case STORE -> new String[]{"BARREL", "BARREL", "WOOL", "BARREL", "HAY", "BARREL", "POT", "WOOL"};
            default -> new String[]{"BED", "CUSHION", "CAULDRON", "POT", "SHELF", "CUSHION", "BARREL", "POT"};
        };
        int k = (int) (Rand.u(salt, 3) * kit.length);
        boolean bed = false;
        for (int x = ix0; x <= ix1; x++) {
            for (int z = iz0; z <= iz1; z++) {
                boolean wall = x == ix0 || x == ix1 || z == iz0 || z == iz1;
                if (!wall || !free.test(x, z) || Rand.u(salt + 4, x, z) < 0.4) continue;
                Dir inward = x == ix0 ? Dir.EAST : x == ix1 ? Dir.WEST : z == iz0 ? Dir.SOUTH : Dir.NORTH;
                String item = kit[k++ % kit.length];
                switch (item) {
                    case "BED" -> {
                        if (bed && s.fit() != Fit.INN) break;
                        int fx = x + inward.dx, fz = z + inward.dz;
                        if (!free.test(fx, fz)) break;
                        String col = Rand.u(salt + 5, x, z) < 0.5 ? "ORANGE_BED" : "WHITE_BED";
                        plan.set(x, y, z, BlockSpec.of(col, "facing=" + inward.opposite().id() + ",part=head,occupied=false"));
                        plan.set(fx, y, fz, BlockSpec.of(col, "facing=" + inward.opposite().id() + ",part=foot,occupied=false"));
                        bed = true;
                    }
                    case "SHELF" -> plan.set(x, y + 1, z, BlockSpec.of(s.wood() + "_SHELF", "facing=" + inward.id()));
                    case "POT" -> plan.set(x, y, z, BlockSpec.of("DECORATED_POT", "facing=" + inward.id()));
                    case "BARREL" -> plan.set(x, y, z, BlockSpec.of("BARREL", "facing=up,open=false"));
                    case "CHEST" -> plan.set(x, y, z, BlockSpec.of("CHEST", "facing=" + inward.id() + ",type=single"));
                    case "LECTERN" -> plan.set(x, y, z, BlockSpec.of("LECTERN", "facing=" + inward.id()));
                    case "LOOM" -> plan.set(x, y, z, BlockSpec.of("LOOM", "facing=" + inward.id()));
                    case "CUSHION" -> Desert.cushion(plan, x, y - 1, z, salt + x * 7 + z);
                    case "WOOL" -> plan.set(x, y, z, BlockSpec.of(Rand.pick(salt + 6, x * 13 + z, Desert.RUGS) + "_WOOL"));
                    case "HAY" -> plan.set(x, y, z, BlockSpec.of("HAY_BLOCK", "axis=y"));
                    case "CAULDRON" -> plan.set(x, y, z, BlockSpec.of("CAULDRON"));
                    default -> plan.set(x, y, z, BlockSpec.of(item));
                }
            }
        }
        // upper storey: a ladder in the corner farthest from the door
        if (s.stories() == 2) {
            int lx = Math.abs(ix0 - inX) > Math.abs(ix1 - inX) ? ix0 : ix1;
            int lz = Math.abs(iz0 - inZ) > Math.abs(iz1 - inZ) ? iz0 : iz1;
            Dir face = lx == ix0 ? Dir.EAST : Dir.WEST;
            for (int yy = y; yy <= G + STOREY; yy++) plan.set(lx, yy, lz, BlockSpec.of("LADDER", "facing=" + face.id()));
            int up = G + STOREY + 1;
            Desert.rug(plan, ix0 + 1, iz0 + 1, ix1 - 1, iz1 - 1, up, salt + 9);
            Desert.hangLantern(plan, cx, G + 2 * STOREY - 1, cz, 0);
        }
    }
}
