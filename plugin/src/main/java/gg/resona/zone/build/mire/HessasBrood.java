package gg.resona.zone.build.mire;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.SiteContext;
import gg.resona.zone.build.SitePlanner;
import gg.resona.zone.build.kit.Paths;
import gg.resona.zone.build.kit.Props;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;

/**
 * 헤사의 둥지 (Hessa's brood) (docs/WORLD.md §3.6): the bog matron's sulfur caldera. A ring of yellow crust and basalt
 * rises out of the flat bog (crest about ten above the water) with a wide gap toward Ember Ferry and a narrow one to the
 * south-west. Inside, a broad walkable floor of sulfur crust, tuff and baked mud slopes gently to a shallow steaming
 * pool: soul sand in its bed sends up bubble columns, frogspawn floats on it, sulfur spikes and potent sulfur grow
 * round its lip. In the middle of the pool, on a mound of mud and roots, lies Hessa's clutch (verdant and ochre
 * froglights half sunk in muddy roots). Three great mangrove-root arches span the caldera overhead, hung with roots
 * and grey moss; the floor under them stays clear for the fight.
 */
public final class HessasBrood implements SitePlanner {

    @Override
    public String site() {
        return "hessas_brood";
    }

    @Override
    public int version() {
        return 2;
    }

    @Override
    public int priority() {
        return 40;
    }

    static final int FLOOR = 63;
    static final double GATE_A = Math.toRadians(-37), GATE_B = Math.toRadians(140);

    @Override
    public BlockPlan plan(SiteContext ctx) {
        BlockPlan plan = new BlockPlan();
        Ground g = ctx.ground;
        long salt = ctx.seed ^ 0x4E55A;
        int cx = ctx.cx(), cz = ctx.cz();
        plan.sweep(BlockPlan.SweepOp.circle(cx + 0.5, cz + 0.5, 44, 55, 110, 4));
        caldera(plan, g, cx, cz, salt);
        arches(plan, cx, cz, salt + 100);
        // the approach from the ferry side: an ash track up through the wide gap
        double ax = Math.cos(GATE_A), az = Math.sin(GATE_A);
        Paths.lay(plan, g, new double[]{cx + ax * 52, cz + az * 52, cx + ax * 36, cz + az * 36}, 3.2, MireKit.ASH, salt + 200);
        MireKit.lamp(plan, g, (int) Math.floor(cx + ax * 40 - az * 4), (int) Math.floor(cz + az * 40 + ax * 4), salt + 201);
        MireKit.lamp(plan, g, (int) Math.floor(cx + ax * 40 + az * 4), (int) Math.floor(cz + az * 40 - ax * 4), salt + 202);
        MireKit.snags(plan, g, cx + 40, cz + 22, 4, 6, salt + 203);
        MireKit.snags(plan, g, cx - 38, cz - 26, 4, 6, salt + 204);
        plan.anchor(new BlockPlan.Anchor("boss", cx + 0.5, FLOOR, cz + 0.5, 180, 0));
        plan.anchor(new BlockPlan.Anchor("entry", cx + ax * 30 + 0.5, FLOOR, cz + az * 30 + 0.5, Props.yaw(-ax, -az), 0));
        plan.anchor(new BlockPlan.Anchor("view", cx + ax * 60, 84, cz + az * 60, Props.yaw(-ax, -az), 18));
        return plan;
    }

    /** Height of the rim above the floor at (x, z), 0 outside the ring or in a gate. */
    private static double rim(long salt, double dx, double dz) {
        double r = Math.hypot(dx, dz);
        double a = Math.atan2(dz, dx);
        double crest = 28.5 + 1.8 * Math.sin(a * 3 + 0.4) + 1.2 * Rand.patch(salt, dx, 0, dz, 8);
        double w = 6.5;
        double h = 9.5 + 3 * Math.sin(a * 2 - 1.1) + 1.6 * Rand.patch(salt + 1, dx, 0, dz, 6);
        double prof = Math.max(0, 1 - Math.pow((r - crest) / w, 2));
        double gate = Math.min(gap(a, GATE_A, 0.24), gap(a, GATE_B, 0.12));
        return h * prof * gate;
    }

    private static double gap(double a, double at, double half) {
        double d = Math.abs(Math.atan2(Math.sin(a - at), Math.cos(a - at)));
        if (d > half * 1.8) return 1;
        if (d < half) return 0;
        return (d - half) / (half * 0.8);
    }

