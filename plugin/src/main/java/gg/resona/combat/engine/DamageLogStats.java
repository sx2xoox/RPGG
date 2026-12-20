package gg.resona.combat.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Running distribution of one player's outgoing hits while {@code /rpgcombat log} is on, grouped by
 * skill + coefficient so the separate damage components of one cast (e.g. the line, the end circle
 * and the delayed echo of {@code first_crack}) stay apart instead of blurring into one spread.
 * Pure and unit tested; the engine records, the command prints {@link #summaryLines()}.
 */
public final class DamageLogStats {

    /** Distinct groups kept; further groups fold into {@code other} so a long session stays bounded. */
    static final int MAX_GROUPS = 128;

    /** One group's distribution. {@code stdDev} is the population standard deviation. */
    public record Stats(String key, long count, double min, double max, double mean, double stdDev,
                        long crits) {
        public double critRate() {
            return count == 0 ? 0 : (double) crits / count;
        }

        /** Coefficient of variation: spread relative to the mean, comparable across skills. */
        public double cv() {
            return mean == 0 ? 0 : stdDev / mean;
        }
    }

    private static final class Acc {
        long count;
        long crits;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double mean;
        double m2; // Welford sum of squared deviations

        void add(double amount, boolean crit) {
            count++;
            if (crit) crits++;
            min = Math.min(min, amount);
            max = Math.max(max, amount);
            double delta = amount - mean;
            mean += delta / count;
            m2 += delta * (amount - mean);
        }

        Stats snapshot(String key) {
            double sd = count == 0 ? 0 : Math.sqrt(Math.max(0, m2 / count));
            return new Stats(key, count, count == 0 ? 0 : min, count == 0 ? 0 : max, mean, sd, crits);
        }
    }

    private final Map<String, Acc> groups = new LinkedHashMap<>();
    private long total;

    /**
     * Records one applied hit. {@code skill} is the source skill id (null for basic attacks),
     * {@code coefficient} the component's coefficient — together they name the group.
     */
    public void record(String skill, double coefficient, double amount, boolean crit) {
        if (!Double.isFinite(amount) || amount < 0) return;
        String key = (skill == null || skill.isBlank() ? "basic" : skill)
                + " x" + String.format(Locale.ROOT, "%.2f", coefficient);
        Acc acc = groups.get(key);
        if (acc == null) {
            if (groups.size() >= MAX_GROUPS) key = "other";
            acc = groups.computeIfAbsent(key, k -> new Acc());
        }
        acc.add(amount, crit);
        total++;
    }

    public long total() {
        return total;
    }

    public boolean isEmpty() {
        return total == 0;
    }

    /** Group distributions, most hits first. */
    public List<Stats> snapshot() {
        List<Stats> out = new ArrayList<>();
        groups.forEach((key, acc) -> out.add(acc.snapshot(key)));
        out.sort((a, b) -> Long.compare(b.count(), a.count()));
        return out;
    }

    /** One plain-text line per group, for chat and the server log. */
    public List<String> summaryLines() {
        List<String> out = new ArrayList<>();
        for (Stats s : snapshot()) {
            out.add(String.format(Locale.ROOT,
                    "%s n=%d min=%.0f max=%.0f mean=%.0f sd=%.0f cv=%.2f crit=%.0f%%",
                    s.key(), s.count(), s.min(), s.max(), s.mean(), s.stdDev(), s.cv(), s.critRate() * 100));
        }
        return out;
    }
}
