package gg.resona.hud.layout;

/**
 * Number formatting for HUD readouts. Pure; uses ASCII only so every character exists in the HUD numeral fonts.
 */
public final class NumberText {

    /** Values above this switch to compact notation (ART.md §13.1: "99,999 초과 값은 12.3K"). */
    public static final long COMPACT_ABOVE = 99_999;

    private NumberText() {
    }

    /** {@code 1250 → "1,250"}. Negative values keep their sign. */
    public static String grouped(long v) {
        boolean neg = v < 0;
        String digits = Long.toString(Math.abs(v));
        StringBuilder sb = new StringBuilder(digits.length() + digits.length() / 3 + 1);
        if (neg) sb.append('-');
        int lead = digits.length() % 3;
        if (lead == 0) lead = 3;
        sb.append(digits, 0, lead);
        for (int i = lead; i < digits.length(); i += 3) sb.append(',').append(digits, i, i + 3);
        return sb.toString();
    }

    /**
     * Compact notation with at most one decimal and no trailing ".0": {@code 12345 → "12.3K"},
     * {@code 250000 → "250K"}, {@code 1500000 → "1.5M"}, {@code 2e9 → "2B"}. Values ≤ 9,999 are grouped plainly.
     * Rounds down so a nearly full pool never reads as full.
     */
    public static String compact(long v) {
        long a = Math.abs(v);
        String sign = v < 0 ? "-" : "";
        if (a < 10_000) return sign + grouped(a);
        long unit;
        char suffix;
        if (a >= 1_000_000_000L) {
            unit = 1_000_000_000L;
            suffix = 'B';
        } else if (a >= 1_000_000L) {
            unit = 1_000_000L;
            suffix = 'M';
        } else {
            unit = 1_000L;
            suffix = 'K';
        }
        long tenths = a * 10 / unit;               // floor
        long whole = tenths / 10;
        long frac = tenths % 10;
        if (whole >= 100 || frac == 0) return sign + whole + suffix;
        return sign + whole + "." + frac + suffix;
    }

    /**
     * {@code "current/max"} readout. Both sides switch to compact notation together when the maximum exceeds
     * {@link #COMPACT_ABOVE}, so the two halves always read in the same unit.
     *
     * @param spaced put a space on each side of the slash
     */
    public static String pair(long current, long max, boolean spaced) {
        boolean compact = max > COMPACT_ABOVE;
        String a = compact ? compact(current) : grouped(current);
        String b = compact ? compact(max) : grouped(max);
        return spaced ? a + " / " + b : a + "/" + b;
    }

    /** Displayed maximum of a pool: whole points, at least 1 when the pool exists. */
    public static long poolMax(double max) {
        if (!(max > 0)) return 0;
        return Math.max(1, (long) Math.floor(max + 1e-9));
    }

    /**
     * Displayed current value of a pool: whole points rounded down, but a non-empty pool never reads 0 and a pool
     * that is not quite full never reads as full (so "1,600/1,600" always means full).
     */
    public static long pool(double value, double max) {
        long m = poolMax(max);
        if (!(value > 0) || m == 0) return 0;
        if (value >= max - 1e-9) return m;
        long v = (long) Math.floor(value + 1e-9);
        if (v >= m) v = m - 1;
        return Math.max(1, v);
    }
}
