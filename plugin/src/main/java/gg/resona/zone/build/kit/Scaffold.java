package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Timber scaffolding and hanging works (docs/WORLD.md §3.7 매달린 마을; usable by any mine, quarry or cliff camp): lattice
 * towers of log corner posts with ring beams and pole bracing, trestle bents, plank decks with knee-braced cantilevers
 * over a drop, rope-and-chain hangers, and ladders. Everything is a few plan cells at absolute positions; weathering
 * (repaired planks, a darker post here and there) comes from patch noise, never from per-block coin flips.
 */
public final class Scaffold {
    private Scaffold() {
    }

    /**
     * Woods: {@code post} log for posts (axis set per use), {@code beam} stripped log for beams, {@code planks} deck,
     * {@code repair} second deck plank (patched in), {@code pole} fence used for bracing and rails, {@code stairs}.
     */
    public record Style(String post, String beam, String planks, String repair, String pole, String stairs) {
    }

    public static final Style DARK = new Style("DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG", "DARK_OAK_PLANKS", "SPRUCE_PLANKS",
            "DARK_OAK_FENCE", "DARK_OAK_STAIRS");
    public static final Style SPRUCE = new Style("SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", "DARK_OAK_PLANKS",
            "SPRUCE_FENCE", "SPRUCE_STAIRS");

    public static BlockSpec log(String m, char axis) {
        return BlockSpec.of(m, "axis=" + axis);
    }

    /** Deck plank at a cell: the main planks with patches of the repair wood. */
    public static BlockSpec plank(Style st, long salt, int x, int y, int z) {
        return BlockSpec.of(Rand.patch(salt, x, y, z, 2.3) > 0.42 ? st.repair() : st.planks());
    }

    /** A vertical post from y0 to y1 (inclusive). */
    public static void post(BlockPlan plan, int x, int z, int y0, int y1, String log) {
        for (int y = y0; y <= y1; y++) plan.set(x, y, z, log(log, 'y'));
    }

    /** A post standing on the ground below {@code topY} (down to the terrain top), with a stone pad where it lands. */
    public static void groundPost(BlockPlan plan, Ground g, int x, int z, int topY, String log, String pad) {
        int gy = g.top(x, z);
        if (gy >= topY) return;
        post(plan, x, z, gy + 1, topY, log);
        if (pad != null) plan.set(x, gy, z, BlockSpec.of(pad));
    }

