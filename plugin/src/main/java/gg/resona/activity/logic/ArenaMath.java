package gg.resona.activity.logic;

/** Arena rating, damage normalisation, brackets and repeat-opponent damping (§5). Pure. */
public final class ArenaMath {

    public static final int START_RATING = 1200;
    public static final int K = 32;

    private ArenaMath() {
    }

    /** Expected score of a against b. */
    public static double expected(double ra, double rb) {
        return 1 / (1 + Math.pow(10, (rb - ra) / 400));
    }

    /** Rating change of a (score 1 win, 0 loss, 0.5 draw), damped. */
    public static int delta(double ra, double rb, double score, double damping) {
        return (int) Math.round(K * (score - expected(ra, rb)) * damping);
    }

    /**
     * Damping of the {@code n}-th earlier match (0-based count of earlier matches) of the same pairing in the last
     * 24 hours: 1, 1/2, 1/3 … and 0 from the sixth match on.
     */
    public static double damping(int earlier) {
        if (earlier >= 5) return 0;
        return 1.0 / (1 + Math.max(0, earlier));
    }

    /**
     * Normalised player-vs-player damage: a hit worth 100% of the attacker's attack power takes {@code share} of the
     * target's maximum health, whatever gear or level either side has.
     */
    public static double normalized(double raw, double attackPower, double targetMaxHealth, double share) {
        if (raw <= 0) return 0;
        double coef = raw / Math.max(1, attackPower);
        return Math.min(coef, 6.0) * share * Math.max(1, targetMaxHealth);
    }

    /** Level bracket index for bracketed queues: 1–29, 30–59, 60–89, 90–100. */
    public static int bracket(int level) {
        if (level < 30) return 0;
        if (level < 60) return 1;
        if (level < 90) return 2;
        return 3;
    }

    /** How far apart two ratings may be after waiting {@code seconds} in the queue. */
    public static int window(int seconds) {
        return 100 + 25 * Math.max(0, seconds) / 10;
    }

    /** Rank badge for a season rating: 0 none, 1 bronze (1400), 2 silver (1600), 3 gold (1800). */
    public static int rank(int rating) {
        if (rating >= 1800) return 3;
        if (rating >= 1600) return 2;
        if (rating >= 1400) return 1;
        return 0;
    }
}
