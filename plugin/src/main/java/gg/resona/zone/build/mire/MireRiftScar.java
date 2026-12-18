package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Snags;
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
 * 늪 균열 흔적 (mire rift scar) (docs/WORLD.md §3.6, §6): where the rift opened over the bog the water boiled off.
 * A charred, cracked disc of baked mud (packed mud and mud bricks crazed like a dried pond, basalt and blackstone
 * scorched toward the middle) round a black fissure with crying obsidian in its bed and a violet glow; the snags
 * round it are burnt to stumps leaning away. Over the crack hangs an arch of torn-up bog: clods of mud and roots,
 * lumps of basalt and splinters of amethyst-violet rift glass round pale froglight cores, frozen mid-fall.
 */
public final class MireRiftScar implements SitePlanner {

    @Override
    public String site() {
        return "mire_rift_scar";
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
        long salt = ctx.seed ^ 0x3A1E;
        double cx = ctx.cx() + 0.5, cz = ctx.cz() + 0.5;
        int G = ctx.y > 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(cx, cz, 18, G - 4, G + 24, 4));
        double ax = Math.cos(Math.toRadians(-58)), az = Math.sin(Math.toRadians(-58));
        for (int x = (int) cx - 17; x <= cx + 17; x++) {
            for (int z = (int) cz - 17; z <= cz + 17; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double along = dx * ax + dz * az, across = -dx * az + dz * ax;
                double oval = Math.hypot(along / 1.4, across) / 10.0 + 0.25 * Rand.patch(salt, x, z, 3);
                if (oval > 1.35) continue;
                int top = g.top(x, z);
                boolean wet = g.wet(x, z);
                double fis = Math.abs(across + 1.5 * Math.sin(along * 0.5) + 0.6 * Rand.patch(salt + 1, along, 0, 0, 2))
                        - (1.7 - Math.abs(along) * 0.1);
                if (fis < 0 && Math.abs(along) < 13) {
                    int depth = 3 + (int) Math.round(3 * (1 - Math.abs(along) / 13.0));
                    for (int y = top - depth + 1; y <= top + 1; y++) plan.set(x, y, z, BlockSpec.AIR);
                    plan.set(x, top - depth, z, BlockSpec.of(Rand.u(salt + 2, x, z) < 0.5 ? "CRYING_OBSIDIAN" : "OBSIDIAN"));
                    for (int y = top - depth - 2; y < top - depth; y++) plan.set(x, y, z, BlockSpec.of("BLACKSTONE"));
                    if (Rand.u(salt + 3, x, z) < 0.12) plan.set(x, top - depth + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
                    continue;
                }
                // the bog boiled dry: cracked mud, scorched toward the crack; puddles left as baked mud too
                double q = Rand.patch(salt + 4, x, z, 2);
                boolean crack = Math.floorMod((int) Math.floor(dx * 0.7 + Rand.patch(salt + 9, x, z, 4) * 3), 4) == 0
                        || Math.floorMod((int) Math.floor(dz * 0.7 + Rand.patch(salt + 10, x, z, 4) * 3), 4) == 0;
                String m;
                if (fis < 1.0) m = q > 0 ? "BLACKSTONE" : "OBSIDIAN";
                else if (oval < 0.45) m = q > 0.1 ? "SMOOTH_BASALT" : q > -0.35 ? "BASALT" : "BLACKSTONE";
                else if (oval < 0.8) m = crack ? (q > 0 ? "BASALT" : "MUD_BRICKS") : (q > 0.25 ? "PACKED_MUD" : q > -0.3 ? "MUD_BRICKS" : "COARSE_DIRT");
                else if (oval < 1.1) m = crack ? "MUD_BRICKS" : q > 0.3 ? "PACKED_MUD" : q > -0.2 ? "COARSE_DIRT" : "MUD";
                else m = q > 0.2 ? "MUD" : "COARSE_DIRT";
                int y = wet ? Math.max(top, g.water(x, z) - 1) : top;
                for (int yy = top + 1; yy < y; yy++) plan.set(x, yy, z, BlockSpec.of("PACKED_MUD"));
                plan.set(x, y, z, BlockSpec.of(m.equals("BASALT") ? "BASALT" : m, m.equals("BASALT") ? "axis=y" : ""));
                plan.set(x, y + 1, z, BlockSpec.AIR);
                if (oval > 0.5 && oval < 1.0 && fis > 1.5 && Rand.u(salt + 5, x, z) < 0.025)
                    plan.set(x, y + 1, z, BlockSpec.of("AMETHYST_CLUSTER", "facing=up,waterlogged=false"));
            }
        }
        // burnt stumps round the rim
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + Rand.u(salt + 30, i) * 0.6;
            int sx = (int) Math.floor(cx + Math.cos(a) * 13.5), sz = (int) Math.floor(cz + Math.sin(a) * 13.5);
            if (g.wet(sx, sz)) continue;
            Snags.snag(plan, sx, g.top(sx, sz), sz, 3 + (int) (Rand.u(salt + 31, i) * 4), false, salt + 40 + i);
        }
        // the arch of torn-up bog over the crack
        Sculpture s = new Sculpture();
        int n = 14;
        List<int[]> cores = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = i / (double) (n - 1);
            double along = -12 + 24 * t + (Rand.u(salt + 11, i) - 0.5) * 2.5;
            double across = (Rand.u(salt + 12, i) - 0.5) * 6;
            double y = G + 3.5 + 9 * Math.sin(Math.PI * t) + Rand.u(salt + 13, i) * 2.5;
            double size = 1.2 + 1.4 * (1 - Math.sin(Math.PI * t)) + Rand.u(salt + 14, i) * 0.5;
            double x = cx + ax * along - az * across, z = cz + az * along + ax * across;
            if (i % 3 == 1) {
                double yaw = Rand.u(salt + 16, i) * Math.PI * 2, tilt = 0.4 + Rand.u(salt + 17, i) * 0.9;
                double L = 2.6 + size * 1.5;
                double ux = Math.cos(yaw) * Math.sin(tilt), uy = Math.cos(tilt), uz = Math.sin(yaw) * Math.sin(tilt);
                double[] p0 = {x - ux * L / 2, y - uy * L / 2, z - uz * L / 2}, p1 = {x + ux * L / 2, y + uy * L / 2, z + uz * L / 2};
                double r = 0.8 + size * 0.3;
                s.add("shard", Forms.crystal(p0, p1, r, 0.55, Rand.u(salt + 18, i) * Math.PI),
                        new double[]{Math.min(p0[0], p1[0]) - r - 1, Math.min(p0[1], p1[1]) - r - 1, Math.min(p0[2], p1[2]) - r - 1,
                                Math.max(p0[0], p1[0]) + r + 1, Math.max(p0[1], p1[1]) + r + 1, Math.max(p0[2], p1[2]) + r + 1}, 0);
                cores.add(new int[]{(int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)});
            } else {
                Rocks.add(s, i % 3 == 0 ? "clod" : "rock", x, y, z, size * 1.1, size * 0.9, size, salt + 15 + i, 0);
            }
        }
        Mat[] rock = {Mat.of("BLACKSTONE"), Mat.of("BASALT", null, null, null), Mat.of("TUFF"), Mat.of("SMOOTH_BASALT", null, null, null)};
        Mat[] clod = {Mat.of("MUD", null, null, null), Mat.of("MUDDY_MANGROVE_ROOTS", null, null, null), Mat.of("PACKED_MUD", null, null, null),
                Mat.of("ROOTED_DIRT", null, null, null)};
        Skin skin = c -> {
            if (c.part.equals("shard")) {
                double q = Rand.patch(salt + 19, c.x, c.y, c.z, 1.2);
                return Mat.of(q > 0.3 ? "PURPLE_STAINED_GLASS" : q > -0.35 ? "AMETHYST_BLOCK" : "MAGENTA_STAINED_GLASS", null, null, null);
            }
            double edge = c.ny + 0.35 * Rand.patch(salt + 23, c.x, c.y, c.z, 1.3);
            if (c.part.equals("clod")) {
                if (c.ny > 0.6 && c.enclosure < 0.5) return Mat.of("MOSS_BLOCK", null, null, null);
                if (edge < -0.4) return Mat.of("MUDDY_MANGROVE_ROOTS", null, null, null);
                return Skin.ramp(clod, Skin.light(c, Rand.patch(salt + 25, c.x, c.y, c.z, 2.0)));
            }
            if (edge < -0.5) return Mat.of(Rand.patch(salt + 20, c.x, c.y, c.z, 1.5) > 0.2 ? "CRYING_OBSIDIAN" : "MAGMA_BLOCK", null, null, null);
            if (c.ny > 0.65 && c.enclosure < 0.5) return Mat.of("TUFF", null, null, null);
            return Skin.ramp(rock, Skin.light(c, Rand.patch(salt + 21, c.x, c.y, c.z, 2.5)));
        };
        Voxelizer.voxelize(s, skin, plan, new Voxelizer.Options(1.6, Set.of(), G + 1));
        for (int[] c : cores) plan.set(c[0], c[1], c[2], BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
        // hanging roots dripping from the clods
        List<Long> keys = new ArrayList<>(plan.cells().keySet());
        for (long k : keys) {
            BlockSpec b = plan.cells().get(k);
            if (!b.material().equals("MUDDY_MANGROVE_ROOTS")) continue;
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (y > G + 3 && plan.get(x, y - 1, z) == null && Rand.u(salt + 50, x, y, z) < 0.5) plan.set(x, y - 1, z, BlockSpec.of("HANGING_ROOTS"));
        }
        for (int i = -11; i <= 11; i += 3) {
            int x = (int) Math.floor(cx + ax * i), z = (int) Math.floor(cz + az * i);
            for (int y = g.top(x, z) + 1; y > g.top(x, z) - 8; y--) {
                BlockSpec at = plan.get(x, y, z), below = plan.get(x, y - 1, z);
                if ((at == null || at.isAir()) && below != null && !below.isAir()) {
                    if (below.material().contains("OBSIDIAN")) plan.set(x, y - 1, z, BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y"));
                    else plan.set(x, y, z, BlockSpec.of("LIGHT", "level=7"));
                    break;
                }
            }
        }
        plan.anchor(new BlockPlan.Anchor("view", cx + 15, g.top((int) cx + 15, (int) cz + 12) + 2, cz + 12, 130, -14));
        return plan;
    }
}
