package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.worldgen.BlockPlan;
import gg.resona.zone.worldgen.BlockSpec;
import gg.resona.zone.worldgen.Dir;

/**
 * Arched openings, arcades and portals for masonry walls (docs/WORLD.md §2.3: depth and rhythm). An arch is cut into a
 * wall plane: the opening rises to a head whose profile (pointed, round, horseshoe, flat) is stepped in whole blocks;
 * every head block that steps down toward the jamb becomes an upside-down stair, so the curve reads at a distance and
 * from below. Openings are written as air so they cut through walls a caller already placed.
 *
 * <p>Coordinates: {@code (x, y, z)} is the bottom cell of the opening's first column, the opening runs {@code width}
 * blocks along {@code along}; {@code y + height} is the first row that is always solid (the crown).
 */
public final class Arches {
    private Arches() {
    }

    /** Head profile. */
    public enum Profile { POINTED, ROUND, HORSESHOE, FLAT }

    /** Opening height of each column (blocks above y) for an arch of {@code width}, {@code height} and profile. */
    public static int[] heights(int width, int height, Profile p) {
        int[] t = new int[width];
        double c = (width - 1) / 2.0, half = Math.max(0.5, width / 2.0);
        int rise = switch (p) {
            case FLAT -> 0;
            case POINTED -> Math.min(height - 2, Math.max(1, (int) Math.ceil(width * 0.55)));
            case ROUND, HORSESHOE -> Math.min(height - 2, Math.max(1, (int) Math.round(width * 0.45)));
        };
        for (int i = 0; i < width; i++) {
            double e = Math.min(1, Math.abs(i - c) / half + (width % 2 == 0 ? 0.5 / half : 0));
            double f = switch (p) {
                case FLAT -> 0;
                case POINTED -> Math.pow(e, 1.25);
                case ROUND -> 1 - Math.sqrt(Math.max(0, 1 - e * e));
                case HORSESHOE -> e < 0.82 ? 1 - Math.sqrt(Math.max(0, 1 - Math.pow(e / 0.82, 2))) * 1.0 : 0.9;
            };
            t[i] = Math.max(1, (int) Math.round(height - rise * f));
            if (width == 1) t[i] = height;
        }
        return t;
    }

    /**
     * Cuts an arched opening and dresses its head in {@code head} (upside-down stairs where the head steps, full
     * blocks above the opening up to the crown row {@code y + height}).
     */
    public static void opening(BlockPlan plan, int x, int y, int z, Dir along, int width, int height, Profile p, Mat head) {
        int[] t = heights(width, height, p);
        for (int i = 0; i < width; i++) {
            int bx = x + along.dx * i, bz = z + along.dz * i;
            for (int h = 0; h < t[i]; h++) plan.set(bx, y + h, bz, BlockSpec.AIR);
            for (int h = t[i]; h <= height; h++) {
                boolean step = h == t[i] && (inner(t, i, width) > t[i]);
                if (step) {
                    Dir out = (i < (width - 1) / 2.0) ? along.opposite() : along;
                    plan.set(bx, y + h, bz, head.stairs(out, true));
                } else {
                    plan.set(bx, y + h, bz, head.block());
                }
            }
        }
    }

    /** Opening height of the neighbour toward the arch centre. */
    private static int inner(int[] t, int i, int width) {
        double c = (width - 1) / 2.0;
        if (Math.abs(i - c) < 0.6) return t[i];
        int j = i < c ? i + 1 : i - 1;
        return t[j];
    }

