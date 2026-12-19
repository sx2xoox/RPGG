package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.HashMap;
import java.util.Map;

/**
 * Timber engineering (docs/WORLD.md §1.6–1.7, §3.3): trestle bridges and causeways that carry a road over water or a
 * dip on log bents with cap beams and knee braces, railings with lantern posts, and raised water flumes. Decks follow a
 * smooth height profile in half-block steps (slabs), so every span is walkable without jumping.
 */
public final class Timber {
    private Timber() {
    }

    /**
     * Materials: {@code deck} planks family, {@code post} upright log, {@code beam} horizontal log, {@code rail} the
     * railing block (fence, wall or bars), {@code lantern} hung from lamp posts, a bent every {@code bentEvery} blocks,
     * a lamp every {@code lampEvery} blocks (0 = none), {@code footing} stone under posts that stand on dry ground.
     */
    public record Style(Mat deck, String post, String beam, String rail, String lantern, int bentEvery, int lampEvery,
                        String footing) {
    }

    /** One deck column: surface height in half blocks and position along the span. */
    record Col(int surf2, double along, double side) {
    }

    /**
     * A trestle deck along {@code pts} (x0, z0, x1, z1, ...) of {@code width} with walking surface height {@code surf}
     * per point (interpolated). Returns the deck columns' surface heights (block top, in half blocks) by column key.
     */
    public static Map<Long, Integer> trestle(BlockPlan plan, Ground g, double[] pts, double[] surf, double width, Style st,
                                             long salt) {
        Map<Long, Col> cols = new HashMap<>();
        double half = width / 2;
        double run = 0;
        for (int i = 0; i + 3 < pts.length; i += 2) {
            double ax = pts[i], az = pts[i + 1], bx = pts[i + 2], bz = pts[i + 3];
            double dx = bx - ax, dz = bz - az, len = Math.hypot(dx, dz);
            if (len < 1e-6) continue;
            double sa = surf[i / 2], sb = surf[i / 2 + 1];
            int x0 = (int) Math.floor(Math.min(ax, bx) - half - 1), x1 = (int) Math.ceil(Math.max(ax, bx) + half + 1);
            int z0 = (int) Math.floor(Math.min(az, bz) - half - 1), z1 = (int) Math.ceil(Math.max(az, bz) + half + 1);
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    double px = x + 0.5, pz = z + 0.5;
                    double t = ((px - ax) * dx + (pz - az) * dz) / (len * len);
                    if (t < -0.02 || t > 1.02) continue;
                    t = Math.max(0, Math.min(1, t));
                    double side = ((px - ax) * dz - (pz - az) * dx) / len;
                    if (Math.abs(side) > half) continue;
                    double s = sa + (sb - sa) * t;
                    long k = key(x, z);
                    Col old = cols.get(k);
                    if (old == null || Math.abs(side) < Math.abs(old.side())) {
                        cols.put(k, new Col((int) Math.round(s * 2), run + t * len, side));
                    }
                }
            }
            run += len;
        }
        Map<Long, Integer> out = new HashMap<>();
        // deck surface + the stringer row under it
        for (Map.Entry<Long, Col> e : cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            Col c = e.getValue();
            int top = c.surf2() / 2;           // block whose top is the surface (or the slab level when odd)
            boolean slab = (c.surf2() & 1) == 1;
            boolean edge = Math.abs(c.side()) > half - 1;
            if (slab) {
                plan.set(x, top, z, st.deck().slab(false));
                plan.set(x, top - 1, z, edge ? BlockSpec.of(st.beam(), axisAlong(pts)) : st.deck().block());
            } else {
                plan.set(x, top - 1, z, st.deck().block());
                if (edge) plan.set(x, top - 2, z, BlockSpec.of(st.beam(), axisAlong(pts)));
            }
            for (int y = top + (slab ? 1 : 0); y <= top + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            out.put(e.getKey(), c.surf2());
        }
        // railings on the outermost columns; bents and lamp posts by distance along the span
        for (Map.Entry<Long, Col> e : cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            Col c = e.getValue();
            boolean outer = false;
            for (Dir d : Dir.values()) {
                if (!cols.containsKey(key(x + d.dx, z + d.dz))) {
                    // only the long sides get rails (the ends stay open to the road)
                    if (c.along() > 0.8 && c.along() < run - 0.8) outer = true;
                }
            }
            if (!outer) continue;
            int top = c.surf2() / 2;
            int railY = (c.surf2() & 1) == 1 ? top + 1 : top;
            int slot = (int) Math.floor(c.along());
            boolean lamp = st.lampEvery() > 0 && slot % st.lampEvery() == st.lampEvery() / 2;
            boolean postHere = slot % st.bentEvery() == 0;
            if (lamp) {
                plan.set(x, railY, z, BlockSpec.of(st.post(), "axis=y"));
                plan.set(x, railY + 1, z, BlockSpec.of(st.rail()));
                plan.set(x, railY + 2, z, BlockSpec.of(st.lantern(), "hanging=false"));
            } else if (postHere) {
                plan.set(x, railY, z, BlockSpec.of(st.post(), "axis=y"));
            } else {
                plan.set(x, railY, z, BlockSpec.of(st.rail()));
            }
        }
        // bents: posts under both deck edges every bentEvery blocks, cap beam across, knee braces
        for (Map.Entry<Long, Col> e : cols.entrySet()) {
            Col c = e.getValue();
            int slot = (int) Math.floor(c.along());
            if (slot % st.bentEvery() != 0 || c.along() < 1.5 || c.along() > run - 1.5) continue;
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            int top = c.surf2() / 2;
            int capY = ((c.surf2() & 1) == 1 ? top - 2 : top - 3);
            plan.set(x, capY, z, BlockSpec.of(st.beam(), axisAcross(pts)));
            // tall bents: horizontal girts across the whole bent every five blocks down (a ladder frame, not stilts)
            int gCol = g.top(x, z);
            if (capY - gCol > 8) {
                for (int ty = capY - 5; ty > gCol + 2; ty -= 5) {
                    if (plan.get(x, ty, z) == null || plan.get(x, ty, z).isAir()) plan.set(x, ty, z, BlockSpec.of(st.beam(), axisAcross(pts)));
                }
            }
            if (Math.abs(c.side()) > half - 1.2) {
                int gTop = g.top(x, z);
                for (int y = capY - 1; y > gTop; y--) plan.set(x, y, z, BlockSpec.of(st.post(), "axis=y"));
                if (!g.wet(x, z) && st.footing() != null) plan.set(x, gTop, z, BlockSpec.of(st.footing()));
                // knee brace toward the centre under the cap
                Dir in = inward(pts, c.side());
                if (in != null && capY - 1 > gTop + 1) {
                    BlockSpec cur = plan.get(x + in.dx, capY - 1, z + in.dz);
                    if (cur == null) plan.set(x + in.dx, capY - 1, z + in.dz, st.deck().stairs(in.opposite(), true));
                }
                // tie beam halfway down tall bents
                if (capY - gTop > 7) {
                    int ty = (capY + gTop) / 2;
                    plan.set(x, ty, z, BlockSpec.of(st.post(), "axis=y"));
                }
            }
        }
        return out;
    }

    /**
     * A raised flume: a one-block water channel along axis-aligned runs through {@code way} (x0, z0, x1, z1, ...) at
     * water level {@code waterY}, planked floor and sides, carried on log posts every {@code every} blocks with stone
     * footings. The water is placed as still source blocks sealed on every side, so nothing flows.
     */
    public static void flume(BlockPlan plan, Ground g, int[] way, int waterY, String planks, String post, String beam, int every,
                             String footing) {
        java.util.LinkedHashSet<Long> water = new java.util.LinkedHashSet<>();
        int n = 0;
        for (int i = 0; i + 3 < way.length; i += 2) {
            int ax = way[i], az = way[i + 1], bx = way[i + 2], bz = way[i + 3];
            int sx = Integer.signum(bx - ax), sz = Integer.signum(bz - az);
            int x = ax, z = az;
            while (true) {
                water.add(key(x, z));
                if (x == bx && z == bz) break;
                x += sx;
                z += sz;
            }
        }
        for (long k : water) {
            int x = (int) (k >> 32), z = (int) k;
            plan.set(x, waterY, z, BlockSpec.of("WATER", "level=0"));
            plan.set(x, waterY - 1, z, Mat.of(planks).block());
            for (Dir d : Dir.values()) {
                long nk = key(x + d.dx, z + d.dz);
                if (water.contains(nk)) continue;
                plan.set(x + d.dx, waterY, z + d.dz, Mat.of(planks).block());
                plan.set(x + d.dx, waterY - 1, z + d.dz, BlockSpec.of(beam, "axis=" + (d.dx != 0 ? "z" : "x")));
                plan.setIfAbsent(x + d.dx, waterY + 1, z + d.dz, Mat.of(planks).slab(false));
            }
        }
        // stringer under the trough and trestle bents: paired legs that splay out below mid-height, tie beams, footings
        for (int i = 0; i + 3 < way.length; i += 2) {
            int ax = way[i], az = way[i + 1], bx = way[i + 2], bz = way[i + 3];
            int sx = Integer.signum(bx - ax), sz = Integer.signum(bz - az);
            int px = sz != 0 ? 1 : 0, pz = sx != 0 ? 1 : 0;           // across the run
            String along = sx != 0 ? "axis=x" : "axis=z", across = sx != 0 ? "axis=z" : "axis=x";
            int len = Math.abs(bx - ax) + Math.abs(bz - az);
            for (int t = 0; t <= len; t++) {
                int x = ax + sx * t, z = az + sz * t;
                plan.setIfAbsent(x, waterY - 2, z, BlockSpec.of(beam, along));
                if ((n++ % every) != 0 || t == 0 && i > 0) continue;
                int top = waterY - 3;
                plan.set(x, waterY - 2, z, BlockSpec.of(beam, across));
                for (int side = -1; side <= 1; side += 2) {
                    plan.set(x + px * side, waterY - 2, z + pz * side, BlockSpec.of(beam, across));
                    int lx = x + px * side, lz = z + pz * side;
                    int gTop = g.top(lx, lz);
                    int mid = (top + gTop) / 2;
                    boolean splay = top - gTop > 7;
                    for (int y = top; y > gTop; y--) {
                        int ox = splay && y < mid ? px * side : 0, oz = splay && y < mid ? pz * side : 0;
                        plan.set(lx + ox, y, lz + oz, BlockSpec.of(post, "axis=y"));
                        if (splay && y == mid) {
                            plan.set(lx + px * side, y, lz + pz * side, Mat.of(planks).stairs(Dir.of(-px * side, -pz * side), true));
                        }
                    }
                    int fx = lx + (splay ? px * side : 0), fz = lz + (splay ? pz * side : 0);
                    int fTop = g.top(fx, fz);
                    if (footing != null && !g.wet(fx, fz)) plan.set(fx, fTop, fz, BlockSpec.of(footing));
                    for (int y = fTop + 1; y < g.top(lx, lz) + 1 && splay; y++) plan.set(fx, y, fz, BlockSpec.of(post, "axis=y"));
                }
                // tie beams across the bent every 5 blocks down, reaching the legs (which stand two out once splayed)
                int gMid = g.top(x, z);
                for (int y = top - 4; y > gMid + 2; y -= 5) {
                    plan.set(x, y, z, BlockSpec.of(beam, across));
                    for (int side = -1; side <= 1; side += 2) {
                        int lx = x + px * side, lz = z + pz * side;
                        int gTop = g.top(lx, lz), mid = (top + gTop) / 2;
                        if (top - gTop > 7 && y < mid && y > gTop) plan.set(lx, y, lz, BlockSpec.of(beam, across));
                    }
                }
            }
        }
    }

    static String axisAlong(double[] pts) {
        double dx = pts[pts.length - 2] - pts[0], dz = pts[pts.length - 1] - pts[1];
        return "axis=" + (Math.abs(dx) > Math.abs(dz) ? "x" : "z");
    }

    static String axisAcross(double[] pts) {
        double dx = pts[pts.length - 2] - pts[0], dz = pts[pts.length - 1] - pts[1];
        return "axis=" + (Math.abs(dx) > Math.abs(dz) ? "z" : "x");
    }

    /** Horizontal direction from a deck edge toward the centre line. */
    static Dir inward(double[] pts, double side) {
        double dx = pts[pts.length - 2] - pts[0], dz = pts[pts.length - 1] - pts[1];
        // side > 0 lies to the right of travel (dz, -dx); inward points back
        double ix = side > 0 ? -dz : dz, iz = side > 0 ? dx : -dx;
        return Dir.of(ix, iz);
    }

    static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    /** Lightly weathered plank choice by patch (mostly the main planks, some darker repairs). */
    public static String weathered(String main, String repair, long salt, int x, int y, int z) {
        return Rand.patch(salt, x, y, z, 3) > 0.55 ? repair : main;
    }
}
