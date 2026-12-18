package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Stairs carved into a steep face that wraps round a centre (a crater wall, a gorge side, a mountain shoulder):
 * docs/WORLD.md §1.5 "어디든 걸어서 간다" and §3.7 사제의 계단. A flight runs <em>along</em> the face between two bearings
 * and descends with it; at every step the tread is placed on the face's own contour for that height (searched in the
 * terrain model), a little toward the drop, so the wall-side half of the tread is cut into the rock and the drop-side
 * half sits on a short built footing — the stair reads as hewn from the cliff, never as a ramp bolted onto it.
 *
 * <p>Collect flights and flat walks with a {@link Builder}, then {@link Builder#build} emits: treads (a dressed
 * stone mix by patches), stairs wherever a neighbouring tread is one higher (every step is walkable), head room, the
 * cut face lined with dressed stone on the wall side, footings down to the ground on the drop side (dark and wet at
 * the foot, lighter toward the tread), and a parapet of wall posts on the drop side with lamp posts at intervals.
 * Pure function of its inputs.
 */
public final class CliffStair {
    private CliffStair() {
    }

    /**
     * Materials. {@code treads} dark → light (patch-picked), {@code step} the stair family, {@code footing} ramp from the
     * foot (wet, dark) to just under the tread, {@code lining} dressed stone on the cut face ({@code liningAccent} on
     * every few blocks), {@code parapet} a wall block family, {@code lamp} hung on the parapet posts.
     */
    public record Style(Mat[] treads, Mat step, String[] footing, String[] lining, String liningAccent, Mat parapet,
                        String lamp) {
    }

    /** Where a tread column came from: tread y, signed offset from the centre line (+ = wall side), arc sample. */
    public record Tread(int y, double lateral, int flight) {
    }

    /** Radius (from the centre) where the face drops to {@code h} along bearing {@code angDeg}, searched inward from rOut. */
    public static double contour(Ground g, double cx, double cz, double angDeg, double h, double rIn, double rOut) {
        double a = Math.toRadians(angDeg), ca = Math.cos(a), sa = Math.sin(a);
        for (double r = rOut; r >= rIn; r -= 0.5) {
            int x = (int) Math.floor(cx + r * ca), z = (int) Math.floor(cz + r * sa);
            if (g.top(x, z) <= h) return r;
        }
        return rIn;
    }

    public static final class Builder {
        private final Ground g;
        private final double cx, cz;
        private final Map<Long, Tread> treads = new LinkedHashMap<>();
        /** Centre line samples {x, z, y, outX, outZ, flight}. */
        public final List<double[]> line = new ArrayList<>();
        /** Lamp / shrine spots {x, z, y, outX, outZ} chosen along the flights (every landing and every ~12 blocks). */
        public final List<double[]> landings = new ArrayList<>();
        private int flights;

        public Builder(Ground g, double cx, double cz) {
            this.g = g;
            this.cx = cx;
            this.cz = cz;
        }

        public Map<Long, Tread> treads() {
            return treads;
        }

