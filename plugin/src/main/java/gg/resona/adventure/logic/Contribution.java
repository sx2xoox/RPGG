package gg.resona.adventure.logic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Participation scores of one event instance (docs/modules/diversity_world.md §2.4). Pure: time is passed in.
 * A player is eligible when their score is at least {@code minShare} of the top score and they contributed within
 * the last {@code recentMillis}.
 */
public final class Contribution {

    private final Map<UUID, Double> scores = new HashMap<>();
    private final Map<UUID, Long> last = new HashMap<>();

    public void add(UUID player, double amount, long now) {
        if (player == null || !(amount > 0) || !Double.isFinite(amount)) return;
        scores.merge(player, amount, Double::sum);
        last.put(player, now);
    }

    public double score(UUID player) {
        return scores.getOrDefault(player, 0.0);
    }

    public double top() {
        double t = 0;
        for (double v : scores.values()) t = Math.max(t, v);
        return t;
    }

    /** Score relative to the top score (0..1); 0 for unknown players. */
    public double share(UUID player) {
        double t = top();
        return t <= 0 ? 0 : score(player) / t;
    }

    public int size() {
        return scores.size();
    }

    public List<UUID> participants() {
        return new ArrayList<>(scores.keySet());
    }

    public List<UUID> eligible(double minShare, long now, long recentMillis) {
        List<UUID> out = new ArrayList<>();
        double t = top();
        if (t <= 0) return out;
        for (Map.Entry<UUID, Double> e : scores.entrySet()) {
            if (e.getValue() / t + 1e-9 < minShare) continue;
            Long at = last.get(e.getKey());
            if (at == null || now - at > recentMillis) continue;
            out.add(e.getKey());
        }
        out.sort((a, b) -> Double.compare(score(b), score(a)));
        return out;
    }
}
