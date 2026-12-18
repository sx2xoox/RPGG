package gg.resona.progression.codex;

import gg.resona.stat.Stat;

import java.util.EnumMap;
import java.util.Map;

/** Milestone and bonus arithmetic of the codex. Pure. */
public final class CodexMath {

    private CodexMath() {
    }

    /** A stat granted for every monster milestone reached in a category, up to {@code cap} in total. */
    public record BonusRule(Stat stat, double perTier, double cap) {
    }

    /** Number of thresholds reached (0..thresholds.length). Thresholds must ascend. */
    public static int tier(long kills, long[] thresholds) {
        int t = 0;
        for (long th : thresholds) {
            if (kills >= th) t++;
            else break;
        }
        return t;
    }

    /** The next threshold to reach, or -1 when all are reached. */
    public static long next(long kills, long[] thresholds) {
        for (long th : thresholds) if (kills < th) return th;
        return -1;
    }

    /** Progress 0..1 from the previous threshold (0 for the first) to the next one; 1 when complete. */
    public static double progress(long kills, long[] thresholds) {
        long prev = 0;
        for (long th : thresholds) {
            if (kills < th) return th == prev ? 0 : (double) (kills - prev) / (th - prev);
            prev = th;
        }
        return 1;
    }

    /** True when the thresholds are positive and strictly ascending. */
    public static boolean validThresholds(long[] thresholds) {
        if (thresholds.length == 0) return false;
        long prev = 0;
        for (long th : thresholds) {
            if (th <= prev) return false;
            prev = th;
        }
        return true;
    }

    /** Whole-number percentage (floor) of {@code have} out of {@code total}; 0 when total is 0. */
    public static int percent(int have, int total) {
        if (total <= 0) return 0;
        return (int) Math.floor(100.0 * Math.min(have, total) / total);
    }

    /** Stats from milestone counts per category: Σ min(cap, tiers × perTier) per stat. Unknown categories give nothing. */
    public static Map<Stat, Double> bonuses(Map<String, Integer> tiersByCategory, Map<String, BonusRule> rules) {
        Map<Stat, Double> out = new EnumMap<>(Stat.class);
        for (Map.Entry<String, Integer> e : tiersByCategory.entrySet()) {
            BonusRule r = rules.get(e.getKey());
            if (r == null || e.getValue() <= 0) continue;
            double v = Math.min(r.cap(), e.getValue() * r.perTier());
            out.merge(r.stat(), v, Double::sum);
        }
        return out;
    }
}