        /**
         * A flight from bearing {@code a0} at height {@code yTop} to {@code a1} at {@code yBot} (either may be higher), on
         * the contour, {@code inset} blocks toward the centre from it, {@code width} wide. A flat landing three blocks
         * long breaks the flight every {@code landEvery} blocks of descent. Radii are searched in [rIn, rOut].
         *
         * @return the last centre sample {x, z, y}
         */
        public double[] flight(double a0, double a1, double yTop, double yBot, double inset, double width, double rIn,
                               double rOut, int landEvery) {
            int f = flights++;
            double rMid = contour(g, cx, cz, (a0 + a1) / 2, (yTop + yBot) / 2, rIn, rOut);
            double len = Math.abs(Math.toRadians(a1 - a0)) * rMid;
            double drop = yTop - yBot;
            int nLand = landEvery > 0 ? (int) Math.floor(Math.abs(drop) / landEvery) : 0;
            double flat = 3.0 * nLand;
            int n = Math.max(2, (int) Math.ceil(len / 0.5));
            double[] ys = new double[n + 1];
            double[] rs = new double[n + 1];
            double sloped = Math.max(1, len - flat);
            // height by arc length: descend at a constant rate, pausing on landings spaced evenly through the drop
            for (int i = 0; i <= n; i++) {
                double s = len * i / n;
                double done = 0, pos = 0;
                double seg = sloped / (nLand + 1);
                double y = yTop;
                for (int k = 0; k <= nLand; k++) {
                    double run = Math.min(seg, Math.max(0, s - pos));
                    done += run;
                    pos += seg;
                    if (s <= pos) break;
                    pos += 3;
                    if (s <= pos) break;
                }
                y = yTop - drop * Math.min(1, done / sloped);
                ys[i] = y;
                double a = a0 + (a1 - a0) * i / n;
                rs[i] = contour(g, cx, cz, a, y - 1.0, rIn, rOut) - inset;
            }
            // smooth the radius (flutes and bays in the face would make the stair wriggle), then limit its change
            double[] sm = new double[n + 1];
            for (int i = 0; i <= n; i++) {
                double sum = 0;
                int c = 0;
                for (int k = Math.max(0, i - 10); k <= Math.min(n, i + 10); k++) {
                    sum += rs[k];
                    c++;
                }
                sm[i] = sum / c;
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 1; i <= n; i++) sm[i] = Math.max(sm[i - 1] - 0.35, Math.min(sm[i - 1] + 0.35, sm[i]));
                for (int i = n - 1; i >= 0; i--) sm[i] = Math.max(sm[i + 1] - 0.35, Math.min(sm[i + 1] + 0.35, sm[i]));
            }
            double[] last = null;
            for (int i = 0; i <= n; i++) {
                double a = Math.toRadians(a0 + (a1 - a0) * i / n);
                double ox = Math.cos(a), oz = Math.sin(a);
                double x = cx + sm[i] * ox, z = cz + sm[i] * oz;
                line.add(new double[]{x, z, ys[i], ox, oz, f});
                last = new double[]{x, z, ys[i]};
                stamp(x, z, ys[i], ox, oz, width, f);
            }
            // lamp spots: start, every ~12 blocks of arc, end
            int every = (int) Math.round(12 / (len / n));
            for (int i = 0; i <= n; i += Math.max(1, every)) {
                double[] q = line.get(line.size() - 1 - n + i);
                landings.add(new double[]{q[0], q[1], Math.floor(q[2] + 0.5), q[3], q[4]});
            }
            return last;
        }

