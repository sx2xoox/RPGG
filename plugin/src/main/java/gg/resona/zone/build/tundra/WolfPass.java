package gg.resona.zone.build.tundra;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Frost;
import gg.resona.zone.build.kit.House;
import gg.resona.zone.build.kit.Megaliths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.build.kit.Rocks;
import gg.resona.zone.build.kit.Trails;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Voxelizer;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Set;

/**
 * 늑대 고개 (Wolf Pass) (docs/WORLD.md §3.5): the saddle where the tundra crossing tops out above the frozen lake.
 * Two tall rocks stand like gate posts at either end of the saddle, the stone refuge hut of the Bellwardens sits in
 * the lee of the western one (bench, firewood, a lantern kept lit), and at the north lip an iron-capped marker cairn
 * and a bench look out over the lake to the Last Howl crag — the first full view of the wolf. Wolf tracks cross the
 * road and run north down the slope toward the crag, stopping well short of the statue ground.
 *
 * <p>Also lays the south trail: the rust_north road from the Rustwood ends in open snow inside the tundra; a graded
 * snow lane with waymarker cairns carries it on to the crossing below the choir, and a warning post stands where the
 * tundra begins on that road (level-drop rule, WORLD.md §1.4).
 */
public final class WolfPass implements SitePlanner {

    static final int[] STATUE = {-430, -2100};
    static final double STATUE_CLEAR = 33;
    /** rust_north end → tundra_crossing (A* on the model, slope-limited). */
    static final double[] SOUTH_TRAIL = {-620, -1760, -636, -1782, -654, -1806, -670, -1830, -676, -1854, -658, -1878, -642, -1902,
            -618, -1926, -598, -1950, -590, -1974, -598, -1987};

    @Override
    public String site() {
        return "wolf_pass";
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
        long salt = ctx.seed ^ 0x3017;
        int G = ctx.y > 0 ? ctx.y : g.top(ctx.cx(), ctx.cz());
        plan.sweep(BlockPlan.SweepOp.circle(-440.5, -2010.5, 24, G - 3, G + 22, 4));
        gateRocks(plan, g, salt);
        refuge(plan, g, G, salt + 100);
        lookout(plan, g, salt + 200);
        tracks(plan, g, salt + 300);
        // the south trail from the Rustwood road
        Trails.Graded t = Trails.lay(plan, g, SOUTH_TRAIL, 3.0, 0.5, Frost.LANE, "SNOW_BLOCK", salt + 400);
        for (int[] m : Trails.marks(t, 40, 18)) TundraKit.cairn(plan, g, m[0] + 3, m[1], 2.0, Dir.NORTH, false, salt + m[1] * 7L);
        TundraKit.cairn(plan, g, -629, -1712, 2.6, Dir.NORTH, true, salt + 401);
        TundraKit.cairn(plan, g, -603, -1991, 2.4, Dir.SOUTH, true, salt + 402);
        Frost.dust(plan, g, salt + 500, 0.75, (x, z) -> t.contains(x, z) || g.col(x, z).onRoad());
        plan.anchor(new BlockPlan.Anchor("statue_view", -421.5, g.top(-422, -2024) + 1, -2023.5, Props.yaw(STATUE[0] + 421.5, STATUE[1] + 2023.5), 4));
        plan.anchor(new BlockPlan.Anchor("view", -405.5, g.top(-406, -1975) + 3, -1974.5, Props.yaw(-35, -35), 10));
        TundraKit.dressCuts(plan, ctx.ground);
        Frost.thaw(plan);
        return plan;
    }

    /** Two tall standing rocks at the ends of the saddle, north of the road, with tumbled boulders at their feet. */
    private static void gateRocks(BlockPlan plan, Ground g, long salt) {
        Sculpture s = new Sculpture();
        int[][] at = {{-460, -1998}, {-417, -1999}};
        for (int i = 0; i < at.length; i++) {
            int x = at[i][0], z = at[i][1];
            int top = g.top(x, z);
            Megaliths.standing(s, "rock", x + 0.5, top + 0.5, z + 0.5, i == 0 ? 75 : 105, 11 + i * 2, 4.2, 3.0, 6 - i * 12, 0, 0, salt + i);
            for (int k = 0; k < 3; k++) {
                double a = Rand.u(salt + 10, i, k) * Math.PI * 2;
                double bx = x + 0.5 + Math.cos(a) * 3.6, bz = z + 0.5 + Math.sin(a) * 3.6;
                if (bz > -1993) continue;   // keep the road clear
                double r = 1.1 + Rand.u(salt + 11, i, k) * 0.8;
                Rocks.add(s, "rock", bx, g.top((int) Math.floor(bx), (int) Math.floor(bz)) + 0.3, bz, r * 1.2, r, r, salt + 12 + k + i * 5, 0.6);
            }
        }
        Voxelizer.voxelize(s, Rocks.skin(Frost.CRAG, -999, salt + 20, null, "rock"), plan, new Voxelizer.Options(1.6, Set.of(), 100));
    }

