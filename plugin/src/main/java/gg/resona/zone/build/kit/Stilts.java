package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pile-built waterside construction (docs/WORLD.md §3.6 stilt villages, usable by any wet site): log piles driven into
 * the bed with flared mangrove roots where they meet mud or water, plank decks laid as one connected network (yards,
 * boardwalks, landings) whose rails are worked out once for the whole network so junctions stay open, stair flights
 * down to the ground, and raising a {@link House} onto piles. Blocks placed below a column's water surface are
 * waterlogged where the block allows it, so nothing leaves dry air pockets in the lagoon.
 */
public final class Stilts {
    private Stilts() {
    }

    /**
     * Deck materials: {@code boards} main → repair slab families picked by a broad patch (never a checker), {@code beam}
     * stripped log under the deck edges, {@code pile} upright log, {@code rail} fence, {@code post} rail post log,
     * {@code lamp} block on the lamp posts (a lantern or a froglight under a little cap), {@code roots} flare piles with
     * mangrove roots.
     */
    public record Style(Mat[] boards, String beam, String pile, String rail, String post, String lamp, boolean roots) {
    }

    /** Whether the block keeps water when placed in it (has a {@code waterlogged} property). */
    public static boolean loggable(String m) {
        return m.endsWith("_FENCE") || m.endsWith("_WALL") || m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_TRAPDOOR")
                || m.equals("LADDER") || m.endsWith("CHAIN") || m.endsWith("LANTERN") || m.endsWith("MANGROVE_ROOTS") || m.endsWith("_PANE")
                || m.equals("IRON_BARS") || m.endsWith("_BARS") || m.equals("LIGHTNING_ROD") || m.endsWith("_LIGHTNING_ROD") || m.equals("LIGHT")
                || m.endsWith("_SIGN") || m.equals("SCAFFOLDING") || m.equals("DECORATED_POT") || m.endsWith("_SHELF") || m.equals("SULFUR_SPIKE")
                || m.equals("POINTED_DRIPSTONE") || m.endsWith("CORAL_FAN") || m.endsWith("CORAL") || m.equals("HANGING_ROOTS")
                || m.endsWith("_DOOR") || m.equals("CAMPFIRE") || m.equals("SOUL_CAMPFIRE") || m.endsWith("_CANDLE") || m.equals("CANDLE");
    }

    /** True when (x, y, z) is under the column's still water. */
    public static boolean underWater(Ground g, int x, int y, int z) {
        int w = g.water(x, z);
        return w != TerrainModel.NONE && y < w && y > g.top(x, z);
    }

    /** {@code s}, waterlogged when it sits under the column's water and can hold it. */
    public static BlockSpec wet(Ground g, int x, int y, int z, BlockSpec s) {
        if (s.isAir() || !underWater(g, x, y, z)) return s;
        if (s.material().equals("AIR")) return s;
        return loggable(s.material()) ? s.with("waterlogged", "true") : s;
    }

    /** Sets a block, waterlogging it under water; air under water becomes water (never a dry pocket). */
    public static void put(BlockPlan plan, Ground g, int x, int y, int z, BlockSpec s) {
        if (s.isAir() && underWater(g, x, y, z)) {
            plan.set(x, y, z, BlockSpec.of("WATER"));
            return;
        }
        plan.set(x, y, z, wet(g, x, y, z, s));
    }

    // ------------------------------------------------------------------ piles

