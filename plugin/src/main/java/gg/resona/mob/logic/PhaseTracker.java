package gg.resona.mob.logic;

/**
 * Boss phase progression by health thresholds. Phases only advance (healing never reverts a phase) until
 * {@link #reset()} (leash reset).
 */
public final class PhaseTracker {

    private final double[] thresholds;
    private int current;

    /** @param thresholds entry thresholds in phase order, e.g. {1.0, 0.65, 0.3} */
    public PhaseTracker(double[] thresholds) {
        this.thresholds = thresholds.clone();
    }

    public int current() {
        return current;
    }

    public int count() {
        return thresholds.length;
    }

    /**
     * Advances to the deepest phase whose threshold the health fraction reached.
     * @return the new phase index, or -1 if unchanged
     */
    public int update(double hpFraction) {
        int target = current;
        for (int i = current + 1; i < thresholds.length; i++) {
            if (hpFraction <= thresholds[i] + 1e-9) target = i;
        }
        if (target == current) return -1;
        current = target;
        return target;
    }

    public void reset() {
        current = 0;
    }

    /** Fractions of the bar where phase boundaries sit (for boss bar pips), excluding the first phase. */
    public double[] boundaries() {
        if (thresholds.length <= 1) return new double[0];
        double[] out = new double[thresholds.length - 1];
        for (int i = 1; i < thresholds.length; i++) out[i - 1] = thresholds[i];
        return out;
    }
}