    private void caldera(BlockPlan plan, Ground g, int cx, int cz, long salt) {
        for (int x = cx - 38; x <= cx + 38; x++) {
            for (int z = cz - 38; z <= cz + 38; z++) {
                double dx = x + 0.5 - cx - 0.5, dz = z + 0.5 - cz - 0.5;
                double r = Math.hypot(dx, dz);
                if (r > 37) continue;
                int top = g.top(x, z);
                double h = rim(salt, dx, dz);
                double q = Rand.patch(salt + 2, x, z, 2.5) + 0.3 * Rand.patch(salt + 3, x, z, 0.9);
                if (r < 26 && h < 1) {
                    floor(plan, g, x, z, r, q, salt);
                    continue;
                }
                int y = Math.max(top, FLOOR - 1) + (int) Math.round(h);
                int base = Math.min(top, FLOOR - 1);
                boolean inner = r < 28.5;
                for (int yy = base + 1; yy <= y; yy++) {
                    String m;
                    int depth = y - yy;
                    if (depth == 0) {
                        if (h < 1.5) m = q > 0.2 ? "MUD" : q > -0.3 ? "COARSE_DIRT" : "MOSS_BLOCK";
                        else if (inner || h > 6) m = q > 0.35 ? "POTENT_SULFUR" : q > -0.25 ? "SULFUR" : "TUFF";
                        else m = q > 0.3 ? "TUFF" : q > -0.2 ? "SULFUR" : "COARSE_DIRT";
                    } else if (depth < 3) {
                        m = q > 0.1 ? "SULFUR" : q > -0.4 ? "TUFF" : "BASALT";
                    } else {
                        m = Rand.patch(salt + 4, x, yy, z, 3) > 0 ? "BASALT" : "BLACKSTONE";
                    }
                    plan.set(x, yy, z, BlockSpec.of(m, m.equals("BASALT") ? "axis=y" : ""));
                }
                for (int yy = y + 1; yy <= y + 3; yy++) plan.setIfAbsent(x, yy, z, BlockSpec.AIR);
                // basalt columns and sulfur spikes on the crest
                if (h > 7 && Rand.u(salt + 5, x, z) < 0.05) {
                    int n = 2 + (int) (Rand.u(salt + 6, x, z) * 4);
                    for (int k = 1; k <= n; k++) plan.set(x, y + k, z, BlockSpec.of("BASALT", "axis=y"));
                } else if (h > 3 && h < 7 && Rand.u(salt + 7, x, z) < 0.015) {
                    spike(plan, x, y + 1, z, 2 + (int) (Rand.u(salt + 8, x, z) * 3));
                }
            }
        }
    }

