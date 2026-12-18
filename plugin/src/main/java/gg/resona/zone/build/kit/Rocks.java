package gg.resona.zone.build.kit;

import gg.resona.zone.build.Mat;
import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;
import gg.resona.zone.build.sculpt.Skin;

/**
 * Organic rock for every region (docs/WORLD.md §2.2–2.3, §7.1): weathered boulders, rock plinths, stepping stones and
 * sea-stack shoulders as signed distance pieces for a {@link Sculpture}, and a rock {@link Skin} that paints them in
 * vertical weathering streaks (never per-block checkers) with moss on sheltered tops, a dark wet band and barnacle
 * crust at the water line.
 *
 * <p>All coordinates are world block coordinates. Every shape is a pure function of its arguments and the salt.
 */
public final class Rocks {

    private Rocks() {
    }

    /** Part tag used by {@link #add}; give your own tag to paint several rock bodies differently. */
    public static final String ROCK = "rock";

    /**
     * Rock palette: {@code streaks} dark → light (picked by a vertical streak noise plus lighting), {@code moss}
     * for up-facing sheltered faces (null = none), {@code wet} for the band just above the water line,
     * {@code barnacles} for the tidal crust (null = none) and {@code submerged} below the water line.
     */
    public record Palette(Mat[] streaks, Mat moss, Mat wet, Mat[] barnacles, Mat submerged) {
    }

    /** Coastal granite-grey: stone, andesite, tuff streaks; mossy cobble wet band; dead coral barnacles. */
    public static final Palette COAST = new Palette(
            new Mat[]{Mat.of("TUFF"), Mat.of("STONE"), Mat.of("ANDESITE"), Mat.of("POLISHED_ANDESITE")},
            Mat.of("MOSS_BLOCK"), Mat.of("MOSSY_COBBLESTONE"),
            new Mat[]{Mat.of("DEAD_BRAIN_CORAL_BLOCK", null, null, null), Mat.of("DEAD_TUBE_CORAL_BLOCK", null, null, null),
                    Mat.of("DEAD_HORN_CORAL_BLOCK", null, null, null)},
            Mat.of("MOSSY_COBBLESTONE"));

    /**
     * Tidal rock (stepping stones, wave-washed ledges): the same streaks as {@link #COAST} but the up-facing tops are
     * algae-dark mossy cobble instead of bright moss, which on a walkable stone reads as a green carpet block.
     */
    public static final Palette TIDAL = new Palette(COAST.streaks(), Mat.of("MOSSY_COBBLESTONE"), Mat.of("MOSSY_COBBLESTONE"),
            COAST.barnacles(), Mat.of("MOSSY_COBBLESTONE"));

    /**
     * A weathered boulder: an ellipsoid swollen into rounded knobs ({@code lump} amplitude, knob size about a third of
     * the smallest radius) and roughened by broad relief, with a gently flattened base so it sits instead of balancing.
     */
    public static Sdf boulder(double cx, double cy, double cz, double rx, double ry, double rz, long salt) {
        double m = Math.min(rx, Math.min(ry, rz));
        Sdf body = Sdfs.ellipsoid(cx, cy, cz, rx, ry, rz);
        Sdf lumpy = Sdfs.lumps(body, salt, Math.max(0.4, m * 0.28), Math.max(1.6, m * 0.75));
        Sdf rough = Sdfs.displace(lumpy, salt + 7, Math.max(0.3, m * 0.18), Math.max(2.0, m * 0.9));
        double floor = cy - ry * 0.72;
        return (x, y, z) -> Sdfs.smax(rough.d(x, y, z), floor - y, 0.8);
    }

    /**
     * An upright rock column (sea stack shoulder, cairn, plinth) from {@code y0} to {@code y1}: radius {@code r0} at the
     * foot tapering to {@code r1} at the top, its outline wobbling with height so it never reads as a cylinder, and
     * vertical grooves (rain runnels) cut into the sides.
     */
    public static Sdf column(double cx, double cz, double y0, double y1, double r0, double r1, long salt) {
        double h = Math.max(1e-6, y1 - y0);
        return (x, y, z) -> {
            double t = Math.max(0, Math.min(1, (y - y0) / h));
            double dx = x - cx, dz = z - cz;
            double ang = Math.atan2(dz, dx);
            double r = r0 + (r1 - r0) * t;
            r *= 1 + 0.16 * Rand.patch(salt, Math.cos(ang) * 3, y * 0.18, Math.sin(ang) * 3, 1.0);
            r -= 0.45 * Math.max(0, Math.sin(ang * 7 + 2 * Rand.patch(salt + 3, y, 0, 0, 9)));   // runnels
            double side = Math.hypot(dx, dz) - r;
            double cap = Math.max(y0 - y, y - y1 + 0.8 * Rand.patch(salt + 5, x, 0, z, 2.5));
            return Math.max(side, cap);
        };
    }

    /** Adds a boulder piece (world bounding box padded for its relief). */
    public static void add(Sculpture s, String part, double cx, double cy, double cz, double rx, double ry, double rz,
                           long salt, double blend) {
        double pad = Math.min(rx, Math.min(ry, rz)) * 0.5 + 0.6;
        s.add(part, boulder(cx, cy, cz, rx, ry, rz, salt),
                new double[]{cx - rx - pad, cy - ry - pad, cz - rz - pad, cx + rx + pad, cy + ry + pad, cz + rz + pad}, blend);
    }

    /** Adds a column piece. */
    public static void addColumn(Sculpture s, String part, double cx, double cz, double y0, double y1, double r0, double r1,
                                 long salt, double blend) {
        double r = Math.max(r0, r1) * 1.2 + 0.5;
        s.add(part, column(cx, cz, y0, y1, r0, r1, salt), new double[]{cx - r, y0 - 0.5, cz - r, cx + r, y1 + 1.0, cz + r}, blend);
    }

    /**
     * Rock skin for the parts in {@code parts} (others go to {@code other}, which may be null): streak index from a
     * noise that is long in y and short across (vertical weathering), shifted by lighting so overhangs darken; tidal
     * bands relative to {@code waterY} (the first air block above sea water, i.e. sea level).
     */
    public static Skin skin(Palette p, int waterY, long salt, Skin other, String... parts) {
        java.util.Set<String> mine = java.util.Set.of(parts.length == 0 ? new String[]{ROCK} : parts);
        return c -> {
            if (!mine.contains(c.part)) return other == null ? null : other.pick(c);
            int y = c.y;
            double crust = Rand.patch(salt + 11, c.x, y * 0.6, c.z, 2.2);
            if (y < waterY - 2) return p.submerged();
            if (y <= waterY && p.barnacles() != null && crust > -0.15 && c.ny < 0.7) {
                return p.barnacles()[(int) Math.floor((crust + 0.15) / 1.15 * p.barnacles().length * 0.999)];
            }
            if (y <= waterY + 1 && c.ny < 0.6) return p.wet();
            if (p.moss() != null && c.ny > 0.62 && c.enclosure < 0.55
                    && Rand.patch(salt + 13, c.x, 0, c.z, 3.5) > 0.05) {
                return p.moss();
            }
            double streak = Rand.patch(salt, c.x * 1.0, y * 0.12, c.z * 1.0, 2.6);
            double light = Skin.light(c, streak);
            return Skin.ramp(p.streaks(), light);
        };
    }
}
