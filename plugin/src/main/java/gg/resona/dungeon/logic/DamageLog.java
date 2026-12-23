package gg.resona.dungeon.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Damage dealt per player, split into the parts of a run. Pure; main thread. */
public final class DamageLog {

    public enum Part { ROOMS, GUARDIAN }

    /** One player's total over the chosen parts. {@code share} is of everyone's damage, {@code bar} of the highest. */
    public record Row(UUID id, int rank, double damage, double share, double bar, double perSecond, double maxHit, int hits) {
    }

    private static final class Tally {
        double damage;
        double maxHit;
        int hits;
    }

    private final Map<UUID, Map<Part, Tally>> players = new LinkedHashMap<>();
    private final Map<Part, Long> millis = new EnumMap<>(Part.class);

    /** Lists a player even before (or without) any damage. */
    public void join(UUID id) {
        players.computeIfAbsent(id, k -> new EnumMap<>(Part.class));
    }

    public void hit(UUID id, Part part, double amount) {
        if (!(amount > 0) || !Double.isFinite(amount)) return;
        join(id);
        Tally t = players.get(id).computeIfAbsent(part, k -> new Tally());
        t.damage += amount;
        t.maxHit = Math.max(t.maxHit, amount);
        t.hits++;
    }

    /** How long a part lasted (so far). */
    public void time(Part part, long ms) {
        millis.put(part, Math.max(0, ms));
    }

    public long time(Part part) {
        return part == null ? millis.values().stream().mapToLong(Long::longValue).sum() : millis.getOrDefault(part, 0L);
    }

    public double total(Part part) {
        double sum = 0;
        for (UUID id : players.keySet()) sum += tally(id, part).damage;
        return sum;
    }

    /** Everyone, highest damage first; {@code part} null = the whole run. */
    public List<Row> rows(Part part) {
        double total = total(part), top = 0;
        double seconds = Math.max(1, time(part) / 1000.0);
        Map<UUID, Tally> sums = new LinkedHashMap<>();
        for (UUID id : players.keySet()) {
            Tally t = tally(id, part);
            sums.put(id, t);
            top = Math.max(top, t.damage);
        }
        List<Map.Entry<UUID, Tally>> order = new ArrayList<>(sums.entrySet());
        order.sort(Comparator.comparingDouble((Map.Entry<UUID, Tally> e) -> e.getValue().damage).reversed());
        List<Row> out = new ArrayList<>(order.size());
        for (Map.Entry<UUID, Tally> e : order) {
            Tally t = e.getValue();
            out.add(new Row(e.getKey(), out.size() + 1, t.damage, total <= 0 ? 0 : t.damage / total,
                    top <= 0 ? 0 : t.damage / top, t.damage / seconds, t.maxHit, t.hits));
        }
        return out;
    }

    /** The first {@code limit} rows; a viewer further down takes the last place, with their real rank. */
    public static List<Row> visible(List<Row> rows, int limit, UUID viewer) {
        if (rows.size() <= limit) return rows;
        List<Row> out = new ArrayList<>(rows.subList(0, limit));
        for (Row r : rows.subList(limit, rows.size())) if (r.id().equals(viewer)) out.set(limit - 1, r);
        return out;
    }

    private Tally tally(UUID id, Part part) {
        Tally sum = new Tally();
        players.getOrDefault(id, Map.of()).forEach((p, t) -> {
            if (part != null && p != part) return;
            sum.damage += t.damage;
            sum.maxHit = Math.max(sum.maxHit, t.maxHit);
            sum.hits += t.hits;
        });
        return sum;
    }
}
