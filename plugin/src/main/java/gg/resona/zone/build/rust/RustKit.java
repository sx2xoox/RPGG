package gg.resona.zone.build.rust;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.Gears;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Patina;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Timber;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * Rustwood's building language (docs/WORLD.md §3.3): dark oak frames on granite and cobble plinths, grey poplar boards,
 * packed-mud and mud-brick infill, copper roofs greened from the eaves up, cinnabar-brick chimneys, iron chains and
 * copper lanterns; plus the street furniture every Rustwood site shares (lamp posts, log stacks, warning cairns,
 * gate frames with a gear crest).
 */
final class RustKit {
    private RustKit() {
    }

    /** Joinery for Rustwood houses. */
    static final House.Trim TRIM = new House.Trim("DARK_OAK",
            new String[]{"MOSSY_COBBLESTONE", "COBBLESTONE", "TUFF", "GRANITE", "POLISHED_GRANITE"}, "COBBLESTONE", "LANTERN",
            new String[]{"MOSSY_COBBLESTONE", "CINNABAR_BRICKS", "BRICKS"},
            new String[]{"POTTED_RED_MUSHROOM", "POTTED_FERN", "POTTED_DEAD_BUSH", "POTTED_BROWN_MUSHROOM", "POTTED_POPLAR_SAPLING"});

    /** Town lanes: packed mud with granite flags and gravel, rooted-dirt and podzol fringe (WORLD.md §2.5). */
    static final Paths.Style LANE = new Paths.Style(new Mat[]{Mat.of("TUFF"), Mat.of("GRANITE"), Mat.of("POLISHED_GRANITE")}, 0.18,
            "PACKED_MUD", new String[]{"ROOTED_DIRT", "COARSE_DIRT", "PODZOL", "GRAVEL"}, Mat.of("MUD_BRICKS"));

    /** Paved square: mud brick and granite setts. */
    static final Paths.Style SETTS = new Paths.Style(new Mat[]{Mat.of("MUD_BRICKS"), Mat.of("GRANITE"), Mat.of("POLISHED_GRANITE"),
            Mat.of("PACKED_MUD")}, 0.7, "PACKED_MUD", new String[]{"COARSE_DIRT", "PACKED_MUD", "GRAVEL"}, Mat.of("MUD_BRICKS"));

    /** Forest trail: trodden earth, few stones. */
    static final Paths.Style TRAIL = new Paths.Style(new Mat[]{Mat.of("MOSSY_COBBLESTONE"), Mat.of("TUFF")}, 0.08,
            "COARSE_DIRT", new String[]{"ROOTED_DIRT", "PODZOL", "COARSE_DIRT"}, Mat.of("MOSSY_COBBLESTONE"));

    /** Road bridges: dark oak deck, log bents, fence rail, lantern posts. */
    static final Timber.Style BRIDGE = new Timber.Style(Mat.of("DARK_OAK_PLANKS"), "DARK_OAK_LOG", "STRIPPED_DARK_OAK_LOG",
            "DARK_OAK_FENCE", "LANTERN", 4, 12, "COBBLESTONE");

    /** Copper ramp for flat crests and plates, light → dark (fresh copper at the top). */
    static final Mat[] CREST = {Patina.CUT[3], Patina.CUT[2], Patina.CUT[1], Patina.CUT[1]};

