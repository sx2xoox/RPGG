package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Camp;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * 고요 호수 (The Soundless Lake) (docs/WORLD.md §3.5): the frozen lake under the Last Howl crag, dressed so the
 * ice never reads as one flat sheet. Pressure ridges — broken, wandering lines of packed ice one block high, heaved
 * to two where plates met — cross it; wind has pushed snow into long patches; blue ice shows through where the
 * surface was swept clean (the deep water's shadow). A handful of ice-fishing holes are kept open, each with a stool,
 * a lantern on a pole and a bucket barrel; one has a canvas windbreak and a sled. The fisherman's hut stands on the
 * south shore with a plank walk out onto the ice. The sight corridors from the shore and the ice to the wolf statue
 * (V2, V3) are kept free of anything taller than a ridge.
 */
public final class SoundlessLake implements SitePlanner {

    static final int X0 = -376, X1 = -120, Z0 = -2190, Z1 = -1995;
    static final int[] STATUE = {-430, -2100};
    static final int[][] VIEWS = {{-330, -2060}, {-270, -2090}};
    /** Fishing holes (x, z) on the ice. */
    static final int[][] HOLES = {{-238, -2016}, {-262, -2034}, {-214, -2044}, {-290, -2112}, {-196, -2122}, {-246, -2150}};

    @Override
    public String site() {
        return "soundless_lake";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 30;
    }

    static boolean lake(Ground g, int x, int z) {
        return g.water(x, z) > g.top(x, z) && g.water(x, z) >= 96;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0x1A4E;
        for (int x = X0; x <= X1; x++) {
            for (int z = Z0; z <= Z1; z++) {
                if (!lake(g, x, z)) continue;
                int ice = g.water(x, z) - 1;     // the frozen surface block
                boolean shoreNear = !lake(g, x + 2, z) || !lake(g, x - 2, z) || !lake(g, x, z + 2) || !lake(g, x, z - 2);
                // pressure ridges: the zero lines of a slow noise, broken by a second one, wobbling. v2: a cell is on the
                // ridge when the noise changes sign toward a 4-neighbour, so the ridge is one connected line of heaved
                // ice (v1's |n| < ε band broke into diagonal dots that read as scattered cubes from the ice)
                double n = ridgeNoise(salt, x, z);
                double brk = Rand.patch(salt + 2, x, z, 9);
                boolean edge = n > 0 && (ridgeNoise(salt, x + 1, z) <= 0 || ridgeNoise(salt, x - 1, z) <= 0
                        || ridgeNoise(salt, x, z + 1) <= 0 || ridgeNoise(salt, x, z - 1) <= 0);
                boolean ridge = edge && brk > -0.25 && !shoreNear;
                double snow = Rand.patch(salt + 3, x, z, 11) + 0.35 * Rand.patch(salt + 4, x, z, 3);
                double blue = Rand.patch(salt + 5, x, z, 6);
                if (ridge) {
                    // heaved plates: packed ice, blue ice where the slab broke through, the crest two high where the
                    // second noise peaks; the ice to either side is crazed (packed) so the ridge has a footing
                    double crest = brk + 0.3 * Rand.patch(salt + 6, x, z, 2.5);
                    plan.set(x, ice + 1, z, BlockSpec.of(blue > 0.35 ? "BLUE_ICE" : "PACKED_ICE"));
                    if (crest > 0.35) plan.set(x, ice + 2, z, BlockSpec.of(crest > 0.6 ? "PACKED_ICE" : "PACKED_ICE_BRICK_SLAB",
                            crest > 0.6 ? "" : "type=bottom"));
                    plan.set(x, ice, z, BlockSpec.of("PACKED_ICE"));
                    continue;
                }
                // snow piles up against the ridges on the lee side
                boolean lee = Math.abs(n) < 0.05 && brk > -0.25 && !shoreNear;
                // (snow layers only ever lie on snow block: vanilla drops a layer standing on ice at the first update)
                if (snow > 0.36 || lee && snow > 0.05) {
                    plan.set(x, ice, z, BlockSpec.of("SNOW_BLOCK"));
                    if (snow > 0.6 || lee) plan.set(x, ice + 1, z, BlockSpec.of("SNOW", "layers=" + (snow > 0.75 ? 3 : lee ? 2 : 1)));
                } else if (blue > 0.5) {
                    plan.set(x, ice, z, BlockSpec.of("BLUE_ICE"));
                } else if (blue < -0.55) {
                    plan.set(x, ice, z, BlockSpec.of("PACKED_ICE"));
                }
            }
        }
        for (int i = 0; i < HOLES.length; i++) hole(plan, g, HOLES[i][0], HOLES[i][1], i, salt + 10 + i);
        hut(plan, g, salt + 50);
        plan.anchor(new BlockPlan.Anchor("view", -330.5, g.top(-331, -2061) + 2, -2060.5, Props.yaw(100, -30), 4));
        plan.anchor(new BlockPlan.Anchor("fisher", -236.5, g.top(-237, -1999) + 1, -1999.5, 0, 0));
        Frost.thaw(plan);
        return plan;
    }

    static double ridgeNoise(long salt, int x, int z) {
        return Rand.patch(salt, x, z, 23) + 0.25 * Rand.patch(salt + 1, x, z, 6);
    }

    /** An open fishing hole with a stool, a pole lantern, a barrel; the third one with a canvas windbreak and a sled. */
    private static void hole(BlockPlan plan, Ground g, int x, int z, int i, long salt) {
        if (!lake(g, x, z)) return;
        int ice = g.water(x, z) - 1;
        // clear the dressing around it (no snow layers near the lantern)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (!lake(g, x + dx, z + dz)) continue;
                plan.remove(x + dx, ice + 1, z + dz);
                plan.remove(x + dx, ice + 2, z + dz);
                if (dx * dx + dz * dz <= 5) plan.set(x + dx, ice, z + dz, BlockSpec.of(Rand.u(salt, dx, dz) < 0.5 ? "PACKED_ICE" : "BLUE_ICE"));
            }
        }
        plan.set(x, ice, z, BlockSpec.of("WATER"));
        if (i % 2 == 0) plan.set(x + 1, ice, z, BlockSpec.of("WATER"));
        // ice chips heaped round the hole
        plan.set(x - 1, ice + 1, z - 1, BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
        plan.set(x + 2, ice + 1, z + 1, BlockSpec.of("PACKED_ICE_BRICK_SLAB", "type=bottom"));
        // stool and gear
        plan.set(x, ice + 1, z + 2, BlockSpec.of("SPRUCE_STAIRS", "facing=south,half=bottom"));
        plan.set(x - 2, ice + 1, z + 1, BlockSpec.of("BARREL", "facing=up,open=" + (i % 2 == 0)));
        plan.set(x + 2, ice + 1, z + 3, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + 2, ice + 2, z + 3, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(x + 2, ice + 3, z + 3, BlockSpec.of("LANTERN"));
        if (i == 2) {
            Camp.ridgeTent(plan, x - 3, ice, z - 3, Dir.EAST, 5, 2, Camp.CANVAS_GREY, "SPRUCE", salt + 1);
            Camp.sled(plan, x + 3, ice + 1, z - 2, Dir.SOUTH, 2, "SPRUCE", salt + 2);
        }
    }

    /** The fisherman's hut on the south shore, door to the lake, a plank walk out over the ice and a drying rack. */
    private static void hut(BlockPlan plan, Ground g, long salt) {
        int x0 = -241, z0 = -1997, w = 7, d = 5;
        int F = TundraKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1);
        plan.sweep(BlockPlan.SweepOp.rect(x0 - 4, z0 - 4, x0 + w + 4, z0 + d + 4, F - 2, F + 14, 2));
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, F, 1, Dir.NORTH, Frost.snowRoof("SPRUCE", Mat.of("SPRUCE_PLANKS"), salt),
                Mat.of("STRIPPED_SPRUCE_LOG"), "SPRUCE_LOG", "STRIPPED_SPRUCE_LOG", "SPRUCE_PLANKS", false, 1, House.Fit.SHELTER, salt,
                TundraKit.TRIM));
        BellwardenCamp.eaves(plan, x0, z0, w, d, b, true, salt);
        BellwardenCamp.footing(plan, g, x0, z0, w, d, F);
        // plank walk from the door out onto the ice
        int wx = b.frontX();
        for (int z = b.frontZ() - 1; z >= b.frontZ() - 9; z--) {
            int y = lake(g, wx, z) ? g.water(wx, z) - 1 : g.top(wx, z);
            for (int k = 0; k <= 1; k++) plan.set(wx + k, y + 1, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        }
        // drying rack: fence posts with a rail, nets (cobweb-free: string-coloured carpet) on it
        int rx = x0 + w + 2, rz = z0 + 1;
        int ry = g.top(rx, rz) + 1;
        plan.set(rx, ry, rz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(rx, ry + 1, rz, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(rx, ry, rz + 3, BlockSpec.of("SPRUCE_FENCE"));
        plan.set(rx, ry + 1, rz + 3, BlockSpec.of("SPRUCE_FENCE"));
        for (int z = rz; z <= rz + 3; z++) plan.set(rx, ry + 2, z, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=east,half=top,open=false"));
        plan.set(rx, ry + 1, rz + 1, BlockSpec.of("WHITE_BANNER", "rotation=4"));
        Props.firewood(plan, x0 - 2, g.top(x0 - 2, z0 + 1) + 1, z0 + 1, Dir.SOUTH, 3, salt + 1);
        Camp.sled(plan, x0 - 3, g.top(x0 - 3, z0 - 3) + 1, z0 - 3, Dir.NORTH, 1, "SPRUCE", salt + 2);
        Props.wallLantern(plan, b.frontX() + 2, F + 3, z0 - 1, Dir.NORTH, "SPRUCE");
    }

}
