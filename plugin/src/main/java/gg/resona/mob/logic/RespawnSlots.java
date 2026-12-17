package gg.resona.mob.logic;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Respawn timers of one spawn group: every death/despawn blocks a slot until its timer expires.
 * Timers are monotonic tick values.
 */
public final class RespawnSlots {

    private final Deque<Long> readyAt = new ArrayDeque<>();

    /** Blocks one slot until {@code now + delay}. Timers are kept sorted by insertion (delays are constant per group). */
    public void block(long now, long delay) {
        if (delay <= 0) return;
        long t = now + delay;
        if (!readyAt.isEmpty() && readyAt.peekLast() > t) {
            // Delay changed by a reload: keep the queue ordered.
            Deque<Long> copy = new ArrayDeque<>();
            while (!readyAt.isEmpty() && readyAt.peekLast() > t) copy.addFirst(readyAt.pollLast());
            readyAt.addLast(t);
            readyAt.addAll(copy);
            return;
        }
        readyAt.addLast(t);
    }

    /** Slots still blocked at {@code now} (expired timers are dropped). */
    public int cooling(long now) {
        while (!readyAt.isEmpty() && readyAt.peekFirst() <= now) readyAt.pollFirst();
        return readyAt.size();
    }

    public void clear() {
        readyAt.clear();
    }
}
