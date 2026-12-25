package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/** 밑구름의 굴: a hollow in the belly of a sky island. A stair winds down to it from the top; the walls are whole, so nobody falls. */
final class WetHollow extends Lair {
    WetHollow() {
        super("wet_hollow", "fallen_belfry", 990, -1810);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = Ground.sky(ctx.model);
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), top = g.top(cx, cz);
        Den d = new Den(plan, g, cx, cz, top - 27, 19, 14, 3, salt);
        Den.Paint wall = (x, y, z, s) -> Den.blend(salt + 10, x, y * 1.5, z, 5, "CALCITE", "TUFF", "TUFF", "PRISMARINE", "STONE");
        // the belly: rock round the room wherever the island is thinner than it
        for (int x = cx - 24; x <= cx + 24; x++) {
            for (int z = cz - 24; z <= cz + 24; z++) {
                double r = Math.hypot(x - cx, z - cz), w = d.wall(x, z) + 4;
                if (r > w) continue;
                int down = (int) Math.round(9 * Math.sqrt(1 - r * r / (w * w)) + 2 + 1.5 * Rand.patch(salt + 11, x, z, 3));
                for (int y = d.floor - down; y < d.floor; y++) plan.set(x, y, z, BlockSpec.of(wall.at(x, y, z, 1)));
                if (r >= d.wall(x, z)) for (int y = d.floor; y <= d.floor + 9; y++) plan.set(x, y, z, BlockSpec.of(wall.at(x, y, z, 1)));
            }
        }
        d.dig((x, y, z, s) -> Den.blend(salt + 12, x, 0, z, 5, "DARK_PRISMARINE", "TUFF", "POLISHED_TUFF", "PRISMARINE_BRICKS", "TUFF_BRICKS"), wall, wall);
        for (int x = cx - 18; x <= cx + 18; x++) {
            for (int z = cz - 18; z <= cz + 18; z++) {
                double u = Rand.u(salt + 13, x, z);
                if (d.share(x, z) > 0.96) continue;
                if (u < 0.05) d.hang(x, z, 1 + (int) (Rand.u(salt + 14, x, z) * 3), BlockSpec.of("CALCITE"), BlockSpec.of("POINTED_DRIPSTONE", "thickness=tip,vertical_direction=down,waterlogged=false"));
                else if (u < 0.07) d.hang(x, z, 1, BlockSpec.of("SEA_LANTERN"), BlockSpec.of("SEA_LANTERN"));
            }
        }
        d.glow(6, 13);
        // windows: slits too narrow to leave by, with sky behind them
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(60 + 27 * i);
            for (double r = d.r - 2; r < d.r + 8; r += 0.4) {
                int x = (int) Math.floor(cx + 0.5 + Math.cos(a) * r), z = (int) Math.floor(cz + 0.5 + Math.sin(a) * r);
                if (d.inside(x, z)) continue;
                boolean pane = r < d.wall(x, z) + 1.6;
                for (int y = d.floor + 3; y <= d.floor + 6; y++) if (pane || plan.get(x, y, z) != null) plan.set(x, y, z, pane ? BlockSpec.of("LIGHT_BLUE_STAINED_GLASS") : BlockSpec.AIR);
            }
        }
        int[] up = stair(plan, g, d, cx, cz, wall, salt);
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, d.floor + 1, cz + 0.5, Props.yaw(1, 0), 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx + 0.5 + d.r - 3, d.floor + 1, cz + 0.5, Props.yaw(-1, 0), 0));
        plan.anchor(new BlockPlan.Anchor("door", up[0] + 0.5, up[1] + 1, up[2] + 0.5, Props.yaw(-1, 0), 0));
        return plan;
    }

    /** A winding stair in a shaft of its own beside the room. */
    private static int[] stair(BlockPlan plan, Ground g, Den d, int cx, int cz, Den.Paint wall, long salt) {
        int sx = cx + (int) d.r + 6, sz = cz, top = g.top(sx, sz);
        double turns = Math.PI * 2 / 11;                                     // eleven blocks of height a turn
        for (int x = sx - 7; x <= sx + 7; x++) {
            for (int z = sz - 7; z <= sz + 7; z++) {
                double r = Math.hypot(x - sx, z - sz);
                if (r > 6.6) continue;
                double a = Math.atan2(z - sz, x - sx);
                for (int y = d.floor - 2; y <= top + 3; y++) {
                    if (r < 5) {
                        // the ribbon starts at the room's side (west) and climbs clockwise
                        double off = ((y - d.floor) * turns + Math.PI - a) / (Math.PI * 2);
                        double near = (off - Math.round(off)) * 11;          // blocks this cell lies above the tread
                        boolean tread = near > -1 && near <= 0;
                        boolean core = r < 1.3;
                        if (y <= d.floor) plan.set(x, y, z, BlockSpec.of("POLISHED_TUFF"));
                        else if (y > top) plan.set(x, y, z, BlockSpec.AIR);
                        else if (core) plan.set(x, y, z, BlockSpec.of(y % 6 == 0 ? "SEA_LANTERN" : "TUFF_BRICKS"));
                        else if (tread) plan.set(x, y, z, near > -0.5 ? BlockSpec.of("TUFF_BRICKS") : BlockSpec.of("TUFF_BRICK_SLAB", "type=bottom"));
                        else plan.set(x, y, z, BlockSpec.AIR);
                    } else if (y <= top) plan.set(x, y, z, BlockSpec.of(wall.at(x, y, z, 1)));
                }
            }
        }
        for (double r = d.r - 2; r < d.r + 6; r += 0.4) {                    // the doorway between them
            for (int w = -1; w <= 1; w++) {
                int x = (int) Math.floor(cx + 0.5 + r), z = cz + w;
                if (d.inside(x, z) || Math.hypot(x - sx, z - sz) < 4.4) continue;
                plan.set(x, d.floor, z, BlockSpec.of("POLISHED_TUFF"));
                for (int y = d.floor + 1; y <= d.floor + 4; y++) plan.set(x, y, z, BlockSpec.AIR);
            }
        }
        // a low curb up on the grass, open where the ribbon comes out
        double out = (top - d.floor) * turns + Math.PI;
        for (int deg = 0; deg < 360; deg += 4) {
            double a = Math.toRadians(deg), off = Math.abs(Math.IEEEremainder(a - out, Math.PI * 2));
            if (off < 0.55) continue;
            int x = (int) Math.round(sx + Math.cos(a) * 5.6), z = (int) Math.round(sz + Math.sin(a) * 5.6);
            plan.set(x, g.top(x, z) + 1, z, BlockSpec.of("TUFF_BRICK_WALL"));
        }
        int ex = (int) Math.round(sx + Math.cos(out) * 8), ez = (int) Math.round(sz + Math.sin(out) * 8);
        return new int[]{ex, g.top(ex, ez), ez};
    }
}
