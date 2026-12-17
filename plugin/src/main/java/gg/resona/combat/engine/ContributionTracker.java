package gg.resona.combat.engine;

import gg.resona.combat.Contributions;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Damage contributions per victim entity. Entries are removed on death/removal and swept when stale
 * so the map never grows with entities that silently disappeared. Pure (time is passed in).
 */
public final class ContributionTracker {

    private static final class Entry {
        final Map<UUID, Double> byPlayer = new LinkedHashMap<>(4);
        double total;
        long lastHit;
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public void record(UUID victim, UUID player, double amount, long now) {
        if (victim == null || player == null || !(amount > 0) || !Double.isFinite(amount)) return;
        Entry e = entries.computeIfAbsent(victim, k -> new Entry());
        e.byPlayer.merge(player, amount, Double::sum);
        e.total += amount;
        e.lastHit = now;
    }

    public Contributions snapshot(UUID victim) {
        Entry e = entries.get(victim);
        if (e == null) return Contributions.EMPTY;
        return new Contributions(e.byPlayer, e.total);
    }

    public Contributions remove(UUID victim) {
        Entry e = entries.remove(victim);
        if (e == null) return Contributions.EMPTY;
        return new Contributions(e.byPlayer, e.total);
    }

    /** Forgets a player's contribution everywhere (not used on logout: contributions survive relogs). */
    public void reset(UUID victim) {
        entries.remove(victim);
    }

    /**
     * Drops entries whose victim is gone ({@code alive} false) or that received no damage for
     * {@code maxIdleMillis} (the victim reset or was abandoned).
     */
    public int sweep(long now, long maxIdleMillis, Predicate<UUID> alive) {
        int removed = 0;
        Iterator<Map.Entry<UUID, Entry>> it = entries.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Entry> en = it.next();
            if (now - en.getValue().lastHit > maxIdleMillis || !alive.test(en.getKey())) {
                it.remove();
                removed++;
            }
        }
        return removed;
    }

    public int size() {
        return entries.size();
    }
}
