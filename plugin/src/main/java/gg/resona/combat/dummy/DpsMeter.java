package gg.resona.combat.dummy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Damage-per-second measurement per attacker over a sliding window. A measuring session starts with
 * the first hit and ends after {@code idleMillis} without hits; finished sessions are returned by
 * {@link #pollFinished(long)} for a summary. Pure; time in milliseconds is passed in.
 */
public final class DpsMeter {

    public record Summary(UUID attacker, double windowDps, double total, int hits, double maxHit, long durationMillis) {
    }

    private record Hit(long at, double amount) {
    }

    private static final class Session {
        final ArrayDeque<Hit> window = new ArrayDeque<>();
        double windowSum;
        final long startedAt;
        long lastHit;
        double total;
        int hits;
        double maxHit;

        Session(long now) {
            this.startedAt = now;
        }
    }

    private final long windowMillis;
    private final long idleMillis;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public DpsMeter(long windowMillis, long idleMillis) {
        this.windowMillis = Math.max(1000, windowMillis);
        this.idleMillis = Math.max(500, idleMillis);
    }

    public void record(UUID attacker, double amount, long now) {
        if (!(amount > 0) || !Double.isFinite(amount)) return;
        Session s = sessions.get(attacker);
        if (s == null || now - s.lastHit > idleMillis) {
            s = new Session(now);
            sessions.put(attacker, s);
        }
        s.window.add(new Hit(now, amount));
        s.windowSum += amount;
        s.lastHit = now;
        s.total += amount;
        s.hits++;
        s.maxHit = Math.max(s.maxHit, amount);
        trim(s, now);
    }

    private void trim(Session s, long now) {
        while (!s.window.isEmpty() && now - s.window.peekFirst().at() > windowMillis) {
            s.windowSum -= s.window.pollFirst().amount();
        }
        if (s.window.isEmpty()) s.windowSum = 0;
    }

    /**
     * DPS over the window. Early in a session the divisor is the elapsed time (at least 1 s) so the
     * number is meaningful from the first seconds. Read-only: a live read after a long server stall
     * must not drop hits the end-of-session summary still counts (it showed "0 DPS" with a 392 total).
     */
    public double dps(UUID attacker, long now) {
        Session s = sessions.get(attacker);
        if (s == null) return 0;
        double sum = 0;
        for (Hit h : s.window) {
            if (now - h.at() <= windowMillis) sum += h.amount();
        }
        double span = Math.min(windowMillis, Math.max(1000, now - s.startedAt));
        return sum / (span / 1000.0);
    }

    public Summary current(UUID attacker, long now) {
        Session s = sessions.get(attacker);
        if (s == null) return null;
        return new Summary(attacker, dps(attacker, now), s.total, s.hits, s.maxHit, s.lastHit - s.startedAt);
    }

    /** Ends sessions idle for longer than the idle timeout and returns their summaries. */
    public List<Summary> pollFinished(long now) {
        List<Summary> out = new ArrayList<>();
        Iterator<Map.Entry<UUID, Session>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Session> e = it.next();
            Session s = e.getValue();
            if (now - s.lastHit > idleMillis) {
                // Window DPS as of the last hit, so idle time does not dilute the result.
                trim(s, s.lastHit);
                double span = Math.min(windowMillis, Math.max(1000, s.lastHit - s.startedAt));
                out.add(new Summary(e.getKey(), s.windowSum / (span / 1000.0), s.total, s.hits, s.maxHit, s.lastHit - s.startedAt));
                it.remove();
            }
        }
        return out;
    }

    public boolean isEmpty() {
        return sessions.isEmpty();
    }

    public void clear() {
        sessions.clear();
    }
}
