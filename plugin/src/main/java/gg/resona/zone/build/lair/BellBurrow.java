package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/** 방울 굴: a burrow in old ice, hung with everything that ever rang nearby. Helmets lie in pellets before it. */
final class BellBurrow extends Lair {
    BellBurrow() {
        super("bell_burrow", "hushed_tundra", 608, -1720);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 36, G - 6, G + 24, 5));
        Den d = new Den(plan, g, cx, cz, G - 7, 18.5, 14, 3, salt);
        Den.Paint ice = (x, y, z, s) -> Den.blend(salt + 10, x, y * 1.5, z, 5, "BLUE_ICE", "PACKED_ICE", "PACKED_ICE", "SNOW_BLOCK", "TUFF");
        d.dig((x, y, z, s) -> s > 0.8 ? "PACKED_ICE" : Den.blend(salt + 11, x, 0, z, 6, "SNOW_BLOCK", "SNOW_BLOCK", "TUFF", "ANDESITE"), ice, (x, y, z, s) -> "SNOW_BLOCK");
        d.hole(cx + 3, cz - 4, 2.4);
        int[] end = d.way(-0.3, 1, 3, 7, 1.8, (x, y, z, s) -> Den.blend(salt + 12, x, 0, z, 3, "TUFF", "ANDESITE", "SNOW_BLOCK"), ice, "ANDESITE_SLAB");
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 18; z <= cz + 18; z++) {
                double s = d.share(x, z), u = Rand.u(salt + 13, x, z);
                if (s > 0.97) continue;
                if (u < 0.05) d.hang(x, z, 2 + (int) (Rand.u(salt + 14, x, z) * 4), BlockSpec.of("IRON_CHAIN", "axis=y"), BlockSpec.of("BELL", "attachment=ceiling,facing=north,powered=false"));
                else if (u < 0.085) d.hang(x, z, 1 + (int) (Rand.u(salt + 14, x, z) * 3), BlockSpec.of("IRON_CHAIN", "axis=y"), BlockSpec.of("LANTERN", "hanging=true"));
                else if (u > 0.93 && s > 0.6) d.hang(x, z, 2, BlockSpec.of("PACKED_ICE"), BlockSpec.of("ICE"));
            }
        }
        d.glow(6, 11);
        // the nest: sticks and stolen cloth against the far wall
        for (int x = cx - 5; x <= cx + 5; x++) {
            for (int z = cz - 17; z <= cz - 11; z++) {
                double e = Math.hypot((x - cx) / 5.2, (z - cz + 14.5) / 3.2);
                if (e > 1 || !d.inside(x, z)) continue;
                plan.set(x, d.floor + 1, z, BlockSpec.of(e > 0.7 ? "SPRUCE_WOOD" : "BROWN_WOOL", e > 0.7 ? (Math.abs(x - cx) > 3 ? "axis=z" : "axis=x") : ""));
                if (e > 0.82 && Rand.u(salt + 15, x, z) < 0.5) plan.set(x, d.floor + 2, z, BlockSpec.of("SPRUCE_SLAB", "type=bottom"));
            }
        }
        // pellets: felt, bone and somebody's helmet
        for (int i = 0; i < 7; i++) {
            int x = end[0] + (int) Math.round(-6 + 12 * Rand.u(salt + 16, i)), z = end[2] + 4 + (int) (Rand.u(salt + 17, i) * 8), y = g.top(x, z) + 1;
            if (Math.abs(x - end[0]) < 3) x += x < end[0] ? -3 : 3;
            y = g.top(x, z) + 1;
            plan.set(x, y, z, BlockSpec.of(i % 2 == 0 ? "GRAY_WOOL" : "BONE_BLOCK", i % 2 == 0 ? "" : "axis=x"));
            plan.set(x + 1, g.top(x + 1, z) + 1, z, BlockSpec.of("GRAY_WOOL"));
            plan.set(x, y + 1, z, i % 3 == 0 ? BlockSpec.of("CAULDRON") : BlockSpec.of("GRAY_CARPET"));
        }
        Frost.drift(plan, g, end[0] - 9, end[2] + 2, Dir.WEST, Dir.SOUTH, 7, 2, salt + 18);
        d.anchors(end[0], end[2], Math.hypot(end[0] - cx, end[2] - cz) + 3);
        return plan;
    }
}
