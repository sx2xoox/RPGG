package gg.resona.zone.build.fields;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.Set;

/**
 * 들판의 균열 흔적 (Fields Rift Scar, docs/WORLD.md §3.2): where a rift tore the meadow. A jagged fissure runs through a
 * ragged oval of scorched ground that grades from crying obsidian at the lips through obsidian and blackstone to tuff
 * and dead coarse earth, then frayed grass. Clods of turf and rock torn out of it hang in the air above in a loose
 * rising spiral, roots dangling from their undersides; the smallest float highest. Violet light glows in the fissure
 * at night.
 */
public final class RiftScar implements SitePlanner {

    @Override
    public String site() {
        return "fields_rift_scar";
    }

    @Override
    public int version() {
        return 1;
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y;
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 18, G - 4, G + 20, 6));
        double ax = Math.cos(Math.toRadians(32)), az = Math.sin(Math.toRadians(32));   // fissure axis
        for (int x = (int) cx - 18; x <= cx + 18; x++) {
            for (int z = (int) cz - 18; z <= cz + 18; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double along = dx * ax + dz * az, across = -dx * az + dz * ax;
                double oval = Math.hypot(along / 1.35, across) / 10.5 + 0.22 * Rand.patch(salt, x, z, 3.5);
                if (oval > 1.25) continue;
                int top = g.top(x, z);
                double fis = Math.abs(across + 1.4 * Math.sin(along * 0.45) + 0.6 * Rand.patch(salt + 1, along, 0, 0, 2)) - (1.6 - Math.abs(along) * 0.09);
                if (fis < 0 && Math.abs(along) < 13) {
                    int depth = 2 + (int) Math.round(2 * (1 - Math.abs(along) / 13.0));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.3 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    if (Rand.u(salt + 3, x, z) < 0.18) plan.set(x, top - depth + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up"));
                    continue;
                }
                String m;
                double k = Math.min(oval, fis < 1.2 ? 0 : oval);
                if (fis < 1.0) m = "CRYING_OBSIDIAN";
                else if (k < 0.35) m = Rand.patch(salt + 4, x, z, 2) > 0 ? "OBSIDIAN" : "BLACKSTONE";
                else if (k < 0.6) m = Rand.patch(salt + 5, x, z, 2) > -0.2 ? "BLACKSTONE" : "TUFF";
                else if (k < 0.85) m = Rand.patch(salt + 6, x, z, 2) > 0 ? "TUFF" : "COARSE_DIRT";
                else if (k < 1.05) m = "COARSE_DIRT";
                else m = Rand.patch(salt + 7, x, z, 1.5) > 0.2 ? "COARSE_DIRT" : "GRASS_BLOCK";
                plan.set(x, top, z, BlockSpec.of(m));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                if (m.equals("COARSE_DIRT") && Rand.u(salt + 8, x, z) < 0.12) plan.set(x, top + 1, z, BlockSpec.of("DEAD_BUSH"));
                if (m.equals("BLACKSTONE") && Rand.u(salt + 9, x, z) < 0.06) plan.set(x, top + 1, z, BlockSpec.of("SMALL_AMETHYST_BUD", "facing=up"));
            }
        }
        // torn clods floating in a rising spiral
        Sculpture s = new Sculpture();
        int n = 14;
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double a = i * 2.1 + Rand.u(salt + 10, i) * 0.8;
            double r = 2.5 + 7.5 * (1 - t) + Rand.u(salt + 11, i) * 2;
            double y = G + 3 + t * 13 + Rand.u(salt + 12, i) * 2;
            double size = 2.6 * (1 - 0.65 * t) + Rand.u(salt + 13, i) * 0.8;
            Rocks.add(s, i % 3 == 0 ? "clod" : "stone", cx + Math.cos(a) * r, y, cz + Math.sin(a) * r, size * 1.2, size * 0.8, size, salt + 14 + i, 0);
        }
        Mat[] dark = {Mat.of("BLACKSTONE"), Mat.of("TUFF"), Mat.of("STONE"), Mat.of("ANDESITE")};
        Skin skin = c -> {
            if (c.part.equals("clod") && c.ny > 0.55) return Mat.of("GRASS_BLOCK", null, null, null);
            if (c.part.equals("clod")) return c.ny < -0.4 ? Mat.of("ROOTED_DIRT", null, null, null) : Mat.of("DIRT", null, null, null);
            if (c.ny < -0.5 && Rand.patch(salt + 20, c.x, c.y, c.z, 1.5) > 0.4) return Mat.of("CRYING_OBSIDIAN", null, null, null);
            return Skin.ramp(dark, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.Result vox = Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G + 1));
        // roots hanging from clod undersides
        for (var e : java.util.List.copyOf(plan.cells().entrySet())) {
            String m = e.getValue().material();
            if (!m.equals("ROOTED_DIRT")) continue;
            long k = e.getKey();
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (vox.solid(x, y - 1, z) || Rand.u(salt + 22, x, y, z) > 0.45) continue;
            plan.set(x, y - 1, z, BlockSpec.of("HANGING_ROOTS"));
        }
        // violet light in the fissure
        for (int i = -10; i <= 10; i += 5) {
            int x = (int) Math.floor(cx + ax * i), z = (int) Math.floor(cz + az * i);
            plan.setIfAbsent(x, g.top(x, z) + 1, z, BlockSpec.of("LIGHT", "level=8"));
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 20, g.top((int) cx - 20, (int) cz + 14) + 2, cz + 14,
                BellowingRam.yawToward(cx - 20, cz + 14, cx, cz), -14));
        return plan;
    }
}
