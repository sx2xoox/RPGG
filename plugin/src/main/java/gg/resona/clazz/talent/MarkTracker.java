package gg.resona.clazz.talent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Remembers when a character last hit a target with a skill, for {@code marked_by} conditions. Only skills
 * some character's talents refer to are recorded, so the map stays small. Time is wall-clock millis.
 */
public final class MarkTracker {

    /** Marks older than this are dropped by {@link #sweep}. */
    public static final long MAX_AGE_MILLIS = 60_000;

    private record Key(UUID caster, UUID target, String skill) {
    }

    private final Map<Key, Long> marks = new HashMap<>();

    public void mark(UUID caster, UUID target, String skill, long now) {
        marks.put(new Key(caster, target, skill), now);
    }

    public boolean marked(UUID caster, UUID target, String skill, double seconds, long now) {
        Long at = marks.get(new Key(caster, target, skill));
        return at != null && now - at <= seconds * 1000;
    }

    public void forgetCaster(UUID caster) {
        marks.keySet().removeIf(k -> k.caster.equals(caster));
    }

    public void sweep(long now) {
        for (Iterator<Long> it = marks.values().iterator(); it.hasNext(); ) {
            if (now - it.next() > MAX_AGE_MILLIS) it.remove();
        }
    }

    public int size() {
        return marks.size();
    }

    public void clear() {
        marks.clear();
    }
}
