package gg.resona.adventure.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Participation scores of one event instance (docs/modules/diversity_world.md §2.4). Pure: time is passed in.
 * <p>
 * A score is everything a player did for the event: damage to its monsters, objectives (shards, sealing, escort time)
 * and support (healing and shields on the people fighting it, buffs, hits taken from its monsters). Shares are measured
 * against a <b>reference</b> score rather than the top score alone: {@code max(35% of top, min(top, 2 × mean))}. In a
 * group of two or three that is the top score; in a crowd of twenty it drops toward twice the average, so one very
 * strong player does not push everyone else under the bar, while the 35% floor keeps a crowd of idle alts from
 * dragging the bar down for a leecher.
 */
public final class Contribution {

    /** Lowest reference as a fraction of the top score. */
    public static final double REFERENCE_FLOOR = 0.35;

    private final Map<UUID, Double> scores = new HashMap<>();
    private final Map<UUID, Double> support = new HashMap<>();
    private final Map<UUID, Long> last = new HashMap<>();

    public void add(UUID player, double amount, long now) {
        if (player == null || !(amount > 0) || !Double.isFinite(amount)) return;
        scores.merge(player, amount, Double::sum);
        last.put(player, now);
    }

    /** Support score (heals, shields, buffs, hits taken): counts like damage and is also kept apart for the summary. */
    public void addSupport(UUID player, double amount, long now) {
        if (player == null || !(amount > 0) || !Double.isFinite(amount)) return;
        add(player, amount, now);
        support.merge(player, amount, Double::sum);
    }

    public double score(UUID player) {
        return scores.getOrDefault(player, 0.0);
    }

    /** Part of the score that came from support. */
    public double supportScore(UUID player) {
        return support.getOrDefault(player, 0.0);
    }

    public boolean has(UUID player) {
        return scores.containsKey(player);
    }

    public double top() {
        double t = 0;
        for (double v : scores.values()) t = Math.max(t, v);
        return t;
    }

    public double total() {
        double t = 0;
        for (double v : scores.values()) t += v;
        return t;
    }

    /** Score that counts as a full share (see the class comment). */
    public double reference() {
        double top = top();
        if (top <= 0) return 0;
        double mean = total() / scores.size();
        return Math.max(REFERENCE_FLOOR * top, Math.min(top, 2 * mean));
    }

    /** Score relative to the reference (0..1, capped); 0 for unknown players. */
    public double share(UUID player) {
        double ref = reference();
        return ref <= 0 ? 0 : Math.min(1, score(player) / ref);
    }

    public int size() {
        return scores.size();
    }

    public List<UUID> participants() {
        return new ArrayList<>(scores.keySet());
    }

    public List<UUID> eligible(double minShare, long now, long recentMillis) {
        List<UUID> out = new ArrayList<>();
        double ref = reference();
        if (ref <= 0) return out;
        for (Map.Entry<UUID, Double> e : scores.entrySet()) {
            if (e.getValue() / ref + 1e-9 < minShare) continue;
            Long at = last.get(e.getKey());
            if (at == null || now - at > recentMillis) continue;
            out.add(e.getKey());
        }
        out.sort((a, b) -> Double.compare(score(b), score(a)));
        return out;
    }
}
