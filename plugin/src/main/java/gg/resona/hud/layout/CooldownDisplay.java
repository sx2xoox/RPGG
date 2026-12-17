package gg.resona.hud.layout;

/** Skill-slot cooldown presentation: the 8-step sweep overlay and the seconds label (pure). */
public final class CooldownDisplay {

    /** Number of sweep overlays ({@code hud.skill.cooldown_1..8}). */
    public static final int STEPS = 8;

    private CooldownDisplay() {
    }

    /**
     * Sweep step for a running cooldown: 0 when ready, else {@code ceil(8 × remaining / total)} clamped to 1..8
     * (overlay k covers k eighths, ART.md §13.2). A remaining time longer than the recorded total reads as full.
     */
    public static int step(long remainingMs, long totalMs) {
        if (remainingMs <= 0) return 0;
        if (totalMs <= 0) return STEPS;
        double r = Math.min(1.0, (double) remainingMs / totalMs);
        return Math.clamp((int) Math.ceil(r * STEPS - 1e-9), 1, STEPS);
    }

    /**
     * Seconds label drawn on the icon. Under 3 s one decimal (rounded up to the next tenth: 2.41 s → "2.5"),
     * under a minute whole seconds rounded up, otherwise whole minutes rounded up with an "m" suffix.
     * Empty when ready.
     */
    public static String label(long remainingMs) {
        if (remainingMs <= 0) return "";
        if (remainingMs < 3_000) {
            long tenths = (remainingMs + 99) / 100;
            return (tenths / 10) + "." + (tenths % 10);
        }
        if (remainingMs < 60_000) return Long.toString((remainingMs + 999) / 1000);
        return ((remainingMs + 59_999) / 60_000) + "m";
    }

    /**
     * Sweep step for a cast in progress shown on the casting slot: the part still to go is covered.
     *
     * @param progress cast: 0 → 1 as it fills; channel: remaining fraction 1 → 0 (as reported by the skill module)
     */
    public static int castStep(double progress, boolean channel) {
        double remaining = channel ? progress : 1.0 - progress;
        if (!(remaining > 0)) return 0;
        return Math.clamp((int) Math.ceil(Math.min(1, remaining) * STEPS - 1e-9), 1, STEPS);
    }
}
