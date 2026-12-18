package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Cover;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 종 능선 전망대 (Toll Ridge Overlook, docs/WORLD.md §3.2): the end of the pilgrim road on the crater crest, where the
 * Hollow Deep and the undersides of the sky islands first come into view. A paved half-moon terrace juts north over
 * the inner slope on a buttressed retaining wall; a parapet runs round its rim, benches face the view, and a stone
 * bell frame with a small toll bell stands at its heart beside the pilgrims' cairn, where each traveller adds a stone.
 */
public final class TollRidgeOverlook implements SitePlanner {

    @Override
    public String site() {
        return "toll_ridge_overlook";
    }

    @Override
    public int version() {
        return 2;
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
        int bx = ctx.cx(), bz = ctx.cz();
        double cx = bx + 0.5, cz = bz + 0.5;
        int P = ctx.y;   // terrace level = plateau
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 20, P - 16, P + 14, 6));
        double R = 11.5;
        for (int x = bx - 14; x <= bx + 14; x++) {
            for (int z = bz - 14; z <= bz + 6; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double r = Math.hypot(dx, dz * (dz < 0 ? 1.0 : 2.2));   // a half moon flattened to the south
                if (r > R + 1) continue;
                int top = g.top(x, z);
                boolean rim = r > R;
                // retaining wall / fill under the terrace down to the ground
                for (int y = Math.min(top, P - 1); y < P; y++) {
                    double p = Rand.patch(salt, x, y, z, 2.5) + (P - y) * 0.12;
                    plan.set(x, y, z, BlockSpec.of(p > 0.6 ? "MOSSY_STONE_BRICKS" : p > -0.2 ? "STONE_BRICKS" : "CRACKED_STONE_BRICKS"));
                }
                for (int y = P + 1; y <= Math.max(P + 1, top + 1); y++) plan.set(x, y, z, BlockSpec.AIR);
                if (rim) {
                    plan.set(x, P, z, BlockSpec.of("STONE_BRICKS"));
                    if (dz < 2) plan.set(x, P + 1, z, BlockSpec.of(((x + z) & 3) == 0 ? "CHISELED_STONE_BRICKS" : "STONE_BRICK_WALL"));
                    continue;
                }
                // paving: concentric courses of stone bricks, mossy at the edges, a ring of polished andesite
                double rr = Math.hypot(dx, dz);
                String m;
                if (Math.abs(rr - 4.5) < 0.6) m = "POLISHED_ANDESITE";
                else if (rr < 1.2) m = "CHISELED_STONE_BRICKS";
                else {
                    double p = Rand.patch(salt + 1, x, z, 2.2) + rr * 0.06;
                    m = p > 0.7 ? "MOSSY_STONE_BRICKS" : p > 0.45 ? "CRACKED_STONE_BRICKS" : "STONE_BRICKS";
                }
                plan.set(x, P, z, BlockSpec.of(m));
            }
        }
        // buttresses on the north face every 6 blocks of the arc
        for (int i = 0; i < 5; i++) {
            double a = Math.toRadians(205 + i * 32.5);
            int x = (int) Math.floor(cx + Math.cos(a) * (R + 1.5)), z = (int) Math.floor(cz + Math.sin(a) * (R + 1.5));
            int top = g.top(x, z);
            for (int y = top; y <= P; y++) {
                int dy = P - y;
                plan.set(x, y, z, BlockSpec.of(dy > 3 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS"));
            }
            Dir out = Dir.of(Math.cos(a), Math.sin(a));
            plan.set(x, P + 1, z, BlockSpec.of("STONE_BRICK_STAIRS", "facing=" + out.opposite().id() + ",half=bottom,shape=straight"));
            plan.set(x + out.dx, top + 1, z + out.dz, BlockSpec.of("STONE_BRICK_STAIRS", "facing=" + out.opposite().id() + ",half=bottom,shape=straight"));
            for (int y = top + 1; y < P - 2; y++) plan.set(x + out.dx, y, z + out.dz, BlockSpec.of("STONE_BRICKS"));
        }
        // the belfry: four piers with round-headed openings, a spruce pyramid roof and a copper finial, tall enough to
        // stand on the skyline above the crest when seen from the fields; the toll bell hangs in its lantern
        int fx = bx, fz = bz - 3;
        belfry(plan, fx, P, fz, salt + 4);
        Sculpture s = new Sculpture();
        Megaliths.cairn(s, "rock", cx + 5.5, P + 1, cz + 1.5, 4.2, 1.8, salt + 5);
        Voxelizer.Result vox = Voxelizer.voxelize(s, Rocks.skin(SingingStones.MENHIR, P + 1, salt + 6, null, "rock"), plan,
                new Voxelizer.Options(1.6, Set.of(), P + 1));
        int ty = P + 1;
        while (vox.solid(bx + 5, ty, bz + 1)) ty++;
        plan.set(bx + 5, ty, bz + 1, BlockSpec.of("WHITE_CANDLE", "candles=4,lit=true"));
        // benches looking north over the deep, lanterns on the parapet ends, a lamp at the road head
        Props.bench(plan, bx - 6, P + 1, bz - 7, Dir.NORTH, Dir.EAST, 3, "SPRUCE");
        Props.bench(plan, bx + 4, P + 1, bz - 7, Dir.NORTH, Dir.EAST, 3, "SPRUCE");
        for (int sx : new int[]{-11, 11}) {
            int x = bx + sx, z = bz + 1;
            plan.set(x, P + 1, z, BlockSpec.of("CHISELED_STONE_BRICKS"));
            plan.set(x, P + 2, z, BlockSpec.of("LANTERN", "hanging=false"));
        }
        Props.lampPost(plan, bx - 3, g.top(bx - 3, bz + 9) + 1, bz + 9, Dir.EAST, "SPRUCE");
        Props.lampPost(plan, bx + 4, g.top(bx + 4, bz + 9) + 1, bz + 9, Dir.WEST, "SPRUCE");
        // steps down from the terrace to the road where the ground is lower
        for (int x = bx - 2; x <= bx + 2; x++) {
            for (int z = bz + 6; z <= bz + 12; z++) {
                int top = g.top(x, z);
                if (top < P - 1) plan.set(x, top + 1, z, BlockSpec.of("STONE_BRICK_STAIRS", "facing=north,half=bottom,shape=straight"));
            }
        }
        for (int x = bx - 20; x <= bx + 20; x++) {
            for (int z = bz - 20; z <= bz + 20; z++) {
                if (Math.hypot(x - bx, z - bz) > 20 || plan.get(x, g.top(x, z), z) != null) continue;
                Cover.column(plan, g, x, z, Cover.KNOLL, salt + 7);
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx, P + 1, cz - 8, 180, 5));
        plan.anchor(new BlockPlan.Anchor("approach", cx, g.top(bx, bz + 40) + 2, cz + 40, 180, -4));
        return plan;
    }

    private static void belfry(BlockPlan plan, int fx, int P, int fz, long salt) {
        int top = P + 8;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                int x = fx + dx, z = fz + dz;
                if (corner) {
                    for (int y = P + 1; y < top; y++) {
                        double p = Rand.patch(salt, x, y, z, 2) - (y - P) * 0.14;
                        plan.set(x, y, z, BlockSpec.of(y == P + 1 ? "CHISELED_STONE_BRICKS" : p > 0.35 ? "MOSSY_STONE_BRICKS" : "STONE_BRICKS"));
                    }
                } else if (edge) {
                    // round-headed opening: upside-down stairs springing from the piers, a keystone in the middle
                    Dir out = Math.abs(dx) == 2 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                    boolean nextToPier = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                    if (nextToPier) {
                        Dir toward = Math.abs(dx) == 2 ? (dz > 0 ? Dir.SOUTH : Dir.NORTH) : (dx > 0 ? Dir.EAST : Dir.WEST);
                        plan.set(x, top - 2, z, BlockSpec.of("STONE_BRICK_STAIRS", "facing=" + toward.opposite().id() + ",half=top,shape=straight"));
                    } else {
                        plan.set(x, top - 2, z, BlockSpec.of("STONE_BRICK_SLAB", "type=top"));
                    }
                    plan.set(x, top - 1, z, BlockSpec.of("STONE_BRICKS"));
                    if (out != null) plan.set(x, P + 1, z, BlockSpec.AIR);
                }
                plan.set(x, top, z, BlockSpec.of(edge ? "STONE_BRICKS" : "SPRUCE_PLANKS"));
            }
        }
        // cornice
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) != 3 && Math.abs(dz) != 3) continue;
                Dir out = Math.abs(dx) == 3 ? (dx > 0 ? Dir.EAST : Dir.WEST) : (dz > 0 ? Dir.SOUTH : Dir.NORTH);
                boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                plan.set(fx + dx, top, fz + dz, corner ? BlockSpec.of("STONE_BRICK_SLAB", "type=top")
                        : BlockSpec.of("STONE_BRICK_STAIRS", "facing=" + out.opposite().id() + ",half=top,shape=straight"));
            }
        }
        // pyramid roof in spruce shingles, three courses, then a copper finial
        for (int k = 0; k < 3; k++) {
            int r = 3 - k, y = top + 1 + k;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = fx + dx, z = fz + dz;
                    boolean rimX = Math.abs(dx) == r, rimZ = Math.abs(dz) == r;
                    if (!rimX && !rimZ) {
                        plan.set(x, y, z, BlockSpec.of("SPRUCE_PLANKS"));
                        continue;
                    }
                    String shape = "straight";
                    Dir face;
                    if (rimX && rimZ) {
                        face = dz < 0 ? Dir.SOUTH : Dir.NORTH;
                        shape = (dx < 0) == (dz < 0) ? "outer_left" : "outer_right";
                        if (dz > 0) shape = dx < 0 ? "outer_right" : "outer_left";
                    } else if (rimX) {
                        face = dx < 0 ? Dir.EAST : Dir.WEST;
                    } else {
                        face = dz < 0 ? Dir.SOUTH : Dir.NORTH;
                    }
                    plan.set(x, y, z, BlockSpec.of("SPRUCE_STAIRS", "facing=" + face.id() + ",half=bottom,shape=" + shape));
                }
            }
        }
        plan.set(fx, top + 4, fz, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
        plan.set(fx, top + 4, fz, BlockSpec.of("CHISELED_STONE_BRICKS"));
        plan.set(fx, top + 5, fz, BlockSpec.of("WAXED_OXIDIZED_LIGHTNING_ROD", "facing=up"));
        // the bell under a beam, a hidden light in the lantern so the belfry glows from the road at night
        for (int dx = -1; dx <= 1; dx++) plan.set(fx + dx, top - 1, fz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
        plan.set(fx, top - 2, fz, BlockSpec.of("BELL", "attachment=ceiling,facing=north"));
        plan.set(fx, P + 3, fz, BlockSpec.of("LIGHT", "level=12"));
        plan.set(fx, top + 1, fz, BlockSpec.of("SPRUCE_PLANKS"));
    }
}
