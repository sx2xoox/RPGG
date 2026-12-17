package gg.resona.combat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable damage contribution snapshot of one victim: player UUID → damage dealt (health and shield
 * actually removed, overkill excluded). Loot and XP modules use {@link #eligible(double)} to apply the
 * "less than 10% contribution gets nothing" rule.
 */
public record Contributions(Map<UUID, Double> damage, double total) {

    public static final Contributions EMPTY = new Contributions(Map.of(), 0);

    public Contributions {
        damage = Collections.unmodifiableMap(new LinkedHashMap<>(damage));
    }

    public double share(UUID player) {
        if (total <= 0) return 0;
        return damage.getOrDefault(player, 0.0) / total;
    }

    /** Players whose share is at least {@code minShare}, highest contribution first. */
    public List<UUID> eligible(double minShare) {
        List<Map.Entry<UUID, Double>> list = new ArrayList<>(damage.entrySet());
        list.sort(Map.Entry.<UUID, Double>comparingByValue().reversed());
        List<UUID> out = new ArrayList<>();
        for (Map.Entry<UUID, Double> e : list) {
            if (total > 0 && e.getValue() / total >= minShare) out.add(e.getKey());
        }
        return out;
    }

    /** Highest contributor or null when nobody dealt damage. */
    public UUID top() {
        UUID best = null;
        double max = 0;
        for (Map.Entry<UUID, Double> e : damage.entrySet()) {
            if (e.getValue() > max) {
                max = e.getValue();
                best = e.getKey();
            }
        }
        return best;
    }

    public boolean isEmpty() {
        return damage.isEmpty();
    }
}
