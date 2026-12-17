package gg.resona.hud.layout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Notification stack (pure; time is passed in). At most {@code maxVisible} entries are shown, oldest first; each
 * shows for its own duration from the moment it becomes visible. When the stack is full a new entry replaces the
 * lowest-priority visible one if it outranks it, otherwise it waits in a priority queue (higher priority first,
 * then arrival). Queued entries older than {@code maxQueueAgeMs} are dropped: a pickup notice that could not be
 * shown within a few seconds is no longer news. Entries with the same non-null key merge: the payload is replaced
 * and a visible entry's timer restarts (used for "×3" loot tallies).
 */
public final class ToastStack<T> {

    public static final class Entry<T> {
        private final String key;
        private final int priority;
        private final long seq;
        private final long queuedAt;
        private T payload;
        private long duration;
        private long expiresAt;

        Entry(String key, int priority, long seq, long queuedAt, T payload, long duration) {
            this.key = key;
            this.priority = priority;
            this.seq = seq;
            this.queuedAt = queuedAt;
            this.payload = payload;
            this.duration = duration;
        }

        public String key() {
            return key;
        }

        public int priority() {
            return priority;
        }

        public T payload() {
            return payload;
        }

        public long expiresAt() {
            return expiresAt;
        }

        /** Arrival order (unique per stack). */
        public long seq() {
            return seq;
        }
    }

    private final List<Entry<T>> visible = new ArrayList<>();
    private final List<Entry<T>> queue = new ArrayList<>();
    private int maxVisible;
    private int maxQueued;
    private long maxQueueAgeMs;
    private long seq;
    private int version;

    public ToastStack(int maxVisible, int maxQueued, long maxQueueAgeMs) {
        configure(maxVisible, maxQueued, maxQueueAgeMs);
    }

    /** Applies new limits; entries beyond a reduced {@code maxVisible} go back to the queue (newest first). */
    public void configure(int maxVisible, int maxQueued, long maxQueueAgeMs) {
        this.maxVisible = Math.max(1, maxVisible);
        this.maxQueued = Math.max(0, maxQueued);
        this.maxQueueAgeMs = Math.max(0, maxQueueAgeMs);
        while (visible.size() > this.maxVisible) {
            Entry<T> e = visible.removeLast();
            enqueue(e);
            version++;
        }
        trimQueue();
    }

    public int maxVisible() {
        return maxVisible;
    }

    /** Changes whenever the visible list or a visible payload changes. */
    public int version() {
        return version;
    }

    public List<Entry<T>> visible() {
        return Collections.unmodifiableList(visible);
    }

    public int queued() {
        return queue.size();
    }

    public boolean isEmpty() {
        return visible.isEmpty() && queue.isEmpty();
    }

    public void clear() {
        if (!visible.isEmpty()) version++;
        visible.clear();
        queue.clear();
    }

    /**
     * Adds or merges an entry.
     *
     * @return true when the visible list changed
     */
    public boolean push(String key, T payload, int priority, long durationMs, long now) {
        long dur = Math.max(1, durationMs);
        if (key != null) {
            for (Entry<T> e : visible) {
                if (key.equals(e.key)) {
                    e.payload = payload;
                    e.duration = dur;
                    e.expiresAt = now + dur;
                    version++;
                    return true;
                }
            }
            for (Entry<T> e : queue) {
                if (key.equals(e.key)) {
                    e.payload = payload;
                    e.duration = dur;
                    return false;
                }
            }
        }
        Entry<T> e = new Entry<>(key, priority, seq++, now, payload, dur);
        if (visible.size() < maxVisible) {
            show(e, now);
            return true;
        }
        Entry<T> weakest = null;
        for (Entry<T> v : visible) {
            if (weakest == null || v.priority < weakest.priority) weakest = v;
        }
        if (weakest != null && priority > weakest.priority) {
            visible.remove(weakest);
            show(e, now);
            return true;
        }
        enqueue(e);
        trimQueue();
        return false;
    }

    /**
     * Expires visible entries, drops stale queued ones and promotes queued entries into free places.
     *
     * @return true when the visible list changed
     */
    public boolean tick(long now) {
        boolean changed = visible.removeIf(e -> now >= e.expiresAt);
        if (maxQueueAgeMs > 0) queue.removeIf(e -> now - e.queuedAt > maxQueueAgeMs);
        while (visible.size() < maxVisible && !queue.isEmpty()) {
            show(queue.removeFirst(), now);
            changed = true;
        }
        if (changed) version++;
        return changed;
    }

    private void show(Entry<T> e, long now) {
        e.expiresAt = now + e.duration;
        visible.add(e);
        version++;
    }

    private void enqueue(Entry<T> e) {
        int i = 0;
        while (i < queue.size()) {
            Entry<T> q = queue.get(i);
            if (q.priority < e.priority || (q.priority == e.priority && q.seq > e.seq)) break;
            i++;
        }
        queue.add(i, e);
    }

    private void trimQueue() {
        while (queue.size() > maxQueued) queue.removeLast();
    }
}
