package gg.resona.zone.build.sculpt;

import java.util.ArrayList;
import java.util.List;

/**
 * A statue as a set of tagged pieces: pieces are smooth-unioned (each with its own blend radius) and carve pieces are
 * subtracted afterwards. The tag of the nearest piece names the part, which the {@link Skin} turns into material
 * (fleece, horn, stone...). Every piece carries a world-space bounding box so far pieces are skipped cheaply.
 */
public final class Sculpture {

    public record Piece(String part, Sdf sdf, double[] box, double blend) {
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final List<Piece> carves = new ArrayList<>();

    public Sculpture add(String part, Sdf sdf, double[] box, double blend) {
        pieces.add(new Piece(part, sdf, box, blend));
        return this;
    }

    /** Subtracts {@code sdf} (blend > 0 rounds the cut edge). */
    public Sculpture carve(Sdf sdf, double[] box, double blend) {
        carves.add(new Piece("carve", sdf, box, blend));
        return this;
    }

    public List<Piece> pieces() {
        return pieces;
    }

    /** Union of the pieces' boxes {x0,y0,z0,x1,y1,z1}. */
    public double[] bounds() {
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (Piece p : pieces) {
            for (int a = 0; a < 3; a++) {
                b[a] = Math.min(b[a], p.box()[a] - p.blend());
                b[a + 3] = Math.max(b[a + 3], p.box()[a + 3] + p.blend());
            }
        }
        return b;
    }

    public double d(double x, double y, double z) {
        return eval(x, y, z, null);
    }

    /** Distance plus the tag of the nearest piece in {@code part[0]}. */
    public double eval(double x, double y, double z, String[] part) {
        double d = Double.MAX_VALUE, best = Double.MAX_VALUE;
        String tag = null;
        for (Piece p : pieces) {
            double lb = boxDist(p.box(), x, y, z);
            if (lb - p.blend() > d && lb > best) continue;
            double pd = p.sdf().d(x, y, z);
            if (pd < best) {
                best = pd;
                tag = p.part();
            }
            d = d == Double.MAX_VALUE ? pd : Sdfs.smin(d, pd, p.blend());
        }
        for (Piece c : carves) {
            if (boxDist(c.box(), x, y, z) > 2 + c.blend()) continue;
            double cd = c.sdf().d(x, y, z);
            d = c.blend() > 0 ? Sdfs.smax(d, -cd, c.blend()) : Math.max(d, -cd);
        }
        if (part != null) part[0] = tag;
        return d;
    }

    static double boxDist(double[] b, double x, double y, double z) {
        double dx = Math.max(Math.max(b[0] - x, x - b[3]), 0);
        double dy = Math.max(Math.max(b[1] - y, y - b[4]), 0);
        double dz = Math.max(Math.max(b[2] - z, z - b[5]), 0);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