        /** A flat or gently sloping walk (across a ledge, between flights) from {x0,z0,y0} to {x1,z1,y1}. */
        public void walk(double x0, double z0, double y0, double x1, double z1, double y1, double width) {
            int f = flights++;
            double len = Math.hypot(x1 - x0, z1 - z0);
            int n = Math.max(1, (int) Math.ceil(len / 0.5));
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n;
                double x = x0 + (x1 - x0) * t, z = z0 + (z1 - z0) * t, y = y0 + (y1 - y0) * t;
                double ox = x - cx, oz = z - cz, l = Math.hypot(ox, oz);
                line.add(new double[]{x, z, y, ox / l, oz / l, f});
                stamp(x, z, y, ox / l, oz / l, width, f);
            }
        }

        private void stamp(double x, double z, double y, double ox, double oz, double width, int f) {
            double half = width / 2;
            int r = (int) Math.ceil(half + 1);
            int ty = (int) Math.floor(y + 0.5);
            for (int bx = (int) Math.floor(x) - r; bx <= (int) Math.floor(x) + r; bx++) {
                for (int bz = (int) Math.floor(z) - r; bz <= (int) Math.floor(z) + r; bz++) {
                    double dx = bx + 0.5 - x, dz = bz + 0.5 - z;
                    if (Math.hypot(dx, dz) > half) continue;
                    double lat = dx * ox + dz * oz;
                    long k = key(bx, bz);
                    Tread old = treads.get(k);
                    // the higher tread wins where flights touch (a landing is never undercut by the next flight)
                    if (old == null || ty > old.y) treads.put(k, new Tread(ty, lat, f));
                }
            }
        }

        /**
         * Emits the stair. Lamps go on the parapet at {@link #landings}; {@code lampEvery} &gt; 0 also lights every
         * n-th landing spot only.
         */
        public void build(BlockPlan plan, Style st, long salt, int lampEvery) {
            // treads, head room and footings
            for (Map.Entry<Long, Tread> e : treads.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue().y();
                int gy = g.top(x, z);
                double p = Rand.patch(salt, x, z, 2.2) * 0.5 + 0.5;
                plan.set(x, y, z, st.treads()[(int) Math.min(st.treads().length - 1, p * st.treads().length)].block());
                for (int yy = y + 1; yy <= Math.max(y + 4, Math.min(gy, y + 6)); yy++) plan.set(x, yy, z, BlockSpec.AIR);
                if (gy < y - 1) footing(plan, st, x, z, gy + 1, y - 1, salt);
            }
            // steps
            for (Map.Entry<Long, Tread> e : treads.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue().y();
                Dir up = null;
                for (Dir d : Dir.values()) {
                    Tread o = treads.get(key(x + d.dx, z + d.dz));
                    if (o != null && o.y() == y + 1) {
                        up = d;
                        break;
                    }
                }
                if (up != null) plan.set(x, y + 1, z, st.step().stairs(up, false));
            }
            // edges: the cut face on the wall side, a parapet on the drop side
            Map<Long, int[]> edge = new HashMap<>();
            for (Map.Entry<Long, Tread> e : treads.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                Tread t = e.getValue();
                for (Dir d : Dir.values()) {
                    long k = key(x + d.dx, z + d.dz);
                    if (treads.containsKey(k)) continue;
                    double ox = x + 0.5 - cx, oz = z + 0.5 - cz, l = Math.hypot(ox, oz);
                    boolean wallSide = (d.dx * ox + d.dz * oz) / l > 0.2;
                    int[] o = edge.get(k);
                    if (o == null || t.y() > o[0]) edge.put(k, new int[]{t.y(), wallSide ? 1 : 0});
                }
            }
            int lcount = 0;
            for (Map.Entry<Long, int[]> e : edge.entrySet()) {
                int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
                int y = e.getValue()[0];
                int gy = g.top(x, z);
                if (e.getValue()[1] == 1 && gy > y) {
                    // cut face: dressed lining from the tread up to the rock top (at most 5), wall cap where it ends
                    int topY = Math.min(gy, y + 5);
                    for (int yy = y; yy <= topY; yy++) {
                        double p = Rand.patch(salt + 7, x, yy, z, 1.8);
                        String m = (yy - y) % 4 == 2 && p > 0.45 ? st.liningAccent()
                                : st.lining()[(int) Math.min(st.lining().length - 1, (p * 0.5 + 0.5) * st.lining().length)];
                        plan.setIfAbsent(x, yy, z, BlockSpec.of(m));
                    }
                } else if (gy <= y) {
                    // drop side (or a wall side that is open): parapet on a footing
                    if (gy < y) footing(plan, st, x, z, gy + 1, y, salt);
                    else plan.setIfAbsent(x, y, z, BlockSpec.of(st.footing()[st.footing().length - 1]));
                    if (plan.get(x, y + 1, z) == null || plan.get(x, y + 1, z).isAir()) {
                        BlockSpec w = st.parapet().wallOrNull();
                        plan.set(x, y + 1, z, w != null ? w : st.parapet().slab(false));
                    }
                }
            }
            // lamps on the parapet nearest each landing spot (drop side)
            for (double[] q : landings) {
                lcount++;
                if (lampEvery > 1 && lcount % lampEvery != 0) continue;
                int bx = (int) Math.floor(q[0] - q[3] * 2.2), bz = (int) Math.floor(q[1] - q[4] * 2.2);
                int by = (int) q[2];
                for (int s = 0; s < 4; s++) {
                    int x = bx - (int) Math.round(q[3] * s), z = bz - (int) Math.round(q[4] * s);
                    BlockSpec here = plan.get(x, by + 1, z);
                    if (here != null && here.isWall()) {
                        plan.set(x, by + 2, z, st.parapet().wallOrNull() != null ? st.parapet().wallOrNull() : here);
                        plan.set(x, by + 3, z, BlockSpec.of(st.lamp()));
                        break;
                    }
                }
            }
        }

        private void footing(BlockPlan plan, Style st, int x, int z, int y0, int y1, long salt) {
            int depth = y1 - y0 + 1;
            for (int y = y0; y <= y1; y++) {
                double t = depth <= 1 ? 1 : (double) (y - y0) / (depth - 1);
                t += 0.25 * Rand.patch(salt + 3, x, y, z, 2.0);
                int i = (int) Math.max(0, Math.min(st.footing().length - 1, Math.floor(t * st.footing().length)));
                plan.setIfAbsent(x, y, z, BlockSpec.of(st.footing()[i]));
            }
        }
    }

    static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }
}
