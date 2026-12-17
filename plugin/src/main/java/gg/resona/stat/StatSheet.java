package gg.resona.stat;

import java.util.Arrays;

/** Final, read-only (by convention) computed stats of a character or mob. */
public final class StatSheet {

    private final double[] values = new double[Stat.VALUES.length];

    public double get(Stat stat) {
        return values[stat.ordinal()];
    }

    public void set(Stat stat, double value) {
        values[stat.ordinal()] = value;
    }

    public void copyFrom(StatSheet other) {
        System.arraycopy(other.values, 0, values, 0, values.length);
    }

    public void clear() {
        Arrays.fill(values, 0);
    }

    public StatSheet copy() {
        StatSheet s = new StatSheet();
        s.copyFrom(this);
        return s;
    }
}
