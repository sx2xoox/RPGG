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

    /**
     * Last pass over a plan round a shrine: nothing above the ground inside r 9.5 (vault ribs and wall heads overhead
     * included) except a step, slab or carpet lying on the ground, so the shrine's ring stays open to the sky.
     */
    static void clearShrine(BlockPlan plan, Ground g, int[] way) {
        if (way == null) return;
        for (long k : new java.util.ArrayList<>(plan.cells().keySet())) {
            int x = BlockPlan.keyX(k), y = BlockPlan.keyY(k), z = BlockPlan.keyZ(k);
            if (Math.hypot(x + 0.5 - (way[0] + 0.5), z + 0.5 - (way[1] + 0.5)) > 9.6) continue;
            BlockSpec b = plan.cells().get(k);
            int top = g.top(x, z);
            if (b.isAir() || y <= top) continue;
            String m = b.material();
            if (y == top + 1 && (m.endsWith("_STAIRS") || m.endsWith("_SLAB") || m.endsWith("_CARPET"))) continue;
            plan.remove(x, y, z);
        }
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
    // ------------------------------------------------------------------ islets and props shared by the sites

    /**
     * A pass-through islet (e.g. chain_steps): the walk from the incoming bridge foot (toward {@code from}, {@code inset}
     * in from the rim) to {@code outFoot}, a toppled pinnacle beside it, a stone lantern at the turn, a wind tree, moss
     * off the rim.
     */
    static void passIsle(BlockPlan plan, Ground g, Sky sky, Sky.Isle is, Sky.Isle from, double inset, double[] outFoot, long salt) {
        double[] a = foot(sky, is, from.x(), from.z(), inset);
        LastLanding.path(plan, g, sky, new double[]{a[0], a[2], (a[0] + outFoot[0]) / 2 + 1, (a[2] + outFoot[2]) / 2 - 1, outFoot[0], outFoot[2]}, 2.5, salt);
        double mx = (a[0] + outFoot[0]) / 2, mz = (a[2] + outFoot[2]) / 2;
        double dx = outFoot[0] - a[0], dz = outFoot[2] - a[2], l = Math.max(1, Math.hypot(dx, dz));
        int px = (int) Math.floor(mx - dz / l * 5), pz = (int) Math.floor(mz + dx / l * 5);
        if (sky.top(px, pz) != Sky.NONE) fallenPinnacle(plan, sky, px, pz, Dir.of(dx, dz), salt + 1);
        int lx = (int) Math.floor(mx + dz / l * 3), lz = (int) Math.floor(mz - dx / l * 3);
        int lt = sky.top(lx, lz);
        if (lt != Sky.NONE && plan.get(lx, lt + 1, lz) == null) {
            plan.set(lx, lt + 1, lz, BlockSpec.of("POLISHED_TUFF_WALL"));
            plan.set(lx, lt + 2, lz, BlockSpec.of("LANTERN", "hanging=false,waterlogged=false"));
        }
        int tx = (int) Math.floor(mx + dz / l * 6), tz = (int) Math.floor(mz - dx / l * 6);
        if (LastLanding.clear(plan, g, sky, tx, tz, 1)) windTree(plan, tx, sky.top(tx, tz), tz, 5, 35, salt + 2);
        LastLanding.mossRim(plan, sky, is, salt + 3);
    }

    /** The point of a link's decks whose distance from (cx, cz) is nearest {@code dist}: {x, feetY, z}, or null. */
    static double[] spanPoint(Links.Built b, double cx, double cz, double dist) {
        double best = Double.MAX_VALUE;
        double[] out = null;
        for (SkyBridges.Span sp : b.spans()) {
            for (Map.Entry<Long, Double> e : sp.surface.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                double d = Math.abs(Math.hypot(x + 0.5 - cx, z + 0.5 - cz) - dist);
                if (d < best) {
                    best = d;
                    out = new double[]{x + 0.5, e.getValue(), z + 0.5};
                }
            }
        }
        return out;
    }

    /**
     * A toppled pinnacle lying on an island from (x, z) along {@code along}: a 2-wide shaft of weathered tuff and
     * deepslate, its dressed base, the verdigris finial at the far end, rubble round the broken foot.
     */
    static void fallenPinnacle(BlockPlan plan, Sky sky, int x, int z, Dir along, long salt) {
        gg.resona.zone.build.kit.Cathedral.Style st = gg.resona.zone.build.kit.Cathedral.BELFRY;
        Dir side = along.cw(1);
        for (int k = 0; k < 6; k++) {
            for (int w = 0; w <= 1; w++) {
                int bx = x + along.dx * k + side.dx * w, bz = z + along.dz * k + side.dz * w;
                int t = sky.top(bx, bz);
                if (t == Sky.NONE) continue;
                plan.set(bx, t + 1, bz, gg.resona.zone.build.kit.Cathedral.stone(st, bx, t + 1, bz, t - 3, salt).block());
                if (k < 4) plan.set(bx, t + 2, bz, gg.resona.zone.build.kit.Cathedral.stone(st, bx, t + 2, bz, t - 3, salt).block());
                else if (k == 4) plan.set(bx, t + 2, bz, st.trim().stairs(along, false));
            }
        }
        int fx = x + along.dx * 6, fz = z + along.dz * 6, ft = sky.top(fx, fz);
        if (ft != Sky.NONE) {
            plan.set(fx, ft + 1, fz, st.dress().block());
            int gx = fx + along.dx, gz = fz + along.dz;
            if (sky.top(gx, gz) != Sky.NONE) {
                plan.set(gx, ft + 1, gz, BlockSpec.of("WAXED_OXIDIZED_LIGHTNING_ROD", "facing=" + along.id() + ",powered=false,waterlogged=false"));
            }
        }
        for (int k = 1; k <= 3; k++) {
            int rx = x - along.dx * k + side.dx * (k % 2), rz = z - along.dz * k + side.dz * (k % 2);
            int rt = sky.top(rx, rz);
            if (rt == Sky.NONE || plan.get(rx, rt + 1, rz) != null) continue;
            plan.set(rx, rt + 1, rz, Rand.u(salt + 3, k) < 0.5 ? st.cracked().block() : st.wall()[1].slab(false));
        }
    }

    /**
     * A small patched sky skiff moored off the rim at {@code bearing} (degrees, 0 = east): a spruce hull 9 long lying
     * along the rim just past it, a gunwale of stripped logs, a mast with a bellied sail of sewn orange and brown wool, a
     * plank to the island and two mooring chains to a post.
     */
    static void skiff(BlockPlan plan, Sky sky, Sky.Isle is, double bearing, long salt) {
        double reach = sky.reach(is, bearing);
        double hx = Math.cos(Math.toRadians(bearing)), hz = Math.sin(Math.toRadians(bearing));
        int rx = (int) Math.floor(is.x() + hx * (reach - 1.5)), rz = (int) Math.floor(is.z() + hz * (reach - 1.5));
        int rimTop = sky.top(rx, rz);
        if (rimTop == Sky.NONE) return;
        Dir out = Dir.of(hx, hz), along = out.cw(1);
        int cx = rx + out.dx * 4, cz = rz + out.dz * 4;
        int deck = rimTop;
        int half = 4;
        for (int u = -half; u <= half; u++) {
            int beam = Math.abs(u) >= half - 1 ? 0 : 1;           // tapered ends
            for (int w = -beam - 1; w <= beam + 1; w++) {
                int x = cx + along.dx * u + out.dx * w, z = cz + along.dz * u + out.dz * w;
                boolean side = Math.abs(w) == beam + 1;
                if (side) {
                    plan.set(x, deck, z, BlockSpec.of("SPRUCE_PLANKS"));
                    plan.set(x, deck + 1, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=" + (along.dx != 0 ? "x" : "z")));
                    plan.set(x, deck - 1, z, BlockSpec.of("SPRUCE_STAIRS", "facing=" + (w < 0 ? out.id() : out.opposite().id()) + ",half=top,shape=straight,waterlogged=false"));
                } else {
                    plan.set(x, deck, z, BlockSpec.of(Rand.patch(salt, x, z, 1.6) > 0.3 ? "DARK_OAK_PLANKS" : "SPRUCE_PLANKS"));
                    plan.set(x, deck - 1, z, BlockSpec.of("DARK_OAK_PLANKS"));
                    if (w == 0) plan.set(x, deck - 2, z, BlockSpec.of("STRIPPED_DARK_OAK_LOG", "axis=" + (along.dx != 0 ? "x" : "z")));
                }
            }
            // stem and stern posts
            if (Math.abs(u) == half) {
                int x = cx + along.dx * u, z = cz + along.dz * u;
                plan.set(x, deck + 1, z, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
                plan.set(x, deck + 2, z, BlockSpec.of("SPRUCE_FENCE"));
            }
        }
        // mast and sail (bellied toward the island's lee, out)
        int mx = cx, mz = cz;
        for (int y = deck + 1; y <= deck + 9; y++) plan.set(mx, y, mz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
        plan.set(mx, deck + 10, mz, BlockSpec.of("SPRUCE_FENCE"));
        for (int u = -3; u <= 3; u++) plan.set(mx + along.dx * u, deck + 9, mz + along.dz * u, BlockSpec.of("SPRUCE_FENCE"));
        for (int y = deck + 4; y <= deck + 8; y++) {
            for (int u = -3; u <= 3; u++) {
                if (u == 0) continue;
                int belly = (y >= deck + 5 && y <= deck + 7 && Math.abs(u) <= 2) ? 1 : 0;
                int x = mx + along.dx * u + out.dx * belly, z = mz + along.dz * u + out.dz * belly;
                boolean patch = Rand.patch(salt + 1, u, y, 1.4) > 0.35;
                plan.set(x, y, z, BlockSpec.of(patch ? "BROWN_WOOL" : (Math.floorMod(u, 2) == 0 ? "ORANGE_WOOL" : "WHITE_WOOL")));
            }
        }
        for (int u = -3; u <= 3; u += 6) plan.set(mx + along.dx * u, deck + 3, mz + along.dz * u, BlockSpec.of("IRON_CHAIN", "axis=y"));
        // plank to the rim and a mooring post
        for (int k = 1; k <= 3; k++) {
            int x = cx - out.dx * (1 + k), z = cz - out.dz * (1 + k);
            int t = sky.top(x, z);
            if (t != Sky.NONE && t >= deck) break;
            plan.set(x, deck, z, BlockSpec.of("SPRUCE_SLAB", "type=top,waterlogged=false"));
        }
        int px = rx - out.dx * 2 + along.dx * 3, pz = rz - out.dz * 2 + along.dz * 3;
        int pt = sky.top(px, pz);
        if (pt != Sky.NONE) {
            plan.set(px, pt + 1, pz, BlockSpec.of("STRIPPED_SPRUCE_LOG", "axis=y"));
            plan.set(px, pt + 2, pz, BlockSpec.of("SPRUCE_FENCE"));
            plan.set(px, pt + 3, pz, BlockSpec.of("LANTERN", "hanging=false,waterlogged=false"));
        }
        plan.set(cx + along.dx * half, deck + 3, cz + along.dz * half, BlockSpec.of("LANTERN", "hanging=false,waterlogged=false"));
    }
}