    /** A horizontal beam from (x0, y, z0) to (x1, y, z1) along x or z. */
    public static void beam(BlockPlan plan, int x0, int y, int z0, int x1, int z1, String log) {
        if (x0 == x1) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) plan.set(x0, y, z, log(log, 'z'));
        } else {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) plan.set(x, y, z0, log(log, 'x'));
        }
    }

    /**
     * A diagonal pole brace in a vertical plane: from (x, y, z) stepping {@code along} one block per block up,
     * {@code len} blocks (fence posts — reads as a lashed pole).
     */
    public static void brace(BlockPlan plan, int x, int y, int z, Dir along, int len, String pole) {
        for (int i = 0; i < len; i++) plan.setIfAbsent(x + along.dx * i, y + i, z + along.dz * i, BlockSpec.of(pole));
    }

    /**
     * A square lattice tower {@code w} blocks wide (corner to corner, w ≥ 4) from y0 to y1: log corner posts, ring beams
     * every {@code bay} blocks, alternating pole braces on each face, a plank landing on every other ring and a
     * ladder up the {@code ladder} face. Returns nothing; the caller tops it.
     */
    public static void tower(BlockPlan plan, int x0, int z0, int w, int y0, int y1, int bay, Dir ladder, Style st, long salt) {
        int x1 = x0 + w - 1, z1 = z0 + w - 1;
        int[][] corners = {{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}};
        for (int[] c : corners) post(plan, c[0], c[1], y0, y1, st.post());
        int ring = 0;
        for (int y = y0 + bay; y <= y1; y += bay, ring++) {
            beam(plan, x0 + 1, y, z0, x1 - 1, z0, st.beam());
            beam(plan, x0 + 1, y, z1, x1 - 1, z1, st.beam());
            beam(plan, x0, y, z0 + 1, x0, z1 - 1, st.beam());
            beam(plan, x1, y, z0 + 1, x1, z1 - 1, st.beam());
            int h = Math.min(bay - 1, w - 2);
            boolean flip = ring % 2 == 0;
            // braces: one diagonal per face per bay, alternating direction ring by ring (a K pattern up the tower)
            brace(plan, flip ? x0 + 1 : x1 - 1, y - bay + 1, z0, flip ? Dir.EAST : Dir.WEST, h, st.pole());
            brace(plan, flip ? x1 - 1 : x0 + 1, y - bay + 1, z1, flip ? Dir.WEST : Dir.EAST, h, st.pole());
            brace(plan, x0, y - bay + 1, flip ? z1 - 1 : z0 + 1, flip ? Dir.NORTH : Dir.SOUTH, h, st.pole());
            brace(plan, x1, y - bay + 1, flip ? z0 + 1 : z1 - 1, flip ? Dir.SOUTH : Dir.NORTH, h, st.pole());
            if (ring % 2 == 1) {
                for (int x = x0 + 1; x <= x1 - 1; x++) {
                    // a plank landing (scaffolding blocks would fall: nothing under them inside the tower)
                    for (int z = z0 + 1; z <= z1 - 1; z++) plan.setIfAbsent(x, y, z, gg.resona.zone.build.Mat.of(st.planks()).slab(true));
                }
            }
        }
        if (ladder != null) {
            // a ladder up the inside of the ladder face, in the middle of it
            int lx, lz;
            if (ladder == Dir.NORTH || ladder == Dir.SOUTH) {
                lx = x0 + w / 2;
                lz = ladder == Dir.NORTH ? z0 + 1 : z1 - 1;
            } else {
                lz = z0 + w / 2;
                lx = ladder == Dir.WEST ? x0 + 1 : x1 - 1;
            }
            for (int y = y0; y <= y1; y++) {
                BlockSpec b = plan.get(lx, y, lz);
                plan.set(lx, y, lz, BlockSpec.of("LADDER", "facing=" + ladder.opposite().id()));
                // the ladder needs a solid backing block on the face
                int bx = lx + ladder.dx, bz = lz + ladder.dz;
                if (plan.get(bx, y, bz) == null || !plan.get(bx, y, bz).isFullSolid()) plan.set(bx, y, bz, plank(st, salt, bx, y, bz));
            }
        }
    }

    /** A plank deck x0..x1, z0..z1 at y, with a beam frame under its rim and a pole rail round the open sides. */
    public static void deck(BlockPlan plan, int x0, int z0, int x1, int z1, int y, Style st, boolean rail, long salt) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
                plan.set(x, y, z, plank(st, salt, x, y, z));
                if (rim) plan.setIfAbsent(x, y - 1, z, log(st.beam(), x == x0 || x == x1 ? 'z' : 'x'));
                if (rim && rail) plan.setIfAbsent(x, y + 1, z, BlockSpec.of(st.pole()));
            }
        }
    }

    /** Knee brace under a cantilevered deck edge: from the deck underside at (x, y, z) stepping back {@code in} and down. */
    public static void knee(BlockPlan plan, int x, int y, int z, Dir in, int len, Style st) {
        for (int i = 0; i < len; i++) {
            int bx = x + in.dx * i, by = y - 1 - i, bz = z + in.dz * i;
            plan.setIfAbsent(bx, by, bz, BlockSpec.of(st.stairs(), "facing=" + in.id() + ",half=top,shape=straight"));
        }
    }

    /** A hanging chain from y1 down to y0 (inclusive) at a column. */
    public static void chain(BlockPlan plan, int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; y++) plan.set(x, y, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
    }

    /**
     * A chain stay between two points (any slope): runs of chain along the dominant axis with short vertical drops, so it
     * reads as a taut line from far and as chain links up close.
     */
    public static void stay(BlockPlan plan, double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        int n = (int) Math.ceil(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz))));
        char axis = Math.abs(dy) >= Math.max(Math.abs(dx), Math.abs(dz)) ? 'y' : Math.abs(dx) >= Math.abs(dz) ? 'x' : 'z';
        int px = Integer.MIN_VALUE, py = 0, pz = 0;
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            int x = (int) Math.floor(ax + dx * t), y = (int) Math.floor(ay + dy * t), z = (int) Math.floor(az + dz * t);
            if (x == px && y == py && z == pz) continue;
            plan.setIfAbsent(x, y, z, BlockSpec.of("IRON_CHAIN", "axis=" + axis));
            px = x;
            py = y;
            pz = z;
        }
    }

    /** A soul lantern hung under (x, y, z) on {@code len} chain links. */
    public static void hangLantern(BlockPlan plan, int x, int y, int z, int len, String lantern) {
        for (int i = 1; i <= len; i++) plan.setIfAbsent(x, y - i, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.setIfAbsent(x, y - len - 1, z, BlockSpec.of(lantern, "hanging=true"));
    }
}
