package gg.resona.zone.build.belfry;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.kit.SkyBridges;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Skin;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.Map;

/**
 * Shared pieces of the Fallen Belfry plans (docs/WORLD.md §3.8): the palette, bridge abutments onto the islands, a
 * wind-bent island tree, rubble and fallen column drums, pale moss hanging off overhangs, fragments of the great bell
 * (curved bronze shells, verdigris outside and gold at the lip) and the shrine clearing rule.
 */
final class BelfryKit {
    private BelfryKit() {
    }

    static final String WOOD = "DARK_OAK";
    /** The bellwarden knights' colours (as in the tundra camp), the Order of Silence's violet. */
    static final String KNIGHT = "BLUE", KNIGHT2 = "WHITE", CULT = "PURPLE";

    static final Mat[] ROCK = {Mat.of("COBBLED_DEEPSLATE"), Mat.of("DEEPSLATE"), Mat.of("TUFF"), Mat.of("TUFF")};
    static final Mat[] PAVE = {Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("TUFF")};
    static final String[] STEP_TOP = {"MOSSY_COBBLESTONE", "TUFF", "POLISHED_TUFF", "MOSS_BLOCK"};
    static final String[] STEP_BODY = {"TUFF", "COBBLED_DEEPSLATE", "DEEPSLATE", "DEEPSLATE"};

    /** Waystone pad: nothing above the ground within this radius (shrine + arrival room). */
    static final double SHRINE_CLEAR = 10.5;

    static boolean nearShrine(int[] way, int x, int z) {
        return way != null && Math.hypot(x + 0.5 - (way[0] + 0.5), z + 0.5 - (way[1] + 0.5)) < SHRINE_CLEAR;
    }

    // ------------------------------------------------------------------ bridges onto islands

    /**
     * Abutments: wherever a bridge deck runs over island ground that falls away under it (the rim drop), the gap is
     * filled with rock down to the ground so the deck grows out of the island; where the ground rises over the deck the
     * walking space is dug out.
     */
    static void abut(BlockPlan plan, Sky sky, SkyBridges.Span span, long salt) {
        for (Map.Entry<Long, Double> e : span.surface.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            int top = sky.top(x, z);
            if (top == Sky.NONE) continue;
            double q = e.getValue();
            int solid = q - Math.floor(q) < 0.25 ? (int) Math.floor(q) - 1 : (int) Math.floor(q);
            int feet = solid + 1;
            if (top < solid - 1 && top >= solid - 12) {
                for (int y = top + 1; y < solid; y++) {
                    if (plan.get(x, y, z) == null) plan.set(x, y, z, ramp(ROCK, (y - top) / (double) (solid - top) * 0.7
                            + 0.25 * Rand.patch(salt, x, y, z, 2.0)).block());
                }
            }
            if (top >= feet) {
                for (int y = feet; y <= Math.min(top, feet + 4); y++) {
                    BlockSpec b = plan.get(x, y, z);
                    if (b == null) plan.set(x, y, z, BlockSpec.AIR);
                }
            }
        }
    }

    static Mat ramp(Mat[] r, double l) {
        return r[(int) Math.floor(Math.max(0, Math.min(0.999, l)) * r.length)];
    }

    /** Feet height {x, feetY, z} of a bridge foot on an island toward a point. */
    static double[] foot(Sky sky, Sky.Isle is, double tx, double tz, double inset) {
        int[] e = sky.edge(is, tx, tz, inset);
        return new double[]{e[0] + 0.5, e[2] + 1, e[1] + 0.5};
    }

    // ------------------------------------------------------------------ island dressing