    /**
     * A pile from {@code topY} down into the bed at (x, z): the log runs one block into the ground; where it meets the
     * mud or water a few mangrove roots flare out and arch down to the bed (muddy roots replace the mud they grip).
     */
    public static void pile(BlockPlan plan, Ground g, int x, int z, int topY, String log, boolean roots, long salt) {
        int gt = g.top(x, z);
        for (int y = gt; y <= topY; y++) plan.set(x, y, z, BlockSpec.of(log, "axis=y"));
        if (!roots) return;
        boolean wetCol = g.wet(x, z);
        int water = g.water(x, z);
        for (Dir d : Dir.values()) {
            double u = Rand.u(salt, x * 4 + d.ordinal(), z);
            if (u < 0.35) continue;
            int rx = x + d.dx, rz = z + d.dz;
            int rt = g.top(rx, rz);
            if (plan.get(rx, rt + 1, rz) != null) continue;
            plan.set(rx, rt, rz, BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
            put(plan, g, rx, rt + 1, rz, BlockSpec.of("MANGROVE_ROOTS"));
            // a second, higher root on wet piles: they reach up to the waterline
            if (wetCol && u > 0.6) {
                int top = Math.min(water, rt + 3);
                for (int y = rt + 2; y <= top; y++) put(plan, g, rx, y, rz, BlockSpec.of("MANGROVE_ROOTS"));
            }
        }
    }

    // ------------------------------------------------------------------ decks

    /**
     * A connected network of plank decks at fixed heights. Add rectangles and polylines, then {@link #build}: the deck
     * surface, edge beams, piles on a lattice, rails on every edge that faces open air and posts with lamps.
     */
    public static final class Deck {
        final Map<Long, Integer> cells = new HashMap<>();     // column -> deck block y
        final Set<Long> open = new HashSet<>();               // columns whose outward edge stays open (stairs, doors)
        final Set<Long> noRail = new HashSet<>();
        final List<int[]> lamps = new ArrayList<>();          // x, z requested lamp posts

        public void rect(int x0, int z0, int x1, int z1, int y) {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) cells.put(key(x, z), y);
            }
        }

