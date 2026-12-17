package gg.resona.economy.common;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * One in-flight economy operation per player (bank move, mail claim, market buy...). A second click while the first
 * is still waiting for the database is ignored, so double clicks can never run an operation twice. A lock that is not
 * released (lost callback) expires after {@code timeoutMillis}. Main thread only.
 */
public final class OpGuard {

    private final Map<UUID, Long> busy = new HashMap<>();
    private final long timeoutMillis;

    public OpGuard(long timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    /** Takes the player's lock; false while another operation runs. */
    public boolean begin(UUID player) {
        long now = System.currentTimeMillis();
        Long since = busy.get(player);
        if (since != null && now - since < timeoutMillis) return false;
        busy.put(player, now);
        return true;
    }

    public void end(UUID player) {
        busy.remove(player);
    }

    public boolean isBusy(UUID player) {
        Long since = busy.get(player);
        return since != null && System.currentTimeMillis() - since < timeoutMillis;
    }

    public void clear(UUID player) {
        busy.remove(player);
    }
}
