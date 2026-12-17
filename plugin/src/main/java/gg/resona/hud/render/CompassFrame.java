package gg.resona.hud.render;

import gg.resona.hud.MarkerKind;
import gg.resona.hud.layout.CompassRibbon;
import gg.resona.hud.layout.DayPhase;
import gg.resona.hud.layout.Sig;

/** Compass line inputs at display precision (pixels), refilled in place every frame. */
public final class CompassFrame {

    public static final int MAX_MARKERS = 32;

    public boolean visible;
    /** Ribbon pixel offset ({@link CompassRibbon#offset}). */
    public int offset;
    /** Facing bearing (text mode wind). */
    public double facing;
    public DayPhase phase;
    public int markers;
    public final MarkerKind[] kind = new MarkerKind[MAX_MARKERS];
    /** Ribbon position of the marker centre. */
    public final int[] x = new int[MAX_MARKERS];
    public final CompassRibbon.Side[] side = new CompassRibbon.Side[MAX_MARKERS];
    /** −1 below, 0 level, 1 above. */
    public final int[] vertical = new int[MAX_MARKERS];
    /** Horizontal distance in blocks (text mode). */
    public final int[] distance = new int[MAX_MARKERS];
    /** Relative angle, degrees, + = right (text mode). */
    public final int[] relative = new int[MAX_MARKERS];

    public long signature(Sig sig, boolean text) {
        sig.reset().add(visible);
        if (!visible) return sig.value();
        sig.add(phase == null ? -1 : phase.ordinal()).add(markers);
        if (text) {
            sig.add(wind());
            for (int i = 0; i < markers; i++) {
                sig.add(kind[i].ordinal()).add(distance[i] / 5).add(Integer.signum(relative[i] / 30)).add(vertical[i]);
            }
        } else {
            sig.add(offset);
            for (int i = 0; i < markers; i++) {
                sig.add(kind[i].ordinal()).add(x[i]).add(side[i].ordinal()).add(vertical[i]);
            }
        }
        return sig.value();
    }

    /** Index of the eight winds for the facing (0 = north, clockwise). */
    public int wind() {
        return (int) Math.floor(CompassRibbon.normalize(facing + 22.5) / 45.0) % 8;
    }
}