    /** Median ground top of a box. */
    static int median(Ground g, int x0, int z0, int x1, int z1) {
        List<Integer> h = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) h.add(g.top(x, z));
        h.sort(Integer::compare);
        return h.get(h.size() / 2);
    }

    /**
     * Street lamp: granite foot, dark oak post, a bracket arm with a chain and a lantern. Copper lanterns (green flame)
     * where {@code copper}, warm iron lanterns otherwise. Light at y + 3.
     */
    static void lamp(BlockPlan plan, int x, int y, int z, Dir arm, boolean copper) {
        plan.set(x, y, z, BlockSpec.of("POLISHED_GRANITE"));
        plan.set(x, y + 1, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        plan.set(x, y + 2, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x, y + 3, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x, y + 4, z, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
        plan.set(x + arm.dx, y + 4, z + arm.dz, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=" + arm.id() + ",half=top,open=false"));
        plan.set(x + arm.dx, y + 3, z + arm.dz, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x + arm.dx, y + 2, z + arm.dz, BlockSpec.of(copper ? "WAXED_EXPOSED_COPPER_LANTERN" : "LANTERN", "hanging=true"));
        plan.set(x, y + 5, z, BlockSpec.of("DARK_OAK_PRESSURE_PLATE"));
    }

    /**
     * Stacked iron-oak logs along {@code along}: {@code rows} courses of logs lying on their sides, each course one log
     * shorter, bound with an iron chain, the cut ends showing (stripped logs at the face).
     */
    static void logStack(BlockPlan plan, int x, int y, int z, Dir along, int len, int rows, long salt) {
        Dir side = along.cw(1);
        String axis = along.dx != 0 ? "x" : "z";
        for (int r = 0; r < rows; r++) {
            int w = Math.max(1, 3 - r);
            for (int s = -w / 2; s <= (w - 1) / 2 + (r == 0 ? 1 : 0); s++) {
                for (int i = r == 0 ? 0 : (int) (Rand.u(salt, r, s) * 2); i < len - (r == 0 ? 0 : 1); i++) {
                    String log = Rand.u(salt + 1, r * 7 + s, i) < 0.3 ? "STRIPPED_DARK_OAK_LOG" : "DARK_OAK_LOG";
                    plan.set(x + along.dx * i + side.dx * s, y + r, z + along.dz * i + side.dz * s, BlockSpec.of(log, "axis=" + axis));
                }
            }
        }
        // chocks
        plan.setIfAbsent(x - along.dx, y, z - along.dz, BlockSpec.of("DARK_OAK_FENCE"));
        plan.setIfAbsent(x + along.dx * len, y, z + along.dz * len, BlockSpec.of("DARK_OAK_FENCE"));
    }

    /**
     * Gate frame over a road: two log posts on granite plinths, a doubled beam with a copper pent roof, a gear crest
     * between the beams and lanterns on chains. {@code (x, z)} is the road centre, {@code across} the direction along the
     * beam, {@code half} the clear half-width.
     */
    static void gate(BlockPlan plan, Ground g, int x, int z, Dir across, int half, long salt) {
        int y = g.top(x, z);
        Dir face = across.cw(1);
        int beamY = y + 7;
        for (int s : new int[]{-half - 1, half + 1}) {
            int px = x + across.dx * s, pz = z + across.dz * s;
            int gy = g.top(px, pz);
            for (int dy = gy - 2; dy <= gy + 1; dy++) {
                plan.set(px, dy, pz, BlockSpec.of(dy == gy + 1 ? "POLISHED_GRANITE" : "GRANITE"));
                for (Dir d : Dir.values()) if (dy == gy) plan.setIfAbsent(px + d.dx, dy + 1, pz + d.dz, Mat.of("GRANITE").stairs(d.opposite(), false));
            }
            for (int dy = gy + 2; dy <= beamY + 1; dy++) plan.set(px, dy, pz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            // braces
            Dir in = s < 0 ? across : across.opposite();
            plan.set(px + in.dx, beamY - 1, pz + in.dz, Mat.of("DARK_OAK_PLANKS").stairs(in.opposite(), true));
        }
        String ax = across.dx != 0 ? "x" : "z";
        for (int s = -half - 2; s <= half + 2; s++) {
            int bx = x + across.dx * s, bz = z + across.dz * s;
            plan.set(bx, beamY, bz, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + ax));
            plan.set(bx, beamY + 4, bz, BlockSpec.of("DARK_OAK_LOG", "axis=" + ax));
            // pent roof: copper stairs both faces, ridge slab
            plan.set(bx + face.dx, beamY + 5, bz + face.dz, Patina.CUT[(s & 1) == 0 ? 2 : 3].stairs(face.opposite(), false));
            plan.set(bx - face.dx, beamY + 5, bz - face.dz, Patina.CUT[(s & 1) == 0 ? 3 : 2].stairs(face, false));
            plan.set(bx, beamY + 5, bz, Patina.CUT[1].block());
            plan.set(bx, beamY + 6, bz, Patina.CUT[1].slab(false));
            if (Math.abs(s) == half + 2) {
                plan.set(bx, beamY + 1, bz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
                plan.set(bx, beamY + 2, bz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
                plan.set(bx, beamY + 3, bz, BlockSpec.of("DARK_OAK_LOG", "axis=y"));
            }
        }
        // gear crest in the frame between the beams
        int[] a = {across.dx, 0, across.dz}, b = {0, 1, 0};
        Gears.flat(plan, x, beamY + 2, z, a, b, 2.2, 8, 4, CREST, Patina.CHISELED[1], salt);
        // lanterns hanging from the beam, either side of the road
        for (int s : new int[]{-half + 1, half - 1}) {
            int lx = x + across.dx * s, lz = z + across.dz * s;
            plan.set(lx, beamY - 1, lz, BlockSpec.of("IRON_CHAIN", "axis=y"));
            plan.set(lx, beamY - 2, lz, BlockSpec.of("WAXED_EXPOSED_COPPER_LANTERN", "hanging=true"));
        }
        for (int dy = y + 1; dy < beamY - 2; dy++) {
            for (int s = -half; s <= half; s++) plan.setIfAbsent(x + across.dx * s, dy, z + across.dz * s, BlockSpec.AIR);
        }
    }

    /**
     * Pilgrims' warning cairn where a road crosses into higher-level land (WORLD.md §1.4): a knee-high stone pile with an
     * old leaning post carrying a red rag and a rusted bell-less hook.
     */
    static void warningCairn(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        String[] st = {"MOSSY_COBBLESTONE", "COBBLESTONE", "TUFF", "GRANITE"};
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) == 2 && Rand.u(salt, dx, dz) < 0.6) continue;
                plan.set(x + dx, y + 1, z + dz, Mat.of(st[(int) (Rand.u(salt + 1, dx, dz) * st.length)]).slab(false));
            }
        }
        plan.set(x, y + 1, z, BlockSpec.of("MOSSY_COBBLESTONE"));
        plan.set(x, y + 2, z, BlockSpec.of("COBBLESTONE_WALL"));
        plan.set(x, y + 3, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x, y + 4, z, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x, y + 5, z, BlockSpec.of("RED_BANNER", "rotation=" + (int) (Rand.u(salt + 2, 0) * 16)));
    }
    /** Autumn crown colours, weighted red and orange over yellow like the dappled forest around. */
    static final String[] AUTUMN_MIX = {"RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES", "RED_POPLAR_LEAVES", "ORANGE_POPLAR_LEAVES",
            "YELLOW_POPLAR_LEAVES"};

    /**
     * A broad autumn poplar like the vanilla dappled-forest trees round the town (which never grow inside a town's
     * decoration-free chunks): a leaning poplar or dark oak trunk, three or four limbs each ending in a clump of one
     * colour, and a crown clump over the top, so a group of them reads as the same mottled red-orange canopy. Leaves are
     * persistent and only fill empty cells. Rooted on ground top (x, y, z), about {@code h} tall.
     */
    static void autumnTree(BlockPlan plan, int x, int y, int z, int h, long salt) {
        String log = Rand.u(salt, 11) < 0.7 ? "POPLAR_LOG" : "DARK_OAK_LOG";
        double lean = Rand.u(salt, 2) * Math.PI * 2, leanAmt = 0.08 + 0.1 * Rand.u(salt, 3);
        double lx = Math.cos(lean) * leanAmt, lz = Math.sin(lean) * leanAmt;
        double tx = x + 0.5, tz = z + 0.5;
        int lastX = x, lastZ = z;
        for (int yy = y + 1; yy <= y + h; yy++) {
            int bx = (int) Math.floor(tx), bz = (int) Math.floor(tz);
            if ((bx != lastX || bz != lastZ) && yy > y + 1) plan.set(bx, yy - 1, bz, BlockSpec.of(log, "axis=y"));
            plan.set(bx, yy, bz, BlockSpec.of(log, "axis=y"));
            lastX = bx;
            lastZ = bz;
            tx += lx;
            tz += lz;
        }
        for (int k = 0; k < 4; k++) {   // root flare
            if (Rand.u(salt + 4, k) < 0.55) continue;
            int[][] o = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            plan.setIfAbsent(x + o[k][0], y + 1, z + o[k][1], BlockSpec.of(log, "axis=" + (o[k][0] != 0 ? "x" : "z")));
        }
        int limbs = 3 + (int) (Rand.u(salt, 5) * 2);
        double crown = 2.3 + 0.8 * Rand.u(salt, 6);
        String main = AUTUMN_MIX[(int) (Rand.u(salt, 7) * AUTUMN_MIX.length)];
        for (int i = 0; i < limbs; i++) {
            double a = lean + i * (Math.PI * 2 / limbs) + Rand.u(salt + 5, i) * 0.9;
            double sy = y + h * (0.5 + 0.25 * Rand.u(salt + 6, i));
            double len = crown + 0.8 + Rand.u(salt + 7, i) * 1.4;
            double sx = x + 0.5 + lx * (sy - y), sz = z + 0.5 + lz * (sy - y);
            double ex = sx + Math.cos(a) * len, ez = sz + Math.sin(a) * len, ey = sy + len * 0.8;
            int steps = (int) Math.ceil(len * 1.6);
            String axis = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? "x" : "z";
            for (int t = 0; t <= steps; t++) {
                double f = t / (double) steps;
                plan.set((int) Math.floor(sx + (ex - sx) * f), (int) Math.floor(sy + (ey - sy) * f), (int) Math.floor(sz + (ez - sz) * f),
                        BlockSpec.of(log, "axis=" + (f < 0.3 ? "y" : axis)));
            }
            // most clumps share the tree's main colour, one in three takes a neighbour colour (mottled, not confetti)
            String lv = Rand.u(salt + 9, i) < 0.66 ? main : AUTUMN_MIX[(int) (Rand.u(salt + 10, i) * AUTUMN_MIX.length)];
            gg.resona.zone.build.kit.Trees.blob(plan, ex, ey + 0.7, ez, crown * (0.85 + 0.3 * Rand.u(salt + 8, i)), crown * 0.7, lv,
                    salt + 20 + i, 0.3);
        }
        gg.resona.zone.build.kit.Trees.blob(plan, x + 0.5 + lx * h, y + h + 0.8, z + 0.5 + lz * h, crown * 1.2, crown * 0.85, main,
                salt + 9, 0.3);
    }
}
