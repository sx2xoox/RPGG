package gg.resona.zone.build.kit;

import gg.resona.zone.build.Ground;
import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * Gothic masonry (docs/WORLD.md §3.8 — the Fallen Belfry's choir, cathedral and spires; any region with a palette):
 * weathered wall stone, pointed lancets with a mullion, sill and hood mould, rose windows with radial tracery, stepped
 * buttresses, flying buttresses, pinnacles with a finial, clustered piers with base and capital, transverse ribs, and a
 * whole ruined nave (facade with portal and rose, bays of buttresses and lancets, a round apse, piers, a few surviving
 * ribs, ragged wall tops, rubble). Pure function of its inputs and the salt.
 *
 * <p>A nave is laid on an {@link Axis}: {@code a} runs from the west front (0) toward the apse, {@code s} across
 * (positive to the right of {@code along}).
 */
public final class Cathedral {
    private Cathedral() {
    }

    /**
     * Palette: wall stone dark → light, the grimy foot, cracked stone, trim (string courses, sills, hoods, copings —
     * needs stairs and slabs), dressed stone (tracery, keystones), pier stone, floor tiles (paired in a pattern), rib
     * stone, rose/lancet glass panes (outer → inner), the pinnacle finial, the hidden light block state.
     */
    public record Style(Mat[] wall, Mat foot, Mat cracked, Mat trim, Mat dress, Mat pier, Mat[] floor, Mat rib, String[] glass,
                        String finial, String mullion) {
    }

    /** Tuff and deepslate with verdigris finials and violet glass (the Fallen Belfry's own churches). */
    public static final Style BELFRY = new Style(
            new Mat[]{Mat.of("DEEPSLATE_BRICKS"), Mat.of("TUFF_BRICKS"), Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF")},
            Mat.of("COBBLED_DEEPSLATE"), Mat.of("CRACKED_DEEPSLATE_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("CHISELED_TUFF_BRICKS"),
            Mat.of("POLISHED_DEEPSLATE"), new Mat[]{Mat.of("TUFF_BRICKS"), Mat.of("POLISHED_TUFF"), Mat.of("CHISELED_TUFF")},
            Mat.of("DEEPSLATE_TILES"), new String[]{"PURPLE_STAINED_GLASS_PANE", "MAGENTA_STAINED_GLASS_PANE", "PINK_STAINED_GLASS_PANE"},
            "WAXED_OXIDIZED_LIGHTNING_ROD", "IRON_BARS");

    /** The Order of Silence's black stone: blackstone bricks, gilded seams, gold finials, deep violet glass. */
    public static final Style CULT = new Style(
            new Mat[]{Mat.of("BLACKSTONE"), Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("POLISHED_BLACKSTONE")},
            Mat.of("COBBLED_DEEPSLATE"), Mat.of("CRACKED_POLISHED_BLACKSTONE_BRICKS"), Mat.of("POLISHED_BLACKSTONE"),
            Mat.of("CHISELED_POLISHED_BLACKSTONE"), Mat.of("POLISHED_DEEPSLATE"),
            new Mat[]{Mat.of("POLISHED_BLACKSTONE_BRICKS"), Mat.of("DEEPSLATE_TILES"), Mat.of("POLISHED_DEEPSLATE")},
            Mat.of("DEEPSLATE_TILES"), new String[]{"PURPLE_STAINED_GLASS_PANE", "MAGENTA_STAINED_GLASS_PANE", "BLACK_STAINED_GLASS_PANE"},
            "GOLD_BLOCK", "IRON_BARS");

    /** Local frame on the grid: origin (ox, oz), a along {@code along}, s to its right. */
    public record Axis(int ox, int oz, Dir along) {
        public Dir side() {
            return along.cw(1);
        }

        public int x(int a, int s) {
            return ox + along.dx * a + side().dx * s;
        }

        public int z(int a, int s) {
            return oz + along.dz * a + side().dz * s;
        }

        /** Local {a, s} of a world column. */
        public int[] local(int x, int z) {
            int dx = x - ox, dz = z - oz;
            return new int[]{dx * along.dx + dz * along.dz, dx * side().dx + dz * side().dz};
        }
    }

    // ------------------------------------------------------------------ stone

    /**
     * Wall stone at a cell: the grimy foot within ~2 of {@code footY}, broad patches across the ramp (never per-block
     * noise), cracked stone in damp patches, lighter stone higher up.
     */
    public static Mat stone(Style st, int x, int y, int z, int footY, long salt) {
        double p = Rand.patch(salt, x, y, z, 3.1);
        double grime = (y - footY) / 2.6 + 0.6 * Rand.patch(salt + 1, x, y, z, 1.7);
        if (grime < 0.6) return st.foot();
        if (Rand.patch(salt + 2, x, y, z, 2.3) > 0.52) return st.cracked();
        double l = 0.5 + 0.45 * p + Math.min(0.25, (y - footY) / 80.0);
        int i = (int) Math.floor(Math.max(0, Math.min(0.999, l)) * st.wall().length);
        return st.wall()[i];
    }

    /** Floor tile of a nave: a pattern of the paired tiles (bands across, a border), worn into cracked patches. */
    public static Mat floor(Style st, Axis ax, int x, int z, int halfW, long salt) {
        int[] l = ax.local(x, z);
        int a = l[0], s = l[1];
        if (Rand.patch(salt + 5, x, z, 2.8) > 0.5) return st.cracked();
        if (Math.abs(s) >= halfW - 1) return st.floor()[0];
        if (Math.abs(s) <= 1) return st.floor()[Math.floorMod(a, 4) == 0 ? 2 : 1];
        return st.floor()[(Math.floorMod(a, 4) < 2) == (Math.floorMod(s, 4) < 2) ? 0 : 1];
    }

    /** Ragged ruin top: wall height at {@code a} (0..H), whole bays fallen where the slow noise dips. */
    public static int ragged(long salt, double a, int h, double ruin) {
        double slow = Rand.patch(salt, a, 0, 11.0), fast = Rand.patch(salt + 1, a, 0, 2.2);
        double keep = 1 - ruin * (0.55 + 0.6 * Math.max(0, -slow)) + 0.12 * fast;
        return (int) Math.round(Math.max(1, Math.min(h, h * keep)));
    }

    // ------------------------------------------------------------------ openings

    /**
     * A lancet in a wall line: (x, y, z) is the bottom-left opening cell, the opening runs {@code w} along
     * {@code along} and {@code h} up with a pointed head; the face looks {@code out}. Glass panes fill it (a mullion of
     * the style's bars down the middle when 3 or wider, a dressed keystone over the head), a trim slab sill sticks out
     * under it and a hood mould of trim stairs follows the head on the outside. {@code broken} leaves the glass out
     * except for a few shards along the frame.
     */
    public static void lancet(BlockPlan plan, int x, int y, int z, Dir along, Dir out, int w, int h, String glass, Style st,
                              boolean broken, long salt) {
        int[] t = Arches.heights(w, h, Arches.Profile.POINTED);
        for (int i = 0; i < w; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            boolean mid = w >= 3 && w % 2 == 1 && i == w / 2;
            for (int k = 0; k < t[i]; k++) {
                BlockSpec b;
                if (mid) b = BlockSpec.of(st.mullion());
                else if (broken && !(k == 0 || k == t[i] - 1 || Rand.u(salt, bx, y + k, bz) < 0.12)) b = BlockSpec.AIR;
                else b = BlockSpec.of(glass);
                plan.set(bx, y + k, bz, b);
            }
            for (int k = t[i]; k <= h; k++) {
                if (i == w / 2 && k == h) plan.set(bx, y + k, bz, st.dress().block());
                else if (plan.get(bx, y + k, bz) == null) plan.set(bx, y + k, bz, stone(st, bx, y + k, bz, y - 6, salt).block());
            }
            // sill and hood on the outside
            plan.set(bx + out.dx, y - 1, bz + out.dz, st.trim().slab(true));
            int hy = y + t[i];
            if (hy <= y + h + 1) {
                Dir face = i < w / 2 ? along : i > (w - 1) / 2 ? along.opposite() : out.opposite();
                plan.setIfAbsent(bx + out.dx, hy, bz + out.dz, i == w / 2 || (w % 2 == 0 && i == w / 2 - 1)
                        ? st.trim().slab(false) : st.trim().stairs(face.opposite(), false));
            }
        }
        // hood mould returns: a stair either side at the springing
        int lx = x - along.dx, lz = z - along.dz, rx = x + along.dx * w, rz = z + along.dz * w;
        int spring = y + t[0];
        plan.setIfAbsent(lx + out.dx, spring, lz + out.dz, st.trim().stairs(along.opposite(), true));
        plan.setIfAbsent(rx + out.dx, spring, rz + out.dz, st.trim().stairs(along, true));
    }

    /**
     * A rose window in the wall plane through (cx, cy, cz) facing {@code out}: a dressed outer ring, {@code spokes}
     * radial tracery bars from an inner ring, coloured glass by ring (outer petals in the first colour, inner in the
     * second, the eye in the third or a light block when {@code glow}), the whole set into the wall one block deep with
     * a trim surround.
     */
    public static void rose(BlockPlan plan, int cx, int cy, int cz, Dir out, double r, int spokes, Style st, boolean glow, long salt) {
        Dir along = out.cw(1);
        int R = (int) Math.ceil(r + 1);
        for (int i = -R; i <= R; i++) {
            for (int j = -R; j <= R; j++) {
                double d = Math.hypot(i, j);
                if (d > r + 0.9) continue;
                int x = cx + along.dx * i, y = cy + j, z = cz + along.dz * i;
                BlockSpec b;
                if (d > r - 0.1) {
                    b = st.trim().block();                           // surround
                    plan.set(x + out.dx, y, z + out.dz, st.trim().block());
                } else if (d > r - 1.05) {
                    b = st.dress().block();                          // outer ring
                } else if (d < 1.2) {
                    b = glow ? BlockSpec.of("PEARLESCENT_FROGLIGHT", "axis=y") : BlockSpec.of("CRYING_OBSIDIAN");
                } else {
                    double ang = Math.atan2(j, i);
                    double spoke = Math.abs(Math.IEEEremainder(ang * spokes / (2 * Math.PI), 1.0)) * (2 * Math.PI / spokes) * d;
                    boolean ring = Math.abs(d - r * 0.45) < 0.5;
                    if (ring || spoke < 0.5) b = BlockSpec.of(st.mullion());
                    else b = BlockSpec.of(d > r * 0.45 ? st.glass()[0] : st.glass()[Math.min(1, st.glass().length - 1)]);
                    // petals: alternate the outer colour by sector
                    if (!ring && spoke >= 0.5 && d > r * 0.45 && st.glass().length > 2
                            && Math.floorMod((int) Math.floor((ang + Math.PI) * spokes / (2 * Math.PI)), 2) == 1 && d > r * 0.7) {
                        b = BlockSpec.of(st.glass()[2]);
                    }
                }
                plan.set(x, y, z, b);
            }
        }
    }

    // ------------------------------------------------------------------ supports

    /**
     * A stepped buttress against a wall: from the wall face at (x, z) (the first cell outside the wall) it sticks out
     * {@code depth} blocks along {@code out}, one block wide; each step outward is lower, capped with trim stairs
     * sloping out; the inner step rises to {@code y1}. {@code pinnacle} adds a pinnacle on top. Footings go down to
     * the ground (or {@code y0}).
     */
    public static void buttress(BlockPlan plan, Ground g, int x, int z, int y0, int y1, Dir out, int depth, Style st, boolean pinnacle,
                                long salt) {
        for (int k = 0; k < depth; k++) {
            int bx = x + out.dx * k, bz = z + out.dz * k;
            int top = y1 - (int) Math.round((y1 - y0) * k / (double) (depth + 0.6));
            int foot = g == null ? y0 : Math.min(y0, g.top(bx, bz) + 1);
            for (int y = foot - 1; y <= top; y++) plan.set(bx, y, bz, stone(st, bx, y, bz, y0, salt).block());
            plan.set(bx, top + 1, bz, st.trim().stairs(out.opposite(), false));
            // a string course step half way
            if (k == depth - 1) plan.setIfAbsent(bx + out.dx, y0 + 2, bz + out.dz, st.trim().stairs(out.opposite(), false));
        }
        if (pinnacle) pinnacle(plan, x, y1 + 1, z, 3, st);
    }

    /** Pinnacle from y: a dressed base, a shaft of trim wall {@code h} high, the finial on top. */
    public static void pinnacle(BlockPlan plan, int x, int y, int z, int h, Style st) {
        plan.set(x, y, z, st.dress().block());
        BlockSpec w = st.trim().wallOrNull();
        for (int k = 1; k <= h; k++) plan.set(x, y + k, z, w != null ? w : st.trim().block());
        plan.set(x, y + h + 1, z, finial(st));
    }

    static BlockSpec finial(Style st) {
        String f = st.finial();
        return f.endsWith("LIGHTNING_ROD") ? BlockSpec.of(f, "facing=up,powered=false,waterlogged=false") : BlockSpec.of(f);
    }

    /**
     * A flying buttress: a half arch of trim from the top of a free pier at (x0, y0, z0) up to the wall at
     * (x1, y1, z1) (the cell outside the wall face), solid on top and stepped underneath.
     */
    public static void flyer(BlockPlan plan, int x0, int y0, int z0, int x1, int y1, int z1, Style st) {
        double L = Math.hypot(x1 - x0, z1 - z0);
        int n = (int) Math.ceil(L * 3) + 1;
        Dir in = Dir.of(x1 - x0, z1 - z0);
        int lastX = Integer.MIN_VALUE, lastZ = 0, lastY = 0;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            // quarter ellipse: steep off the pier, flattening toward the wall
            double y = y0 + (y1 - y0) * Math.sin(t * Math.PI / 2);
            int x = (int) Math.floor(x0 + 0.5 + (x1 - x0) * t), z = (int) Math.floor(z0 + 0.5 + (z1 - z0) * t);
            int yy = (int) Math.floor(y);
            if (x == lastX && z == lastZ && yy == lastY) continue;
            plan.set(x, yy, z, st.trim().block());
            plan.set(x, yy + 1, z, st.trim().stairs(in.opposite(), false));
            if (plan.get(x, yy - 1, z) == null) plan.set(x, yy - 1, z, st.trim().stairs(in, true));
            lastX = x;
            lastZ = z;
            lastY = yy;
        }
    }

    /**
     * A clustered pier from y0 to y1: a pier-stone core with four trim-wall shafts round it, a base of trim stairs and
     * a capital of upside-down stairs; {@code broken} snaps it at a lower height with a ragged top (and returns the
     * height it ends at).
     */
    public static int pier(BlockPlan plan, int x, int z, int y0, int y1, Style st, boolean broken, long salt) {
        int top = broken ? y0 + 2 + (int) (Rand.u(salt, x, z) * Math.max(1, (y1 - y0) * 0.6)) : y1;
        BlockSpec shaft = st.trim().wallOrNull() != null ? st.trim().wallOrNull() : st.trim().block();
        for (int y = y0 - 1; y <= top; y++) plan.set(x, y, z, st.pier().block());
        for (Dir d : Dir.values()) {
            int sx = x + d.dx, sz = z + d.dz;
            plan.set(sx, y0, sz, st.trim().stairs(d.opposite(), false));
            int st0 = broken ? top - (int) (Rand.u(salt + 1, sx, sz) * 2) : top - 1;
            for (int y = y0 + 1; y <= st0; y++) plan.set(sx, y, sz, shaft);
            if (!broken) plan.set(sx, top, sz, st.trim().stairs(d.opposite(), true));
        }
        if (!broken) plan.set(x, top + 1, z, st.dress().block());
        return top;
    }

    /**
     * A transverse rib: a pointed arch of rib stone across the nave from (x, y, z) (springing on one wall) {@code span}
     * cells along {@code across}, rising {@code rise}; one block thick with a stair edge underneath.
     */
    public static void rib(BlockPlan plan, int x, int y, int z, Dir across, int span, int rise, Style st) {
        int[] prev = null;
        for (int i = 0; i <= span; i++) {
            double t = i / (double) span, e = Math.abs(2 * t - 1);
            int h = (int) Math.round(rise * (1 - Math.pow(e, 1.6)));
            int bx = x + across.dx * i, bz = z + across.dz * i;
            int from = prev == null ? h : Math.min(h, prev[0] + 1);
            for (int k = Math.min(from, h); k <= Math.max(h, prev == null ? h : prev[0] - 1); k++) {
                plan.set(bx, y + k, bz, st.rib().block());
            }
            if (i > 0 && i < span) {
                Dir face = t < 0.5 ? across.opposite() : across;
                plan.setIfAbsent(bx, y + h - 1, bz, st.rib().stairs(face.opposite(), true));
            }
            prev = new int[]{h};
        }
    }

    // ------------------------------------------------------------------ nave

    /** Nave parameters. */
    public static final class Nave {
        public Axis axis;
        public int floorY;            // floor top block
        public int length = 40;       // west front (a = 0) to the start of the apse
        public int halfW = 9;         // wall line at s = ±halfW
        public int height = 16;       // wall height above the floor
        public int bay = 6;           // buttress spacing
        public double ruin = 0.4;     // 0 whole .. 1 mostly fallen
        public boolean apse = true;
        public boolean facade = true;
        public double roseR = 5;
        public boolean roseGlow = false;
        public int portalW = 5, portalH = 8;
        public boolean piers = true;
        public int[] ribsAt = {};     // bays with a surviving rib
        public boolean brokenGlass = true;
        public Style style = BELFRY;
        public long salt;
        /** Leave these columns alone (e.g. a waystone clearing): no wall, pier or rubble there. */
        public java.util.function.BiPredicate<Integer, Integer> keepOut = (x, z) -> false;
    }

    /** What a nave built: the door (outside the portal), the altar point, interior light points. */
    public record NaveBuilt(int doorX, int doorZ, int altarX, int altarZ, List<int[]> lights) {
    }

    /**
     * A ruined gothic nave on the ground: floor tiles over the footprint (raised on a stone plinth where the ground
     * falls away), side walls with ragged tops, a buttress with a pinnacle at every bay and a lancet between, the west
     * facade with a stepped pointed portal, a rose window and corner turrets, a round apse with tall lancets,
     * clustered piers in two rows (some snapped, their drums lying on the floor), a few surviving transverse ribs and
     * rubble along the fallen stretches.
     */
    public static NaveBuilt nave(BlockPlan plan, Ground g, Nave n) {
        Axis ax = n.axis;
        Style st = n.style;
        Dir along = ax.along(), side = ax.side();
        int fy = n.floorY, W = n.halfW, L = n.length, H = n.height;
        long salt = n.salt;
        List<int[]> lights = new ArrayList<>();
        int aEnd = n.apse ? L + W : L;
        // floor + plinth
        for (int a = -1; a <= aEnd + 1; a++) {
            for (int s = -W - 1; s <= W + 1; s++) {
                if (n.apse && a > L && Math.hypot(a - L, s) > W + 0.5) continue;
                int x = ax.x(a, s), z = ax.z(a, s);
                if (n.keepOut.test(x, z)) continue;
                int gt = g.top(x, z);
                for (int y = Math.min(gt, fy - 1); y < fy; y++) {
                    if (y >= gt - 1 || y >= fy - 4) plan.set(x, y, z, stone(st, x, y, z, fy - 6, salt + 7).block());
                }
                boolean wallLine = Math.abs(s) == W + 1 || a == -1;
                plan.set(x, fy, z, wallLine ? st.foot().block() : floor(st, ax, x, z, W, salt).block());
                for (int y = fy + 1; y <= fy + 3; y++) plan.setIfAbsent(x, y, z, BlockSpec.AIR);
            }
        }
        // side walls
        for (int side0 = -1; side0 <= 1; side0 += 2) {
            Dir out = side0 > 0 ? side : side.opposite();
            for (int a = 0; a <= L; a++) {
                int s = side0 * W;
                int x = ax.x(a, s), z = ax.z(a, s);
                if (n.keepOut.test(x, z)) continue;
                int top = ragged(salt + 11 + side0, a, H, n.ruin);
                if (Math.floorMod(a, n.bay) == 0) top = Math.max(top, (int) (H * 0.8));   // walls hold up at the buttresses
                for (int y = fy; y <= fy + top; y++) plan.set(x, y, z, stone(st, x, y, z, fy, salt).block());
                // coping where the wall still stands to full height, rubble crown where it broke
                if (top >= H - 1) plan.set(x, fy + top + 1, z, st.trim().slab(false));
                else if (Rand.u(salt + 12, x, z) < 0.35) plan.setIfAbsent(x, fy + top + 1, z, st.cracked().slab(false));
                // string course outside at sill height
                if (Math.floorMod(a, n.bay) != 0 && top > 4) plan.setIfAbsent(x + out.dx, fy + 3, z + out.dz, st.trim().stairs(out.opposite(), true));
                // rubble below fallen stretches, outside and inside
                if (top < H * 0.5) {
                    for (int k = 1; k <= 3; k++) {
                        int rs = s - side0 * k;
                        int rx = ax.x(a, rs), rz = ax.z(a, rs);
                        if (Rand.u(salt + 13, rx, rz) < 0.5 - 0.12 * k) {
                            plan.setIfAbsent(rx, fy + 1, rz, Rand.u(salt + 14, rx, rz) < 0.5 ? st.cracked().block() : st.wall()[0].slab(false));
                        }
                        int ox2 = ax.x(a, s + side0 * k), oz2 = ax.z(a, s + side0 * k);
                        if (Rand.u(salt + 15, ox2, oz2) < 0.4 - 0.1 * k) {
                            int gy = g.top(ox2, oz2);
                            plan.setIfAbsent(ox2, gy + 1, oz2, Rand.u(salt + 16, ox2, oz2) < 0.5 ? st.cracked().block() : st.wall()[1].slab(false));
                        }
                    }
                }
            }
            // bays: buttress at multiples of bay, lancet centred between
            for (int a = 0; a <= L; a += n.bay) {
                int s = side0 * (W + 1);
                int x = ax.x(a, s), z = ax.z(a, s);
                if (n.keepOut.test(x, z)) continue;
                int wtop = fy + Math.max(ragged(salt + 11 + side0, a, H, n.ruin), (int) (H * 0.8));
                buttress(plan, g, x, z, fy, wtop - 1, out, 3, st, true, salt + a);
                int mid = a + n.bay / 2;
                if (mid + 1 >= L) continue;
                int top = ragged(salt + 11 + side0, mid, H, n.ruin);
                int wy = fy + 4, wh = Math.min(H - 6, Math.max(5, (int) (H * 0.55)));
                if (top < wh + 5) continue;   // that stretch fell: no window left
                int lx = ax.x(mid - 1, side0 * W), lz = ax.z(mid - 1, side0 * W);
                lancet(plan, lx, wy, lz, along, out, 3, wh, st.glass()[(a / n.bay) % 2 == 0 ? 0 : Math.min(1, st.glass().length - 1)], st,
                        n.brokenGlass && Rand.u(salt + 17, a, side0) < 0.6, salt + 18);
                // hidden light inside under the window
                int ix = ax.x(mid, side0 * (W - 1)), iz = ax.z(mid, side0 * (W - 1));
                lights.add(new int[]{ix, wy + 1, iz});
            }
        }
        // facade
        if (n.facade) {
            int gable = H + W / 2 + 2;
            for (int s = -W - 1; s <= W + 1; s++) {
                int x = ax.x(0, s), z = ax.z(0, s);
                double e = Math.abs(s) / (double) (W + 1);
                int top = H + (int) Math.round((gable - H) * (1 - e));
                for (int y = fy; y <= fy + top; y++) plan.set(x, y, z, stone(st, x, y, z, fy, salt + 21).block());
                Dir slope = s < 0 ? side.opposite() : side;
                if (s != 0) plan.set(x, fy + top + 1, z, st.trim().stairs(slope.opposite(), false));
                else pinnacle(plan, x, fy + top + 1, z, 2, st);
            }
            // portal: stepped pointed rings, outermost proud of the wall
            int pw = n.portalW, ph = n.portalH;
            for (int ring = 2; ring >= 0; ring--) {
                int w = pw + ring * 2, h = ph + ring;
                int s0 = -w / 2;
                int k = ring == 2 ? -1 : 0;
                int x = ax.x(k, s0), z = ax.z(k, s0);
                if (ring == 2) {
                    for (int s = s0 - 1; s <= s0 + w; s++) {
                        for (int y = fy; y <= fy + h + 1; y++) plan.set(ax.x(-1, s), y, ax.z(-1, s), stone(st, ax.x(-1, s), y, ax.z(-1, s), fy, salt + 22).block());
                    }
                }
                Arches.opening(plan, x, fy + 1, z, side, w, h, Arches.Profile.POINTED, ring == 0 ? st.dress() : st.trim());
            }
            // the doorway itself through the wall (a = 0) and the porch slab
            Arches.opening(plan, ax.x(0, -pw / 2), fy + 1, ax.z(0, -pw / 2), side, pw, ph, Arches.Profile.POINTED, st.dress());
            for (int s = -pw / 2 - 1; s <= pw / 2 + 1; s++) {
                plan.set(ax.x(-2, s), fy, ax.z(-2, s), st.trim().block());
                plan.set(ax.x(-3, s), fy, ax.z(-3, s), st.trim().slab(false));
            }
            // rose window above the portal
            int ry = fy + ph + 3 + (int) Math.round(n.roseR);
            rose(plan, ax.x(0, 0), ry, ax.z(0, 0), along.opposite(), n.roseR, 12, st, n.roseGlow, salt + 23);
            lights.add(new int[]{ax.x(2, 0), ry, ax.z(2, 0)});
            // corner turrets
            for (int sd = -1; sd <= 1; sd += 2) {
                int tx = ax.x(-1, sd * (W + 1)), tz = ax.z(-1, sd * (W + 1));
                int tt = fy + H + 6;
                for (int y = fy - 1; y <= tt; y++) {
                    for (int[] o : new int[][]{{0, 0}, {-1, 0}, {0, sd}, {-1, sd}}) {
                        int x = ax.x(-1 + o[0], sd * (W + 1) + o[1]), z = ax.z(-1 + o[0], sd * (W + 1) + o[1]);
                        plan.set(x, y, z, stone(st, x, y, z, fy, salt + 24).block());
                    }
                }
                for (int[] o : new int[][]{{0, 0}, {-1, 0}, {0, sd}, {-1, sd}}) {
                    pinnacle(plan, ax.x(-1 + o[0], sd * (W + 1) + o[1]), tt + 1, ax.z(-1 + o[0], sd * (W + 1) + o[1]), o[0] == -1 && o[1] == sd ? 4 : 2, st);
                }
                // a slit window up the turret front
                for (int y = fy + 6; y < fy + 10; y++) plan.set(ax.x(-2, sd * (W + 1)), y, ax.z(-2, sd * (W + 1)), BlockSpec.of(st.mullion()));
                plan.set(tx, fy, tz, st.dress().block());
            }
        }
        // apse: a half round of wall beyond a = L with tall lancets and radial buttresses
        if (n.apse) {
            int prevX = Integer.MIN_VALUE, prevZ = 0;
            for (double t = -90; t <= 90; t += 1.5) {
                double rad = Math.toRadians(t);
                int a = L + (int) Math.round(Math.cos(rad) * W), s = (int) Math.round(Math.sin(rad) * W);
                int x = ax.x(a, s), z = ax.z(a, s);
                if (x == prevX && z == prevZ) continue;
                prevX = x;
                prevZ = z;
                if (n.keepOut.test(x, z)) continue;
                int top = ragged(salt + 31, t, H + 2, n.ruin * 0.6);
                for (int y = fy; y <= fy + top; y++) plan.set(x, y, z, stone(st, x, y, z, fy, salt).block());
                if (top >= H + 1) plan.set(x, fy + top + 1, z, st.trim().slab(false));
            }
            for (int k = -2; k <= 2; k++) {
                double rad = Math.toRadians(k * 36);
                int a = L + (int) Math.round(Math.cos(rad) * (W + 1)), s = (int) Math.round(Math.sin(rad) * (W + 1));
                Dir out = Dir.of(Math.cos(rad) * along.dx + Math.sin(rad) * side.dx, Math.cos(rad) * along.dz + Math.sin(rad) * side.dz);
                int x = ax.x(a, s), z = ax.z(a, s);
                if (!n.keepOut.test(x, z)) buttress(plan, g, x, z, fy, fy + H, out, 3, st, true, salt + 40 + k);
                // lancets between buttresses: tall slits of glass in the wall
                double rm = Math.toRadians(k * 36 + 18);
                if (k == 2) continue;
                int wa = L + (int) Math.round(Math.cos(rm) * W), ws = (int) Math.round(Math.sin(rm) * W);
                int wx = ax.x(wa, ws), wz = ax.z(wa, ws);
                int top = ragged(salt + 31, k * 36 + 18, H + 2, n.ruin * 0.6);
                for (int y = fy + 4; y < fy + Math.min(top - 1, H - 2); y++) {
                    plan.set(wx, y, wz, BlockSpec.of(st.glass()[Math.floorMod(k, st.glass().length)]));
                }
                int ia = L + (int) Math.round(Math.cos(rm) * (W - 2)), is = (int) Math.round(Math.sin(rm) * (W - 2));
                lights.add(new int[]{ax.x(ia, is), fy + 5, ax.z(ia, is)});
            }
        }
        // piers in two rows, snapped where the walls fell most
        if (n.piers) {
            int ps = Math.max(3, W - 4);
            for (int a = n.bay; a < L; a += n.bay) {
                for (int sd = -1; sd <= 1; sd += 2) {
                    int x = ax.x(a, sd * ps), z = ax.z(a, sd * ps);
                    if (n.keepOut.test(x, z)) continue;
                    boolean broken = Rand.u(salt + 50, a, sd) < 0.35 + 0.4 * n.ruin;
                    int top = pier(plan, x, z, fy + 1, fy + H - 2, st, broken, salt + 51);
                    if (broken) {
                        // its drums lie toward the nave centre
                        int len = 2 + (int) (Rand.u(salt + 52, a, sd) * 3);
                        for (int k = 0; k < len; k++) {
                            int dx2 = ax.x(a + 1 + (k % 2), sd * (ps - 2 - k)), dz2 = ax.z(a + 1 + (k % 2), sd * (ps - 2 - k));
                            if (!n.keepOut.test(dx2, dz2)) plan.set(dx2, fy + 1, dz2, st.pier().block());
                        }
                    } else {
                        // arcade arch along the row to the next standing pier
                        int nx = a + n.bay;
                        if (nx < L) {
                            for (int k = 1; k < n.bay; k++) {
                                double e = Math.abs(2.0 * k / n.bay - 1);
                                int h = (int) Math.round((n.bay / 2.0) * (1 - Math.pow(e, 1.4)));
                                int ax2 = ax.x(a + k, sd * ps), az2 = ax.z(a + k, sd * ps);
                                if (Rand.u(salt + 53, a, sd) < 0.4) break;
                                plan.set(ax2, top + h - 1, az2, st.rib().block());
                                plan.set(ax2, top + h, az2, st.rib().block());
                            }
                        }
                    }
                }
            }
        }
        // surviving ribs across the nave
        for (int b : n.ribsAt) {
            int a = b * n.bay;
            if (a <= 0 || a >= L) continue;
            int wtop = fy + (int) (H * 0.8);
            rib(plan, ax.x(a, -W), wtop, ax.z(a, -W), side, 2 * W, W + 2, st);
        }
        int doorX = ax.x(-4, 0), doorZ = ax.z(-4, 0);
        int altarA = n.apse ? L + W / 2 : L - 3;
        return new NaveBuilt(doorX, doorZ, ax.x(altarA, 0), ax.z(altarA, 0), lights);
    }
}
