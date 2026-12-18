package gg.resona.activity.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * One angler's tournament card: every counted catch, the score (sum of the best {@link #TOP}) and the rate limit.
 * Pure (time passed in).
 */
public final class TournamentScore {

    public static final int TOP = 3;

    public record Catch(String fish, double length, double points) {
    }

    private final List<Catch> catches = new ArrayList<>();
    private final long minGapMillis;
    private long lastAt = Long.MIN_VALUE / 2;

    public TournamentScore(long minGapMillis) {
        this.minGapMillis = minGapMillis;
    }

    /** Counts a catch unless it came sooner than the gap after the last counted one. */
    public boolean add(Catch c, long now) {
        if (now - lastAt < minGapMillis) return false;
        lastAt = now;
        catches.add(c);
        return true;
    }

    public int count() {
        return catches.size();
    }

    public List<Catch> best() {
        return catches.stream().sorted(Comparator.comparingDouble(Catch::points).reversed()).limit(TOP).toList();
    }

    public double score() {
        double s = 0;
        for (Catch c : best()) s += c.points();
        return Math.round(s * 10) / 10.0;
    }

    /** Ranks cards by score, then by more catches, then by who got there first (insertion order of the input). */
    public static <K> List<K> rank(java.util.LinkedHashMap<K, TournamentScore> cards) {
        List<K> keys = new ArrayList<>(cards.keySet());
        keys.sort(Comparator.comparingDouble((K k) -> cards.get(k).score()).reversed()
                .thenComparing(Comparator.comparingInt((K k) -> cards.get(k).count()).reversed()));
        return keys;
    }
}
