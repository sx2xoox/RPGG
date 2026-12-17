package gg.resona.core.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

public final class Formats {
    private Formats() {
    }

    private static final ThreadLocal<DecimalFormat> INT = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT)));
    private static final ThreadLocal<DecimalFormat> ONE = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)));
    private static final ThreadLocal<DecimalFormat> TWO = ThreadLocal.withInitial(
            () -> new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)));

    /** 12,345 */
    public static String integer(double v) {
        return INT.get().format(Math.round(v));
    }

    /** 12.3 */
    public static String decimal(double v) {
        return ONE.get().format(v);
    }

    public static String decimal2(double v) {
        return TWO.get().format(v);
    }

    /** 0.153 -> 15.3% */
    public static String percent(double fraction) {
        return ONE.get().format(fraction * 100.0) + "%";
    }

    /** 1.2K / 3.4M / 5.6B for compact HUD numbers. */
    public static String compact(double v) {
        double a = Math.abs(v);
        if (a < 10_000) return integer(v);
        if (a < 1_000_000) return ONE.get().format(v / 1_000.0) + "K";
        if (a < 1_000_000_000) return ONE.get().format(v / 1_000_000.0) + "M";
        return ONE.get().format(v / 1_000_000_000.0) + "B";
    }

    /** 3725s -> 1시간 2분 5초 (omits zero leading units). */
    public static String duration(long seconds) {
        if (seconds < 0) seconds = 0;
        long d = seconds / 86400, h = (seconds % 86400) / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append("일 ");
        if (h > 0) sb.append(h).append("시간 ");
        if (m > 0 && d == 0) sb.append(m).append("분 ");
        if (d == 0 && h == 0) sb.append(s).append("초");
        return sb.toString().trim();
    }

    /** Roman numerals for tiers (1..3999). */
    public static String roman(int n) {
        if (n <= 0) return String.valueOf(n);
        int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] s = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length; i++) {
            while (n >= v[i]) {
                n -= v[i];
                sb.append(s[i]);
            }
        }
        return sb.toString();
    }
}
