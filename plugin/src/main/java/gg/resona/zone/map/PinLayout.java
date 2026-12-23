package gg.resona.zone.map;

import java.util.List;

/** Keeps map icons readable: icons closer than {@link #GAP} px push each other apart, a few pixels at most. */
final class PinLayout {

    static final double GAP = 10;
    /** Farthest an icon may stand from its true place. */
    static final double MAX_SHIFT = 9;

    /** Mutable icon centre; {@code fixed} icons do not give way. */
    static class Spot {
        double homeX, homeY;
        final boolean fixed;
        double x, y;

        Spot(double x, double y, boolean fixed) {
            this.homeX = this.x = x;
            this.homeY = this.y = y;
            this.fixed = fixed;
        }
    }

    private PinLayout() {
    }

    /** Moves icons that would cover a name plate to its nearer long edge; call before {@link #settle}. */
    static void clear(List<? extends Spot> spots, double x, double y, double w, double h) {
        double r = GAP / 2;
        for (Spot s : spots) {
            if (s.fixed || s.x <= x - r || s.x >= x + w + r || s.y <= y - r || s.y >= y + h + r) continue;
            s.y = s.homeY = s.y < y + h / 2 ? y - r : y + h + r;
        }
    }

    /** Deterministic: the same spots always settle in the same places. */
    static void settle(List<? extends Spot> spots) {
        for (int pass = 0; pass < 24; pass++) {
            boolean moved = false;
            for (int i = 0; i < spots.size(); i++) {
                for (int j = i + 1; j < spots.size(); j++) {
                    Spot a = spots.get(i), b = spots.get(j);
                    if (a.fixed && b.fixed) continue;
                    double dx = b.x - a.x, dy = b.y - a.y, d = Math.hypot(dx, dy);
                    if (d >= GAP) continue;
                    if (d < 0.01) {
                        double t = (i * 5 + j * 3) * 0.7;
                        dx = Math.cos(t);
                        dy = Math.sin(t);
                        d = 1;
                    }
                    double push = GAP - Math.hypot(b.x - a.x, b.y - a.y);
                    double sa = a.fixed ? 0 : b.fixed ? 1 : 0.5;
                    shift(a, -dx / d * push * sa, -dy / d * push * sa);
                    shift(b, dx / d * push * (1 - sa), dy / d * push * (1 - sa));
                    moved = true;
                }
            }
            if (!moved) return;
        }
    }

    private static void shift(Spot s, double dx, double dy) {
        double x = s.x + dx - s.homeX, y = s.y + dy - s.homeY, d = Math.hypot(x, y);
        double k = d > MAX_SHIFT ? MAX_SHIFT / d : 1;
        s.x = s.homeX + x * k;
        s.y = s.homeY + y * k;
    }
}
