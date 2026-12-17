package gg.resona.stat;

/**
 * Collects contributions from all {@link StatProvider}s.
 * {@code flat} values are summed; {@code increase} values are summed and applied as
 * {@code final = flat * (1 + increase)} for FLAT/DECIMAL stats. For PERCENT stats only flat is used
 * (values already fractions) unless a provider explicitly uses {@link #increase}.
 */
public final class StatAccumulator {

    final double[] flat = new double[Stat.VALUES.length];
    final double[] increase = new double[Stat.VALUES.length];

    public StatAccumulator add(Stat stat, double value) {
        flat[stat.ordinal()] += value;
        return this;
    }

    public StatAccumulator increase(Stat stat, double fraction) {
        increase[stat.ordinal()] += fraction;
        return this;
    }

    public double flat(Stat stat) {
        return flat[stat.ordinal()];
    }

    public double increase(Stat stat) {
        return increase[stat.ordinal()];
    }

    public void reset() {
        java.util.Arrays.fill(flat, 0);
        java.util.Arrays.fill(increase, 0);
    }
}
