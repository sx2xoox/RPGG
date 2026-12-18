package gg.resona.social.common;

import gg.resona.data.Database;
import gg.resona.data.SqlFunction;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs the social module's database work strictly in submission order, also on MySQL where {@link Database#async}
 * uses a thread pool. A failed step never blocks the ones after it. Results complete on the database thread.
 */
public final class SerialWriter {

    private final Database db;
    private final Logger log;
    private CompletableFuture<?> tail = CompletableFuture.completedFuture(null);

    public SerialWriter(Database db, Logger log) {
        this.db = db;
        this.log = log;
    }

    /** Queues a transaction after every earlier one. */
    public synchronized <T> CompletableFuture<T> transaction(SqlFunction<T> fn) {
        CompletableFuture<T> next = tail.handle((x, err) -> null).thenCompose(x -> db.transaction(fn));
        tail = next;
        return next;
    }

    /** Waits for queued work (shutdown). */
    public void drain(long seconds) {
        CompletableFuture<?> t;
        synchronized (this) {
            t = tail;
        }
        try {
            t.handle((x, err) -> null).get(seconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.log(Level.SEVERE, "[social] pending database work did not finish", e);
        }
    }
}