    /**
     * A small wind-bent tree on an island top: a stripped dark oak trunk leaning away from the wind {@code leanDeg}
     * (0 = east, 90 = south) as it rises, one or two short limbs, a flat crown of dark oak leaves swept to the lee side.
     */
    static void windTree(BlockPlan plan, int x, int y, int z, int h, double leanDeg, long salt) {
        double lx = Math.cos(Math.toRadians(leanDeg)), lz = Math.sin(Math.toRadians(leanDeg));
        double px = x + 0.5, pz = z + 0.5;
        int prevX = x, prevZ = z;
        for (int k = 1; k <= h; k++) {
            double t = k / (double) h;
            px = x + 0.5 + lx * h * 0.55 * t * t;
            pz = z + 0.5 + lz * h * 0.55 * t * t;
            int bx = (int) Math.floor(px), bz = (int) Math.floor(pz);
            if (bx != prevX || bz != prevZ) {
                // keep the trunk joined: a bridging log on the old column at this height
                plan.set(prevX, y + k, prevZ, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (bx != prevX ? "x" : "z")));
            }
            plan.set(bx, y + k, bz, BlockSpec.of(k == 1 ? "DARK_OAK_LOG" : "STRIPPED_DARK_OAK_LOG", "axis=y"));
            prevX = bx;
            prevZ = bz;
        }
        plan.set(x, y + 1, z, BlockSpec.of("DARK_OAK_WOOD", "axis=y"));
        // a limb out to the lee side two thirds up
        int ly = y + Math.max(2, h * 2 / 3);
        int ex = (int) Math.floor(px + lx * 2.2), ez = (int) Math.floor(pz + lz * 2.2);
        plan.setIfAbsent((int) Math.floor(px + lx * 1.1), ly, (int) Math.floor(pz + lz * 1.1),
                BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (Math.abs(lx) > Math.abs(lz) ? "x" : "z")));
        // crown: flattened blob shifted downwind
        double ccx = px + lx * 1.6, ccz = pz + lz * 1.6, ccy = y + h + 0.6;
        double r = 2.4 + h * 0.18;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    int bx = (int) Math.floor(ccx) + dx, by = (int) Math.floor(ccy) + dy, bz = (int) Math.floor(ccz) + dz;
                    double ux = (bx + 0.5 - ccx), uz = (bz + 0.5 - ccz), uy = (by + 0.5 - ccy) * 1.9;
                    // windward side clipped (the crown is combed downwind)
                    double up = ux * lx + uz * lz;
                    double rr = r * (up < 0 ? 0.62 : 1.0);
                    double d = Math.sqrt(ux * ux + uz * uz + uy * uy) / rr + 0.25 * Rand.patch(salt, bx, by, bz, 1.4);
                    if (d > 1) continue;
                    if (plan.get(bx, by, bz) == null) plan.set(bx, by, bz, BlockSpec.of("DARK_OAK_LEAVES", "persistent=true"));
                }
            }
        }
        plan.setIfAbsent(ex, ly + 1, ez, BlockSpec.of("DARK_OAK_LEAVES", "persistent=true"));
    }

    /** A low clump of fallen masonry on the ground round (cx, cz): blocks, slabs and stairs, the biggest pieces nearest. */
    static void rubble(BlockPlan plan, Ground g, double cx, double cz, double r, Mat[] stones, long salt) {
        int R = (int) Math.ceil(r);
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                int x = (int) Math.floor(cx) + dx, z = (int) Math.floor(cz) + dz;
                double d = Math.hypot(x + 0.5 - cx, z + 0.5 - cz) / r + 0.35 * Rand.patch(salt, x, z, 1.5);
                if (d > 1) continue;
                int y = g.top(x, z) + 1;
                if (plan.get(x, y, z) != null) continue;
                Mat m = stones[(int) Math.floor(Rand.u(salt + 1, x, z) * stones.length)];
                double u = Rand.u(salt + 2, x, z);
                if (d < 0.45 && u < 0.55) {
                    plan.set(x, y, z, m.block());
                    if (d < 0.2 && u < 0.25) plan.setIfAbsent(x, y + 1, z, m.slab(false));
                } else if (u < 0.4) {
                    plan.set(x, y, z, m.slab(false));
                } else if (u < 0.6) {
                    plan.set(x, y, z, m.stairs(Dir.values()[(int) (Rand.u(salt + 3, x, z) * 4)], false));
                }
            }
        }
    }

    /** A fallen column: deepslate drums lying along {@code along} from (x, y, z), a capital block at the far end. */
    static void drum(BlockPlan plan, int x, int y, int z, Dir along, int len, Mat cap) {
        String axis = along.dx != 0 ? "x" : "z";
        for (int k = 0; k < len; k++) {
            int bx = x + along.dx * k, bz = z + along.dz * k;
            plan.set(bx, y, bz, k == len - 1 && cap != null ? cap.block() : BlockSpec.of(k % 3 == 2 ? "POLISHED_BASALT" : "DEEPSLATE", "axis=" + axis));
        }
    }

    /** Pale moss hanging from under (x, y + 1, z): {@code len} blocks, the tip last. */
    static void hangMoss(BlockPlan plan, int x, int y, int z, int len) {
        for (int k = 0; k < len; k++) {
            if (plan.get(x, y - k, z) != null) return;
            plan.set(x, y - k, z, BlockSpec.of("PALE_HANGING_MOSS", "tip=" + (k == len - 1)));
        }
    }

    /**
     * Fringes the overhanging edges of a plan's solid cells with pale hanging moss and the odd chain: any cell with air
     * (no plan cell, no island) below it, in damp patches. Cheap: only the listed cells are tested.
     */
    static void mossUnder(BlockPlan plan, Sky sky, Iterable<int[]> cells, long salt) {
        for (int[] c : cells) {
            int x = c[0], y = c[1], z = c[2];
            if (plan.get(x, y - 1, z) != null) continue;
            int t = sky.top(x, z);
            if (t != Sky.NONE && t >= y - 1) continue;
            double p = Rand.patch(salt, x, y, z, 2.5);
            if (p < 0.25) continue;
            hangMoss(plan, x, y - 1, z, 1 + (int) (Rand.u(salt + 1, x, z) * (p > 0.5 ? 4 : 2)));
        }
    }

    // ------------------------------------------------------------------ bell fragments

    /** Bell profile: radius at height fraction v (0 = lip, 1 = crown), relative to the lip radius. */
    static double bellR(double v) {
        if (v < 0.08) return 1.0 - 0.6 * v;                       // flared lip
        return 0.95 - 0.38 * Math.pow((v - 0.08) / 0.92, 0.8) - 0.1 * Math.pow(Math.max(0, v - 0.85) / 0.15, 2);
    }

    /**
     * A piece of the great bell: a sector {@code arcDeg} wide of the bell's wall (lip radius {@code R}, height
     * {@code H}, wall {@code thick}) from height fraction {@code v0} to {@code v1}, its axis tilted {@code tiltDeg}
     * toward {@code facingDeg} (tilt −90 lays it on its side as a vault over the facing direction's opposite), placed
     * with the middle of its lip arc at (cx, cy, cz). The broken edges are ragged. The skin reads as a bell: verdigris
     * outside in weathering runs, bright copper inside, a gold band at the lip, two raised rings of cut copper and gold
     * on the fresh breaks.
     */
    static final class Bell {
        final double ox, oy, oz, ax, ay, az, ux, uy, uz, wx, wz, R, H, thick, half, v0, v1;
        final long salt;
        final String part;

        Bell(String part, double cx, double cy, double cz, double facingDeg, double tiltDeg, double R, double H, double thick,
             double arcDeg, double v0, double v1, long salt) {
            this.part = part;
            double f = Math.toRadians(facingDeg), t = Math.toRadians(tiltDeg);
            double hx = Math.cos(f), hz = Math.sin(f);
            ax = hx * Math.sin(t);
            ay = Math.cos(t);
            az = hz * Math.sin(t);
            ux = hx * Math.cos(t);
            uy = -Math.sin(t);
            uz = hz * Math.cos(t);
            wx = -hz;
            wz = hx;
            this.R = R;
            this.H = H;
            this.thick = thick;
            this.half = Math.toRadians(arcDeg) / 2;
            this.v0 = v0;
            this.v1 = v1;
            this.salt = salt;
            // the lip arc's middle sits R out from the bell axis along u
            ox = cx - ux * R;
            oy = cy - uy * R;
            oz = cz - uz * R;
        }

        /** {height fraction v, radial distance, angle} of a point. */
        double[] local(double x, double y, double z) {
            double dx = x - ox, dy = y - oy, dz = z - oz;
            double h = dx * ax + dy * ay + dz * az, pu = dx * ux + dy * uy + dz * uz, pw = dx * wx + dz * wz;
            return new double[]{h / H, Math.hypot(pu, pw), Math.atan2(pw, pu)};
        }

        Sdf sdf() {
            return (x, y, z) -> {
                double[] l = local(x, y, z);
                double v = l[0], rho = l[1], ang = l[2];
                double rag = 0.06 * Rand.patch(salt, x, y, z, 1.6);
                double dWall = Math.abs(rho - R * bellR(Math.max(0, Math.min(1, v)))) - thick / 2;
                double dV = Math.max((v0 + rag) - v, v - (v1 + rag)) * H;
                double dA = (Math.abs(ang) - (half + rag)) * Math.max(1, rho);
                return Math.max(dWall, Math.max(dV, dA));
            };
        }

        void addTo(Sculpture s) {
            double m = Math.max(R, H) * 1.3 + 2;
            double cx = ox + ax * H / 2, cy = oy + ay * H / 2, cz = oz + az * H / 2;
            s.add(part, sdf(), new double[]{cx - m, cy - m, cz - m, cx + m, cy + m, cz + m}, 0);
        }

        /** Skin for this piece's cells (others go to {@code other}). */
        Skin skin(Skin other) {
            return c -> {
                if (!c.part.equals(part)) return other == null ? null : other.pick(c);
                double[] l = local(c.x + 0.5, c.y + 0.5, c.z + 0.5);
                double v = l[0], rho = l[1], ang = l[2];
                double wallR = R * bellR(Math.max(0, Math.min(1, v)));
                boolean outside = rho >= wallR;
                boolean edge = Math.abs(ang) > half - 0.9 / Math.max(1, rho) || v > v1 - 0.6 / H || (v < v0 + 0.6 / H && v0 > 0.02);
                if (edge && v0 >= 0) {
                    if (Rand.u(salt + 9, c.x, c.y, c.z) < 0.5) return Mat.of("RAW_GOLD_BLOCK", null, null, null);
                }
                if (v < 0.07) return Mat.of("GOLD_BLOCK", null, null, null);                         // the lip band
                if (Math.abs(v - 0.16) < 0.022 || Math.abs(v - 0.58) < 0.02) {
                    return outside ? Mat.of("WAXED_OXIDIZED_CUT_COPPER") : Mat.of("WAXED_CUT_COPPER");
                }
                if (!outside) {
                    double p = Rand.patch(salt + 4, c.x, c.y, c.z, 2.4);
                    return p > 0.3 ? Mat.of("WAXED_EXPOSED_COPPER") : Mat.of("WAXED_COPPER_BLOCK");
                }
                // outside: verdigris with weathered runs where rain does not reach (the underside of a tilted piece)
                double run = Rand.patch(salt + 5, c.x * 1.2, c.y * 0.25, c.z * 1.2, 2.0);
                if (c.ny < -0.35 || run > 0.55) return Mat.of("WAXED_WEATHERED_COPPER");
                return Mat.of("WAXED_OXIDIZED_COPPER");
            };
        }
    }
}
