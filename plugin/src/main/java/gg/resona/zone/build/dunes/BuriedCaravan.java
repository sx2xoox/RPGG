package gg.resona.zone.build.dunes;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Desert;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 묻힌 대상단 (Buried Caravan), a Consortium caravan the dunes swallowed (docs/WORLD.md §3.4): three wagons half
 * under a wind-shaped drift — one tipped on its side, one sunk to the axles with its awning hoops still standing, one
 * all but gone with only its tailboard and a wheel showing — a camel's bleached skeleton, burst crates and jars, a
 * lantern pole leaning out of the sand. The drift is sculpted (smooth sand slabs on its shoulders), not a box.
 */
public final class BuriedCaravan implements SitePlanner {

    @Override
    public String site() {
        return "buried_caravan";
    }

    @Override
    public int version() {
        return 3;
    }

    @Override
    public int priority() {
        return 30;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz();
        int G = g.top(cx, cz);
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 20, G - 4, G + 14, 4));
        // ---- wagons first (the drift is laid over them afterwards and only fills empty cells)
        wagon(plan, g, cx - 6, cz - 3, Dir.EAST, 0, true, salt + 1);      // sunk to the axles, hoops standing
        tipped(plan, g, cx + 4, cz + 2, salt + 2);                          // on its side
        tail(plan, g, cx - 1, cz + 7, salt + 3);                            // nearly gone
        hoopsOnly(plan, g, cx + 3, cz - 2, Dir.NORTH, salt + 11);           // under the ridge: only the hoops break the sand
        // ---- the drift: a long wind-built ridge running north-east over the wagons
        Sculpture s = new Sculpture();
        s.add("sand", Sdfs.displace(Sdfs.ellipsoid(cx - 2, G - 1.5, cz + 1, 11, 5.2, 6.5), salt + 4, 1.1, 5),
                new double[]{cx - 15, G - 4, cz - 9, cx + 12, G + 6, cz + 10}, 0);
        s.add("sand", Sdfs.displace(Sdfs.ellipsoid(cx + 7, G - 2, cz + 5, 6, 3.6, 4.5), salt + 5, 0.8, 4),
                new double[]{cx, G - 4, cz - 1, cx + 15, G + 4, cz + 12}, 2.5);
        Mat sand = Mat.of("SAND", null, null, null), slab = Mat.of("SMOOTH_SANDSTONE");
        Skin skin = c -> c.ny > 0.55 && Rand.patch(salt + 6, c.x, c.z, 3) > 0.25 ? Mat.of("SAND", null, null, null) : (c.ny < 0.1 ? slab : sand);
        // the voxelizer writes over the plan; keep the wagons by voxelizing into a scratch plan and merging into air only
        BlockPlan drift = new BlockPlan();
        Voxelizer.voxelize(s, skin, drift, new Voxelizer.Options(99, Set.of(), G - 3));
        for (var e : drift.cells().entrySet()) {
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            BlockSpec at = plan.get(x, y, z);
            if (at != null && !at.isAir()) continue;
            BlockSpec v = e.getValue();
            // sand must stand on something: drop loose sand that would hang over a wagon gap to sandstone
            if (v.material().equals("SAND")) {
                BlockSpec below = plan.get(x, y - 1, z);
                if (below != null && below.isAir()) v = BlockSpec.of("SANDSTONE");
            }
            plan.set(x, y, z, v);
        }
        // wind ripples on the drift: smooth sandstone slab crests across the wind (wind from the west)
        for (var e : drift.cells().entrySet()) {
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (drift.get(x, y + 1, z) != null || plan.get(x, y + 1, z) != null) continue;
            if (!"SAND".equals(plan.get(x, y, z) == null ? "" : plan.get(x, y, z).material())) continue;
            double w = (x * 0.8 + z * 0.35) + 2.0 * Rand.patch(salt + 12, x, z, 6);
            if (Math.floorMod((int) Math.floor(w), 4) == 0) plan.set(x, y + 1, z, BlockSpec.of("SMOOTH_SANDSTONE_SLAB", "type=bottom"));
        }
        // ---- the awning torn off the first wagon, draped from its mast down the lee of the drift (striped, torn edges)
        drape(plan, g, cx - 1, cz - 3, Dir.EAST, Dir.SOUTH, 9, 5, g.top(cx - 6, cz - 3) + 8, salt + 13);
        // ---- the Consortium's cargo: crates of glass burst open, panes and blocks glinting half in the sand
        int[][] fan = {{4, 5}, {5, 6}, {6, 5}, {7, 7}, {5, 8}, {8, 6}, {9, 8}, {6, 9}, {10, 7}, {8, 9}, {11, 9}, {7, 10}};
        String[] glass = {"LIGHT_BLUE_STAINED_GLASS", "GLASS", "CYAN_STAINED_GLASS", "TINTED_GLASS", "WHITE_STAINED_GLASS"};
        for (int i = 0; i < fan.length; i++) {
            int x = cx + fan[i][0], z = cz + fan[i][1], y = g.top(x, z);
            BlockSpec at = plan.get(x, y + 1, z);
            if (at != null && !at.isAir()) continue;
            String m = glass[(int) (Rand.u(salt + 14, x, z) * glass.length)];
            if (Rand.u(salt + 15, x, z) < 0.45) plan.set(x, y, z, BlockSpec.of(m));                       // sunk flush
            else plan.set(x, y + 1, z, BlockSpec.of(m.equals("TINTED_GLASS") ? "GLASS_PANE" : m + "_PANE"));
        }
        plan.set(cx + 7, g.top(cx + 7, cz + 4) + 1, cz + 4, BlockSpec.of("SPRUCE_TRAPDOOR", "facing=east,half=bottom,open=false"));
        plan.set(cx + 9, g.top(cx + 9, cz + 6) + 1, cz + 6, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        // ---- the camel: a spine of bone blocks, ribs of bone walls (fences of birch bleached), a skull
        int bx = cx + 8, bz = cz - 7, by = g.top(bx, bz);
        for (int i = 0; i < 6; i++) {
            int x = bx - i, y = by + (i == 0 || i == 5 ? 1 : 2) - (i > 3 ? 1 : 0);
            plan.set(x, y, bz, BlockSpec.of("BONE_BLOCK", "axis=x"));
            if (i >= 1 && i <= 3) {
                plan.set(x, y - 1, bz - 1, BlockSpec.of("BIRCH_FENCE"));
                plan.set(x, y - 1, bz + 1, BlockSpec.of("BIRCH_FENCE"));
            }
        }
        plan.set(bx + 1, by + 1, bz, BlockSpec.of("SKELETON_SKULL", "rotation=4"));
        plan.set(bx - 6, by + 1, bz + 1, BlockSpec.of("BONE_BLOCK", "axis=z"));
        // ---- spill: crates, jars and rugs half sunk, a lantern pole leaning out of the drift
        Desert.cargo(plan, cx - 10, g.top(cx - 10, cz + 4), cz + 4, Dir.SOUTH, salt + 7);
        Desert.jars(plan, cx + 1, g.top(cx + 1, cz - 8), cz - 8, salt + 8);
        Desert.jars(plan, cx - 12, g.top(cx - 12, cz - 4), cz - 4, salt + 9);
        int lx = cx - 9, lz = cz - 8, ly = g.top(lx, lz);
        plan.set(lx, ly + 1, lz, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(lx, ly + 2, lz, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(lx + 1, ly + 3, lz, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(lx + 2, ly + 3, lz, BlockSpec.of("JUNGLE_FENCE"));
        plan.set(lx + 2, ly + 2, lz, BlockSpec.of("LANTERN", "hanging=true"));
        plan.set(cx + 10, g.top(cx + 10, cz + 9) + 1, cz + 9, BlockSpec.of("ORANGE_CARPET"));
        plan.set(cx + 11, g.top(cx + 11, cz + 9) + 1, cz + 9, BlockSpec.of("ORANGE_CARPET"));
        // dead bushes and dry grass round the drift
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 18; z <= cz + 18; z++) {
                double d = Math.hypot(x - cx, z - cz);
                if (d < 12 || d > 18) continue;
                int y = g.top(x, z);
                if (plan.get(x, y + 1, z) != null) continue;
                double r = Rand.u(salt + 10, x, z);
                if (r < 0.03) plan.set(x, y + 1, z, BlockSpec.of("DEAD_BUSH"));
                else if (r < 0.06) plan.set(x, y + 1, z, BlockSpec.of("SHORT_DRY_GRASS"));
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 16.5, g.top(cx - 16, cz + 12) + 2, cz + 12.5, -125, -12));
        plan.anchor(new BlockPlan.Anchor("cache", cx - 5.5, G + 1, cz - 2.5, 0, 0));
        return plan;
    }

    /** A wagon bed along {@code along} sunk {@code sink} blocks, with wheels and (optionally) awning hoops and torn cloth. */
    private void wagon(BlockPlan plan, Ground g, int x, int z, Dir along, int sink, boolean hoops, long salt) {
        Dir side = along.cw(1);
        int y = g.top(x, z) - sink;
        for (int i = 0; i < 6; i++) {
            for (int s = -1; s <= 1; s++) {
                int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                plan.set(bx, y + 1, bz, BlockSpec.of(Rand.patch(salt, bx, bz, 2) > 0.2 ? "STRIPPED_SPRUCE_LOG" : "SPRUCE_PLANKS",
                        Rand.patch(salt, bx, bz, 2) > 0.2 ? "axis=" + (along.dx != 0 ? "x" : "z") : ""));
                if (Math.abs(s) == 1 && i != 2) plan.set(bx, y + 2, bz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
            }
        }
        // wheels: dark oak trapdoors standing against the bed sides
        for (int i : new int[]{1, 4}) {
            for (int s : new int[]{-2, 2}) {
                int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                Dir face = s < 0 ? side : side.opposite();
                plan.set(bx, y + 1, bz, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=" + face.id() + ",half=bottom,open=true"));
            }
        }
        if (hoops) {
            String[] cloth = {"WHITE_WOOL", "ORANGE_WOOL"};
            for (int i : new int[]{0, 2, 4}) {
                for (int s = -1; s <= 1; s++) {
                    int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                    int h = Math.abs(s) == 1 ? 3 : 4;
                    if (Math.abs(s) == 1) plan.set(bx, y + 2, bz, BlockSpec.of("JUNGLE_FENCE"));
                    plan.set(bx, y + h, bz, BlockSpec.of("JUNGLE_FENCE"));
                    if (Math.abs(s) == 1) plan.set(bx, y + 3, bz, BlockSpec.of("JUNGLE_FENCE"));
                }
            }
            // what is left of the canvas: strips between the first two hoops
            for (int i = 0; i <= 4; i++) {
                for (int s = -1; s <= 1; s++) {
                    if (Rand.u(salt + 3, i, s) < (i >= 3 ? 0.55 : 0.2)) continue;
                    int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                    int h = Math.abs(s) == 1 ? 4 : 5;
                    plan.set(bx, y + h, bz, BlockSpec.of(cloth[s == 0 ? 0 : 1]));          // stripes run along the wagon
                }
            }
            // the caravan's standard: a mast at the tail with a torn striped pennant still flying
            int mx = x + along.dx * 5, mz = z + along.dz * 5;
            for (int k = 2; k <= 10; k++) plan.set(mx, y + k, mz, (k == 10 ? BlockSpec.of("JUNGLE_FENCE") : BlockSpec.of("STRIPPED_JUNGLE_LOG", "axis=y")));
            for (int k = 1; k <= 4; k++) {
                for (int r = 0; r < 3 - (k > 2 ? 1 : 0); r++) {
                    if (Rand.u(salt + 4, k, r) < 0.2) continue;
                    plan.set(mx + side.dx * k, y + 9 - r, mz + side.dz * k, BlockSpec.of((r & 1) == 0 ? "ORANGE_WOOL" : "WHITE_WOOL"));
                }
            }
            plan.set(mx, y + 11, mz, BlockSpec.of("LIGHTNING_ROD", "facing=up,powered=false"));
            plan.set(x + along.dx * 3, y + 2, z + along.dz * 3, BlockSpec.of("CHEST", "facing=" + side.id() + ",type=single,waterlogged=false"));
        }
    }

    /** A wagon buried under the ridge: only the three awning hoops (and a strip of cloth) break the sand. */
    private void hoopsOnly(BlockPlan plan, Ground g, int x, int z, Dir along, long salt) {
        Dir side = along.cw(1);
        int y = g.top(x, z) + 1;
        for (int i : new int[]{0, 2, 4}) {
            for (int s = -1; s <= 1; s++) {
                int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                int h = Math.abs(s) == 1 ? 3 : 4;
                for (int k = 2; k <= h; k++) if (Math.abs(s) == 1 || k == h) plan.set(bx, y + k, bz, BlockSpec.of("JUNGLE_FENCE"));
            }
        }
        for (int i = 1; i <= 2; i++) plan.set(x + along.dx * i, y + 5, z + along.dz * i, BlockSpec.of("ORANGE_WOOL"));
    }

    /**
     * A torn striped awning slung from {@code topY} at ({@code x},{@code z}) down along {@code along} until it lies on
     * the sand, {@code width} wide toward {@code side}: stripes run with the fall, the lower edge and a few holes torn.
     */
    private void drape(BlockPlan plan, Ground g, int x, int z, Dir along, Dir side, int len, int width, int topY, long salt) {
        for (int s = 0; s < width; s++) {
            int prev = Integer.MIN_VALUE;
            String c = (s & 1) == 0 ? "ORANGE" : "WHITE";
            int tornFrom = len - 1 - (int) (Rand.u(salt, s) * 3);          // ragged lower edge
            for (int i = 0; i < len && i <= tornFrom; i++) {
                int bx = x + along.dx * i + side.dx * s, bz = z + along.dz * i + side.dz * s;
                int ground = g.top(bx, bz);
                int y = (int) Math.floor(topY - i * 1.15 - s * 0.35);
                if (y <= ground + 1) {
                    // lying on the sand: the rest of the strip is carpet
                    BlockSpec at = plan.get(bx, ground + 1, bz);
                    if (at == null || at.isAir()) plan.set(bx, ground + 1, bz, BlockSpec.of(c + "_CARPET"));
                    prev = ground + 1;
                    continue;
                }
                // hanging: one solid strip, filling the step down from the previous row so the sheet has no gaps
                int top = prev == Integer.MIN_VALUE ? y : Math.max(y, prev - 1);
                for (int yy = y; yy <= top; yy++) {
                    BlockSpec at = plan.get(bx, yy, bz);
                    if (at == null || at.isAir()) plan.set(bx, yy, bz, BlockSpec.of(c + "_WOOL"));
                }
                prev = y;
            }
        }
    }

    /** A wagon tipped on its side: the bed stands as a wall, two wheels up in the air, cargo spilled. */
    private void tipped(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        for (int i = 0; i < 6; i++) {
            for (int h = 1; h <= 3; h++) {
                plan.set(x + i, y + h, z, BlockSpec.of(h == 2 ? "STRIPPED_SPRUCE_LOG" : "SPRUCE_PLANKS", h == 2 ? "axis=x" : ""));
            }
            plan.set(x + i, y + 1, z + 1, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        }
        for (int i : new int[]{1, 4}) {
            plan.set(x + i, y + 4, z, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=bottom,open=false"));
            plan.set(x + i, y + 1, z - 1, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=south,half=bottom,open=true"));
        }
        Desert.cargo(plan, x + 1, y, z + 2, Dir.EAST, salt);
        plan.set(x + 5, y + 1, z + 3, BlockSpec.of("DECORATED_POT", "facing=west"));
    }

    /** All that shows of the third wagon: a tailboard edge and one wheel rim. */
    private void tail(BlockPlan plan, Ground g, int x, int z, long salt) {
        int y = g.top(x, z);
        for (int i = 0; i < 3; i++) plan.set(x + i, y + 1, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(x + 3, y + 1, z, BlockSpec.of("DARK_OAK_TRAPDOOR", "facing=north,half=bottom,open=true"));
        plan.set(x - 1, y + 1, z + 1, BlockSpec.of("BARREL", "facing=east,open=false"));
    }
}
