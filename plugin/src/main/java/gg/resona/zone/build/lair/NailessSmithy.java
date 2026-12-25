package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/** 쇠 없는 대장간 터: a smithy that lost every nail and hinge. The walls stand, what was held by iron lies where it fell. */
final class NailessSmithy extends Lair {
    NailessSmithy() {
        super("nailess_smithy", "rustwood", -580, -1124);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 27, G - 4, G + 34, 6));
        // the yard: cinders and flagstones trodden flat, dished towards the middle where it sleeps
        for (int x = cx - 28; x <= cx + 28; x++) {
            for (int z = cz - 28; z <= cz + 28; z++) {
                double e = Math.hypot(x - cx, z - cz) + 1.8 * Rand.patch(salt, x, z, 5);
                int t = g.top(x, z);
                if (e > 27) continue;
                int y = e < 21 ? G : (int) Math.round(G + (t - G) * (e - 21) / 6.0);
                for (int k = Math.min(t, y) - 1; k < y; k++) plan.set(x, k, z, BlockSpec.of("STONE"));
                for (int k = y + 1; k <= Math.max(t, y) + 3; k++) plan.set(x, k, z, BlockSpec.AIR);
                String m = e < 20.5 ? Den.blend(salt + 1, x, 0, z, 4.5, "BLACKSTONE", "TUFF", "GRAVEL", "COBBLESTONE", "COARSE_DIRT", "STONE_BRICKS")
                        : Rand.patch(salt + 2, x, z, 3) > 0 ? "COARSE_DIRT" : "PODZOL";
                plan.set(x, y, z, BlockSpec.of(m));
                if (e > 21.5 && Rand.u(salt + 3, x, z) < 0.2) plan.set(x, y + 1, z, BlockSpec.of(Rand.u(salt + 4, x, z) < 0.6 ? "LEAF_LITTER" : "DEAD_BUSH", Rand.u(salt + 4, x, z) < 0.6 ? "facing=north,segment_amount=3" : ""));
            }
        }
        wall(plan, cx, cz, G, salt);
        hearth(plan, cx, G + 1, cz - 17, salt);
        barn(plan, cx + 13, G + 1, cz + 9, salt);
        // empty racks, a grindstone frame without its stone, coal bins: whatever held no iron
        for (int i = 0; i < 4; i++) {
            int x = cx - 17, z = cz - 6 + i * 3;
            plan.set(x, G + 1, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(x, G + 2, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            if (i < 3) for (int k = 1; k < 3; k++) plan.set(x, G + 2, z + k, BlockSpec.of("SPRUCE_SLAB", "type=top"));
        }
        Props.firewood(plan, cx - 15, G + 1, cz + 10, Dir.SOUTH, 4, salt + 20);
        plan.set(cx + 15, G + 1, cz - 9, BlockSpec.of("COAL_BLOCK"));
        plan.set(cx + 16, G + 1, cz - 9, BlockSpec.of("COAL_BLOCK"));
        plan.set(cx + 15, G + 2, cz - 9, BlockSpec.of("COAL_BLOCK"));
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, G + 1, cz + 0.5, 0, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx + 0.5, G + 1, cz + 17.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("door", cx + 0.5, g.top(cx, cz + 30) + 1, cz + 30.5, 180, 0));
        return plan;
    }

    /** A yard wall in pieces: tall where the chimney held it, gone where the gate was. */
    private static void wall(BlockPlan plan, int cx, int cz, int G, long salt) {
        for (int deg = 0; deg < 720; deg++) {
            double a = Math.toRadians(deg / 2.0);
            double gate = Math.abs(Math.toDegrees(Math.atan2(Math.sin(a - Math.PI / 2), Math.cos(a - Math.PI / 2))));
            if (gate < 17) continue;
            int x = (int) Math.round(cx + Math.cos(a) * 20.4), z = (int) Math.round(cz + Math.sin(a) * 20.4);
            double h = 1.6 + 3.6 * (Rand.patch(salt + 5, Math.cos(a) * 20, Math.sin(a) * 20, 6) + 0.35) + (Math.sin(a) < -0.75 ? 2.5 : 0);
            for (int y = 1; y <= Math.min(7, Math.round(h)); y++) {
                String m = Den.blend(salt + 6, x, y * 1.6, z, 3, "COBBLED_DEEPSLATE", "COBBLESTONE", "STONE_BRICKS", "CRACKED_STONE_BRICKS", "BRICKS");
                plan.set(x, G + y, z, BlockSpec.of(m));
            }
            if (h < 1.2 && Rand.u(salt + 7, x, z) < 0.4) plan.set(x, G + 1, z, BlockSpec.of("COBBLESTONE_SLAB", "type=bottom"));
        }
    }

    /** The forge: brick hood and a chimney, and the block where the anvil stood. */
    private static void hearth(BlockPlan plan, int x0, int y, int z0, long salt) {
        for (int x = x0 - 4; x <= x0 + 4; x++) {
            for (int z = z0 - 2; z <= z0 + 1; z++) {
                boolean bed = Math.abs(x - x0) < 3 && z == z0 + 1;
                for (int k = 0; k < 9; k++) {
                    int w = k < 1 ? 4 : k < 4 ? (z == z0 + 1 ? 0 : 4) : k < 7 ? 7 - k + 1 : 1;
                    boolean open = k >= 1 && k < 4 && Math.abs(x - x0) < 3 && z >= z0;
                    if (Math.abs(x - x0) > w || open || w == 0) continue;
                    if (k >= 4 && z < z0 - 1) continue;
                    plan.set(x, y + k, z, BlockSpec.of(k == 0 && bed ? "BLACKSTONE" : Den.blend(salt + 8, x, y + k, z, 2.5, "BRICKS", "BRICKS", "COBBLESTONE", "STONE_BRICKS")));
                }
            }
        }
        for (int k = 9; k < 15; k++) {
            plan.set(x0, y + k, z0 - 1, BlockSpec.of("BRICKS"));
            plan.set(x0 + 1, y + k, z0 - 1, BlockSpec.of(k > 12 ? "BRICK_WALL" : "BRICKS"));
            if (k < 13) plan.set(x0, y + k, z0, BlockSpec.of("BRICKS"));
        }
        for (int x = x0 - 1; x <= x0 + 1; x++) plan.set(x, y + 1, z0, BlockSpec.of("COAL_BLOCK"));
        // the anvil's stump: polished on top, nothing on it
        plan.set(x0 + 5, y, z0 + 5, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=y"));
    }

    /** The barn beside it folded when its nails went: rafters flat on the ground like a hand of cards. */
    private static void barn(BlockPlan plan, int x0, int y, int z0, long salt) {
        for (int i = 0; i < 6; i++) {
            int z = z0 - 5 + i * 2;
            int len = 5 + (int) (Rand.u(salt + 9, i) * 3);
            for (int k = 0; k < len; k++) {
                int x = x0 - 1 + k, up = k > len - 3 && i % 2 == 0 ? 1 : 0;
                if (Math.hypot(x - (x0 - 13), z - (z0 - 9)) > 18.8) continue;
                if (up == 1) plan.set(x, y, z, BlockSpec.of("SPRUCE_PLANKS"));
                plan.set(x, y + up, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=x"));
                if (k % 2 == 0) plan.set(x, y, z + 1, BlockSpec.of("DARK_OAK_SLAB", "type=bottom"));
            }
        }
    }
}
