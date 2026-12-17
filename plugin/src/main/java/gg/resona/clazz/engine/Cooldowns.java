package gg.resona.clazz.engine;

/** Pure cooldown arithmetic (milliseconds). */
public final class Cooldowns {
    private Cooldowns() {
    }

    /**
     * Cooldown after cooldown reduction. CDR is clamped to {@code [0, cap]} (BALANCE.md caps it at 40%)
     * so no gear or buff combination can push a skill below {@code (1 − cap)} of its base.
     */
    public static long effectiveMillis(double baseSeconds, double cooldownReduction, double cap) {
        if (!(baseSeconds > 0)) return 0;
        double cdr = Double.isFinite(cooldownReduction) ? Math.clamp(cooldownReduction, 0, Math.max(0, cap)) : 0;
        return Math.round(baseSeconds * 1000.0 * (1.0 - cdr));
    }

    /** Remaining time until {@code readyAt}; never negative. */
    public static long remaining(long readyAt, long now) {
        return Math.max(0, readyAt - now);
    }

    /** 0..1 fraction of the cooldown still remaining (1 = just started). */
    public static double fraction(long remaining, long total) {
        if (total <= 0 || remaining <= 0) return 0;
        return Math.min(1, (double) remaining / total);
    }

    /**
     * Basic-attack interval: base seconds divided by {@code 1 + attackSpeed} (attack speed clamped to
     * [-0.5, 1.0] like the vanilla attribute bridge), never below {@code minSeconds}.
     */
    public static long attackIntervalMillis(double baseSeconds, double attackSpeed, double minSeconds) {
        double as = Double.isFinite(attackSpeed) ? Math.clamp(attackSpeed, -0.5, 1.0) : 0;
        double s = Math.max(minSeconds, baseSeconds / (1 + as));
        return Math.round(s * 1000.0);
    }

    /** HUD sweep step 1..8 for a remaining fraction (0 = ready). */
    public static int sweepStep(double fraction) {
        if (fraction <= 0) return 0;
        return Math.clamp((int) Math.ceil(fraction * 8), 1, 8);
    }
}