    /** The Bellwardens' stone refuge in the lee of the west rock: one room, a hearth, bunk, firewood, a lantern. */
    private static void refuge(BlockPlan plan, Ground g, int G, long salt) {
        int x0 = -456, z0 = -2016, w = 7, d = 6;
        int F = TundraKit.median(g, x0, z0, x0 + w - 1, z0 + d - 1);
        House.Built b = House.build(plan, new House.Spec(x0, z0, w, d, F, 1, Dir.SOUTH, Frost.snowRoof("SPRUCE", Mat.of("COBBLED_DEEPSLATE"), salt),
                Mat.of("COBBLED_DEEPSLATE"), "STRIPPED_SPRUCE_LOG", "SPRUCE_LOG", "SPRUCE_PLANKS", false, 0, House.Fit.SHELTER, salt,
                TundraKit.TRIM));
        BellwardenCamp.eaves(plan, x0, z0, w, d, b, true, salt);
        BellwardenCamp.footing(plan, g, x0, z0, w, d, F);
        Props.bench(plan, x0 + 4, F + 1, z0 + d + 1, Dir.SOUTH, Dir.EAST, 2, "SPRUCE");
        Props.firewood(plan, x0 + w + 1, F + 1, z0 + 1, Dir.SOUTH, 4, salt + 1);
        Props.wallLantern(plan, b.frontX() + 2, F + 3, z0 + d, Dir.SOUTH, "SPRUCE");
        gg.resona.zone.build.kit.Camp.sled(plan, x0 - 2, F + 1, z0 + d + 2, Dir.NORTH, 1, "SPRUCE", salt);
        plan.anchor(new BlockPlan.Anchor("refuge", b.frontX() + 0.5, F + 1, b.frontZ() + 1.5, 0, 0));
    }

    /** The north lip: an iron-capped marker cairn and a bench facing the Last Howl crag across the lake. */
    private static void lookout(BlockPlan plan, Ground g, long salt) {
        int x = -425, z = -2026;
        TundraKit.cairn(plan, g, x, z, 3.0, Dir.NORTH, false, salt);
        int top = g.top(x, z);
        int cap = top + 1;
        while (plan.get(x, cap, z) != null && !plan.get(x, cap, z).isAir()) cap++;
        plan.set(x, cap, z, BlockSpec.of("IRON_BARS"));
        plan.set(x, cap + 1, z, BlockSpec.of("IRON_BARS"));
        plan.set(x, cap + 2, z, BlockSpec.of("LIGHTNING_ROD", "facing=up"));
        int bx = -421, bz = -2022;
        Props.bench(plan, bx, g.top(bx, bz) + 1, bz, Dir.SOUTH, Dir.EAST, 3, "SPRUCE");
        Props.lampPost(plan, bx + 4, g.top(bx + 4, bz) + 1, bz, Dir.WEST, "SPRUCE");
    }

    /** Wolf tracks: a dented line of paw prints from the road over the lip and down toward the crag (stops outside r33). */
    private static void tracks(BlockPlan plan, Ground g, long salt) {
        double[] pts = {-447, -1985, -440, -1996, -436, -2010, -433, -2024, -437, -2040, -432, -2052, -428, -2066};
        double carry = 0;
        for (int i = 0; i + 3 < pts.length; i += 2) {
            double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
            double len = Math.hypot(bx - ax, bz - az);
            double nx = -(bz - az) / len, nz = (bx - ax) / len;
            for (double s = carry; s < len; s += 1.35) {
                int k = (int) Math.round((s + i * 50) / 1.35);
                double side = (k % 2 == 0 ? 0.6 : -0.6) + (Rand.u(salt, k) - 0.5) * 0.4;
                int x = (int) Math.floor(ax + (bx - ax) * s / len + nx * side), z = (int) Math.floor(az + (bz - az) * s / len + nz * side);
                if (Math.hypot(x - STATUE[0], z - STATUE[1]) < STATUE_CLEAR || g.col(x, z).onRoad()) continue;
                int top = g.top(x, z);
                if (plan.get(x, top + 1, z) != null) continue;
                plan.set(x, top, z, BlockSpec.of("SNOW", "layers=6"));
                plan.set(x, top + 1, z, BlockSpec.AIR);
                carry = s + 1.35 - len;
            }
        }
    }
}
