package gg.resona.finale.logic;

/** Velkar's health for the number of players on the stage when the fight starts (fixed for that fight). */
public final class PartyScaling {

    /** Extra health per player after the first. */
    public static final double PER_PLAYER = 0.7;
    /** Cap (reached at six players). */
    public static final double MAX = 4.5;

    private PartyScaling() {
    }

    public static double healthScale(int players) {
        int n = Math.max(1, players);
        return Math.min(MAX, 1 + PER_PLAYER * (n - 1));
    }
}
