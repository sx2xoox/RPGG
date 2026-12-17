package gg.resona.profession.craft;

import java.util.random.RandomGenerator;

/**
 * Craft quality 0..4 (조악함 · 평범함 · 견고함 · 정교함 · 걸작). {@code m} is the profession level above the recipe level
 * plus the quality perk bonus:
 * <pre>
 * P(4) = clamp(0.01 + 0.006·m, 0, 0.15) + masterwork perk
 * P(3) = clamp(0.06 + 0.012·m, 0, 0.35)
 * P(2) = clamp(0.20 + 0.012·m, 0, 0.40)
 * P(0) = clamp(0.18 − 0.012·m, 0, 0.18)
 * P(1) = the rest
 * </pre>
 */
public final class QualityRoller {

    public static final int POOR = 0, NORMAL = 1, STURDY = 2, FINE = 3, MASTERWORK = 4;

    private QualityRoller() {
    }

    /** Probabilities of quality 0..4 (sum 1). */
    public static double[] chances(double margin, double masterworkBonus) {
        double m = Math.max(0, margin);
        double p4 = clamp(0.01 + 0.006 * m, 0, 0.15) + Math.max(0, masterworkBonus);
        double p3 = clamp(0.06 + 0.012 * m, 0, 0.35);
        double p2 = clamp(0.20 + 0.012 * m, 0, 0.40);
        double p0 = clamp(0.18 - 0.012 * m, 0, 0.18);
        double[] p = {p0, 0, p2, p3, p4};
        double fixed = p0 + p2 + p3 + p4;
        if (fixed > 1) {
            // only possible with a large masterwork bonus: scale the lower grades down, masterwork first
            double rest = Math.max(0, 1 - Math.min(1, p4));
            double lower = p0 + p2 + p3;
            p[4] = Math.min(1, p4);
            for (int i : new int[]{0, 2, 3}) p[i] = lower <= 0 ? 0 : p[i] / lower * rest;
            p[1] = 0;
        } else {
            p[1] = 1 - fixed;
        }
        return p;
    }

    public static int roll(double margin, double masterworkBonus, RandomGenerator rng) {
        double[] p = chances(margin, masterworkBonus);
        double r = rng.nextDouble();
        double acc = 0;
        for (int q = 0; q < p.length; q++) {
            acc += p[q];
            if (r < acc) return q;
        }
        return NORMAL;
    }

    /** Extra stackable output fraction per quality: 0, 0, 0, 0.5, 1.0 (the fraction is a chance of one more). */
    public static int bonusUnits(int quality, int baseAmount, RandomGenerator rng) {
        double f = switch (quality) {
            case FINE -> 0.5;
            case MASTERWORK -> 1.0;
            default -> 0;
        };
        double extra = baseAmount * f;
        int whole = (int) Math.floor(extra);
        if (rng.nextDouble() < extra - whole) whole++;
        return whole;
    }

    /** Item level bonus of crafted gear per quality. */
    public static int itemLevelBonus(int quality) {
        return switch (quality) {
            case STURDY -> 1;
            case FINE -> 2;
            case MASTERWORK -> 3;
            default -> 0;
        };
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