    /**
     * An arcade along {@code along} from (x, y, z): {@code bays} openings of {@code width} separated by piers
     * {@code pier} wide, all {@code depth} blocks thick toward {@code back}; crowned by a continuous course at
     * {@code y + height} and a dressed cornice one block out at {@code y + height + 1} on the front face. Pier feet get
     * a plinth course of {@code plinth}. Returns the total length.
     */
    public static int arcade(BlockPlan plan, int x, int y, int z, Dir along, Dir back, int bays, int width, int height, int pier,
                             int depth, Profile p, Mat face, Mat head, Mat plinth, Mat cornice) {
        int len = bays * width + (bays + 1) * pier;
        for (int d = 0; d < depth; d++) {
            int ox = x + back.dx * d, oz = z + back.dz * d;
            for (int i = 0; i < len; i++) {
                int bx = ox + along.dx * i, bz = oz + along.dz * i;
                for (int h = 0; h <= height; h++) plan.set(bx, y + h, bz, h == 0 && plinth != null ? plinth.block() : face.block());
            }
            for (int b = 0; b < bays; b++) {
                int s = pier + b * (width + pier);
                opening(plan, ox + along.dx * s, y, oz + along.dz * s, along, width, height, p, head);
            }
        }
        if (cornice != null) {
            Dir front = back.opposite();
            for (int i = -1; i <= len; i++) {
                int bx = x + along.dx * i + front.dx, bz = z + along.dz * i + front.dz;
                plan.set(bx, y + height + 1, bz, cornice.stairs(back, true));
            }
        }
        return len;
    }

    /**
     * An iwan portal: a tall rectangular frame (pishtaq) {@code frameW} wide standing proud of the wall by one block,
     * holding a deep pointed arch whose rings step inward {@code depth} times (a stepped hood that reads as carved
     * shade), a band of {@code trim} round the frame, an inlay line of {@code accent} over the arch, and the opening
     * itself {@code openW} × {@code openH}. (x, z) is the wall-line cell at the portal's left edge, the face looks
     * {@code out}; returns the centre column {x, z} of the opening on the wall line.
     */
    public static int[] iwan(BlockPlan plan, int x, int y, int z, Dir along, Dir out, int frameW, int frameH, int openW,
                             int openH, int depth, Mat body, Mat trim, Mat head, Mat accent) {
        // frame: wall line plus one block proud
        for (int k = 0; k <= 1; k++) {
            int ox = x + out.dx * k, oz = z + out.dz * k;
            for (int i = 0; i < frameW; i++) {
                int bx = ox + along.dx * i, bz = oz + along.dz * i;
                for (int h = 0; h < frameH; h++) {
                    boolean edge = i == 0 || i == frameW - 1 || h == frameH - 1;
                    plan.set(bx, y + h, bz, (k == 1 && edge) ? trim.block() : body.block());
                }
            }
        }
        // coping on top of the frame
        for (int i = -1; i <= frameW; i++) {
            int bx = x + out.dx + along.dx * i, bz = z + out.dz + along.dz * i;
            plan.set(bx, y + frameH, bz, trim.slab(false));
            plan.set(x + along.dx * i, y + frameH, z + along.dz * i, trim.slab(false));
        }
        // stepped rings: outermost at the frame face (k = 1), each ring one block deeper and one narrower each side
        int c0 = (frameW - openW) / 2;
        int rings = Math.max(1, depth);
        for (int r = 0; r < rings; r++) {
            int w = openW + 2 * (rings - 1 - r);
            int h = openH + (rings - 1 - r);
            int s = c0 - (rings - 1 - r);
            int k = 1 - r;   // 1 = proud face, 0 = wall line, -1.. = recess behind the wall
            int ox = x + out.dx * k + along.dx * s, oz = z + out.dz * k + along.dz * s;
            // the recess behind the wall line needs side walls and a back
            if (k < 0) {
                for (int i = -1; i <= w; i++) {
                    int bx = ox + along.dx * i, bz = oz + along.dz * i;
                    for (int hh = 0; hh <= h + 1; hh++) plan.setIfAbsent(bx, y + hh, bz, body.block());
                }
            }
            opening(plan, ox, y, oz, along, w, h, Profile.POINTED, r == 0 ? head : body);
        }
        // accent line over the outer ring
        int outerW = openW + 2 * (rings - 1), outerH = openH + rings - 1;
        int s0 = c0 - (rings - 1);
        int[] t = heights(outerW, outerH, Profile.POINTED);
        for (int i = 0; i < outerW; i++) {
            int bx = x + out.dx + along.dx * (s0 + i), bz = z + out.dz + along.dz * (s0 + i);
            int hy = y + t[i] + 1;
            if (hy < y + frameH - 1 && accent != null) plan.set(bx, hy, bz, accent.block());
        }
        int mid = c0 + openW / 2;
        return new int[]{x + along.dx * mid, z + along.dz * mid};
    }
}
