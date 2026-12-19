package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Roofs;
import gg.resona.zone.build.kit.Trees;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 물레방아 터 (Old Mill Race, docs/WORLD.md §3.2): Gord's watermill on the west shore of the mill pond. A stone-lined
 * race leaves the pond through a sluice, runs west along the shore and turns south past the mill's east wall, where
 * a great undershot wheel (r 5, spokes, paddles) dips into it, and ends in a still tail basin. The mill is a two-storey
 * house with a stone ground floor and a timber upper floor under a thatch roof; millstones lean on its wall, sacks and
 * a cart wait in the yard, a little jetty reaches into the pond, and a lane runs down to the waystone by the river.
 * All water is source blocks in closed channels (level with the pond), so nothing flows or leaks.
 */
public final class OldMillRace implements SitePlanner {

    @Override
    public String site() {
        return "old_mill_race";
    }

    @Override
    public int version() {
        return 3;
    }

    @Override
    public int priority() {
        return 30;
    }

    // house footprint and race geometry (absolute, fitted to the pond shore of layout v1: pond surface y 69)
    static final int HX0 = -96, HZ0 = -418, HW = 11, HD = 9;
    static final int RX0 = -83, RX1 = -82;          // race, two wide, west wall at -84, east wall at -81
    static final int RZ_HEAD = -423, RZ_END = -401; // race runs south from the head channel to the tail basin
    static final int WATER = 69;
    static final double WZ = -413.5, WY = 72.5, WR = 4.6;

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.rect(HX0 - 6, RZ_HEAD - 6, -60, RZ_END + 8, WATER - 3, G + 18, 6));

        // ---------------------------------------------------------------- the race
        race(plan, g, salt);

        // ---------------------------------------------------------------- the mill house
        Mat plaster = Mat.of("CALCITE");
        House.Built b = House.build(plan, new House.Spec(HX0, HZ0, HW, HD, G, 2, Dir.SOUTH, Roofs.thatch(plaster), plaster,
                "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", true, 0, House.Fit.BAKERY, salt + 1));
        stoneGroundFloor(plan, G, salt + 2);
        // axle through the east wall into the mill, a gear wheel (grindstone) and millstones inside
        int ax0 = HX0 + HW - 2;
        for (int x = ax0; x <= RX1 + 1; x++) plan.set(x, (int) WY, (int) Math.floor(WZ), BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
        plan.set(ax0 - 1, (int) WY, (int) Math.floor(WZ), BlockSpec.of("GRINDSTONE", "face=wall,facing=west"));
        for (int[] m : new int[][]{{HX0 + 3, HZ0 + 3}, {HX0 + 4, HZ0 + 3}}) {
            plan.set(m[0], G + 1, m[1], BlockSpec.of("SMOOTH_STONE_SLAB", "type=double"));
            plan.set(m[0], G + 2, m[1], BlockSpec.of("SMOOTH_STONE_SLAB", "type=bottom"));
        }
        // the wheel
        wheel(plan, salt + 3);

        // ---------------------------------------------------------------- yard
        int yz = HZ0 + HD;   // first row south of the house
        // spare millstones leaning on the west wall, flour sacks, a cart, barrels
        for (int i = 0; i < 2; i++) {
            plan.set(HX0 - 1, G + 1, HZ0 + 2 + i * 2, BlockSpec.of("SMOOTH_STONE"));
            plan.set(HX0 - 1, G + 2, HZ0 + 2 + i * 2, BlockSpec.of("SMOOTH_STONE_SLAB", "type=bottom"));
            plan.set(HX0 - 2, G + 1, HZ0 + 2 + i * 2, BlockSpec.of("SMOOTH_STONE_SLAB", "type=bottom"));
        }
        for (int i = 0; i < 4; i++) {
            int x = HX0 + 1 + i, z = yz + 2 + (i % 2);
            plan.set(x, G + 1, z, BlockSpec.of(i == 2 ? "WHITE_WOOL" : "BROWN_WOOL"));
            if (i == 1) plan.set(x, G + 2, z, BlockSpec.of("WHITE_CARPET"));
        }
        Props.cart(plan, HX0 + 7, G + 1, yz + 4, Dir.EAST, false);
        plan.set(HX0 + 7, G + 2, yz + 4, BlockSpec.of("BROWN_WOOL"));
        Props.stack(plan, HX0 + 1, G + 1, HZ0 - 2, Dir.EAST, salt + 4);
        Props.firewood(plan, HX0 + 5, G + 1, HZ0 - 2, Dir.EAST, 4, salt + 5);
        Props.lampPost(plan, HX0 + 9, G + 1, yz + 2, Dir.WEST, "SPRUCE");
        Props.bench(plan, HX0 + 4, G + 1, yz + 6, Dir.SOUTH, Dir.EAST, 2, "SPRUCE");
        // the jetty: planks on posts into the pond north-east of the sluice
        int jz = RZ_HEAD - 1;
        for (int x = -71; x <= -63; x++) {
            for (int z = jz - 1; z <= jz; z++) {
                plan.set(x, WATER + 1, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
                if (((x + 71) % 3 == 0)) for (int y = WATER - 3; y <= WATER; y++) plan.set(x, y, z, BlockSpec.of("SPRUCE_LOG", "axis=y"));
            }
        }
        plan.set(-63, WATER + 2, jz - 1, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(-63, WATER + 3, jz - 1, BlockSpec.of("LANTERN", "hanging=false"));
        plan.set(-64, WATER + 2, jz, BlockSpec.of("BARREL", "facing=up,open=false"));

        // ---------------------------------------------------------------- lanes, trees, cover
        Paths.Laid lane = Paths.lay(plan, g, new double[]{b.frontX() + 0.5, b.frontZ() + 0.5, b.frontX() + 1.5, yz + 8.5, -78.5, -398.5,
                -72.5, -394.5}, 2.4, Paths.LANE, salt + 6);
        Paths.lay(plan, g, new double[]{HX0 + 2.5, HZ0 - 2.5, -74.5, RZ_HEAD - 2.5, -70.5, jz + 0.5}, 1.8, Paths.TRACK, salt + 7);
        Trees.oak(plan, -104, g.top(-104, -404), -404, 8, salt + 8);
        Trees.birch(plan, -102, g.top(-102, -427), -427, 7, salt + 9);
        Trees.birch(plan, -76, g.top(-76, -431), -431, 6, salt + 10);
        for (int x = HX0 - 14; x <= -58; x++) {
            for (int z = RZ_HEAD - 12; z <= RZ_END + 10; z++) {
                if (lane.contains(x, z)) continue;
                if (x >= HX0 - 3 && x <= HX0 + HW + 2 && z >= HZ0 - 3 && z <= HZ0 + HD + 7) continue;
                if (Math.hypot(x + 0.5 - (-69.5), z + 0.5 - (-391.5)) < 11.5) continue;
                Cover.column(plan, g, x, z, Cover.FIELDS, salt + 11);
            }
        }
        // reeds and lily pads along the pond shore
        for (int x = -76; x <= -58; x++) {
            for (int z = RZ_HEAD - 14; z <= RZ_HEAD + 6; z++) {
                Ground.Col c = g.col(x, z);
                // the pond is terrain water (its own level, not the race's WATER): pads float on its surface
                int wl = c.water();
                if (!c.wet() || wl < c.top() || plan.get(x, wl, z) != null) continue;
                double r = Rand.u(salt + 12, x, z);
                if (wl - c.top() >= 2 && r < 0.3) {
                    plan.set(x, c.top() + 1, z, BlockSpec.of("SEAGRASS"));
                } else if (r < 0.06 && plan.get(x, wl + 1, z) == null) {
                    plan.set(x, wl + 1, z, BlockSpec.of("LILY_PAD"));
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("gord", b.frontX() + 0.5, G + 1, b.frontZ() + 1.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("view", -112.5, g.top(-113, -394) + 2, -394.5, BellowingRam.yawToward(-112.5, -394.5, -82, -413), -6));
        return plan;
    }

    /** Ground storey walls of the mill in coursed stone instead of plaster (darker at the foot, mossy on the north). */
    private static void stoneGroundFloor(BlockPlan plan, int G, long s) {
        for (int x = HX0; x < HX0 + HW; x++) {
            for (int z = HZ0; z < HZ0 + HD; z++) {
                if (x != HX0 && x != HX0 + HW - 1 && z != HZ0 && z != HZ0 + HD - 1) continue;
                for (int y = G + 1; y <= G + 3; y++) {
                    BlockSpec b = plan.get(x, y, z);
                    if (b == null || !(b.material().equals("CALCITE") || b.material().endsWith("COBBLESTONE") || b.material().equals("ANDESITE")
                            || b.material().equals("STONE_BRICKS"))) continue;
                    double p = Rand.patch(s, x, y, z, 3) + (z == HZ0 ? 0.4 : 0) - (y - G - 1) * 0.25;
                    plan.set(x, y, z, BlockSpec.of(p > 0.35 ? "MOSSY_STONE_BRICKS" : p > -0.2 ? "STONE_BRICKS" : "CRACKED_STONE_BRICKS"));
                }
            }
        }
    }

    private void race(BlockPlan plan, Ground g, long s) {
        // head channel along z = RZ_HEAD..RZ_HEAD+1 from the race east to the pond; then the race south
        int headZ0 = RZ_HEAD, headZ1 = RZ_HEAD + 1;
        for (int x = RX0; x <= -60; x++) {
            for (int z = headZ0 - 1; z <= headZ1 + 1; z++) {
                if (g.col(x, z).wet()) continue;   // reached the pond
                boolean wall = z == headZ0 - 1 || z == headZ1 + 1;
                if (x < RX0) continue;
                channelColumn(plan, g, x, z, wall && x > RX1 + 1 || wall && z == headZ0 - 1, s);
            }
        }
        for (int z = headZ0 - 1; z <= RZ_END + 1; z++) {
            for (int x = RX0 - 1; x <= RX1 + 1; x++) {
                boolean wall = x == RX0 - 1 || x == RX1 + 1 || z == headZ0 - 1 || z == RZ_END + 1;
                if (x == RX1 + 1 && z >= headZ0 && z <= headZ1) wall = false;   // the bend into the head channel
                channelColumn(plan, g, x, z, wall, s);
            }
        }
        // wheel pit: deeper floor under the wheel
        for (int z = (int) Math.floor(WZ - WR - 1); z <= (int) Math.floor(WZ + WR + 1); z++) {
            for (int x = RX0; x <= RX1; x++) {
                plan.set(x, WATER - 3, z, BlockSpec.of("MOSSY_STONE_BRICKS"));
                plan.set(x, WATER - 2, z, BlockSpec.of("WATER"));
                plan.set(x, WATER - 1, z, BlockSpec.of("WATER"));
            }
        }
        // sluice gate at the head: a timber frame with a raised spruce trapdoor gate
        int sx = -70;
        for (int z = headZ0 - 1; z <= headZ1 + 1; z += headZ1 - headZ0 + 2) {
            for (int y = WATER; y <= WATER + 4; y++) plan.set(sx, y, z, BlockSpec.of("SPRUCE_LOG", "axis=y"));
        }
        for (int z = headZ0 - 1; z <= headZ1 + 1; z++) plan.set(sx, WATER + 4, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=z"));
        for (int z = headZ0; z <= headZ1; z++) {
            plan.set(sx, WATER + 2, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=east,half=top,open=false"));
            plan.set(sx, WATER + 3, z, BlockSpec.of("IRON_CHAIN", "axis=y"));
        }
        plan.set(sx + 1, WATER + 3, headZ0 - 1, BlockSpec.of("LEVER", "face=wall,facing=east,powered=false"));
        // footbridge over the race south of the wheel
        int fz = (int) Math.floor(WZ + WR + 2.5);
        for (int x = RX0 - 1; x <= RX1 + 1; x++) {
            plan.set(x, g.top(RX0 - 2, fz) + 1, fz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
            plan.set(x, g.top(RX0 - 2, fz) + 1, fz + 1, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        }
        // tail basin: a still pool with a stone lip and lily pads
        for (int x = RX0 - 3; x <= RX1 + 3; x++) {
            for (int z = RZ_END - 1; z <= RZ_END + 3; z++) {
                boolean rim = x == RX0 - 3 || x == RX1 + 3 || z == RZ_END + 3 || z == RZ_END - 1 && (x < RX0 - 1 || x > RX1 + 1);
                channelColumn(plan, g, x, z, rim, s);
            }
        }
        plan.set(RX1 + 1, WATER + 1, RZ_END + 1, BlockSpec.of("LILY_PAD"));
    }

    /** One column of the race: wall (stone, capped with a wall post / slab) or water over a stone floor. */
    private static void channelColumn(BlockPlan plan, Ground g, int x, int z, boolean wall, long s) {
        int top = g.top(x, z);
        if (wall) {
            BlockSpec existing = plan.get(x, WATER + 1, z);
            if (existing != null && existing.material().equals("WATER")) return;
            for (int y = WATER - 2; y <= Math.max(top, WATER + 1); y++) {
                double p = Rand.patch(s, x, y, z, 2.5) - (y - WATER) * 0.3;
                plan.set(x, y, z, BlockSpec.of(p > 0.25 ? "MOSSY_STONE_BRICKS" : p > -0.35 ? "STONE_BRICKS" : "CRACKED_STONE_BRICKS"));
            }
            int capY = Math.max(top, WATER + 1) + 1;
            plan.set(x, capY, z, BlockSpec.of(((x + z) & 3) == 0 ? "MOSSY_STONE_BRICK_WALL" : "STONE_BRICK_SLAB", ((x + z) & 3) == 0 ? "" : "type=bottom"));
            return;
        }
        plan.set(x, WATER - 2, z, BlockSpec.of("STONE_BRICKS"));
        plan.set(x, WATER - 1, z, BlockSpec.of("WATER"));
        plan.set(x, WATER, z, BlockSpec.of("WATER"));
        for (int y = WATER + 1; y <= Math.max(top, WATER + 1) + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
    }

    /** The undershot wheel in the race: two rims, eight spokes, paddles; the hub on the axle. */
    private static void wheel(BlockPlan plan, long s) {
        for (int x = RX0; x <= RX1; x++) {
            for (int y = (int) Math.floor(WY - WR - 1.5); y <= (int) Math.floor(WY + WR + 1.5); y++) {
                for (int z = (int) Math.floor(WZ - WR - 1.5); z <= (int) Math.floor(WZ + WR + 1.5); z++) {
                    double dy = y + 0.5 - WY, dz = z + 0.5 - WZ, r = Math.hypot(dy, dz);
                    double a = Math.atan2(dy, dz);
                    boolean wet = y <= WATER;
                    BlockSpec b = null;
                    if (Math.abs(r - WR) < 0.55) {
                        b = BlockSpec.of("STRIPPED_SPRUCE_WOOD", "axis=x");
                    } else if (r > WR + 0.45 && r < WR + 1.45) {
                        // paddles every 30 degrees
                        double k = (Math.toDegrees(a) + 360) % 30;
                        if (k < 9 || k > 21 && x == RX1) {
                            Dir out = Math.abs(dy) > Math.abs(dz) ? null : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                            b = out == null ? BlockSpec.of("SPRUCE_SLAB", "type=" + (dy > 0 ? "bottom" : "top") + ",waterlogged=" + wet)
                                    : BlockSpec.of("SPRUCE_TRAPDOOR", "facing=" + out.id() + ",half=bottom,open=true,waterlogged=" + wet);
                        }
                    } else if (r < WR - 0.4 && r > 0.8) {
                        double k = (Math.toDegrees(a) + 360) % 45;
                        if ((k < 6 || k > 39) && x == RX1) b = BlockSpec.of("SPRUCE_FENCE", "waterlogged=" + wet);
                    }
                    if (b != null) plan.set(x, y, z, b);
                }
            }
        }
        plan.set(RX0, (int) WY, (int) Math.floor(WZ), BlockSpec.of("SPRUCE_LOG", "axis=x"));
        plan.set(RX1, (int) WY, (int) Math.floor(WZ), BlockSpec.of("SPRUCE_LOG", "axis=x"));
        // the far bearing on the outer race wall: a stone pier
        for (int y = WATER + 1; y < (int) WY; y++) plan.set(RX1 + 1, y, (int) Math.floor(WZ), BlockSpec.of("STONE_BRICKS"));
        plan.set(RX1 + 1, (int) WY, (int) Math.floor(WZ), BlockSpec.of("STONE_BRICK_STAIRS", "facing=east,half=bottom,shape=straight"));
    }
}