    /** The inner floor: crust ring, baked mud, the pool and the clutch mound in the middle. */
    private void floor(BlockPlan plan, Ground g, int x, int z, double r, double q, long salt) {
        int top = g.top(x, z);
        for (int yy = FLOOR; yy <= Math.max(top, FLOOR) + 2; yy++) plan.set(x, yy, z, BlockSpec.AIR);
        for (int yy = Math.min(top, FLOOR - 4); yy < FLOOR - 1; yy++) plan.set(x, yy, z, BlockSpec.of("PACKED_MUD"));
        double pool = 9.5 + 1.5 * Rand.patch(salt + 10, x, z, 4);
        if (r < 3.2) {
            // the clutch mound
            plan.set(x, FLOOR - 1, z, BlockSpec.of("MUD"));
            plan.set(x, FLOOR - 2, z, BlockSpec.of("MUD"));
            double u = Rand.u(salt + 11, x, z);
            if (r < 2.2 && u < 0.45) plan.set(x, FLOOR - 1, z, BlockSpec.of(u < 0.25 ? "VERDANT_FROGLIGHT" : "OCHRE_FROGLIGHT", "axis=y"));
            else if (r > 2) plan.set(x, FLOOR - 1, z, BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
            if (r > 2.2 && Rand.u(salt + 12, x, z) < 0.5) plan.set(x, FLOOR, z, BlockSpec.of("MANGROVE_ROOTS", "waterlogged=false"));
            return;
        }
        if (r < pool) {
            // shallow pool: one block of water over mud, soul sand vents with bubble columns
            boolean vent = Rand.u(salt + 13, x, z) < 0.07 && r > 4.5;
            plan.set(x, FLOOR - 2, z, BlockSpec.of(vent ? "SOUL_SAND" : q > 0.2 ? "MUD" : "CLAY"));
            plan.set(x, FLOOR - 1, z, vent ? BlockSpec.of("BUBBLE_COLUMN", "drag=false") : BlockSpec.of("WATER"));
            if (!vent && r > 4 && Rand.u(salt + 14, x, z) < 0.07) plan.set(x, FLOOR, z, BlockSpec.of("FROGSPAWN"));
            else if (!vent && Rand.u(salt + 15, x, z) < 0.05) plan.set(x, FLOOR, z, BlockSpec.of("LILY_PAD"));
            return;
        }
        String m;
        if (r < pool + 1.5) m = q > 0.2 ? "POTENT_SULFUR" : q > -0.3 ? "SULFUR" : "MUD";
        else if (r < 16) m = q > 0.3 ? "SULFUR" : q > -0.15 ? "POLISHED_SULFUR" : q > -0.5 ? "TUFF" : "PACKED_MUD";
        else if (r < 22) m = q > 0.35 ? "TUFF" : q > -0.1 ? "PACKED_MUD" : q > -0.45 ? "SULFUR" : "MUD";
        else m = q > 0.3 ? "SULFUR" : q > -0.2 ? "TUFF" : "COARSE_DIRT";
        plan.set(x, FLOOR - 1, z, BlockSpec.of(m));
        // a few hot cracks (magma) and spikes round the pool lip, none in the middle of the fighting ring
        if (r > pool + 0.5 && r < pool + 3 && Rand.u(salt + 16, x, z) < 0.12) spike(plan, x, FLOOR, z, 1 + (int) (Rand.u(salt + 17, x, z) * 3));
        else if (r > 18 && Rand.u(salt + 18, x, z) < 0.012) plan.set(x, FLOOR - 1, z, BlockSpec.of("MAGMA_BLOCK"));
        else if (r > 20 && Rand.u(salt + 19, x, z) < 0.025) spike(plan, x, FLOOR, z, 2 + (int) (Rand.u(salt + 20, x, z) * 3));
    }

    /** An upright sulfur spike {@code h} tall from y. */
    static void spike(BlockPlan plan, int x, int y, int z, int h) {
        for (int k = 0; k < h; k++) {
            String t = h == 1 ? "tip" : k == h - 1 ? "tip" : k == h - 2 ? "frustum" : k == 0 ? "base" : "middle";
            plan.set(x, y + k, z, BlockSpec.of("SULFUR_SPIKE", "thickness=" + t + ",vertical_direction=up"));
        }
    }

    /**
     * Three root arches spanning the caldera: thick muddy-root ropes rising from the rim, bowing over the floor at about
     * eighteen up, with hanging roots and pale moss dripping from them.
     */
    private void arches(BlockPlan plan, int cx, int cz, long salt) {
        double[] angles = {0.35, 1.5, 2.55};
        for (int i = 0; i < angles.length; i++) {
            double a = angles[i];
            double ux = Math.cos(a), uz = Math.sin(a);
            double off = (i - 1) * 7 + (Rand.u(salt, i) - 0.5) * 3;
            double px = -uz * off, pz = ux * off;
            for (double t = -29; t <= 29; t += 0.35) {
                double x = cx + 0.5 + px + ux * t, z = cz + 0.5 + pz + uz * t;
                double y = FLOOR + 4 + 16 * Math.cos(t / 29 * Math.PI / 2) + 2.5 * Math.sin(t * 0.21 + i);
                double thick = 0.85 + 0.8 * Math.pow(Math.abs(t) / 29, 2);
                int r = (int) Math.ceil(thick);
                for (int ox = -r; ox <= r; ox++) {
                    for (int oy = -r; oy <= r; oy++) {
                        for (int oz = -r; oz <= r; oz++) {
                            if (ox * ox + oy * oy + oz * oz > thick * thick) continue;
                            int bx = (int) Math.floor(x + ox), by = (int) Math.floor(y + oy), bz = (int) Math.floor(z + oz);
                            if (by < FLOOR) continue;
                            boolean rough = Rand.u(salt + 1, bx, by, bz) < 0.35;
                            plan.set(bx, by, bz, rough ? BlockSpec.of("MANGROVE_ROOTS", "waterlogged=false") : BlockSpec.of("MUDDY_MANGROVE_ROOTS", "axis=y"));
                        }
                    }
                }
            }
        }
        // drips under the arches
        for (long k : new java.util.ArrayList<>(plan.cells().keySet())) {
            BlockSpec b = plan.cells().get(k);
            if (!b.material().contains("MANGROVE_ROOTS")) continue;
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (y < FLOOR + 8 || plan.get(x, y - 1, z) != null) continue;
            double u = Rand.u(salt + 2, x, y, z);
            if (u < 0.18) plan.set(x, y - 1, z, BlockSpec.of("HANGING_ROOTS"));
            else if (u < 0.3) {
                int n = 1 + (int) (Rand.u(salt + 3, x, z) * 3);
                for (int j = 1; j <= n; j++) plan.set(x, y - j, z, BlockSpec.of("PALE_HANGING_MOSS", "tip=" + (j == n)));
            }
        }
    }
}
