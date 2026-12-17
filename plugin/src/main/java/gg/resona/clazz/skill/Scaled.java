package gg.resona.clazz.skill;

import java.util.Arrays;

/**
 * A number that depends on skill rank (1..{@link #MAX_RANK}). Content writes it as a constant
 * ({@code 1.4}), an explicit list ({@code [1.4, 1.55, 1.7, 1.85, 2.0]}) or a linear rule
 * ({@code {base: 1.4, per_rank: 0.15}}; rank 1 = base). Immutable.
 */
public final class Scaled {

    public static final int MAX_RANK = 5;
    public static final Scaled ZERO = constant(0);

    private final double[] values;

    private Scaled(double[] values) {
        this.values = values;
    }

    public static Scaled constant(double v) {
        double[] a = new double[MAX_RANK];
        Arrays.fill(a, v);
        return new Scaled(a);
    }

    /** base at rank 1, plus {@code perRank} for every rank above 1. */
    public static Scaled linear(double base, double perRank) {
        double[] a = new double[MAX_RANK];
        for (int i = 0; i < MAX_RANK; i++) a[i] = base + perRank * i;
        return new Scaled(a);
    }

    /** One value per rank. Shorter arrays repeat their last value. */
    public static Scaled of(double... perRank) {
        if (perRank.length == 0) return ZERO;
        double[] a = new double[MAX_RANK];
        for (int i = 0; i < MAX_RANK; i++) a[i] = perRank[Math.min(i, perRank.length - 1)];
        return new Scaled(a);
    }

    /** Value at a rank; ranks outside 1..MAX_RANK are clamped. */
    public double at(int rank) {
        return values[Math.clamp(rank, 1, MAX_RANK) - 1];
    }

    public boolean isConstant() {
        for (double v : values) if (v != values[0]) return false;
        return true;
    }

    public boolean allAtLeast(double min) {
        for (double v : values) if (!(v >= min)) return false;
        return true;
    }

    /** True when the value never increases with rank (costs, cooldowns). */
    public boolean nonIncreasing() {
        for (int i = 1; i < values.length; i++) if (values[i] > values[i - 1] + 1e-9) return false;
        return true;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Scaled s && Arrays.equals(values, s.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        return isConstant() ? String.valueOf(values[0]) : Arrays.toString(values);
    }
}
