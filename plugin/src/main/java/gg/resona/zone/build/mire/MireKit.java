package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Snags;
import gg.resona.zone.build.kit.Stilts;
import gg.resona.zone.build.kit.Wharf;
import gg.resona.zone.terrain.TerrainModel;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Ashen Mire palettes and small shared pieces (docs/WORLD.md §3.6): mangrove and charred dark oak joinery (mangrove only in roots and bark: its planks read salmon in the ash fog), mud-brick
 * and packed-mud walls over basalt footings, ash-grey tuff, ochre froglight lamps (the "ember" light of the mire),
 * plank decks on piles, mud-brick lanes, reeds, lily pads and fire-killed snags. The lagoon surface is the sea: its
 * top water block is {@link #WATER_TOP}.
 */
final class MireKit {
    private MireKit() {
    }

    /** Top water block of the lagoon and the bog pools (sea level 63 = first air above). */
    static final int WATER_TOP = 62;
    /** Deck block height of Ember Ferry's walks and house floors (stand at 68; four clear above the lagoon). */
    static final int DECK = 67;

    static final String WOOD = "SPRUCE";
    static final String POST = "DARK_OAK_LOG";
    static final String BEAM = "STRIPPED_DARK_OAK_LOG";

    /**
     * Ferry walks: grey-brown spruce boards with dark oak patches (rain-dark, never the pink of fresh mangrove, which
     * reads salmon in the ash fog), dark oak edge beams and rails; mangrove survives only in the piles' root flares.
     */
    static final Stilts.Style DECKS = new Stilts.Style(
            new Mat[]{Mat.of("SPRUCE_PLANKS"), Mat.of("SPRUCE_PLANKS"), Mat.of("DARK_OAK_PLANKS")},
            "DARK_OAK_LOG", "DARK_OAK_LOG", "DARK_OAK_FENCE", "STRIPPED_DARK_OAK_LOG", "OCHRE_FROGLIGHT", true);

    static final House.Trim TRIM = new House.Trim(WOOD,
            new String[]{"MUD_BRICKS", "PACKED_MUD", "MUD_BRICKS", "TUFF_BRICKS", "MUD_BRICKS"}, "STRIPPED_DARK_OAK_WOOD", "LANTERN",
            new String[]{"MUD_BRICKS", "MUD_BRICKS", "POLISHED_BLACKSTONE_BRICKS"},
            new String[]{"POTTED_FERN", "POTTED_DEAD_BUSH", "POTTED_MANGROVE_PROPAGULE", "POTTED_BROWN_MUSHROOM", "POTTED_RED_MUSHROOM"});

    /** Charred shingles: dark oak at the eaves (rain-black), mangrove toward the ridge, a stripped dark oak ridge. */
    static Roofs.Cover shingle(long salt) {
        Mat[] ramp = {Mat.of("DARK_OAK_PLANKS"), Mat.of("DARK_OAK_PLANKS"), Mat.of("SPRUCE_PLANKS")};
        return new Roofs.Cover(ramp[0], BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"), null, Mat.of("MUD_BRICKS"), false, ramp, salt);
    }

    /** Mud-tile roof: mud bricks, darker deepslate tiles at the drip edge where the ash runs off. */
    static Roofs.Cover mudTile(long salt) {
        Mat[] ramp = {Mat.of("DEEPSLATE_TILES"), Mat.of("MUD_BRICKS"), Mat.of("MUD_BRICKS"), Mat.of("MUD_BRICKS")};
        return new Roofs.Cover(ramp[1], BlockSpec.of("PACKED_MUD"), null, Mat.of("PACKED_MUD"), false, ramp, salt);
    }

    /**
     * Sod roof: turf and moss-grown stone over a dark oak drip course, a moss ridge — the bog grows over everything the
     * ferrymen leave alone for a season (the green tops read against the ash-grey fog from the lagoon).
     */
    static Roofs.Cover mangrove(long salt) {
        Mat[] ramp = {Mat.of("DARK_OAK_PLANKS"), Mat.of("MOSSY_COBBLESTONE"), Mat.of("MOSSY_COBBLESTONE"), Mat.of("MOSSY_STONE_BRICKS")};
        return new Roofs.Cover(ramp[1], BlockSpec.of("MOSS_BLOCK"), null, Mat.of("DARK_OAK_PLANKS"), false, ramp, salt);
    }

    /** Mud-brick lane: brick flags in packed mud, a ragged muddy fringe. */
    static final Paths.Style LANE = new Paths.Style(new Mat[]{Mat.of("MUD_BRICKS"), Mat.of("PACKED_MUD", null, null, null),
            Mat.of("MUD_BRICKS"), Mat.of("TUFF_BRICKS")}, 0.62, "PACKED_MUD", new String[]{"MUD", "COARSE_DIRT", "MUD", "GRAVEL"},
            Mat.of("MUD_BRICKS"));

    /** Ash track: gravel and tuff, worn mud between. */
    static final Paths.Style ASH = new Paths.Style(new Mat[]{Mat.of("GRAVEL", null, null, null), Mat.of("TUFF"), Mat.of("COBBLED_DEEPSLATE")},
            0.4, "COARSE_DIRT", new String[]{"MUD", "GRAVEL", "COARSE_DIRT"}, Mat.of("TUFF"));

    /** Scorched rock: basalt and blackstone streaks, ash-grey tuff on the tops, mud at the waterline. */
    static final Rocks.Palette SCORCH = new Rocks.Palette(
            new Mat[]{Mat.of("BLACKSTONE"), Mat.of("BASALT", null, null, null), Mat.of("SMOOTH_BASALT", null, null, null), Mat.of("TUFF")},
            Mat.of("TUFF"), Mat.of("MUD"), null, Mat.of("MUD"));

    /** Mire stone (ruins): tuff and mud bricks gone grey with ash, mossy at the foot. */
    static final Mat[] RUIN = {Mat.of("MOSSY_COBBLESTONE"), Mat.of("TUFF_BRICKS"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"),
            Mat.of("CHISELED_TUFF_BRICKS", null, null, null)};

    /** Median ground top over a box. */
    static int median(Ground g, int x0, int z0, int x1, int z1) {
        int n = 0;
        int[] v = new int[(x1 - x0 + 1) * (z1 - z0 + 1)];
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) v[n++] = g.top(x, z);
        java.util.Arrays.sort(v, 0, n);
        return v[n / 2];
    }

    /**
     * A ground lamp: a mud-brick foot, a charred post, and an ochre froglight under a little mangrove hood (an ember in
     * the ash fog), or a hanging lantern on an arm for variety.
     */
    static void lamp(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        boolean wetCol = g.wet(x, z);
        int base = wetCol ? g.water(x, z) : y + 1;
        if (wetCol) for (int yy = y; yy < base; yy++) plan.set(x, yy, z, BlockSpec.of("MUD_BRICKS"));
        plan.set(x, base, z, BlockSpec.of("MUD_BRICK_WALL"));
        plan.set(x, base + 1, z, BlockSpec.of(BEAM, "axis=y"));
        plan.set(x, base + 2, z, BlockSpec.of(BEAM, "axis=y"));
        if (Rand.u(salt, x, z) < 0.6) {
            plan.set(x, base + 3, z, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
            for (Dir d : Dir.values()) plan.set(x + d.dx, base + 3, z + d.dz, BlockSpec.of(WOOD + "_TRAPDOOR", "facing=" + d.id() + ",half=top,open=true"));
            plan.set(x, base + 4, z, Mat.of("DARK_OAK_PLANKS").slab(false));
        } else {
            Dir arm = Dir.values()[(int) (Rand.u(salt + 1, x, z) * 4)];
            plan.set(x, base + 3, z, BlockSpec.of(BEAM, "axis=y"));
            plan.set(x + arm.dx, base + 3, z + arm.dz, BlockSpec.of("DARK_OAK_FENCE"));
            plan.set(x + arm.dx, base + 2, z + arm.dz, BlockSpec.of("LANTERN", "hanging=true"));
            plan.set(x, base + 4, z, BlockSpec.of("DARK_OAK_FENCE"));
        }
    }

    /**
     * Dresses untouched ground in the box: reeds along every muddy shore, seagrass and lily pads in the shallows,
     * fern and grass tufts, firefly bushes; {@code mask} keeps columns bare.
     */
    static void dress(BlockPlan plan, Ground g, int x0, int z0, int x1, int z1, double density, long salt, Mask mask) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (mask != null && !mask.allow(x, z)) continue;
                if (Rand.patch(salt, x, z, 7) < 1 - 2 * density) continue;
                Wharf.reeds(plan, g, x, z, salt + 1);
            }
        }
    }

    /** A cluster of snags round (x, z): one big, a few small, skipping wet and built columns. */
    static void snags(BlockPlan plan, Ground g, int x, int z, int n, int spread, long salt) {
        for (int i = 0; i < n; i++) {
            int sx = x + (int) Math.round((Rand.u(salt, i) - 0.5) * 2 * spread);
            int sz = z + (int) Math.round((Rand.u(salt + 1, i) - 0.5) * 2 * spread);
            if (g.wet(sx, sz)) continue;
            int sy = g.top(sx, sz);
            if (plan.get(sx, sy + 1, sz) != null) continue;
            Snags.snag(plan, sx, sy, sz, (i == 0 ? 9 : 5) + (int) (Rand.u(salt + 2, i) * 5), i == 0, salt + 10L * i);
        }
    }

    /** True where the column is open water of at least {@code depth} blocks. */
    static boolean deep(Ground g, int x, int z, int depth) {
        int w = g.water(x, z);
        return w != TerrainModel.NONE && w - 1 - g.top(x, z) >= depth;
    }

    /**
     * A mangrove: an arching root cage (roots leave the trunk two to four blocks up and bow down into the mud or water),
     * a leaning trunk, two or three short limbs and a broad, low, ragged crown of persistent leaves with propagules
     * hanging under it. Grows in water or on mud.
     */
    static void mangrove(BlockPlan plan, Ground g, int x, int z, int h, long salt) {
        int gt = g.top(x, z);
        int base = g.wet(x, z) ? g.water(x, z) - 1 : gt;
        int lift = 2 + (int) (Rand.u(salt, 1) * 2);
        double lean = Rand.u(salt, 2) * Math.PI * 2;
        double lx = Math.cos(lean) * 0.18, lz = Math.sin(lean) * 0.18;
        int trunk0 = base + lift;
        double tx = x + 0.5, tz = z + 0.5;
        int topX = x, topZ = z;
        for (int y = trunk0; y <= trunk0 + h; y++) {
            int i = y - trunk0;
            topX = (int) Math.floor(tx + lx * i);
            topZ = (int) Math.floor(tz + lz * i);
            if (plan.get(topX, y, topZ) == null) plan.set(topX, y, topZ, BlockSpec.of("MANGROVE_LOG", "axis=y"));
        }
        // roots: arcs from the trunk foot down to the ground in 5-7 directions
        int roots = 5 + (int) (Rand.u(salt, 3) * 3);
        for (int k = 0; k < roots; k++) {
            double a = k * Math.PI * 2 / roots + Rand.u(salt + 4, k) * 0.7;
            double reach = 2.2 + Rand.u(salt + 5, k) * 1.8;
            for (double t = 0; t <= 1.0001; t += 0.12) {
                double rx = tx + Math.cos(a) * reach * t, rz = tz + Math.sin(a) * reach * t;
                int bx = (int) Math.floor(rx), bz = (int) Math.floor(rz);
                int floor = g.top(bx, bz);
                double ry = trunk0 - 0.5 - (trunk0 - floor) * (t * t);
                int by = (int) Math.floor(ry);
                if (by <= floor) by = floor + 1;
                if (plan.get(bx, by, bz) == null) Stilts.put(plan, g, bx, by, bz, BlockSpec.of("MANGROVE_ROOTS"));
                if (t > 0.9) plan.set(bx, floor, bz, BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
            }
        }
        // limbs and crown
        int top = trunk0 + h;
        int limbs = 2 + (int) (Rand.u(salt, 6) * 2);
        for (int k = 0; k < limbs; k++) {
            double a = lean + Math.PI * 2 * k / limbs + Rand.u(salt + 7, k) * 0.8;
            int len = 2 + (int) (Rand.u(salt + 8, k) * 2);
            int ly = top - 1 - (int) (Rand.u(salt + 9, k) * 2);
            double px = topX + 0.5, pz = topZ + 0.5;
            for (int s2 = 1; s2 <= len; s2++) {
                px += Math.cos(a);
                pz += Math.sin(a);
                int bx = (int) Math.floor(px), bz = (int) Math.floor(pz), by = ly + s2 / 2;
                if (plan.get(bx, by, bz) == null) plan.set(bx, by, bz, BlockSpec.of("MANGROVE_LOG", Math.abs(Math.cos(a)) > 0.7 ? "axis=x" : "axis=z"));
            }
            gg.resona.zone.build.kit.Trees.blob(plan, px, ly + len / 2.0 + 1.2, pz, 2.6 + Rand.u(salt + 10, k), 1.5, "MANGROVE_LEAVES", salt + 20 + k, 0.35);
        }
        gg.resona.zone.build.kit.Trees.blob(plan, topX + 0.5, top + 1.0, topZ + 0.5, 3.2, 1.7, "MANGROVE_LEAVES", salt + 30, 0.35);
        // propagules hanging under the crown
        for (int k = 0; k < 6; k++) {
            int px = topX + (int) Math.round((Rand.u(salt + 11, k) - 0.5) * 6), pz = topZ + (int) Math.round((Rand.u(salt + 12, k) - 0.5) * 6);
            for (int y = top + 2; y >= top - 2; y--) {
                BlockSpec b = plan.get(px, y, pz);
                if (b != null && b.material().equals("MANGROVE_LEAVES") && plan.get(px, y - 1, pz) == null) {
                    plan.set(px, y - 1, pz, BlockSpec.of("MANGROVE_PROPAGULE", "hanging=true,age=4"));
                    break;
                }
            }
        }
    }

    /**
     * The ash hunters' lookout: a mud-brick foot with an arched door, a braced 4×4 dark oak shaft, a railed lookout
     * deck overhanging the shaft at {@code h}, roof posts and a steep shingle hip roof with a finial, a ladder inside
     * and trophies hung under the deck (skulls, bone, hide). (x, z) is the north-west post. Returns the deck y.
     */
    static int lookout(BlockPlan plan, Ground g, int x, int z, int h, long salt) {
        int x1 = x + 4, z1 = z + 4;
        int G = median(g, x, z, x1, z1);
        int deck = G + h;
        // mud brick foot, 4 high, battered
        for (int bx = x - 1; bx <= x1 + 1; bx++) {
            for (int bz = z - 1; bz <= z1 + 1; bz++) {
                boolean ring = bx == x - 1 || bx == x1 + 1 || bz == z - 1 || bz == z1 + 1;
                int gt = g.top(bx, bz);
                for (int y = gt - 1; y <= G; y++) plan.set(bx, y, bz, BlockSpec.of(ring ? "MUD_BRICKS" : "PACKED_MUD"));
                if (ring) {
                    double p = Rand.patch(salt, bx, bz, 2);
                    plan.set(bx, G + 1, bz, Mat.of(p > 0.3 ? "TUFF_BRICKS" : "MUD_BRICKS").slab(false));
                }
                for (int y = G + 1; y <= deck + 6; y++) if (!ring) plan.setIfAbsent(bx, y, bz, BlockSpec.AIR);
            }
        }
        for (int bx = x; bx <= x1; bx++) {
            for (int bz = z; bz <= z1; bz++) {
                boolean edge = bx == x || bx == x1 || bz == z || bz == z1;
                if (!edge) continue;
                boolean corner = (bx == x || bx == x1) && (bz == z || bz == z1);
                for (int y = G + 1; y <= G + 4; y++) {
                    if (corner) plan.set(bx, y, bz, BlockSpec.of(POST, "axis=y"));
                    else plan.set(bx, y, bz, BlockSpec.of(y == G + 4 ? "MUD_BRICKS" : "PACKED_MUD"));
                }
                if (corner) for (int y = G + 5; y <= deck + 4; y++) plan.set(bx, y, bz, BlockSpec.of(POST, "axis=y"));
            }
        }
        // door on the west side
        int dz = z + 2;
        plan.set(x, G + 1, dz, BlockSpec.of(WOOD + "_DOOR", "facing=west,half=lower,hinge=left,open=false"));
        plan.set(x, G + 2, dz, BlockSpec.of(WOOD + "_DOOR", "facing=west,half=upper,hinge=left,open=false"));
        plan.set(x, G + 3, dz, BlockSpec.of(BEAM, "axis=z"));
        plan.set(x - 1, G + 1, dz, BlockSpec.AIR);
        plan.set(x - 1, G + 2, dz, BlockSpec.AIR);
        // braces: diagonal stair runs on each face every five blocks, mid rails
        for (int y = G + 6; y < deck - 1; y += 5) {
            for (int i = 1; i <= 3; i++) {
                plan.setIfAbsent(x + i, y, z, BlockSpec.of(BEAM, "axis=x"));
                plan.setIfAbsent(x + i, y, z1, BlockSpec.of(BEAM, "axis=x"));
                plan.setIfAbsent(x, y, z + i, BlockSpec.of(BEAM, "axis=z"));
                plan.setIfAbsent(x1, y, z + i, BlockSpec.of(BEAM, "axis=z"));
            }
            plan.setIfAbsent(x + 1, y + 1, z, Mat.of("DARK_OAK_PLANKS").stairs(gg.resona.zone.worldgen.Dir.EAST, false));
            plan.setIfAbsent(x + 3, y + 1, z1, Mat.of("DARK_OAK_PLANKS").stairs(gg.resona.zone.worldgen.Dir.WEST, false));
            plan.setIfAbsent(x, y + 2, z + 3, Mat.of("DARK_OAK_PLANKS").stairs(gg.resona.zone.worldgen.Dir.NORTH, false));
            plan.setIfAbsent(x1, y + 2, z + 1, Mat.of("DARK_OAK_PLANKS").stairs(gg.resona.zone.worldgen.Dir.SOUTH, false));
        }
        // ladder up the inside of the east face
        for (int y = G + 1; y <= deck; y++) plan.set(x1 - 1, y, z + 2, BlockSpec.of("LADDER", "facing=west"));
        plan.set(x1 - 1, G + 4, z + 2, BlockSpec.of("LADDER", "facing=west"));
        for (int y = G + 5; y <= deck; y++) plan.set(x1, y, z + 2, BlockSpec.of("DARK_OAK_PLANKS"));
        // deck with an overhang, railing, trophies under the overhang
        for (int bx = x - 1; bx <= x1 + 1; bx++) {
            for (int bz = z - 1; bz <= z1 + 1; bz++) {
                boolean post = (bx == x || bx == x1) && (bz == z || bz == z1);
                if (post) continue;
                boolean edge = bx == x - 1 || bx == x1 + 1 || bz == z - 1 || bz == z1 + 1;
                if (bx == x1 - 1 && bz == z + 2) continue;   // ladder hatch
                plan.set(bx, deck, bz, edge ? Mat.of("DARK_OAK_PLANKS").slab(true) : BlockSpec.of("SPRUCE_PLANKS"));
                if (edge) {
                    plan.set(bx, deck + 1, bz, BlockSpec.of("DARK_OAK_FENCE"));
                    gg.resona.zone.worldgen.Dir out = bx == x - 1 ? gg.resona.zone.worldgen.Dir.WEST : bx == x1 + 1 ? gg.resona.zone.worldgen.Dir.EAST
                            : bz == z - 1 ? gg.resona.zone.worldgen.Dir.NORTH : gg.resona.zone.worldgen.Dir.SOUTH;
                    plan.setIfAbsent(bx, deck - 1, bz, Mat.of("DARK_OAK_PLANKS").stairs(out.opposite(), true));
                    double u = Rand.u(salt + 3, bx, bz);
                    if (u < 0.12) plan.setIfAbsent(bx, deck - 2, bz, BlockSpec.of("SKELETON_SKULL", "rotation=" + (int) (u * 120) % 16));
                    else if (u < 0.2) plan.setIfAbsent(bx, deck - 2, bz, BlockSpec.of("IRON_CHAIN", "axis=y"));
                }
            }
        }
        // roof: posts carry a steep hip roof
        Roofs.Cover cap = shingle(salt + 4);
        gg.resona.zone.build.kit.Hips.Result r = gg.resona.zone.build.kit.Hips.roof(plan, x, z, x1, z1, deck + 4, 2, 2, cap);
        plan.set(x + 2, r.topY() + 1, z + 2, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x + 2, r.topY() + 2, z + 2, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false"));
        plan.set(x + 2, deck + 3, z + 2, BlockSpec.of("IRON_CHAIN", "axis=y"));
        plan.set(x + 2, deck + 2, z + 2, BlockSpec.of("LANTERN", "hanging=true"));
        // ember beacon: a froglight under each roof corner, seen from the lagoon at night
        plan.set(x + 1, deck + 3, z + 1, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
        plan.set(x1 - 1, deck + 3, z1 - 1, BlockSpec.of("OCHRE_FROGLIGHT", "axis=y"));
        // the hunters' rack of trophies at the foot: bone, a hide on a frame, skulls on posts
        plan.set(x - 2, G + 1, z1, BlockSpec.of("BONE_BLOCK", "axis=x"));
        plan.set(x - 2, G + 2, z1, BlockSpec.of("SKELETON_SKULL", "rotation=12"));
        plan.set(x - 2, G + 1, z1 - 1, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x - 2, G + 2, z1 - 1, BlockSpec.of("DARK_OAK_FENCE"));
        plan.set(x - 2, G + 3, z1 - 1, BlockSpec.of("BROWN_CARPET"));
        return deck;
    }

    @FunctionalInterface
    interface Mask {
        boolean allow(int x, int z);
    }
}
