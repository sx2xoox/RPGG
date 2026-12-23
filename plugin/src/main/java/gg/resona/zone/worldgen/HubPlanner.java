package gg.resona.zone.worldgen;

/**
 * Deterministic plan of the starter hub, 루멘 항구 (Lumen Harbor), plus the hidden character-select room (limbo).
 *
 * <p>Layout around the hub center (local x east, z south, y 0 = ground surface):
 * <ul>
 *   <li>a round plaza (r 13.5) with a sunken fountain; above it floats the cracked First Toll bell</li>
 *   <li>paved roads north, east and west ending in gate arches at r 56; a short road south to the quay</li>
 *   <li>east road: six market stalls, the bank (north) and the smithy (south)</li>
 *   <li>north-west: the guild hall and the quest board; north-east: the rift court with its gate</li>
 *   <li>south-west: the training yard; south: quay, walled basin, pier and the lighthouse island</li>
 *   <li>a garden ring around the plaza, trees, flowers; the hub waystone site at (16, 16) is left open</li>
 * </ul>
 * Everything is derived from the coordinates, so the same inputs always give the same plan.
 */
public final class HubPlanner {

    /** Radius of the leveled hub site. */
    public static final int RADIUS = 62;
    /** Local offset of the hub waystone shrine; the planner keeps its 7×7 site clear. */
    public static final int WAYSTONE_X = 16;
    public static final int WAYSTONE_Z = 16;

    private static final String PATH = "DIRT_PATH";

    private final BlockPlan plan = new BlockPlan();
    private final Canvas c;
    private final int minDy;
    private final int limboDy;

    private HubPlanner(int cx, int baseY, int cz, int minY, int maxY) {
        this.c = new Canvas(plan, cx, baseY, cz);
        this.minDy = minY - baseY;
        this.limboDy = limboY(baseY, minY, maxY) - baseY;
    }

    /** Y of the limbo room floor: high above the clouds but inside the build limit. */
    public static int limboY(int baseY, int minY, int maxY) {
        return Math.max(baseY + 48, Math.min(maxY - 24, baseY + 280));
    }

    /**
     * @param cx    hub center x
     * @param baseY ground surface y at the center (the plaza is paved at this level)
     * @param cz    hub center z
     * @param minY  world min height
     * @param maxY  world max height (exclusive)
     */
    public static BlockPlan plan(int cx, int baseY, int cz, int minY, int maxY) {
        HubPlanner h = new HubPlanner(cx, baseY, cz, minY, maxY);
        h.build();
        return h.plan;
    }

    private void build() {
        BlockSpec grass = BlockSpec.of("GRASS_BLOCK");
        BlockSpec dirt = BlockSpec.of("DIRT");
        // the op measures from block corners: -0.5 makes it the same rim LumenCity starts from, with no column between
        plan.terrain(BlockPlan.TerrainOp.circle(c.worldX(0, 0) - 0.5, c.worldZ(0, 0) - 0.5, RADIUS + 0.5, c.worldY(0), 32,
                grass, dirt, 3, dirt, 24));
        plaza();
        bell();
        harbor();
        lighthouse(0, 45);
        roads();
        stalls();
        bank();
        smithy();
        guildHall();
        questBoard(-9, -17);
        trainingYard();
        riftCourt(30, -27);
        garden();
        waystoneApproach();
        houses();
        town();
        trees();
        groundCover();
        limbo();
        anchors();
        plan.connect();
    }

    // ------------------------------------------------------------------ helpers

    /** Harbor basin water: walled on three sides with chamfered southern corners, a canal leading to the sea gate. */
    static boolean basin(int x, int z) {
        int ax = Math.abs(x);
        if (z >= 30 && z <= 56 && ax <= 21 && ax + z <= 71) return true;
        return z >= 57 && z <= 59 && ax <= 3;
    }

    /** Stone quay around the basin's sides and southern end (the northern quay is laid separately). */
    static boolean sideQuay(int x, int z) {
        int ax = Math.abs(x);
        if (basin(x, z) || z < 30 || z > 59 || ax > 24 || ax + z > 77) return false;
        return !(z >= 57 && ax <= 6); // sea gate towers
    }

    private int low(int dy) {
        return Math.max(dy, minDy);
    }

    private static double dist(double x, double z) {
        return Math.sqrt(x * x + z * z);
    }

    /** Stable pseudo-random 0..99 for a column. */
    static int hash(int x, int z, int salt) {
        long v = x * 73856093L ^ z * 19349663L ^ salt * 83492791L;
        v ^= v >>> 13;
        v *= 0x5bd1e995L;
        v ^= v >>> 15;
        v *= 0x27d4eb2dL;
        v ^= v >>> 16;
        return (int) Math.floorMod(v, 100L);
    }

    private void set(int x, int y, int z, String m) {
        c.set(x, y, z, BlockSpec.of(m));
    }

    private void set(int x, int y, int z, BlockSpec b) {
        c.set(x, y, z, b);
    }

    private boolean empty(int x, int y, int z) {
        return c.get(x, y, z) == null;
    }

    private void column(int x, int z, int y0, int y1, String m) {
        for (int y = y0; y <= y1; y++) set(x, y, z, m);
    }

    private static Dir toward(int fromX, int fromZ, int toX, int toZ) {
        return Dir.of(toX - fromX, toZ - fromZ);
    }

    /** Wall base, dark oak post, lantern on top. */
    private void postLamp(int x, int z, int height) {
        set(x, 1, z, BlockSpec.of("STONE_BRICK_WALL"));
        for (int y = 2; y <= height; y++) set(x, y, z, BlockSpec.of("DARK_OAK_FENCE"));
        set(x, height + 1, z, States.upright("LANTERN"));
    }

    /** Street lamp with an arm reaching toward {@code arm}; the lantern hangs under the arm. */
    private void streetLamp(int x, int z, Dir arm) {
        set(x, 1, z, BlockSpec.of("STONE_BRICK_WALL"));
        for (int y = 2; y <= 5; y++) set(x, y, z, BlockSpec.of("DARK_OAK_FENCE"));
        set(x + arm.dx, 5, z + arm.dz, BlockSpec.of("DARK_OAK_FENCE"));
        set(x + arm.dx, 4, z + arm.dz, States.hanging("LANTERN"));
        set(x, 6, z, States.slab("DARK_OAK_SLAB", "bottom"));
    }

    /** Lamp with two arms (east and west) and a lantern on top. */
    private void plazaLamp(int x, int z) {
        set(x, 1, z, BlockSpec.of("POLISHED_ANDESITE"));
        set(x, 2, z, BlockSpec.of("STONE_BRICK_WALL"));
        for (int y = 3; y <= 5; y++) set(x, y, z, BlockSpec.of("DARK_OAK_FENCE"));
        for (int s : new int[]{-1, 1}) {
            set(x + s, 5, z, BlockSpec.of("DARK_OAK_FENCE"));
            set(x + s, 4, z, States.hanging("LANTERN"));
        }
        set(x, 6, z, States.upright("LANTERN"));
    }

    // ------------------------------------------------------------------ plaza & fountain

