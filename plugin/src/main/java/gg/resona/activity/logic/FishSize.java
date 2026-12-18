package gg.resona.activity.logic;

import gg.resona.activity.model.FishSpecies;

import java.util.Locale;

/**
 * Fish lengths (docs/modules/diversity_activities.md §2). {@code length = min + (max − min) · u^1.6}: small fish are
 * common, the top of the range is rare. Grades are quantiles of that distribution, so every species has the same
 * odds of a trophy whatever its size. Pure.
 */
public final class FishSize {

    public static final double SKEW = 1.6;

    public enum Grade {
        NORMAL, BIG, TROPHY, RECORD;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private FishSize() {
    }

    /** Length for a uniform draw {@code u} in [0, 1), rounded to 0.1 cm. */
    public static double length(FishSpecies f, double u) {
        double cm = f.minCm() + (f.maxCm() - f.minCm()) * Math.pow(Math.clamp(u, 0, 1), SKEW);
        return Math.round(cm * 10) / 10.0;
    }

    /** Quantile (0..1) of a length: the share of catches that are shorter. */
    public static double quantile(FishSpecies f, double cm) {
        double range = f.maxCm() - f.minCm();
        if (range <= 0) return 0;
        double frac = Math.clamp((cm - f.minCm()) / range, 0, 1);
        return Math.pow(frac, 1 / SKEW);
    }

    public static Grade grade(FishSpecies f, double cm) {
        double q = quantile(f, cm);
        if (q >= 0.99) return Grade.RECORD;
        if (q >= 0.95) return Grade.TROPHY;
        if (q >= 0.80) return Grade.BIG;
        return Grade.NORMAL;
    }

    /** Tournament points of one catch: {@code 100 × length / max × rarity}, one decimal. */
    public static double points(FishSpecies f, double cm) {
        if (f.maxCm() <= 0) return 0;
        return Math.round(1000 * cm / f.maxCm() * f.rarity()) / 10.0;
    }
}
