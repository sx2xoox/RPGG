package gg.resona.progression.reputation;

/**
 * Reputation ranks of a faction. {@code thresholds[i]} is the reputation needed for rank {@code i + 1}
 * ({@code thresholds[0]} is normally 0: the rank every character starts in). Below the first threshold the character is
 * at rank 0 (distrusted). Pure.
 */
public final class RankTable {

    private final int[] thresholds;
    private final int floor;

    /**
     * @param thresholds strictly ascending values, one per rank
     * @param floor      lowest reputation a character can fall to (≤ thresholds[0])
     */
    public RankTable(int[] thresholds, int floor) {
        if (thresholds.length == 0) throw new IllegalArgumentException("no ranks");
        for (int i = 1; i < thresholds.length; i++) {
            if (thresholds[i] <= thresholds[i - 1]) throw new IllegalArgumentException("thresholds must ascend");
        }
        if (floor > thresholds[0]) throw new IllegalArgumentException("floor above first threshold");
        this.thresholds = thresholds.clone();
        this.floor = floor;
    }

    public int ranks() {
        return thresholds.length;
    }

    public int floor() {
        return floor;
    }

    /** Highest reputation that still counts (the last threshold; further gains are kept up to it). */
    public int ceiling() {
        return thresholds[thresholds.length - 1];
    }

    public int threshold(int rank) {
        if (rank <= 0) return floor;
        return thresholds[Math.min(rank, thresholds.length) - 1];
    }

    /** 0 (below the first threshold) .. ranks(). */
    public int rank(int value) {
        int r = 0;
        for (int th : thresholds) {
            if (value >= th) r++;
            else break;
        }
        return r;
    }

    public int clamp(long value) {
        return (int) Math.max(floor, Math.min(ceiling(), value));
    }

    /** Reputation still needed for the next rank, 0 at the top rank. */
    public int toNext(int value) {
        int r = rank(value);
        if (r >= thresholds.length) return 0;
        return thresholds[r] - value;
    }

    /** Progress 0..1 inside the current rank. 1 at the top rank. */
    public double progress(int value) {
        int r = rank(value);
        if (r >= thresholds.length) return 1;
        int lo = r == 0 ? floor : thresholds[r - 1];
        int hi = thresholds[r];
        return hi == lo ? 1 : Math.clamp((double) (value - lo) / (hi - lo), 0, 1);
    }
}