    private void plaza() {
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                double d = dist(x, z);
                if (d >= 13.5) continue;
                boolean plinth = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                if (plinth) {
                    for (int y = low(-2); y <= 1; y++) set(x, y, z, "POLISHED_DEEPSLATE");
                    continue;
                }
                if (d < 3.6) {
                    boolean light = (Math.abs(x) == 2 && z == 0) || (x == 0 && Math.abs(z) == 2);
                    set(x, low(-2), z, light ? "SEA_LANTERN" : "DARK_PRISMARINE");
                    for (int y = low(-2) + 1; y <= 0; y++) set(x, y, z, "WATER");
                } else if (d < 4.6) {
                    for (int y = low(-2); y <= 0; y++) set(x, y, z, "STONE_BRICKS");
                    set(x, 1, z, States.slab("POLISHED_DEEPSLATE_SLAB", "bottom"));
                } else {
                    set(x, 0, z, plazaTile(x, z, d));
                }
            }
        }
        // Plinth top: chiseled seal with a crystal, stairs rising toward it, buds on the corners.
        set(0, 2, 0, "CHISELED_DEEPSLATE");
        set(0, 3, 0, States.upright("AMETHYST_CLUSTER"));
        for (Dir d : Dir.values()) set(d.dx, 2, d.dz, States.stairs("POLISHED_DEEPSLATE_STAIRS", d.opposite()));
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                set(sx, 2, sz, "POLISHED_DEEPSLATE");
                set(sx, 3, sz, States.upright("SMALL_AMETHYST_BUD"));
            }
        }
        for (int sx : new int[]{-8, 8}) {
            for (int sz : new int[]{-8, 8}) plazaLamp(sx, sz);
        }
    }

    private static BlockSpec plazaTile(int x, int z, double d) {
        if (d < 6.5) return BlockSpec.of("POLISHED_ANDESITE");
        if (d < 7.5) return BlockSpec.of("POLISHED_DEEPSLATE");
        if (d < 10.5 || (d >= 11.5 && d < 12.5)) {
            double a = Math.atan2(z, x);
            double step = Math.PI / 4;
            double off = Math.abs(a - Math.round(a / step) * step) * d;
            if (off < 0.75) return BlockSpec.of("POLISHED_ANDESITE");
            return BlockSpec.of(hash(x, z, 1) < 7 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS");
        }
        if (d < 11.5) return BlockSpec.of("POLISHED_DEEPSLATE");
        return BlockSpec.of("POLISHED_ANDESITE");
    }

    // ------------------------------------------------------------------ the First Toll bell

    private void bell() {
        // Side profile of a church bell hanging mouth-down, lip at y 5: {outer radius, wall thickness (0 = solid)}.
        // Radii are picked for clean block circles: 5.4 -> 11 wide, 4.6/4.2 -> 9 wide (rounder / squarer corners),
        // 3.65 -> 7, 2.9 -> 5, 1.5 -> 3. The waist uses the squarer 9 so the sound bow and shoulder read as bulges.
        double[][] profile = {
                {5.4, 1.3},  // lip (sound bow)
                {4.6, 1.1},
                {4.6, 1.1},
                {4.2, 1.1},  // waist
                {4.2, 1.1},  // inscription band
                {4.2, 1.1},
                {4.6, 0},    // shoulder
                {3.65, 0},
                {2.9, 0},
                {1.5, 0},    // crown
        };
        // One weathered-copper body; darker cut copper at the lip, a chiseled band of glyphs at the waist and
        // oxidized patina at the crown that runs down the sides in a few drips.
        int base = 5;
        int band = 4;
        for (int i = 0; i < profile.length; i++) {
            int y = base + i;
            double out = profile[i][0], in = profile[i][1] == 0 ? -1 : out - profile[i][1];
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    double d = dist(x, z);
                    if (d >= out || d < in) continue;
                    double a = Math.toDegrees(Math.atan2(z, x));
                    if (crack(i, a)) continue;
                    String m;
                    if (i >= profile.length - 3) m = i == profile.length - 1 ? "WAXED_OXIDIZED_CUT_COPPER" : "WAXED_OXIDIZED_COPPER";
                    else if (i == 0) m = "WAXED_WEATHERED_CUT_COPPER";
                    else if (i == band) m = (x + z) % 2 == 0 ? "WAXED_OXIDIZED_CHISELED_COPPER" : "WAXED_WEATHERED_CUT_COPPER";
                    else m = "WAXED_WEATHERED_COPPER";
                    // patina drips: some columns stay oxidized a few rows below the shoulder
                    int drip = hash(x, z, 9);
                    if (i > 0 && i != band && i < profile.length - 3 && drip < 30 && i >= profile.length - 3 - (1 + drip % 4)) {
                        m = "WAXED_OXIDIZED_COPPER";
                    }
                    set(x, y, z, m);
                }
            }
        }
        // Headstock and canons on the crown, hung by chains from a timber belfry frame.
        int top = base + profile.length;
        set(0, top, 0, "WAXED_OXIDIZED_CHISELED_COPPER");
        for (int x = -2; x <= 2; x++) if (x != 0) set(x, top, 0, States.axis("STRIPPED_DARK_OAK_LOG", 'x'));
        for (int x : new int[]{-2, 2}) set(x, top + 1, 0, States.axis("IRON_CHAIN", 'y'));
        int beam = top + 2;
        for (int x = -8; x <= 8; x++) set(x, beam, 0, States.axis("DARK_OAK_LOG", 'x'));
        set(0, beam + 1, 0, States.slab("DARK_OAK_SLAB", "bottom"));
        for (int x = -1; x <= 1; x += 2) set(x, beam + 1, 0, States.stairs("DARK_OAK_STAIRS", x < 0 ? Dir.EAST : Dir.WEST));
        for (int s : new int[]{-1, 1}) {
            int px = 7 * s;
            Dir out = s < 0 ? Dir.WEST : Dir.EAST;
            // stone footing with a stepped base
            set(px, 1, 0, "POLISHED_DEEPSLATE");
            for (Dir d : Dir.values()) {
                if (d.dx == -s) continue;
                set(px + d.dx, 1, d.dz, States.stairs("POLISHED_DEEPSLATE_STAIRS", d.opposite()));
            }
            for (int y = 2; y < beam; y++) set(px, y, 0, States.axis("DARK_OAK_LOG", 'y'));
            // knee braces under the beam on both sides of the post
            set(px - s, beam - 1, 0, States.stairs("DARK_OAK_STAIRS", out, "top"));
            set(px + s, beam - 1, 0, States.stairs("DARK_OAK_STAIRS", out.opposite(), "top"));
            set(px + s, beam, 0, States.stairs("DARK_OAK_STAIRS", out.opposite()));
            // lanterns hung from the beam ends, facing the plaza
            set(px, beam - 1, 1, BlockSpec.of("DARK_OAK_FENCE"));
            set(px, beam - 2, 1, States.hanging("LANTERN"));
            set(px, beam - 1, -1, BlockSpec.of("DARK_OAK_FENCE"));
            set(px, beam - 2, -1, States.hanging("LANTERN"));
        }
        // Clapper inside the mouth: chain and a glowing ball.
        for (int y = base + 3; y <= base + 5; y++) set(0, y, 0, States.axis("IRON_CHAIN", 'y'));
        set(0, base + 2, 0, "SEA_LANTERN");
        // Fragments frozen mid-fall below the crack on the south face.
        set(0, base - 1, 6, "WAXED_WEATHERED_CUT_COPPER");
        set(1, base - 2, 7, States.slab("WAXED_WEATHERED_CUT_COPPER_SLAB", "top"));
        set(-1, base - 3, 7, States.stairs("WAXED_WEATHERED_CUT_COPPER_STAIRS", Dir.SOUTH, "top"));
    }

    /** Jagged crack running up the bell's south face from the lip, widest at the bottom. */
    private static boolean crack(int row, double angleDeg) {
        double[] center = {88, 84, 92, 87, 90};
        double[] half = {15, 11, 8, 5, 3};
        return row < center.length && Math.abs(angleDeg - center[row]) <= half[row];
    }

    // ------------------------------------------------------------------ roads & gates

    private void roads() {
        for (Dir d : new Dir[]{Dir.NORTH, Dir.EAST, Dir.WEST}) {
            road(d, 12, RADIUS);
            for (int t : new int[]{22, 30, 38, 46}) {
                for (int s : new int[]{-1, 1}) {
                    int[] p = along(d, t, 3 * s);
                    if (!empty(p[0], 1, p[1])) continue;
                    int[] q = along(d, t, 2 * s);
                    streetLamp(p[0], p[1], toward(p[0], p[1], q[0], q[1]));
                }
            }
            gate(d, 56);
        }
        road(Dir.SOUTH, 12, 25);
        for (int s : new int[]{-1, 1}) streetLamp(3 * s, 22, s < 0 ? Dir.EAST : Dir.WEST);
    }

    /** Local (x, z) at distance {@code t} along {@code d} with lateral offset {@code o}. */
    private static int[] along(Dir d, int t, int o) {
        return switch (d) {
            case NORTH -> new int[]{o, -t};
            case SOUTH -> new int[]{o, t};
            case EAST -> new int[]{t, o};
            case WEST -> new int[]{-t, o};
        };
    }

    private void road(Dir d, int from, int to) {
        for (int t = from; t <= to; t++) {
            for (int o = -2; o <= 2; o++) {
                int[] p = along(d, t, o);
                if (!empty(p[0], 0, p[1])) continue;
                String m;
                if (Math.abs(o) == 2) m = "POLISHED_ANDESITE";
                else if (t % 8 == 0) m = "POLISHED_ANDESITE";
                else {
                    int h = hash(p[0], p[1], 2);
                    m = h < 8 ? "CRACKED_STONE_BRICKS" : h < 13 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS";
                }
                // Past the last houses the paving gives way to a trodden path.
                if (t > 44) {
                    double wild = (t - 44) / 16.0;
                    if (hash(p[0], p[1], 3) < wild * 100) m = hash(p[0], p[1], 4) < 15 ? "COARSE_DIRT" : PATH;
                }
                set(p[0], 0, p[1], m);
            }
        }
    }

    /** Town gate across a road: two pillars, a lintel with a keystone, a hanging lantern and wall stubs. */
    private void gate(Dir d, int t) {
        Canvas g = c.facing(along(d, t, 0)[0], 0, along(d, t, 0)[1], d.opposite());
        // In gate space x runs across the road; the arch faces the town (local north = toward the plaza).
        for (int s : new int[]{-1, 1}) {
            int x = 3 * s;
            g.set(x, 0, 0, BlockSpec.of("POLISHED_ANDESITE"));
            g.set(x, 1, 0, BlockSpec.of("CHISELED_STONE_BRICKS"));
            for (int y = 2; y <= 5; y++) g.set(x, y, 0, BlockSpec.of(y == 3 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS"));
            g.set(x, 6, 0, BlockSpec.of("CHISELED_STONE_BRICKS"));
            g.set(2 * s, 6, 0, States.stairs("STONE_BRICK_STAIRS", s < 0 ? Dir.WEST : Dir.EAST, "top"));
            for (int k = 4; k <= 6; k++) {
                g.set(k * s, 0, 0, BlockSpec.of("POLISHED_ANDESITE"));
                g.set(k * s, 1, 0, BlockSpec.of(k == 6 ? "STONE_BRICKS" : "STONE_BRICK_WALL"));
                if (k < 6) g.set(k * s, 2, 0, BlockSpec.of("STONE_BRICK_WALL"));
            }
            g.set(6 * s, 2, 0, BlockSpec.of("STONE_BRICK_WALL"));
            g.set(6 * s, 3, 0, States.upright("LANTERN"));
        }
        for (int x = -4; x <= 4; x++) {
            g.set(x, 7, 0, Math.abs(x) == 4 ? States.slab("STONE_BRICK_SLAB", "bottom") : BlockSpec.of("STONE_BRICKS"));
        }
        g.set(0, 7, 0, BlockSpec.of("CHISELED_STONE_BRICKS"));
        for (int x = -3; x <= 3; x++) if (x != 0) g.set(x, 8, 0, States.slab("STONE_BRICK_SLAB", "bottom"));
        g.set(0, 8, 0, BlockSpec.of("STONE_BRICK_WALL"));
        g.set(0, 9, 0, States.upright("LANTERN"));
        g.set(0, 6, 0, States.hanging("LANTERN"));
    }

    // ------------------------------------------------------------------ market

    private void stalls() {
        String[] north = {"weapons", "armor", "potions"};
        String[] south = {"general", "market", "provisions"};
        int[] xs = {18, 26, 34};
        String[][] cloth = {{"RED_WOOL", "WHITE_WOOL"}, {"BLUE_WOOL", "WHITE_WOOL"}, {"PURPLE_WOOL", "WHITE_WOOL"},
                {"GREEN_WOOL", "WHITE_WOOL"}, {"ORANGE_WOOL", "WHITE_WOOL"}, {"YELLOW_WOOL", "WHITE_WOOL"}};
        for (int i = 0; i < 3; i++) {
            stall(c.facing(xs[i], 0, -4, Dir.SOUTH), north[i], cloth[i]);
            stall(c.facing(xs[i], 0, 4, Dir.NORTH), south[i], cloth[3 + i]);
        }
    }

    /** Market stall, template facing north: counter on z = 0, back wall on z = 3, striped two-tier awning. */
    private static void stall(Canvas s, String kind, String[] cloth) {
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z <= 3; z++) s.set(x, 0, z, BlockSpec.of("SPRUCE_PLANKS"));
        }
        for (int x : new int[]{-2, 2}) {
            for (int y = 1; y <= 3; y++) s.set(x, y, 0, BlockSpec.of("SPRUCE_FENCE"));
            for (int y = 1; y <= 4; y++) s.set(x, y, 3, States.axis("SPRUCE_LOG", 'y'));
        }
        for (int x = -1; x <= 1; x++) {
            s.set(x, 1, 3, BlockSpec.of("SPRUCE_PLANKS"));
            s.set(x, 2, 3, BlockSpec.of("SPRUCE_PLANKS"));
            s.set(x, 3, 3, x == 0 ? States.axis("STRIPPED_SPRUCE_LOG", 'x') : BlockSpec.of("SPRUCE_PLANKS"));
            s.set(x, 4, 3, BlockSpec.of("SPRUCE_PLANKS"));
        }
        // awning: low tier over the counter, high tier over the back
        for (int x = -2; x <= 2; x++) {
            String wool = cloth[Math.floorMod(x, 2)];
            for (int z = -1; z <= 1; z++) s.set(x, 4, z, BlockSpec.of(wool));
            for (int z = 2; z <= 3; z++) s.set(x, 5, z, BlockSpec.of(wool));
        }
        // The merchant stands in a gap of the counter (x = 0) with the wares on the barrel tops either side, and the
        // lantern hangs at the side post: a centre-piece on the counter (anvil, brewing stand, pot, plant) and a
        // lantern over the head hid the merchant and the hand item from the front at 3 and 8 blocks and sat on the
        // name plate (docs/modules/npc_presentation.md §9, screens/npc/skins/critic1/g4/11, g2b/29, g2b/31).
        s.set(2, 3, 1, States.hanging("LANTERN"));
        s.set(-1, 1, 0, BlockSpec.of("BARREL", "facing=up"));
        s.set(1, 1, 0, BlockSpec.of("BARREL", "facing=up"));
        switch (kind) {
            case "weapons" -> {
                s.set(1, 1, 2, BlockSpec.of("SMITHING_TABLE"));
                s.set(-1, 1, 2, BlockSpec.of("GRINDSTONE", "face=floor,facing=north"));
                s.set(1, 2, 0, BlockSpec.of("CANDLE", "candles=2,lit=true"));
            }
            case "armor" -> {
                s.set(-1, 2, 0, BlockSpec.of("ANVIL", "facing=east"));
                s.set(1, 1, 2, BlockSpec.of("CHISELED_BOOKSHELF", "facing=north"));
            }
            case "potions" -> {
                s.set(-1, 2, 0, BlockSpec.of("BREWING_STAND"));
                s.set(1, 2, 0, BlockSpec.of("POTTED_BLUE_ORCHID"));
                s.set(1, 1, 2, BlockSpec.of("WATER_CAULDRON", "level=3"));
                s.set(-1, 1, 2, BlockSpec.of("CANDLE", "candles=3,lit=true"));
            }
            case "general" -> {
                s.set(1, 2, 0, BlockSpec.of("DECORATED_POT", "facing=north"));
                s.set(-1, 1, 2, BlockSpec.of("BARREL", "facing=up"));
                s.set(-1, 2, 2, BlockSpec.of("BARREL", "facing=north"));
            }
            case "market" -> {
                s.set(1, 2, 0, BlockSpec.of("POTTED_AZALEA_BUSH"));
                s.set(-1, 2, 0, BlockSpec.of("CANDLE", "candles=1,lit=true"));
                s.set(1, 1, 2, BlockSpec.of("LECTERN", "facing=north"));
            }
            default -> {
                s.set(1, 2, 0, BlockSpec.of("PUMPKIN"));
                s.set(-1, 1, 2, BlockSpec.of("HAY_BLOCK", "axis=x"));
                s.set(1, 1, 2, BlockSpec.of("SMOKER", "facing=north"));
            }
        }
        s.anchor("vendor_" + kind, 0, 1, 1, Dir.NORTH);
        if (kind.equals("market")) s.anchor("market", 0, 1, 1, Dir.NORTH);
    }

    // ------------------------------------------------------------------ bank, smithy, guild hall

    private void bank() {
        Buildings.build(c, 40, -16, 52, -6, true, 5, 4, false, Buildings.CIVIC);
        // forecourt path from the road
        for (int x = 45; x <= 47; x++) for (int z = -5; z <= -3; z++) set(x, 0, z, "POLISHED_ANDESITE");
        // columns flanking the door
        for (int x : new int[]{44, 48}) {
            set(x, 0, -5, "POLISHED_ANDESITE");
            set(x, 1, -5, "CHISELED_STONE_BRICKS");
            for (int y = 2; y <= 4; y++) set(x, y, -5, States.axis("QUARTZ_PILLAR", 'y'));
            set(x, 5, -5, "CHISELED_QUARTZ_BLOCK");
        }
        set(46, 5, -5, States.hanging("LANTERN"));
        // interior: counter, vaults, carpets
        for (int x = 42; x <= 50; x++) {
            if (x == 46) continue;
            set(x, 1, -11, "POLISHED_ANDESITE");
            set(x, 2, -11, States.slab("SMOOTH_STONE_SLAB", "bottom"));
        }
        set(46, 1, -11, States.slab("SMOOTH_STONE_SLAB", "top"));
        set(44, 1, -15, BlockSpec.of("VAULT", "facing=south"));
        set(48, 1, -15, BlockSpec.of("VAULT", "facing=south"));
        set(46, 1, -15, "GOLD_BLOCK");
        set(46, 2, -15, "CHISELED_STONE_BRICKS");
        for (int z = -10; z <= -7; z++) set(46, 1, z, "CYAN_CARPET");
        plan.anchor(new BlockPlan.Anchor("bank", c.worldX(46, -13) + 0.5, c.worldY(1), c.worldZ(46, -13) + 0.5, Dir.SOUTH.yaw(), 0));
    }

    private void smithy() {
        Buildings.build(c, 40, 6, 50, 14, false, 5, 5, true, Buildings.FORGE);
        // forecourt
        for (int x = 40; x <= 50; x++) {
            for (int z = 3; z <= 5; z++) set(x, 0, z, hash(x, z, 5) < 30 ? "COBBLESTONE" : "STONE_BRICKS");
        }
        // hearth in the back-left corner with a brick chimney
        for (int y = 1; y <= 2; y++) {
            for (int x = 41; x <= 43; x++) {
                for (int z = 12; z <= 13; z++) set(x, y, z, "BRICKS");
            }
        }
        set(42, 1, 12, BlockSpec.AIR);
        set(42, 1, 13, BlockSpec.of("CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
        set(42, 2, 12, States.stairs("BRICK_STAIRS", Dir.SOUTH, "top"));
        int chimneyTop = 13;
        for (int y = 3; y <= chimneyTop; y++) set(42, y, 13, "BRICKS");
        set(42, chimneyTop + 1, 13, BlockSpec.of("BRICK_WALL"));
        set(44, 1, 13, BlockSpec.of("BLAST_FURNACE", "facing=north"));
        set(45, 1, 9, BlockSpec.of("ANVIL", "facing=east"));
        set(48, 1, 13, BlockSpec.of("WATER_CAULDRON", "level=3"));
        set(49, 1, 13, BlockSpec.of("GRINDSTONE", "face=floor,facing=west"));
        set(49, 1, 11, BlockSpec.of("SMITHING_TABLE"));
        set(49, 1, 10, BlockSpec.of("BARREL", "facing=up"));
        set(41, 1, 8, BlockSpec.of("STONECUTTER", "facing=east"));
        plan.anchor(new BlockPlan.Anchor("blacksmith", c.worldX(46, 10) + 0.5, c.worldY(1), c.worldZ(46, 10) + 0.5,
                Dir.NORTH.yaw(), 0));
    }

    private void guildHall() {
        Buildings.build(c, -41, -18, -25, -6, true, 6, 5, false, Buildings.TIMBER);
        for (int x = -34; x <= -32; x++) for (int z = -5; z <= -3; z++) set(x, 0, z, "POLISHED_ANDESITE");
        // interior: runner, lectern, shelves, long tables
        for (int z = -14; z <= -7; z++) set(-33, 1, z, "BLUE_CARPET");
        set(-33, 1, -15, BlockSpec.of("LECTERN", "facing=south"));
        for (int x = -40; x <= -36; x++) for (int y = 1; y <= 2; y++) set(x, y, -17, "BOOKSHELF");
        for (int x = -30; x <= -26; x++) for (int y = 1; y <= 2; y++) set(x, y, -17, "BOOKSHELF");
        for (int s : new int[]{-1, 1}) {
            int tx = -33 + 4 * s;
            for (int z = -13; z <= -9; z++) {
                set(tx, 1, z, States.slab("SPRUCE_SLAB", "top"));
                set(tx - 1, 1, z, States.stairs("SPRUCE_STAIRS", Dir.WEST));
                set(tx + 1, 1, z, States.stairs("SPRUCE_STAIRS", Dir.EAST));
            }
            set(tx, 2, -11, BlockSpec.of("CANDLE", "candles=3,lit=true"));
        }
        // banner-like cloth over the door
        set(-33, 4, -5, BlockSpec.of("BLUE_WALL_BANNER", "facing=south"));
        plan.anchor(new BlockPlan.Anchor("guild_hall", c.worldX(-33, -16) + 0.5, c.worldY(1), c.worldZ(-33, -16) + 0.5,
                Dir.SOUTH.yaw(), 0));
        plan.anchor(new BlockPlan.Anchor("guild_hall_door", c.worldX(-33, -4) + 0.5, c.worldY(1), c.worldZ(-33, -4) + 0.5,
                Dir.NORTH.yaw(), 0));
    }

    private void questBoard(int x, int z) {
        Canvas q = c.facing(x, 0, z, Dir.SOUTH);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -1; dz <= 2; dz++) q.set(dx, 0, dz, BlockSpec.of("POLISHED_ANDESITE"));
        }
        for (int s : new int[]{-2, 2}) for (int y = 1; y <= 3; y++) q.set(s, y, 1, States.axis("DARK_OAK_LOG", 'y'));
        for (int dx = -1; dx <= 1; dx++) {
            q.set(dx, 1, 1, BlockSpec.of("SPRUCE_PLANKS"));
            q.set(dx, 2, 1, BlockSpec.of("SPRUCE_PLANKS"));
            q.set(dx, 3, 1, BlockSpec.of("SPRUCE_PLANKS"));
        }
        q.set(-1, 3, 0, BlockSpec.of("WHITE_WALL_BANNER", "facing=north"));
        q.set(0, 3, 0, BlockSpec.of("LIGHT_GRAY_WALL_BANNER", "facing=north"));
        q.set(1, 3, 0, BlockSpec.of("WHITE_WALL_BANNER", "facing=north"));
        for (int dx = -3; dx <= 3; dx++) {
            q.set(dx, 4, 0, States.stairs("DARK_OAK_STAIRS", Dir.SOUTH));
            q.set(dx, 4, 1, BlockSpec.of("DARK_OAK_PLANKS"));
            q.set(dx, 4, 2, States.stairs("DARK_OAK_STAIRS", Dir.NORTH));
            q.set(dx, 5, 1, States.slab("DARK_OAK_SLAB", "bottom"));
        }
        q.set(-3, 3, 0, States.hanging("LANTERN"));
        q.set(3, 3, 0, States.hanging("LANTERN"));
        q.set(3, 1, 1, BlockSpec.of("BARREL", "facing=up"));
        q.set(3, 1, 2, BlockSpec.of("BARREL", "facing=north"));
        q.set(-3, 1, 1, BlockSpec.of("SPRUCE_PLANKS"));
        q.set(-3, 2, 1, BlockSpec.of("FLOWER_POT"));
        q.anchor("quest_board", 0, 1, -1, Dir.NORTH);
    }

    // ------------------------------------------------------------------ training yard

    private void trainingYard() {
        int x0 = -46, x1 = -24, z0 = 8, z1 = 24;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                int h = hash(x, z, 6);
                set(x, 0, z, h < 62 ? "COARSE_DIRT" : h < 82 ? "PACKED_MUD" : h < 94 ? "GRAVEL" : "ROOTED_DIRT");
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                boolean entrance = z == z0 && x >= -36 && x <= -34;
                if (edge && !entrance) set(x, 1, z, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        // entrance path and corner/entrance lamps
        for (int x = -36; x <= -34; x++) for (int z = 3; z <= 8; z++) set(x, 0, z, PATH);
        for (int x : new int[]{-37, -33}) {
            set(x, 1, z0, States.axis("SPRUCE_LOG", 'y'));
            set(x, 2, z0, States.axis("SPRUCE_LOG", 'y'));
            set(x, 3, z0, States.upright("LANTERN"));
        }
        for (int[] p : new int[][]{{x0, z0}, {x1, z0}, {x0, z1}, {x1, z1}}) {
            set(p[0], 2, p[1], BlockSpec.of("SPRUCE_FENCE"));
            set(p[0], 3, p[1], States.upright("LANTERN"));
        }
        // dummy pads in the north row, archery targets along the south fence
        int k = 1;
        for (int x = -42; x <= -30; x += 4) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) set(x + dx, 0, 14 + dz, dx == 0 && dz == 0 ? "CHISELED_STONE_BRICKS" : "POLISHED_ANDESITE");
            }
            plan.anchor(new BlockPlan.Anchor("training_dummy_" + k++, c.worldX(x, 14) + 0.5, c.worldY(1), c.worldZ(x, 14) + 0.5,
                    Dir.NORTH.yaw(), 0));
        }
        for (int x = -43; x <= -29; x += 4) {
            set(x, 1, 23, States.axis("HAY_BLOCK", 'y'));
            set(x, 2, 23, "TARGET");
        }
        // racks and crates along the east fence
        set(-25, 1, 10, BlockSpec.of("BARREL", "facing=up"));
        set(-25, 2, 10, BlockSpec.of("BARREL", "facing=west"));
        set(-25, 1, 11, BlockSpec.of("BARREL", "facing=up"));
        set(-25, 1, 13, BlockSpec.of("GRINDSTONE", "face=floor,facing=north"));
        for (int z = 16; z <= 20; z++) set(-25, 1, z, States.stairs("SPRUCE_STAIRS", Dir.EAST));
        set(-45, 1, 10, States.axis("HAY_BLOCK", 'x'));
        set(-45, 1, 11, States.axis("HAY_BLOCK", 'z'));
        set(-44, 1, 10, States.axis("HAY_BLOCK", 'y'));
        set(-45, 2, 10, States.axis("HAY_BLOCK", 'y'));
        plan.anchor(new BlockPlan.Anchor("trainer", c.worldX(-35, 10) + 0.5, c.worldY(1), c.worldZ(-35, 10) + 0.5,
                Dir.SOUTH.yaw(), 0));
    }

    // ------------------------------------------------------------------ rift court

    private void riftCourt(int ox, int oz) {
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                double d = dist(x, z);
                if (d >= 7.5) continue;
                String m;
                if (d < 1.5) m = "CHISELED_POLISHED_BLACKSTONE";
                else if (d < 2.5) m = "POLISHED_BLACKSTONE";
                else if (d < 5.5) m = hash(ox + x, oz + z, 7) < 12 ? "CRACKED_POLISHED_BLACKSTONE_BRICKS" : "POLISHED_BLACKSTONE_BRICKS";
                else if (d < 6.5) m = "POLISHED_BLACKSTONE";
                else m = "POLISHED_BLACKSTONE_BRICKS";
                set(ox + x, 0, oz + z, m);
            }
        }
        // path to the east road
        for (int z = oz + 8; z <= -3; z++) {
            for (int x = ox - 1; x <= ox + 1; x++) {
                if (!empty(x, 0, z) && dist(x - ox, z - oz) < 7.5) continue;
                set(x, 0, z, x == ox ? "POLISHED_BLACKSTONE_BRICKS" : "POLISHED_BLACKSTONE");
            }
        }
        // soul braziers on the diagonals
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int x = ox + 4 * sx, z = oz + 4 * sz;
                set(x, 1, z, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
                set(x, 2, z, BlockSpec.of("SOUL_CAMPFIRE", "lit=true,signal_fire=false,facing=north"));
            }
        }
        // the gate: two layers of frame, crying obsidian lining, a violet veil, an amethyst keystone
        int gz = oz - 7;
        int[] open = {2, 2, 2, 2, 2, 2, 1, 0, -1, -2};
        for (int y = 1; y <= 10; y++) {
            int o = open[y - 1];
            for (int dx = -5; dx <= 5; dx++) {
                int a = Math.abs(dx);
                for (int layer = 0; layer <= 1; layer++) {
                    int z = gz - layer;
                    if (a <= o) {
                        if (layer == 1) set(ox + dx, y, z, BlockSpec.of("PURPLE_STAINED_GLASS_PANE"));
                        else set(ox + dx, y, z, BlockSpec.AIR);
                    } else if (a == o + 1) {
                        set(ox + dx, y, z, o >= 0 ? "CRYING_OBSIDIAN" : "AMETHYST_BLOCK");
                    } else if (a <= o + 2 + (y <= 6 ? 1 : 0)) {
                        set(ox + dx, y, z, y == 1 || y == 6 ? "CHISELED_POLISHED_BLACKSTONE" : "POLISHED_BLACKSTONE_BRICKS");
                    }
                }
            }
        }
        set(ox, 10, gz, "AMETHYST_BLOCK");
        set(ox, 10, gz - 1, "AMETHYST_BLOCK");
        set(ox, 11, gz, States.upright("AMETHYST_CLUSTER"));
        for (int dx = -5; dx <= 5; dx++) {
            set(ox + dx, 0, gz, "POLISHED_BLACKSTONE");
            set(ox + dx, 0, gz - 1, "POLISHED_BLACKSTONE");
        }
        for (int s : new int[]{-1, 1}) {
            set(ox + 6 * s, 1, gz, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
            set(ox + 6 * s, 2, gz, BlockSpec.of("POLISHED_BLACKSTONE_WALL"));
            set(ox + 6 * s, 3, gz, States.upright("SOUL_LANTERN"));
            set(ox + 2 * s, 1, gz + 1, States.upright("AMETHYST_CLUSTER"));
            set(ox + 2 * s, 0, gz + 1, "AMETHYST_BLOCK");
        }
        plan.anchor(new BlockPlan.Anchor("rift_gate", c.worldX(ox, gz + 3) + 0.5, c.worldY(1), c.worldZ(ox, gz + 3) + 0.5,
                Dir.NORTH.yaw(), 0));
    }

    // ------------------------------------------------------------------ harbor

    private void harbor() {
        int floor = low(-3);
        // quay
        for (int x = -24; x <= 24; x++) {
            for (int z = 26; z <= 29; z++) {
                String m = z == 29 ? "POLISHED_ANDESITE" : hash(x, z, 8) < 10 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS";
                set(x, 0, z, m);
                if (z == 29) for (int y = floor; y < 0; y++) set(x, y, z, "STONE_BRICKS");
            }
        }
        // Basin: water two blocks deep over a sandy bed, walled by a stone quay with a polished edge.
        for (int x = -24; x <= 24; x++) {
            for (int z = 30; z <= 59; z++) {
                if (basin(x, z)) {
                    int h = hash(x, z, 9);
                    set(x, floor, z, h < 18 ? "GRAVEL" : h < 24 ? "CLAY" : "SAND");
                    for (int y = floor + 1; y < 0; y++) set(x, y, z, "WATER");
                    if (h > 93 && floor + 1 < -1) set(x, floor + 1, z, "SEAGRASS");
                    set(x, 0, z, BlockSpec.AIR);
                    continue;
                }
                if (!sideQuay(x, z) || dist(x, z) > RADIUS - 1.5) continue;
                boolean edge = basin(x + 1, z) || basin(x - 1, z) || basin(x, z + 1) || basin(x, z - 1);
                int h = hash(x, z, 8);
                if (edge) {
                    for (int y = floor; y < 0; y++) set(x, y, z, y == -1 && h < 55 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS");
                    set(x, 0, z, "POLISHED_ANDESITE");
                } else {
                    set(x, 0, z, h < 10 ? "CRACKED_STONE_BRICKS" : h < 16 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS");
                }
            }
        }
        seaGate(floor);
        // side quays: bollards on the edge, lamps, cargo
        for (int s : new int[]{-1, 1}) {
            for (int z : new int[]{36, 48}) set(22 * s, 1, z, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
            postLamp(23 * s, 42, 3);
            postLamp(12 * s, 58, 3);
        }
        set(-23, 1, 52, BlockSpec.of("BARREL", "facing=up"));
        set(-23, 1, 53, BlockSpec.of("BARREL", "facing=up"));
        set(-23, 2, 52, BlockSpec.of("BARREL", "facing=east"));
        set(-23, 1, 30, "SPRUCE_PLANKS");
        set(-23, 1, 31, States.slab("SPRUCE_SLAB", "bottom"));
        set(23, 1, 33, States.axis("STRIPPED_SPRUCE_WOOD", 'y'));
        set(23, 1, 34, BlockSpec.of("BARREL", "facing=up"));
        // east jetty with a rowboat tied alongside, and a second boat by the fishing jetty
        for (int x = 15; x <= 21; x++) {
            for (int z = 40; z <= 42; z++) set(x, 0, z, BlockSpec.of("SPRUCE_PLANKS"));
        }
        for (int z : new int[]{40, 42}) {
            for (int y = floor; y < 0; y++) set(15, y, z, States.axis("SPRUCE_LOG", 'y'));
            set(15, 1, z, BlockSpec.of("SPRUCE_FENCE"));
        }
        set(15, 2, 42, States.upright("LANTERN"));
        rowboat(17, 44);
        rowboat(-14, 35);
        // lighthouse island
        int ix = 0, iz = 45;
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                double d = dist(x, z);
                if (d >= 7.2) continue;
                for (int y = floor; y < 0; y++) set(ix + x, y, iz + z, "STONE");
                int h = hash(ix + x, iz + z, 10);
                if (d >= 5.6) set(ix + x, 0, iz + z, h < 35 ? "MOSSY_COBBLESTONE" : h < 60 ? "COBBLESTONE" : h < 80 ? "STONE" : "GRAVEL");
                else set(ix + x, 0, iz + z, "GRASS_BLOCK");
            }
        }
        // pier from the quay to the island
        for (int z = 30; z <= 38; z++) {
            for (int x = -2; x <= 2; x++) {
                set(x, 0, z, Math.abs(x) == 2 ? States.axis("STRIPPED_SPRUCE_LOG", 'z') : BlockSpec.of("SPRUCE_PLANKS"));
            }
            for (int s : new int[]{-2, 2}) {
                if (z == 30 || z == 34 || z == 38) {
                    for (int y = floor; y < 0; y++) set(s, y, z, States.axis("SPRUCE_LOG", 'y'));
                }
                set(s, 1, z, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        for (int s : new int[]{-2, 2}) {
            set(s, 2, 34, BlockSpec.of("SPRUCE_FENCE"));
            set(s, 3, 34, States.upright("LANTERN"));
        }
        for (int z = 39; z <= 41; z++) for (int x = -1; x <= 1; x++) set(x, 0, z, PATH);
        // fishing jetty
        for (int x = -16; x <= -12; x++) {
            for (int z = 30; z <= 33; z++) set(x, 0, z, BlockSpec.of("SPRUCE_PLANKS"));
        }
        for (int[] p : new int[][]{{-16, 33}, {-12, 33}}) {
            for (int y = floor; y < 0; y++) set(p[0], y, p[1], States.axis("SPRUCE_LOG", 'y'));
            set(p[0], 1, p[1], BlockSpec.of("SPRUCE_FENCE"));
        }
        set(-16, 2, 33, States.upright("LANTERN"));
        set(-12, 2, 33, States.upright("LANTERN"));
        set(-12, 1, 32, BlockSpec.of("BARREL", "facing=up"));
        plan.anchor(new BlockPlan.Anchor("fishing", c.worldX(-14, 33) + 0.5, c.worldY(1), c.worldZ(-14, 33) + 0.5,
                Dir.SOUTH.yaw(), 0));
        // quay furniture: benches facing the water, bollards, crates, lamps
        for (int x : new int[]{-10, -9, 9, 10}) set(x, 1, 27, States.stairs("SPRUCE_STAIRS", Dir.NORTH));
        // armrests: an open trapdoor's panel sits on the side opposite its facing
        for (int x : new int[]{-11, -8, 8, 11}) {
            String f = x == -11 || x == 8 ? "west" : "east";
            set(x, 1, 27, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + f + ",half=bottom,open=true"));
        }
        for (int x : new int[]{-19, -6, 6, 19}) set(x, 1, 29, BlockSpec.of("POLISHED_DEEPSLATE_WALL"));
        set(15, 1, 27, BlockSpec.of("BARREL", "facing=up"));
        set(16, 1, 27, BlockSpec.of("BARREL", "facing=up"));
        set(16, 2, 27, BlockSpec.of("BARREL", "facing=north"));
        set(16, 1, 26, "SPRUCE_PLANKS");
        set(17, 1, 27, States.axis("STRIPPED_SPRUCE_WOOD", 'y'));
        set(-17, 1, 26, BlockSpec.of("BARREL", "facing=up"));
        for (int x : new int[]{-14, 14}) postLamp(x, 28, 3);
        for (int x : new int[]{-4, 4}) postLamp(x, 28, 3);
        plan.anchor(new BlockPlan.Anchor("harbor", c.worldX(0, 28) + 0.5, c.worldY(1), c.worldZ(0, 28) + 0.5,
                Dir.SOUTH.yaw(), 0));
    }

    /** Fortified sea gate at the canal mouth: two towers, an arch, a raised portcullis and shut timber doors. */
    private void seaGate(int floor) {
        int gz = 60;
        for (int s : new int[]{-1, 1}) {
            for (int ax = 4; ax <= 6; ax++) {
                int x = ax * s;
                for (int z = 57; z <= 61; z++) {
                    for (int y = floor; y <= 7; y++) {
                        int h = hash(x * 3 + y, z, 21);
                        String m = y == 4 ? "POLISHED_ANDESITE"
                                : y <= 1 && h < 30 ? "MOSSY_STONE_BRICKS" : h < 8 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS";
                        set(x, y, z, m);
                    }
                }
            }
            // corbelled parapet: an overhanging ring of upturned stairs with merlons on top
            for (int ax = 3; ax <= 7; ax++) {
                for (int z = 56; z <= 62; z++) {
                    boolean ring = ax == 7 || z == 56 || z == 62 || (ax == 3 && (z == 56 || z == 62));
                    if (ax == 3 && !ring) continue;
                    int x = ax * s;
                    if (ring) {
                        Dir out = z == 56 ? Dir.NORTH : z == 62 ? Dir.SOUTH : s < 0 ? Dir.WEST : Dir.EAST;
                        if (ax == 7 && (z == 56 || z == 62)) set(x, 7, z, "STONE_BRICKS");
                        else set(x, 7, z, States.stairs("STONE_BRICK_STAIRS", out.opposite(), "top"));
                        boolean merlon = (ax == 7 && (z == 56 || z == 62)) || (ax + z) % 2 == 0;
                        set(x, 8, z, merlon ? BlockSpec.of("STONE_BRICKS") : States.slab("STONE_BRICK_SLAB", "bottom"));
                    } else {
                        set(x, 8, z, "POLISHED_ANDESITE");
                    }
                }
            }
            // arrow slits on the outer faces
            for (int y : new int[]{2, 3, 5, 6}) {
                set(6 * s, y, 59, "POLISHED_BLACKSTONE");
                set(5 * s, y, 61, "POLISHED_BLACKSTONE");
            }
            set(5 * s, 9, 59, States.upright("LANTERN"));
            set(5 * s, 5, 57, "CHISELED_STONE_BRICKS");
            set(5 * s, 4, 56, BlockSpec.of("STONE_BRICK_WALL"));
            set(5 * s, 3, 56, States.hanging("LANTERN"));
        }
        // arch over the canal
        for (int z = gz - 1; z <= gz + 1; z++) {
            for (int x = -3; x <= 3; x++) {
                for (int y = 5; y <= 7; y++) set(x, y, z, y == 7 && z == gz - 1 ? "POLISHED_ANDESITE" : "STONE_BRICKS");
            }
            set(-3, 4, z, States.stairs("STONE_BRICK_STAIRS", Dir.WEST, "top"));
            set(3, 4, z, States.stairs("STONE_BRICK_STAIRS", Dir.EAST, "top"));
            if ((z & 1) == 0) for (int x = -3; x <= 3; x += 2) set(x, 8, z, BlockSpec.of("STONE_BRICK_WALL"));
        }
        set(0, 6, gz - 2, "CHISELED_STONE_BRICKS");
        // shut doors: planks with two iron-dark beams and a centre seam; back wall behind them
        for (int x = -3; x <= 3; x++) {
            int topY = Math.abs(x) == 3 ? 3 : 4;
            for (int y = floor; y <= topY; y++) {
                BlockSpec m;
                if (x == 0) m = States.axis("STRIPPED_DARK_OAK_LOG", 'y');
                else if (y == 0 || y == 3) m = States.axis("DARK_OAK_LOG", 'x');
                else m = BlockSpec.of("DARK_OAK_PLANKS");
                set(x, y, gz, m);
            }
            for (int y = floor; y <= 4; y++) set(x, y, gz + 1, "STONE_BRICKS");
        }
        // raised portcullis showing its spikes under the arch
        for (int x = -3; x <= 3; x++) {
            int topY = Math.abs(x) == 3 ? 3 : 4;
            for (int y = 2; y <= topY; y++) set(x, y, gz - 1, BlockSpec.of("IRON_BARS"));
        }
    }

    /** Small rowboat sitting in the water, bow to the north, at {@code (x..x+1, z..z+4)}. */
    private void rowboat(int x, int z) {
        for (int dx = 0; dx <= 1; dx++) {
            set(x + dx, -1, z, BlockSpec.of("SPRUCE_STAIRS", "facing=north,half=bottom,shape=straight,waterlogged=true"));
            set(x + dx, -1, z + 4, BlockSpec.of("SPRUCE_STAIRS", "facing=south,half=bottom,shape=straight,waterlogged=true"));
            for (int dz = 1; dz <= 3; dz++) {
                String type = dz == 2 ? "top" : "bottom";
                set(x + dx, -1, z + dz, BlockSpec.of("SPRUCE_SLAB", "type=" + type + ",waterlogged=true"));
            }
        }
    }

    private void lighthouse(int lx, int lz) {
        String white = "CALCITE", dark = "DARK_PRISMARINE";
        for (int y = 1; y <= 19; y++) {
            boolean lower = y <= 9;
            double out = lower ? 3.6 : 2.8, in = lower ? 2.5 : 1.5;
            String band = y <= 2 ? "STONE_BRICKS" : ((y - 3) / 3) % 2 == 0 ? white : dark;
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    double d = dist(x, z);
                    if (d < in) {
                        set(lx + x, y, lz + z, BlockSpec.AIR);
                        if (y == 1) set(lx + x, 0, lz + z, "POLISHED_ANDESITE");
                    } else if (d < out) {
                        set(lx + x, y, lz + z, band);
                    } else if (y == 10 && d < 3.6) {
                        set(lx + x, y, lz + z, States.slab("POLISHED_ANDESITE_SLAB", "bottom"));
                    } else if (y == 19 && d < 3.5) {
                        set(lx + x, y, lz + z, States.stairs("STONE_BRICK_STAIRS", Dir.of(-x, -z), "top"));
                    }
                }
            }
        }
        // door facing the pier, windows on the other sides
        set(lx, 1, lz - 3, BlockSpec.of("SPRUCE_DOOR", "facing=south,half=lower,hinge=left,open=false"));
        set(lx, 2, lz - 3, BlockSpec.of("SPRUCE_DOOR", "facing=south,half=upper,hinge=left,open=false"));
        set(lx, 3, lz - 3, "CHISELED_STONE_BRICKS");
        set(lx, 4, lz - 4, States.hanging("LANTERN"));
        set(lx, 5, lz - 4, States.slab("POLISHED_ANDESITE_SLAB", "top"));
        for (int[] w : new int[][]{{3, 0}, {-3, 0}, {0, 3}}) {
            set(lx + w[0], 5, lz + w[1], BlockSpec.of("GLASS_PANE"));
            set(lx + w[0], 6, lz + w[1], BlockSpec.of("GLASS_PANE"));
        }
        for (int[] w : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            set(lx + w[0], 14, lz + w[1], BlockSpec.of("GLASS_PANE"));
            set(lx + w[0], 15, lz + w[1], BlockSpec.of("GLASS_PANE"));
        }
        // gallery, railing, lantern room, copper cap
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                double d = dist(x, z);
                if (d < 3.5) set(lx + x, 20, lz + z, "POLISHED_ANDESITE");
                if (d >= 2.4 && d < 3.5) set(lx + x, 21, lz + z, BlockSpec.of("WAXED_OXIDIZED_COPPER_BARS"));
            }
        }
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean corner = x != 0 && z != 0;
                for (int y = 21; y <= 23; y++) {
                    if (x == 0 && z == 0) set(lx, y, lz, "SEA_LANTERN");
                    else set(lx + x, y, lz + z, corner ? "WAXED_OXIDIZED_CUT_COPPER" : "GLASS");
                }
                if (x == 0 && z == 0) set(lx, 24, lz, "WAXED_OXIDIZED_CUT_COPPER");
                else if (corner) set(lx + x, 24, lz + z, States.slab("WAXED_OXIDIZED_CUT_COPPER_SLAB", "bottom"));
                else set(lx + x, 24, lz + z, States.stairs("WAXED_OXIDIZED_CUT_COPPER_STAIRS", Dir.of(-x, -z)));
            }
        }
        set(lx, 25, lz, "WAXED_OXIDIZED_CHISELED_COPPER");
        set(lx, 26, lz, States.upright("WAXED_OXIDIZED_LIGHTNING_ROD"));
        plan.anchor(new BlockPlan.Anchor("lighthouse", c.worldX(lx, lz - 5) + 0.5, c.worldY(1), c.worldZ(lx, lz - 5) + 0.5,
                Dir.SOUTH.yaw(), 0));
    }

    // ------------------------------------------------------------------ greenery

    private static final String[] FLOWERS = {"CORNFLOWER", "AZURE_BLUET", "OXEYE_DAISY", "LILY_OF_THE_VALLEY", "ALLIUM",
            "CORNFLOWER", "AZURE_BLUET", "SHORT_GRASS"};

    private void garden() {
        for (int x = -17; x <= 17; x++) {
            for (int z = -17; z <= 17; z++) {
                double d = dist(x, z);
                if (d < 13.5 || d >= 16.5) continue;
                if (Math.abs(x) <= 3 || Math.abs(z) <= 3) continue;
                if (x > 0 && z > 0 && Math.abs(x - z) <= 2) continue;
                if (!empty(x, 1, z)) continue;
                if (d >= 15.5) {
                    set(x, 1, z, BlockSpec.of(hash(x, z, 11) < 30 ? "FLOWERING_AZALEA_LEAVES" : "AZALEA_LEAVES", "persistent=true"));
                } else {
                    set(x, 0, z, "GRASS_BLOCK");
                    int h = hash(x, z, 12);
                    if (h < 70) set(x, 1, z, FLOWERS[h % FLOWERS.length]);
                }
            }
        }
    }

    private void waystoneApproach() {
        for (int x = 8; x <= 14; x++) {
            for (int z = 8; z <= 14; z++) {
                if (Math.abs(x - z) > 1 || x + z < 18 || x + z > 26) continue;
                if (dist(x, z) < 13.5) continue;
                set(x, 0, z, "POLISHED_ANDESITE");
            }
        }
        // keep the shrine site free of plan cells: the waystone builder owns it
        for (int x = WAYSTONE_X - 3; x <= WAYSTONE_X + 3; x++) {
            for (int z = WAYSTONE_Z - 3; z <= WAYSTONE_Z + 3; z++) {
                for (int y = 0; y <= 8; y++) c.clear(x, y, z);
            }
        }
    }

    /** Footprints of the townhouses; trees and lawn tufts keep off them. */
    private final HubHouses.Lots lots = new HubHouses.Lots();

    /**
     * Townhouse rows (HubHouses): both sides of the north street from the gate to the guild-hall corner, the two
     * harbour fronts facing the basin quays, and three houses by the west gate. Kept clear of every anchor and NPC
     * offset (gate_north +4,+3 and gate_west +5,+4 stand in the open), the quest-board pad and the rift court.
     */
    private void houses() {
        HubHouses.Roof teal = HubHouses.Roof.TEAL, slate = HubHouses.Roof.SLATE, clay = HubHouses.Roof.CLAY;
        String spruce = "STRIPPED_SPRUCE_LOG", oak = "DARK_OAK_LOG", sdo = "STRIPPED_DARK_OAK_LOG";
        // north street, west side (fronts face east onto the road), gate -> south
        HubHouses.row(c, lots, -6, -53, Dir.EAST,
                new HubHouses.House(6, 7, 2, true, 1, "CALCITE", true, spruce, teal, true, -1, true, "WARPED", 0, 2, 0),
                new HubHouses.House(7, 8, 2, false, 1, "WHITE_TERRACOTTA", false, oak, slate, false, 2, false, "DARK_OAK", 0, 3, 2),
                new HubHouses.House(5, 7, 1, false, 2, "LIGHT_BLUE_TERRACOTTA", false, spruce, clay, false, 0, false, "BIRCH", 0, 2, 4),
                new HubHouses.House(8, 7, 2, true, 1, "CALCITE", true, oak, clay, true, 0, false, "MANGROVE", 0, 5, 1),
                new HubHouses.House(6, 8, 2, false, 2, "PINK_TERRACOTTA", false, sdo, teal, false, 1, true, "SPRUCE", 0, 2, 3));
        // north street, east side (fronts face west), south -> gate
        HubHouses.row(c, lots, 6, -26, Dir.WEST,
                new HubHouses.House(8, 8, 2, true, 1, "CALCITE", true, spruce, slate, true, -1, false, "DARK_OAK", 0, 2, 5),
                new HubHouses.House(6, 7, 2, false, 2, "YELLOW_TERRACOTTA", false, oak, teal, false, 0, false, "BIRCH", 0, 2, 6),
                new HubHouses.House(7, 9, 2, true, 1, "WHITE_TERRACOTTA", false, spruce, clay, false, 0, false, "WARPED", 0, 3, 7),
                new HubHouses.House(7, 7, 2, false, 1, "CALCITE", true, oak, teal, false, 2, true, "MANGROVE", 0, 3, 0));
        // west harbour front (faces east onto the side quay), north -> south
        HubHouses.row(c, lots, -27, 30, Dir.EAST,
                new HubHouses.House(7, 7, 2, true, 1, "CALCITE", true, spruce, teal, true, 0, false, "WARPED", -1, 3, 2),
                new HubHouses.House(6, 8, 2, false, 2, "LIGHT_BLUE_TERRACOTTA", false, oak, slate, false, 0, false, "SPRUCE", 0, 2, 5),
                new HubHouses.House(7, 6, 1, true, 1, "SPRUCE_PLANKS", false, spruce, clay, false, 1, true, "DARK_OAK", 0, 3, 1));
        // east harbour front (faces west onto the side quay), south -> north
        HubHouses.row(c, lots, 27, 49, Dir.WEST,
                new HubHouses.House(7, 7, 2, false, 1, "PINK_TERRACOTTA", false, sdo, teal, false, 2, false, "SPRUCE", 0, 3, 4),
                new HubHouses.House(6, 7, 2, true, 1, "CALCITE", true, oak, clay, true, 0, false, "WARPED", 0, 2, 6),
                new HubHouses.House(7, 7, 2, true, 2, "WHITE_TERRACOTTA", false, spruce, slate, false, 1, true, "DARK_OAK", 0, 3, 3));
        // west gate: two houses north of the road (fronts face south), one south of it (faces north)
        HubHouses.row(c, lots, -45, -6, Dir.SOUTH,
                new HubHouses.House(5, 6, 1, false, 2, "CALCITE", false, oak, slate, false, 0, false, "WARPED", 0, 2, 7),
                new HubHouses.House(5, 5, 2, false, 1, "WHITE_TERRACOTTA", true, spruce, teal, false, 0, false, "BIRCH", 0, 2, 2));
        // the windmill on the green behind the west row of the north street
        HubHouses.windmill(c, lots, -30, -40);
        HubHouses.row(c, lots, -53, 7, Dir.NORTH,
                new HubHouses.House(6, 6, 2, true, 1, "CALCITE", true, spruce, clay, true, -1, false, "MANGROVE", 0, 3, 5));
        orchard();
    }

    /**
     * Blossoming orchard on the north-east green, between the north street's east yards and the rift court: a rough
     * fence that follows the hub rim, small fruit trees in staggered, jittered rows (oak leaves with azalea blossom),
     * beehives, a picking ladder, apple barrels and a hay cart by the gate in the south, which opens toward the
     * rift court lane. Keeps every block inside the rim (dist ≤ RADIUS − 4).
     */
    private void orchard() {
        int x0 = 21, x1 = 43, z0 = -56, z1 = -38;
        java.util.function.BiPredicate<Integer, Integer> inside = (x, z) ->
                x >= x0 && x <= x1 && z >= z0 && z <= z1 && dist(x, z) <= RADIUS - 4.5;
        // fence on the edge cells of the inside region; gate in the south side
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!inside.test(x, z)) continue;
                boolean edge = !inside.test(x + 1, z) || !inside.test(x - 1, z) || !inside.test(x, z + 1) || !inside.test(x, z - 1);
                if (edge) {
                    if (z == z1 && (x == 31 || x == 32)) {
                        set(x, 1, z, BlockSpec.of("SPRUCE_FENCE_GATE", "facing=south,open=false,in_wall=false"));
                        set(x, 0, z, "DIRT_PATH");
                        set(x, 0, z + 1, "DIRT_PATH");
                    } else if (hash(x, z, 91) < 90) {
                        set(x, 1, z, BlockSpec.of("OAK_FENCE")); // a few gaps: an old fence, not a wall
                    }
                } else {
                    int h = hash(x, z, 92);
                    if (h < 10) set(x, 1, z, BlockSpec.of(h < 4 ? "LILY_OF_THE_VALLEY" : h < 7 ? "DANDELION" : "OXEYE_DAISY"));
                    else if (h < 16) set(x, 1, z, BlockSpec.of("MOSS_CARPET"));
                    else if (h < 30) set(x, 1, z, BlockSpec.of("SHORT_GRASS"));
                }
            }
        }
        // worn path from the gate north through the middle
        for (int z = z1 - 1; z >= z0 + 3; z--) {
            int x = 31 + (hash(0, z, 93) < 35 ? 1 : 0);
            if (!inside.test(x, z)) break;
            set(x, 0, z, hash(x, z, 94) < 60 ? "DIRT_PATH" : "COARSE_DIRT");
            if (c.get(x, 1, z) != null && !c.get(x, 1, z).material().contains("FENCE")) c.set(x, 1, z, BlockSpec.AIR);
        }
        // staggered rows of small fruit trees, every position jittered
        int n = 0;
        for (int row = 0; row < 5; row++) {
            int z = z1 - 4 - row * 4;
            for (int col = 0; col < 5; col++) {
                int x = x0 + 2 + col * 4 + (row % 2 == 0 ? 0 : 2) + (hash(row, col, 95) % 3) - 1;
                int tz = z + (hash(col, row, 96) % 3) - 1;
                if (Math.abs(x - 31) <= 1 || !inside.test(x - 2, tz) || !inside.test(x + 2, tz)
                        || !inside.test(x, tz - 2) || !inside.test(x, tz + 2)) continue;
                fruitTree(x, tz, n++);
            }
        }
        // by the gate: apple barrels, a hay cart, a ladder against the first tree
        set(29, 1, z1 - 1, BlockSpec.of("BARREL", "facing=up"));
        set(28, 1, z1 - 1, BlockSpec.of("BARREL", "facing=up"));
        set(28, 2, z1 - 1, BlockSpec.of("RED_CARPET"));
        set(34, 1, z1 - 1, States.upright("HAY_BLOCK"));
        set(35, 1, z1 - 1, States.upright("HAY_BLOCK"));
        set(34, 2, z1 - 1, States.upright("HAY_BLOCK"));
        set(36, 1, z1 - 1, BlockSpec.of("COMPOSTER"));
        set(33, 1, z1 - 2, BlockSpec.of("SPRUCE_FENCE"));
        set(33, 2, z1 - 2, BlockSpec.of("LANTERN", "hanging=false"));
        lots.boxes.add(new int[]{x0, z0, x1, z1});
    }

    /** Small fruit tree: 2–3 log trunk, a squat leaf crown of oak leaves with azalea blossom, sometimes a beehive. */
    private void fruitTree(int x, int z, int n) {
        int h = 2 + hash(x, z, 97) % 2;
        for (int y = 1; y <= h; y++) set(x, y, z, States.axis("OAK_LOG", 'y'));
        double r = 2.0 + (hash(z, x, 98) % 3) * 0.2;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 0; dy <= 3; dy++) {
                    double dd = Math.sqrt(dx * dx + dz * dz + (dy - 1.2) * (dy - 1.2) * 2.2);
                    if (dd > r) continue;
                    if (dd > r - 0.7 && hash(x + dx * 5 + dy, z + dz * 3, 99) < 40) continue;
                    if (dx == 0 && dz == 0 && dy == 0) continue;
                    int y = h + dy;
                    if (!empty(x + dx, y, z + dz) && !c.get(x + dx, y, z + dz).material().equals("SHORT_GRASS")) continue;
                    int k = hash(x + dx, z + dz + y * 7, 100);
                    set(x + dx, y, z + dz, BlockSpec.of(k < 30 ? "FLOWERING_AZALEA_LEAVES" : k < 42 ? "AZALEA_LEAVES" : "OAK_LEAVES",
                            "persistent=true"));
                }
            }
        }
        // fallen blossom under the crown
        for (int[] d : new int[][]{{1, 1}, {-1, 2}, {2, -1}, {-2, -1}}) {
            int px = x + d[0], pz = z + d[1];
            if (empty(px, 1, pz) || "SHORT_GRASS".equals(c.get(px, 1, pz).material())) {
                if (hash(px, pz, 101) < 55) set(px, 1, pz, BlockSpec.of("PINK_PETALS", "facing=" + Dir.values()[hash(px, pz, 102) % 4].name().toLowerCase()
                        + ",flower_amount=" + (1 + hash(pz, px, 103) % 4)));
            }
        }
        if (n % 3 == 1) set(x, h, z + 1, BlockSpec.of("BEEHIVE", "facing=south,honey_level=0"));
        if (n == 0) {
            set(x, 1, z + 1, BlockSpec.of("LADDER", "facing=south"));
            set(x, 2, z + 1, BlockSpec.of("LADDER", "facing=south"));
        }
    }

    /**
     * The rest of the disc: lanes out to the ring street, the chapel, and houses and gardens on what was lawn
     * ({@link CityFill}). Runs after everything with a fixed place, so it only ever takes free ground.
     */
    private void town() {
        CityFill f = new CityFill(c, lots, 1);
        f.rim(RADIUS);
        f.chapel(45, -22);
        for (int x = -RADIUS - 5; x <= RADIUS + 5; x++) {
            for (int z = -RADIUS - 5; z <= RADIUS + 5; z++) {
                double d = dist(x, z);
                if (CityFill.ring(x, z)) f.street(x, z);       // paved by the outskirts, houses here front onto it
                if (d > RADIUS - 0.5) continue;
                boolean taken = lots.hits(x, z, 0);
                for (int y = 0; y <= 6 && !taken; y++) {
                    BlockSpec b = c.get(x, y, z);
                    taken = b != null && !(y == 0 && b.material().equals("GRASS_BLOCK"));
                }
                boolean main = z <= 0 && Math.abs(x) <= 2 && d > 13.5 || Math.abs(z) <= 2 && d > 13.5;
                if (main) f.street(x, z);
                else if (CityFill.lane(x, z) && !lots.hits(x, z, 0) && (!taken || c.get(x, 1, z) == null)) {
                    f.street(x, z);
                    if (c.get(x, 0, z) == null) f.pave(x, z);
                } else if (!taken && d > 17.5) f.open(x, z);
            }
        }
        f.use(WAYSTONE_X, WAYSTONE_Z, 5);
        for (BlockPlan.Anchor a : plan.anchors().values()) {
            f.use((int) Math.floor(a.x()) - c.worldX(0, 0), (int) Math.floor(a.z()) - c.worldZ(0, 0), 5);
        }
        f.use(-51, 4, 4);                                      // the west gate's NPC stands beside the arch
        for (int x = 28; x <= 34; x++) for (int z = -38; z <= -34; z++) f.use(x, z, 0);   // orchard gate
        f.houses();
        f.lamps(11);
        f.gardens();
        fill = f;
    }

    private CityFill fill;

    private void trees() {
        int[][] oaks = {{-14, -27}, {-36, -28}, {-8, -38}, {12, -24}, {45, -27}, {36, -46}, {27, 19}, {50, 22}, {-10, 21},
                {-50, 30}, {-56, -12}, {58, 10}, {22, -44}};
        int[][] birches = {{-22, -31}, {16, -37}, {36, 15}, {-52, 18}, {-26, -44}};
        int[][] spruces = {{-46, -22}, {-20, -46}, {-40, -42}, {52, -35}, {8, -48}, {46, 32}, {-44, 38}, {57, -16}};
        int[][] cherries = {{-18, -22}, {-44, -30}, {33, 24}};
        for (int[] t : oaks) if (room(t[0], t[1])) roundTree(t[0], t[1], "OAK_LOG", "OAK_LEAVES", 5, 2.7);
        for (int[] t : birches) if (room(t[0], t[1])) roundTree(t[0], t[1], "BIRCH_LOG", "BIRCH_LEAVES", 6, 2.3);
        for (int[] t : cherries) if (room(t[0], t[1])) roundTree(t[0], t[1], "CHERRY_LOG", "CHERRY_LEAVES", 5, 3.0);
        for (int[] t : spruces) if (room(t[0], t[1])) spruce(t[0], t[1]);
    }

    private boolean room(int x, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) if (!fill.free(x + dx, z + dz)) return false;
        }
        return !lots.hits(x, z, 2);
    }

    private void roundTree(int x, int z, String log, String leaves, int height, double r) {
        int h = height + hash(x, z, 13) % 2;
        for (int y = 1; y <= h; y++) set(x, y, z, States.axis(log, 'y'));
        int ri = (int) Math.ceil(r);
        for (int dx = -ri; dx <= ri; dx++) {
            for (int dz = -ri; dz <= ri; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    double dd = Math.sqrt(dx * dx + dz * dz + dy * dy * 1.6);
                    if (dd > r) continue;
                    if (dd > r - 0.8 && hash(x + dx * 7 + dy, z + dz * 5, 14) < 35) continue;
                    if (dx == 0 && dz == 0 && dy <= 0) continue;
                    int y = h + dy;
                    if (y < 2) continue;
                    if (empty(x + dx, y, z + dz)) set(x + dx, y, z + dz, BlockSpec.of(leaves, "persistent=true"));
                }
            }
        }
        set(x, 0, z, "GRASS_BLOCK");
    }

    private void spruce(int x, int z) {
        int h = 8 + hash(x, z, 15) % 2;
        for (int y = 1; y <= h; y++) set(x, y, z, States.axis("SPRUCE_LOG", 'y'));
        double[] radii = {2.6, 1.6, 2.2, 1.3, 1.6, 0.9, 1.0, 0.5};
        for (int i = 0; i < radii.length; i++) {
            int y = 3 + i;
            double r = radii[i];
            int ri = (int) Math.ceil(r);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    if (dx == 0 && dz == 0 && y <= h) continue;
                    if (Math.sqrt(dx * dx + dz * dz) > r) continue;
                    if (empty(x + dx, y, z + dz)) set(x + dx, y, z + dz, BlockSpec.of("SPRUCE_LEAVES", "persistent=true"));
                }
            }
        }
        set(x, h + 1, z, BlockSpec.of("SPRUCE_LEAVES", "persistent=true"));
        set(x, h + 2, z, BlockSpec.of("SPRUCE_LEAVES", "persistent=true"));
    }

    /** Grass tufts and a few flowers on open lawn; never on paths or next to buildings' doors. */
    private void groundCover() {
        String[] cover = {"SHORT_GRASS", "SHORT_GRASS", "SHORT_GRASS", "FERN", "DANDELION", "POPPY", "AZURE_BLUET", "SHORT_GRASS"};
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (dist(x, z) > RADIUS - 0.5) continue;
                if (!empty(x, 0, z) && !"GRASS_BLOCK".equals(c.get(x, 0, z).material())) continue;
                if (!empty(x, 1, z)) continue;
                if (Math.abs(x - WAYSTONE_X) <= 4 && Math.abs(z - WAYSTONE_Z) <= 4) continue;
                if (nearPath(x, z)) continue;
                int h = hash(x, z, 16);
                if (h < 14) set(x, 1, z, cover[h % cover.length]);
            }
        }
    }

    private boolean nearPath(int x, int z) {
        for (Dir d : Dir.values()) {
            BlockSpec n = c.get(x + d.dx, 0, z + d.dz);
            if (n != null && !n.material().equals("GRASS_BLOCK")) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ limbo

    private void limbo() {
        int L = limboDy;
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                boolean wall = Math.abs(x) == 8 || Math.abs(z) == 8;
                set(x, L, z, wall ? BlockSpec.of("DEEPSLATE_BRICKS") : limboFloor(x, z));
                double d = dist(x, z);
                set(x, L + 8, z, d < 1.6 ? BlockSpec.of("GLASS") : d < 2.6 ? BlockSpec.of("CHISELED_DEEPSLATE")
                        : BlockSpec.of("DEEPSLATE_TILES"));
                for (int y = L + 1; y <= L + 7; y++) {
                    if (wall) {
                        String m = y == L + 1 ? "POLISHED_DEEPSLATE" : y == L + 6 ? "CHISELED_DEEPSLATE" : "DEEPSLATE_BRICKS";
                        set(x, y, z, m);
                    } else {
                        set(x, y, z, BlockSpec.AIR);
                    }
                }
            }
        }
        // pilasters
        for (int s : new int[]{-4, 4}) {
            for (int y = L + 1; y <= L + 7; y++) {
                String m = y == L + 7 ? "CHISELED_DEEPSLATE" : "POLISHED_DEEPSLATE";
                set(s, y, -7, m);
                set(s, y, 7, m);
                set(-7, y, s, m);
                set(7, y, s, m);
            }
        }
        // hanging lanterns
        for (int sx : new int[]{-4, 4}) {
            for (int sz : new int[]{-3, 3}) {
                set(sx, L + 7, sz, States.axis("IRON_CHAIN", 'y'));
                set(sx, L + 6, sz, States.hanging("LANTERN"));
            }
        }
        // rose window in the north wall
        String[] rose = {
                "..fff..",
                ".fLCLf.",
                "fLCWCLf",
                "fCWYWCf",
                "fLCWCLf",
                ".fLCLf.",
                "..fff.."};
        for (int r = 0; r < 7; r++) {
            for (int col = 0; col < 7; col++) {
                char ch = rose[r].charAt(col);
                String m = switch (ch) {
                    case 'f' -> "CHISELED_DEEPSLATE";
                    case 'L' -> "LIGHT_BLUE_STAINED_GLASS";
                    case 'C' -> "CYAN_STAINED_GLASS";
                    case 'W' -> "WHITE_STAINED_GLASS";
                    case 'Y' -> "YELLOW_STAINED_GLASS";
                    default -> null;
                };
                if (m != null) set(col - 3, L + 7 - r, -8, m);
            }
        }
        // slit windows east and west
        for (int y = L + 3; y <= L + 5; y++) {
            set(8, y, 0, BlockSpec.of("LIGHT_BLUE_STAINED_GLASS_PANE"));
            set(-8, y, 0, BlockSpec.of("LIGHT_BLUE_STAINED_GLASS_PANE"));
        }
        plan.anchor(new BlockPlan.Anchor("limbo", c.worldX(0, 0) + 0.5, c.worldY(L + 1), c.worldZ(0, 0) + 0.5,
                Dir.NORTH.yaw(), -12));
    }

    private static BlockSpec limboFloor(int x, int z) {
        double d = dist(x, z);
        if (d < 0.5) return BlockSpec.of("SEA_LANTERN");
        if (d < 2.5) return BlockSpec.of("POLISHED_DEEPSLATE");
        if (d < 3.5) return BlockSpec.of("DEEPSLATE_TILES");
        if ((Math.abs(x) == 4 && z == 0) || (x == 0 && Math.abs(z) == 4)) return BlockSpec.of("SEA_LANTERN");
        if (d < 5.5) return BlockSpec.of("POLISHED_DEEPSLATE");
        if (d < 6.5) return BlockSpec.of("DEEPSLATE_TILES");
        return BlockSpec.of("DEEPSLATE_BRICKS");
    }

    // ------------------------------------------------------------------ anchors

    private void anchors() {
        anchor("spawn", 0, 1, 19, Dir.NORTH.yaw(), -8);
        anchor("plaza", 0, 1, 6, Dir.NORTH.yaw(), 0);
        anchor("tutorial_start", 0, 1, 27, Dir.NORTH.yaw(), 0);
        anchor("guide", 3, 1, 27, Dir.WEST.yaw(), 0);
        anchor("gate_north", 0, 1, -54, Dir.NORTH.yaw(), 0);
        anchor("gate_east", 54, 1, 0, Dir.EAST.yaw(), 0);
        anchor("gate_west", -54, 1, 0, Dir.WEST.yaw(), 0);
    }

    private void anchor(String name, int x, int y, int z, float yaw, float pitch) {
        plan.anchor(new BlockPlan.Anchor(name, c.worldX(x, z) + 0.5, c.worldY(y), c.worldZ(x, z) + 0.5, yaw, pitch));
    }
}
