package gg.resona.zone.build.fields;

import gg.resona.zone.build.kit.Waysides;
import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Trees;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 순례자 문 (Pilgrim Arch): where the pilgrim road leaves Lumen Harbor's outskirts and enters the Whispering Fields. Two
 * tapering stone piers carry a timber lintel under a little thatch hood; the lintel ends curl into copper ram's horns
 * (the region's emblem, after the Bellowing Ram), copper lanterns hang under it on chains, and ribbon banners flutter
 * on both faces. Low fence wings, flower shrubs and a mossy milestone at the foot of the piers tie it into the meadow.
 */
public final class PilgrimArch implements SitePlanner {

    @Override
    public String site() {
        return "fields_pilgrim_arch";
    }

    @Override
    public int version() {
        return 5;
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
        int z = ctx.cz();
        // road centre on this row (smallest road distance)
        int rx = ctx.cx();
        double best = Double.MAX_VALUE;
        for (int x = ctx.cx() - 12; x <= ctx.cx() + 12; x++) {
            Ground.Col c = g.col(x, z);
            if (c.roadClass() > 0 && c.roadD() < best) {
                best = c.roadD();
                rx = x;
            }
        }
        int xl = rx - 5, xr = rx + 5;
        int y0 = Math.min(g.top(xl, z), g.top(xr, z));
        int Y = Math.max(g.top(xl, z), g.top(xr, z)) + 1;
        plan.sweep(BlockPlan.SweepOp.rect(rx - 12, z - 6, rx + 12, z + 6, y0 - 1, Y + 12, 5));
        // piers: 2x2, battered foot, mossy to clean upward, chiselled cap and a slab crown
        for (int px : new int[]{xl - 1, xr}) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    int x = px + dx, zz = z + dz;
                    int top = g.top(x, zz);
                    for (int y = top; y <= Y + 6; y++) {
                        double p = Rand.patch(salt, x, y, zz, 2) - (y - Y) * 0.3;
                        String m = y >= Y + 6 ? "CHISELED_STONE_BRICKS" : p > 0.4 ? "MOSSY_STONE_BRICKS" : p > -0.3 ? "STONE_BRICKS" : "CRACKED_STONE_BRICKS";
                        plan.set(x, y, zz, BlockSpec.of(m));
                    }
                    plan.set(x, Y + 7, zz, BlockSpec.of("STONE_BRICK_SLAB", "type=bottom"));
                }
            }
            // battered foot: stairs round the outside of the base
            int outX = px == xl - 1 ? px - 1 : px + 2;
            Dir away = px == xl - 1 ? Dir.WEST : Dir.EAST;
            for (int dz = 0; dz <= 1; dz++) plan.set(outX, g.top(outX, z + dz) + 1, z + dz,
                    BlockSpec.of("MOSSY_STONE_BRICK_STAIRS", "facing=" + away.opposite().id() + ",half=bottom,shape=straight"));
            for (int dx = 0; dx <= 1; dx++) {
                plan.set(px + dx, g.top(px + dx, z - 1) + 1, z - 1, BlockSpec.of("STONE_BRICK_STAIRS", "facing=south,half=bottom,shape=straight"));
                plan.set(px + dx, g.top(px + dx, z + 2) + 1, z + 2, BlockSpec.of("STONE_BRICK_STAIRS", "facing=north,half=bottom,shape=straight"));
            }
        }
        // lintel: two logs deep, with braces, a thatch hood over it
        for (int x = xl - 2; x <= xr + 2; x++) {
            for (int dz = 0; dz <= 1; dz++) plan.set(x, Y + 5, z + dz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
            plan.set(x, Y + 6, z - 1, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=south,half=bottom,shape=straight"));
            plan.set(x, Y + 6, z + 2, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=north,half=bottom,shape=straight"));
            if (x > xl - 1 && x < xr) {
                plan.set(x, Y + 6, z, BlockSpec.of("HAY_BLOCK", "axis=x"));
                plan.set(x, Y + 6, z + 1, BlockSpec.of("HAY_BLOCK", "axis=x"));
                plan.set(x, Y + 7, z, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=south,half=bottom,shape=straight"));
                plan.set(x, Y + 7, z + 1, BlockSpec.of("BAMBOO_MOSAIC_STAIRS", "facing=north,half=bottom,shape=straight"));
            }
        }
        for (int dz = 0; dz <= 1; dz++) {
            plan.set(xl + 1, Y + 4, z + dz, BlockSpec.of("SPRUCE_STAIRS", "facing=west,half=top,shape=straight"));
            plan.set(xr - 1, Y + 4, z + dz, BlockSpec.of("SPRUCE_STAIRS", "facing=east,half=top,shape=straight"));
        }
        // lintel ends: a sloped copper horn-tip cap on each log end, a short curl tucked under it
        // and a hanging lantern below (attached to the lintel, nothing floats)
        for (int sd = -1; sd <= 1; sd += 2) {
            int ex = sd < 0 ? xl - 3 : xr + 3;
            String in = sd < 0 ? "east" : "west";
            for (int dz = 0; dz <= 1; dz++) {
                plan.set(ex, Y + 5, z + dz, BlockSpec.of("WAXED_OXIDIZED_CUT_COPPER_STAIRS", "facing=" + in + ",half=bottom,shape=straight"));
                plan.set(ex - sd, Y + 4, z + dz, BlockSpec.of("WAXED_WEATHERED_CUT_COPPER_STAIRS", "facing=" + in + ",half=top,shape=straight"));
            }
            plan.set(ex, Y + 4, z, BlockSpec.of("WAXED_WEATHERED_COPPER_CHAIN", "axis=y"));
            plan.set(ex, Y + 3, z, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=true"));
        }
        // lanterns, banners on both faces
        for (int sx : new int[]{-2, 2}) {
            plan.set(rx + sx, Y + 4, z, BlockSpec.of("WAXED_WEATHERED_COPPER_CHAIN", "axis=y"));
            plan.set(rx + sx, Y + 3, z, BlockSpec.of("WAXED_WEATHERED_COPPER_LANTERN", "hanging=true"));
        }
        // banners hang on the lintel faces (a wall banner needs a block behind it, the LIGHT below is not one)
        plan.set(rx, Y + 5, z - 1, BlockSpec.of("YELLOW_WALL_BANNER", "facing=north"));
        plan.set(rx, Y + 5, z + 2, BlockSpec.of("LIGHT_BLUE_WALL_BANNER", "facing=south"));
        plan.set(rx, Y + 4, z, BlockSpec.of("LIGHT", "level=12"));
        // fence wings curving away, shrubs, milestone
        for (int sd = -1; sd <= 1; sd += 2) {
            for (int i = 0; i < 6; i++) {
                int x = (sd < 0 ? xl - 2 : xr + 2) + sd * i, zz = z + (i * i) / 9;
                plan.set(x, g.top(x, zz) + 1, zz, BlockSpec.of("SPRUCE_FENCE"));
            }
            int sx = sd < 0 ? xl - 3 : xr + 3;
            Trees.shrub(plan, sx, g.top(sx, z - 2), z - 2, 1.3, "FLOWERING_AZALEA_LEAVES", salt + 10 + sd);
            Trees.shrub(plan, sx + sd * 3, g.top(sx + sd * 3, z + 3), z + 3, 1.1, "AZALEA_LEAVES", salt + 20 + sd);
        }
        Sculpture s = new Sculpture();
        Megaliths.standing(s, "rock", xr + 2.5, g.top(xr + 2, z - 4) + 1, z - 3.5, 90, 2.6, 1.6, 1.0, 3, 0, 0, salt + 30);
        Voxelizer.voxelize(s, Rocks.skin(SingingStones.MENHIR, g.top(xr + 2, z - 4) + 1, salt + 31, null, "rock"), plan,
                new Voxelizer.Options(1.6, Set.of(), y0 - 2));
        Props.stoneLantern(plan, xl - 2, g.top(xl - 2, z - 3) + 1, z - 3, salt + 32);
        plan.anchor(new BlockPlan.Anchor("view", rx + 0.5, g.top(rx, z + 45) + 2, z + 45.5, 180, -6));
        Waysides.build(plan, ctx, Waysides.FIELDS, salt + 7000);
        return plan;
    }
}
