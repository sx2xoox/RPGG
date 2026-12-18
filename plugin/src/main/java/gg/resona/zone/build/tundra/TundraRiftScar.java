package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 설원 균열 흔적 (tundra rift scar) (docs/WORLD.md §3.5, §6): on the high shelf east of the camp, where the rift
 * opened, the cold went wrong. A black fissure (obsidian, crying obsidian at the bottom) runs through a disc of
 * ground that froze from the inside out — blue ice and packed ice at the lip, frost-white calcite and tuff further
 * out, the snow scoured off. Above it hangs a frozen arch of debris: rock lumps with ice torn from their undersides
 * and tumbling shards of rift ice (light blue / purple glass round a pale froglight core). A cold violet glow lies in
 * the crack at night.
 */
public final class TundraRiftScar implements SitePlanner {

    @Override
    public String site() {
        return "tundra_rift_scar";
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
        long salt = ctx.seed ^ 0x51CE;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y > 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 16, G - 4, G + 22, 4));
        double ax = Math.cos(Math.toRadians(32)), az = Math.sin(Math.toRadians(32));
        for (int x = (int) cx - 16; x <= cx + 16; x++) {
            for (int z = (int) cz - 16; z <= cz + 16; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double along = dx * ax + dz * az, across = -dx * az + dz * ax;
                double oval = Math.hypot(along / 1.35, across) / 9.5 + 0.25 * Rand.patch(salt, x, z, 3);
                if (oval > 1.3) continue;
                int top = g.top(x, z);
                if (Math.abs(top - G) > 6) continue;
                double fis = Math.abs(across + 1.4 * Math.sin(along * 0.55) + 0.6 * Rand.patch(salt + 1, along, 0, 0, 2))
                        - (1.6 - Math.abs(along) * 0.1);
                if (fis < 0 && Math.abs(along) < 12) {
                    int depth = 2 + (int) Math.round(3 * (1 - Math.abs(along) / 12.0));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.45 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    for (int y = top - depth - 2; y < top - depth; y++) plan.set(x, y, z, BlockSpec.of("BLUE_ICE"));
                    if (Rand.u(salt + 3, x, z) < 0.18) Frost.crystal(plan, x, top - depth + 1, z, "up");
                    continue;
                }
                String m;
                double q = Rand.patch(salt + 4, x, z, 2);
                if (fis < 0.9) m = q > 0 ? "OBSIDIAN" : "BLUE_ICE";
                else if (oval < 0.4) m = q > -0.1 ? "BLUE_ICE" : "PACKED_ICE";
                else if (oval < 0.65) m = q > 0.2 ? "BLUE_ICE" : q > -0.3 ? "PACKED_ICE" : "CHISELED_PACKED_ICE";
                else if (oval < 0.9) m = q > 0.15 ? "PACKED_ICE" : q > -0.25 ? "CALCITE" : "TUFF";
                else if (oval < 1.1) m = q > 0.3 ? "CALCITE" : q > -0.2 ? "SNOW_BLOCK" : "TUFF";
                else m = q > 0.35 ? "PACKED_ICE" : "SNOW_BLOCK";
                plan.set(x, top, z, BlockSpec.of(m));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                // hoarfrost spikes standing out of the frozen ground, leaning away from the crack
                if (oval < 0.9 && fis > 1.2 && Rand.u(salt + 5, x, z) < 0.05) Frost.crystal(plan, x, top + 1, z, "up");
            }
        }
        // the arch of debris frozen in the air over the crack
        Sculpture s = new Sculpture();
        int n = 13;
        List<int[]> cores = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double along = -11 + 22 * t + (Rand.u(salt + 11, i) - 0.5) * 2.5;
            double across = (Rand.u(salt + 12, i) - 0.5) * 5.5;
            double y = G + 3.5 + 8.5 * Math.sin(Math.PI * t) + Rand.u(salt + 13, i) * 2.5;
            double size = 1.2 + 1.3 * (1 - Math.sin(Math.PI * t)) + Rand.u(salt + 14, i) * 0.5;
            double x = cx + ax * along - az * across, z = cz + az * along + ax * across;
            if (i % 3 == 1) {
                double yaw = Rand.u(salt + 16, i) * Math.PI * 2, tilt = 0.4 + Rand.u(salt + 17, i) * 0.9;
                double L = 2.4 + size * 1.5;
                double ux = Math.cos(yaw) * Math.sin(tilt), uy = Math.cos(tilt), uz = Math.sin(yaw) * Math.sin(tilt);
                double[] p0 = {x - ux * L / 2, y - uy * L / 2, z - uz * L / 2}, p1 = {x + ux * L / 2, y + uy * L / 2, z + uz * L / 2};
                double r = 0.8 + size * 0.3;
                s.add("shard", Forms.crystal(p0, p1, r, 0.55, Rand.u(salt + 18, i) * Math.PI),
                        new double[]{Math.min(p0[0], p1[0]) - r - 1, Math.min(p0[1], p1[1]) - r - 1, Math.min(p0[2], p1[2]) - r - 1,
                                Math.max(p0[0], p1[0]) + r + 1, Math.max(p0[1], p1[1]) + r + 1, Math.max(p0[2], p1[2]) + r + 1}, 0);
                cores.add(new int[]{(int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)});
            } else {
                Rocks.add(s, "rock", x, y, z, size * 1.1, size * 0.95, size, salt + 15 + i, 0);
            }
        }
        Mat[] rock = {Mat.of("TUFF"), Mat.of("ANDESITE"), Mat.of("STONE"), Mat.of("CALCITE")};
        Skin skin = c -> {
            if (c.part.equals("shard")) {
                double q = Rand.patch(salt + 19, c.x, c.y, c.z, 1.2);
                return Mat.of(q > 0.3 ? "LIGHT_BLUE_STAINED_GLASS" : q > -0.35 ? "PURPLE_STAINED_GLASS" : "BLUE_ICE", null, null, null);
            }
            double edge = c.ny + 0.35 * Rand.patch(salt + 23, c.x, c.y, c.z, 1.3);
            if (edge < -0.5) return Mat.of(Rand.patch(salt + 20, c.x, c.y, c.z, 1.5) > 0.2 ? "BLUE_ICE" : "CRYING_OBSIDIAN", null, null, null);
            if (edge < -0.2) return Mat.of(Rand.patch(salt + 24, c.x, c.y, c.z, 1.5) > 0 ? "PACKED_ICE" : "OBSIDIAN", null, null, null);
            if (c.ny > 0.65 && c.enclosure < 0.5) return Mat.of("SNOW_BLOCK", null, null, null);
            return Skin.ramp(rock, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G + 1));
        for (int[] c : cores) plan.set(c[0], c[1], c[2], BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
        for (int i = -10; i <= 10; i += 3) {
            int x = (int) Math.floor(cx + ax * i), z = (int) Math.floor(cz + az * i);
            for (int y = g.top(x, z) + 1; y > g.top(x, z) - 7; y--) {
                BlockSpec at = plan.get(x, y, z), below = plan.get(x, y - 1, z);
                if ((at == null || at.isAir()) && below != null && !below.isAir()) {
                    if (below.material().contains("OBSIDIAN")) plan.set(x, y - 1, z, BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
                    else plan.set(x, y, z, BlockSpec.of("LIGHT", "level=7"));
                    break;
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx - 16, g.top((int) cx - 16, (int) cz + 13) + 2, cz + 13, -130, -14));
        Frost.thaw(plan);
        return plan;
    }
}
