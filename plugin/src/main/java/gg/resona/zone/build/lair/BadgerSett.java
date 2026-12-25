package gg.resona.zone.build.lair;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/** 밭갈이의 흙굴: a wide earth den under an abandoned field whose furrows run every way but straight. */
final class BadgerSett extends Lair {
    BadgerSett() {
        super("badger_sett", "whispering_fields", -244, -712);
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        int cx = ctx.cx(), cz = ctx.cz(), G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 40, G - 6, G + 24, 5));
        Den d = new Den(plan, g, cx, cz, G - 15, 18, 10.5, 4, salt);
        Den.Paint earth = (x, y, z, s) -> Den.blend(salt + 10, x, y, z, 4, "PACKED_MUD", "ROOTED_DIRT", "DIRT", "COARSE_DIRT");
        d.dig((x, y, z, s) -> Den.blend(salt + 11, x, 0, z, 5, "COARSE_DIRT", "DIRT", "COARSE_DIRT", "PACKED_MUD", "ROOTED_DIRT"), earth,
                (x, y, z, s) -> "GRASS_BLOCK");
        // where it broke through once: daylight, and the earth that fell in
        d.hole(cx - 5, cz - 6, 3.6);
        int[] end = d.way(0.35, 1, 2.6, 6, 1.3, (x, y, z, s) -> Den.blend(salt + 12, x, 0, z, 3, "COARSE_DIRT", "DIRT", "PACKED_MUD"), earth, "MUD_BRICK_SLAB");
        for (int x = cx - 17; x <= cx + 17; x++) {
            for (int z = cz - 17; z <= cz + 17; z++) {
                double s = d.share(x, z);
                if (s < 0.96 && Rand.u(salt + 13, x, z) < 0.13) {
                    int len = 1 + (int) (Rand.u(salt + 14, x, z) * 2.2);
                    d.hang(x, z, len, BlockSpec.of("OAK_LOG", "axis=y"), BlockSpec.of("HANGING_ROOTS"));
                }
                if (s > 0.86 && s < 0.97 && Rand.u(salt + 15, x, z) < 0.12) plan.set(x, d.floor + 1, z, BlockSpec.of(Rand.u(salt + 16, x, z) < 0.5 ? "ROOTED_DIRT" : "COARSE_DIRT"));
            }
        }
        // what it dragged down with it: planks, a wheel of hay, bones along the wall
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(20 + 37 * i);
            int x = (int) Math.round(cx + Math.cos(a) * 15.2), z = (int) Math.round(cz + Math.sin(a) * 15.2);
            if (!d.inside(x, z) || Math.hypot(x - (cx + 6), z - (cz + 16)) < 6) continue;
            String[] junk = {"HAY_BLOCK", "OAK_FENCE", "BONE_BLOCK", "BARREL"};
            String m = junk[i % junk.length];
            plan.set(x, d.floor + 1, z, m.equals("BARREL") ? BlockSpec.of(m, "facing=east,open=true") : m.equals("OAK_FENCE") ? BlockSpec.of(m) : BlockSpec.of(m, i % 2 == 0 ? "axis=x" : "axis=z"));
        }
        d.glow(6, 13);
        field(plan, g, d, cx, cz, salt, end);
        d.anchors(end[0], end[2], Math.hypot(end[0] - cx, end[2] - cz) + 3);
        return plan;
    }

    /** The field over it: patches ploughed at odds with each other, rails kicked over, a scarecrow face down. */
    private static void field(BlockPlan plan, Ground g, Den d, int cx, int cz, long salt, int[] end) {
        for (int x = cx - 34; x <= cx + 34; x++) {
            for (int z = cz - 34; z <= cz + 34; z++) {
                double e = Math.max(Math.abs(x - cx), Math.abs(z - cz)) + 2.5 * Rand.patch(salt + 30, x, z, 6);
                int y = g.top(x, z);
                if (e > 32 || g.wet(x, z) || plan.get(x, y, z) != null && !"GRASS_BLOCK".equals(plan.get(x, y, z).material())) continue;
                if (plan.get(x, y + 1, z) != null) continue;
                // each patch has its own direction; the badger turned the field three times
                int patch = (int) Math.floor((Rand.patch(salt + 31, x, z, 15) + 1) * 2.5);
                double a = Math.toRadians(new double[]{8, 62, 131, 95, 27, 160}[Math.min(5, patch)]);
                int row = Math.floorMod((int) Math.floor(x * Math.cos(a) + z * Math.sin(a)), 4);
                String m = row == 0 ? "MUD" : row == 1 || row == 3 ? "COARSE_DIRT" : Rand.patch(salt + 32, x, z, 4) > 0.1 ? "GRASS_BLOCK" : "ROOTED_DIRT";
                plan.set(x, y, z, BlockSpec.of(m));
                if (m.equals("GRASS_BLOCK") && Rand.u(salt + 33, x, z) < 0.35) plan.set(x, y + 1, z, BlockSpec.of(Rand.u(salt + 34, x, z) < 0.6 ? "SHORT_GRASS" : "FERN"));
                if (m.equals("ROOTED_DIRT") && Rand.u(salt + 35, x, z) < 0.06) plan.set(x, y + 1, z, BlockSpec.of("DEAD_BUSH"));
            }
        }
        for (int i = 0; i < 132; i++) {                                   // the fence, mostly down
            int side = i / 33, k = i % 33 * 2 - 32;
            int x = cx + (side == 0 ? k : side == 1 ? 33 : side == 2 ? -k : -33), z = cz + (side == 0 ? -33 : side == 1 ? k : side == 2 ? 33 : -k);
            if (Math.hypot(x - end[0], z - end[2]) < 7 || Rand.patch(salt + 40, i, 0, 5) < -0.15) continue;
            int y = g.top(x, z);
            if (plan.get(x, y + 1, z) != null) continue;
            boolean up = Rand.patch(salt + 41, i, 0, 4) > 0.1;
            boolean alongX = side % 2 == 0;
            for (int s = 0; s < 2; s++) {
                int px = x + (alongX ? s : 0), pz = z + (alongX ? 0 : s), py = g.top(px, pz);
                if (up) plan.set(px, py + 1, pz, BlockSpec.of("OAK_FENCE"));
                else if (s == 0) plan.set(px, py + 1, pz, BlockSpec.of("STRIPPED_OAK_LOG", alongX ? "axis=z" : "axis=x"));
            }
        }
        int hx = cx + 20, hz = cz - 18;
        Props.cart(plan, hx, g.top(hx, hz) + 1, hz, Dir.EAST, true);
        int sx = cx - 21, sz = cz + 14;
        Props.scarecrow(plan, sx, g.top(sx, sz) + 1, sz, Dir.SOUTH, Dir.EAST, salt + 42);
    }
}
