package gg.resona.zone.build.kit;

import gg.resona.zone.build.Rand;
import gg.resona.zone.build.sculpt.Forms;
import gg.resona.zone.build.sculpt.Frame;
import gg.resona.zone.build.sculpt.Sculpture;
import gg.resona.zone.build.sculpt.Sdf;
import gg.resona.zone.build.sculpt.Sdfs;

/**
 * Small sculpted figures for landmarks (frozen choirs, mourners, pilgrims): a robed, hooded body authored at a local
 * height of about 6 units (u forward, v up, w right) and built at any size through the frame's scale. Shapes stay
 * big and simple so they still read at block resolution from 20+ blocks away: a robe flaring to the ground, sloped
 * shoulders, a hood round a small face, arms bent forward. Parts: {@code robe}, {@code hood}, {@code face},
 * {@code book} (held in front) and {@code song} (a crystal of breath rising from the mouth), so the skin can paint
 * them apart.
 */
public final class Figures {
    private Figures() {
    }

    public enum Pose {
        /** Book held open at the chest in both hands, head lifted. */
        SINGING,
        /** Right arm raised high (a conductor's beat), left hand at the waist. */
        CONDUCTING
    }

    /**
     * Adds one robed figure to {@code s}. {@code lift} tilts the head back (0 = level, 1 = face to the sky),
     * {@code sway} leans the whole body sideways a little (−1..1) so a row of figures is not a row of clones.
     */
    public static void robed(Sculpture s, Frame f, Pose pose, double lift, double sway, boolean song, long salt) {
        double sw = sway * 0.35;
        double bulk = 0.92 + Rand.u(salt, 1) * 0.16;
        // robe: a cone flaring to the ground, the hem slightly forward-heavy, folds pushed in by a soft displacement
        Sdf robe = Sdfs.smooth(0.8,
                Sdfs.cone(0, -0.6, 0, 0.1, 3.7, sw * 0.6, 1.55 * bulk, 0.95 * bulk),
                Forms.ellipsoid(new double[]{0.05, 3.75, sw * 0.7}, new double[]{0, 1, 0}, 0.8, new double[]{0, 0, 1}, 1.2 * bulk, 0.85));
        robe = Sdfs.displace(robe, salt + 2, 0.18, 1.3);
        s.add("robe", f.wrap(robe), f.bounds(-2.2, -0.8, -2.2, 2.2, 4.8, 2.2), 0);
        // head: tilted back by lift, a hood round it open at the front
        double hu = 0.15 - 0.15 * lift, hv = 5.0, hw = sw;
        double r = 0.62;
        s.add("face", f.wrap(Sdfs.sphere(hu, hv, hw, r)), f.bounds(hu - 1, hv - 1, hw - 1, hu + 1, hv + 1, hw + 1), 0.2);
        double fu = Math.cos(lift * 1.1), fv = Math.sin(lift * 1.1);     // face direction in the u-v plane
        Sdf cowl = Sdfs.ellipsoid(hu - 0.22 * fu, hv + 0.1, hw, 0.9, 0.95, 0.85);
        Sdf open = Sdfs.sphere(hu + fu * 0.85, hv + fv * 0.85, hw, 0.62);
        Sdf face = Sdfs.sphere(hu, hv, hw, r + 0.05);
        Sdf hood = (u, v, w) -> Math.max(Math.max(cowl.d(u, v, w), -open.d(u, v, w)), -face.d(u, v, w));
        s.add("hood", f.wrap(hood), f.bounds(hu - 1.5, hv - 1.3, hw - 1.3, hu + 1.3, hv + 1.3, hw + 1.3), 0.5);
        // arms
        double sv = 4.1;
        if (pose == Pose.SINGING) {
            for (int side : new int[]{-1, 1}) {
                double[] sh = {0.05, sv, side * 0.95 + sw};
                double[] el = {0.45, 3.2, side * 0.95 + sw};
                double[] ha = {1.1, 3.55, side * 0.42 + sw};
                s.add("robe", f.wrap(Sdfs.capsule(sh[0], sh[1], sh[2], el[0], el[1], el[2], 0.42)), f.bounds(-0.6, 2.6, -1.8, 1.8, 4.6, 1.8), 0.4);
                s.add("robe", f.wrap(Sdfs.capsule(el[0], el[1], el[2], ha[0], ha[1], ha[2], 0.36)), f.bounds(-0.6, 2.6, -1.8, 1.8, 4.6, 1.8), 0.3);
            }
            // the open hymn book, tilted up toward the face
            Sdf book = Sdfs.box(1.35, 3.75, sw, 0.12, 0.42, 0.62, 0.02);
            s.add("book", f.wrap(book), f.bounds(0.8, 3.0, -1.2 + sw, 1.9, 4.5, 1.2 + sw), 0);
        } else {
            double[] sh = {0.0, sv, 0.95 + sw}, el = {0.25, 5.1, 1.35 + sw}, ha = {0.55, 6.4, 1.15 + sw};
            s.add("robe", f.wrap(Sdfs.capsule(sh[0], sh[1], sh[2], el[0], el[1], el[2], 0.42)), f.bounds(-0.8, 3.4, 0, 1.4, 6.0, 2.2), 0.4);
            s.add("robe", f.wrap(Sdfs.capsule(el[0], el[1], el[2], ha[0], ha[1], ha[2], 0.34)), f.bounds(-0.6, 4.4, 0, 1.4, 7.2, 2.2), 0.3);
            s.add("book", f.wrap(Sdfs.capsule(ha[0], ha[1], ha[2], ha[0] + 0.5, ha[1] + 1.1, ha[2] - 0.2, 0.12)),
                    f.bounds(0, 6, 0, 1.6, 8.2, 2), 0);   // the baton
            double[] lsh = {0.0, sv, -0.95 + sw}, lel = {0.35, 3.1, -1.15 + sw}, lha = {0.75, 2.7, -0.55 + sw};
            s.add("robe", f.wrap(Sdfs.capsule(lsh[0], lsh[1], lsh[2], lel[0], lel[1], lel[2], 0.42)), f.bounds(-0.8, 2.2, -2.2, 1.4, 4.6, 0), 0.4);
            s.add("robe", f.wrap(Sdfs.capsule(lel[0], lel[1], lel[2], lha[0], lha[1], lha[2], 0.36)), f.bounds(-0.6, 2.2, -2.2, 1.4, 4.0, 0), 0.3);
        }
        if (song) {
            // the last note, frozen as it left the mouth: a slim crystal rising up and forward from the face
            double[] a = {hu + fu * 0.9, hv + fv * 0.6, hw};
            double[] b = {a[0] + fu * 0.9 + 0.2, a[1] + 1.7 + fv * 0.5, a[2] + (Rand.u(salt, 3) - 0.5) * 0.6};
            s.add("song", f.wrap(Forms.crystal(a, b, 0.38, 0.5, Rand.u(salt, 4) * 3)),
                    f.bounds(a[0] - 1, a[1] - 1, a[2] - 1, b[0] + 1, b[1] + 1, b[2] + 1), 0);
        }
    }
}
