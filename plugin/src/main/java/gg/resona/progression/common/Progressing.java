package gg.resona.progression.common;

/** Saturating arithmetic for long counters. */
public final class Progressing {

    private Progressing() {
    }

    public static long add(long a, long b) {
        long r = a + b;
        if (((a ^ r) & (b ^ r)) < 0) return b > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        return r;
    }
}