        /** A walk of {@code width} along the polyline (x0, z0, x1, z1, ...) at deck block {@code y}. */
        public void walk(double[] pts, double width, int y) {
            double half = width / 2;
            for (int i = 0; i + 3 < pts.length; i += 2) {
                double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
                double dx = bx - ax, dz = bz - az, l2 = dx * dx + dz * dz;
                int x0 = (int) Math.floor(Math.min(ax, bx) - half - 1), x1 = (int) Math.ceil(Math.max(ax, bx) + half + 1);
                int z0 = (int) Math.floor(Math.min(az, bz) - half - 1), z1 = (int) Math.ceil(Math.max(az, bz) + half + 1);
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        double px = x + 0.5, pz = z + 0.5;
                        double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / l2));
                        double qx = ax + dx * t - px, qz = az + dz * t - pz;
                        if (qx * qx + qz * qz <= half * half + 0.05) cells.putIfAbsent(key(x, z), y);
                    }
                }
            }
        }

        /** Leave the edge of this column open (no rail): a stair head, a door, a jetty end. */
        public void open(int x, int z) {
            open.add(key(x, z));
        }

        public void noRail(int x0, int z0, int x1, int z1) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) noRail.add(key(x, z));
        }

        public void lamp(int x, int z) {
            lamps.add(new int[]{x, z});
        }

        public boolean contains(int x, int z) {
            return cells.containsKey(key(x, z));
        }

        public int y(int x, int z) {
            Integer y = cells.get(key(x, z));
            return y == null ? Integer.MIN_VALUE : y;
        }

        public Map<Long, Integer> cells() {
            return cells;
        }

        /**
         * Lays the network. Structures already in the plan win: a deck column under a wall keeps the wall, and an
         * edge whose outside neighbour is built at walking height (a house wall, a door) gets no rail.
         */
        public void build(BlockPlan plan, Ground g, Style st, long salt) {
            // surface and beams
            for (Map.Entry<Long, Integer> e : cells.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue();
                if (plan.get(x, y, z) != null) continue;
                double p = Rand.patch(salt, x, z, 3.5) + 0.3 * Rand.patch(salt + 1, x, z, 1.2);
                Mat b = p > 0.55 && st.boards().length > 1 ? st.boards()[1] : p < -0.75 && st.boards().length > 2 ? st.boards()[2] : st.boards()[0];
                // boards run across the walk: alternate full planks and top slabs in broad bands so the deck has grain
                boolean slab = Math.floorMod(x * 3 + z * 7, 5) != 0 || Rand.patch(salt + 2, x, z, 2.0) > 0.2;
                put(plan, g, x, y, z, slab ? b.slab(true) : b.block());
                boolean edge = false;
                for (Dir d : Dir.values()) if (!cells.containsKey(key(x + d.dx, z + d.dz))) edge = true;
                if (edge && plan.get(x, y - 1, z) == null) put(plan, g, x, y - 1, z, BlockSpec.of(st.beam(), "axis=" + beamAxis(x, z)));
                for (int yy = y + 1; yy <= y + 3; yy++) plan.setIfAbsent(x, yy, z, BlockSpec.AIR);
            }
            // piles: every third edge column, every fourth interior column on a lattice
            for (Map.Entry<Long, Integer> e : cells.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue();
                boolean edge = false;
                for (Dir d : Dir.values()) if (!cells.containsKey(key(x + d.dx, z + d.dz))) edge = true;
                boolean lattice = edge ? Math.floorMod(x + z, 3) == 0 : Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0;
                if (!lattice) continue;
                if (plan.get(x, y - 1, z) != null && !plan.get(x, y - 1, z).material().contains("LOG")) continue;
                pile(plan, g, x, z, y - 1, st.pile(), st.roots(), salt + 3);
            }
            // rails
            Set<Long> lampSet = new HashSet<>();
            for (int[] l : lamps) lampSet.add(key(l[0], l[1]));
            for (Map.Entry<Long, Integer> e : cells.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue();
                long k = e.getKey();
                if (open.contains(k) || noRail.contains(k)) continue;
                boolean rail = false;
                for (Dir d : Dir.values()) {
                    long nk = key(x + d.dx, z + d.dz);
                    Integer ny = cells.get(nk);
                    if (ny != null && Math.abs(ny - y) <= 1) continue;
                    if (open.contains(nk)) continue;
                    BlockSpec level = plan.get(x + d.dx, y, z + d.dz);
                    if (ny == null && level != null && level.isFullSolid() && plan.get(x + d.dx, y + 1, z + d.dz) != null
                            && plan.get(x + d.dx, y + 1, z + d.dz).isAir()) continue;   // another walk (a trestle) carries on here
                    BlockSpec nb = plan.get(x + d.dx, y + 1, z + d.dz);
                    if (nb != null && !nb.isAir()) continue;       // a wall / door / structure meets the deck here
                    rail = true;
                }
                if (!rail || plan.get(x, y + 1, z) != null && !plan.get(x, y + 1, z).isAir()) continue;
                if (lampSet.contains(k)) {
                    put(plan, g, x, y + 1, z, BlockSpec.of(st.post(), "axis=y"));
                    put(plan, g, x, y + 2, z, BlockSpec.of(st.post(), "axis=y"));
                    lampTop(plan, x, y + 3, z, st.lamp(), st.rail());
                } else if (Math.floorMod(x * 5 + z * 3, 7) == 0) {
                    put(plan, g, x, y + 1, z, BlockSpec.of(st.post(), "axis=y"));
                } else {
                    put(plan, g, x, y + 1, z, BlockSpec.of(st.rail()));
                }
            }
        }

        private String beamAxis(int x, int z) {
            boolean ew = cells.containsKey(key(x + 1, z)) && cells.containsKey(key(x - 1, z));
            boolean ns = cells.containsKey(key(x, z + 1)) && cells.containsKey(key(x, z - 1));
            return ew && !ns ? "x" : ns && !ew ? "z" : Math.floorMod(x + z, 2) == 0 ? "x" : "z";
        }
    }

    /** The head of a lamp post at {@code y}: a lantern on a fence, or a froglight under a slab hood. */
    public static void lampTop(BlockPlan plan, int x, int y, int z, String lamp, String rail) {
        if (lamp.endsWith("LANTERN")) {
            plan.set(x, y, z, BlockSpec.of(lamp, "hanging=false"));
        } else {
            plan.set(x, y, z, BlockSpec.of(lamp));
            plan.set(x, y + 1, z, BlockSpec.of(rail.replace("_FENCE", "_TRAPDOOR"), "facing=north,half=bottom,open=false"));
        }
    }

    /**
     * A stair flight from a deck at {@code deckY} at (x, z) down to the ground, stepping {@code down} each block, with
     * rails both sides. Returns the ground cell reached {x, y, z}.
     */
    public static int[] steps(BlockPlan plan, Ground g, int x, int z, int deckY, Dir down, int width, String stairs, String rail,
                              long salt) {
        Dir side = down.cw(1);
        int y = deckY;
        int cx = x, cz = z;
        for (int i = 1; i <= 12; i++) {
            cx = x + down.dx * i;
            cz = z + down.dz * i;
            y = deckY - i + 1;
            int gt = Integer.MAX_VALUE;
            for (int w = 0; w < width; w++) gt = Math.min(gt, g.top(cx + side.dx * w, cz + side.dz * w));
            if (y <= gt + 1) {
                for (int w = 0; w < width; w++) {
                    int px = cx + side.dx * w, pz = cz + side.dz * w;
                    int t = g.top(px, pz);
                    if (t < y - 1) for (int yy = t + 1; yy < y; yy++) put(plan, g, px, yy, pz, BlockSpec.of("MUD_BRICKS"));
                }
                return new int[]{cx, Math.max(gt, y - 1), cz};
            }
            for (int w = -1; w <= width; w++) {
                int px = cx + side.dx * w, pz = cz + side.dz * w;
                if (w == -1 || w == width) {
                    put(plan, g, px, y, pz, BlockSpec.of(rail));
                    if (i % 4 == 1) for (int yy = g.top(px, pz) + 1; yy < y; yy++) put(plan, g, px, yy, pz, BlockSpec.of(rail));
                } else {
                    put(plan, g, px, y - 1, pz, BlockSpec.of(stairs, "facing=" + down.opposite().id() + ",half=bottom,shape=straight"));
                    plan.setIfAbsent(px, y, pz, BlockSpec.AIR);
                    plan.setIfAbsent(px, y + 1, pz, BlockSpec.AIR);
                    // stringer under the flight
                    if (i % 3 == 0) for (int yy = g.top(px, pz) + 1; yy < y - 1; yy++) put(plan, g, px, yy, pz, BlockSpec.of(rail));
                }
            }
        }
        return new int[]{cx, y, cz};
    }

    /**
     * Puts a house built at {@code floorY} by {@link House#build} onto piles: the solid footing under the floor is
     * hollowed to joists (edge beams, a log under every third column), and piles run from the corners and every third
     * wall column down into the bed.
     */
    public static void raise(BlockPlan plan, Ground g, int x0, int z0, int x1, int z1, int floorY, String pile, String beam,
                             String wood, boolean roots, long salt) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean edgeX = x == x0 || x == x1, edgeZ = z == z0 || z == z1;
                // floor joists
                if (edgeX || edgeZ) put(plan, g, x, floorY - 1, z, BlockSpec.of(beam, "axis=" + (edgeZ && !edgeX ? "x" : "z")));
                else if (Math.floorMod(x - x0, 3) == 0) put(plan, g, x, floorY - 1, z, BlockSpec.of(beam, "axis=z"));
                else put(plan, g, x, floorY - 1, z, BlockSpec.AIR);
                put(plan, g, x, floorY - 2, z, BlockSpec.AIR);
                boolean pileHere = (edgeX && edgeZ) || (edgeX && Math.floorMod(z - z0, 3) == 0) || (edgeZ && Math.floorMod(x - x0, 3) == 0);
                if (pileHere) pile(plan, g, x, z, floorY - 2, pile, roots, salt);
                else for (int y = g.top(x, z) + 1; y < floorY - 2; y++) {
                    BlockSpec cur = plan.get(x, y, z);
                    if (cur == null) put(plan, g, x, y, z, BlockSpec.AIR);
                }
            }
        }
        // cross braces under the long sides (a knee from each corner pile)
        for (int x : new int[]{x0, x1}) {
            for (int z : new int[]{z0, z1}) {
                int y = floorY - 2;
                if (y - 1 <= g.top(x, z)) continue;
                Dir inX = x == x0 ? Dir.EAST : Dir.WEST;
                put(plan, g, x + inX.dx, y, z, BlockSpec.of(wood + "_STAIRS", "facing=" + inX.opposite().id() + ",half=top,shape=straight"));
            }
        }
    }

    public static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }
}
