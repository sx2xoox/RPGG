package gg.resona.zone.worldgen;

import gg.resona.zone.model.ShrinePalette;

/**
 * Waystone shrine (공명 신전): a 5×5 pavilion on a 7×7 slab apron. Four light-capped corner pillars carry a crown of
 * slab beams with hanging lanterns; in the middle a pedestal holds the resonance core block with a crystal on top.
 *
 * <pre>
 *  y+4  C b b b C     C = cap, b = beam slab (lanterns hang beneath the middle beams)
 *  y+3  L . . . L     L = light, crown on the core
 *  y+1..2 P . K . P   P = pillar, K = pedestal (y+1) / core (y+2)
 *  y+0  apron slabs around corner/edge/floor tiles
 * </pre>
 */
public final class ShrinePlanner {

    /** Local offsets of the interactive blocks (pedestal, core, crown) relative to the floor center. */
    public static final int[] INTERACTIVE_DY = {1, 2, 3};

    /**
     * Height of the name plate's bottom edge above the floor block: 1.0 above the top of the highest block (the keystone
     * light at y+5, top face y+6), so the plate never touches the roof from any approach (docs/modules/npc_presentation.md §5).
     */
    public static final double LABEL_DY = 7.0;

    private ShrinePlanner() {
    }

    /**
     * @param x      center column
     * @param floorY floor block y (players stand on y + 1)
     */
    public static BlockPlan plan(int x, int floorY, int z, ShrinePalette p) {
        BlockPlan plan = new BlockPlan();
        BlockSpec foundation = BlockSpec.of(p.get("foundation"));
        plan.terrain(BlockPlan.TerrainOp.rect(x - 3, z - 3, x + 3, z + 3, floorY - 1, 7, foundation, foundation, 1, foundation, 12));
        Canvas c = new Canvas(plan, x, floorY, z);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int dy = 1; dy <= 6; dy++) c.set(dx, dy, dz, BlockSpec.AIR);
                int ax = Math.abs(dx), az = Math.abs(dz);
                BlockSpec floor;
                if (ax == 3 || az == 3) floor = States.slab(p.get("apron"), "bottom");
                else if (ax == 2 && az == 2) floor = BlockSpec.of(p.get("corner"));
                else if (ax == 2 || az == 2) floor = BlockSpec.of(p.get("edge"));
                else if (ax == 0 && az == 0) floor = BlockSpec.of(p.get("cap"));
                else floor = BlockSpec.of(p.get("floor"));
                c.set(dx, 0, dz, floor);
            }
        }
        for (int sx : new int[]{-2, 2}) {
            for (int sz : new int[]{-2, 2}) {
                c.set(sx, 1, sz, States.upright(p.get("pillar")));
                c.set(sx, 2, sz, States.upright(p.get("pillar")));
                c.set(sx, 3, sz, States.upright(p.get("light")));
                c.set(sx, 4, sz, States.upright(p.get("cap")));
            }
        }
        for (int i = -1; i <= 1; i++) {
            c.set(i, 4, -2, States.slab(p.get("beam"), "bottom"));
            c.set(i, 4, 2, States.slab(p.get("beam"), "bottom"));
            c.set(-2, 4, i, States.slab(p.get("beam"), "bottom"));
            c.set(2, 4, i, States.slab(p.get("beam"), "bottom"));
        }
        // Ceiling around an open oculus; a glowing keystone floats above it and lanterns flank the crystal.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                c.set(dx, 4, dz, States.slab(p.get("beam"), "bottom"));
                if (dx != 0 && dz != 0) c.set(dx, 3, dz, States.hanging(p.get("lantern")));
            }
        }
        c.set(0, 5, 0, States.upright(p.get("light")));
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) c.set(d[0], 5, d[1], States.slab(p.get("beam"), "bottom"));
        c.set(0, 1, 0, States.upright(p.get("pedestal")));
        c.set(0, 2, 0, States.upright(p.get("core")));
        c.set(0, 3, 0, States.upright(p.get("crown")));
        plan.connect();
        return plan;
    }
}
