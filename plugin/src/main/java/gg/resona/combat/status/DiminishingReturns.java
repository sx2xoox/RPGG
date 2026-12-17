package gg.resona.combat.status;

/**
 * Diminishing returns for control effects on one entity. Each control application within the window
 * of the previous one halves the next duration: 100% → 50% → 25% → immune. The window restarts on
 * every application, so permanent lock is impossible. Pure; time is in server ticks.
 */
public final class DiminishingReturns {

    private static final double[] FACTORS = {1.0, 0.5, 0.25, 0.0};

    private int level;
    private long resetAt;

    /** Duration multiplier for an application at {@code now}. */
    public double factor(long now) {
        if (now >= resetAt) level = 0;
        return FACTORS[Math.min(level, FACTORS.length - 1)];
    }

    /** Records an application at {@code now} that lasted (after scaling) any positive duration. */
    public void record(long now, int windowTicks) {
        if (now >= resetAt) level = 0;
        level++;
        resetAt = now + windowTicks;
    }

    public boolean expired(long now) {
        return now >= resetAt;
    }

    public int level() {
        return level;
    }
}
